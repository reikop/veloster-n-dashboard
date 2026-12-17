package com.veloster.dashboard;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Minimal DTLS 1.2 server for WebRTC data channels: one suite
 * (ECDHE-ECDSA-AES128-GCM-SHA256, P-256), no client certificate, no
 * HelloVerifyRequest, no renegotiation. Retransmits a flight when the
 * browser retransmits its previous one.
 */
final class Dtls {
    interface Wire { void send(byte[] datagram)throws IOException; }
    interface App { void connected(); void closed(); }

    /** Fixed server identity: P-256 private scalar and its self-signed certificate. */
    static final class Identity {
        final BigInteger key; final byte[] cert;
        Identity(BigInteger key,byte[] cert){this.key=key;this.cert=cert;}
        String fingerprint()throws GeneralSecurityException{
            byte[] h=MessageDigest.getInstance("SHA-256").digest(cert);
            StringBuilder s=new StringBuilder();
            for(byte b:h){if(s.length()>0)s.append(':');s.append(Integer.toHexString(256+(b&255)).substring(1).toUpperCase(java.util.Locale.US));}
            return s.toString();
        }
    }

    private static final int CHANGE_CIPHER=20,ALERT=21,HANDSHAKE=22,APPLICATION=23;
    private static final int CLIENT_HELLO=1,SERVER_HELLO=2,CERTIFICATE=11,KEY_EXCHANGE=12,HELLO_DONE=14,CLIENT_KEY=16,FINISHED=20;
    private static final int SUITE=0xC02B;

    private final Identity identity;
    private final Wire wire;
    private final App app;
    private final SecureRandom random;
    private final ByteArrayOutputStream transcript=new ByteArrayOutputStream();
    private final Map<Integer,byte[]> fragments=new HashMap<Integer,byte[]>();
    private final Map<Integer,boolean[]> filled=new HashMap<Integer,boolean[]>();
    private final long[] writeSeq=new long[2];
    private int nextReceive,nextSend;
    private int state; // 0 hello, 1 waiting client key, 2 waiting finished, 3 open, 4 closed
    private byte[] clientRandom,serverRandom,master;
    private boolean ems,renegotiation,pointFormats;
    private BigInteger ephemeral;
    private Gcm readKey,writeKey;
    private byte[] readIv,writeIv;
    private List<byte[]> flight=new ArrayList<byte[]>();  // handshake messages (full headers), epoch 0
    private byte[] finalFinished;                         // server Finished message for resends

    private long helloAt,helloMs,agreeMs,totalMs;
    private static final Object spareLock=new Object();
    private static P256.Spare spare;
    private static boolean preparing;

    /** Computes the next handshake's key and nonce on a low-priority thread. */
    static void prepare(final SecureRandom random){
        synchronized(spareLock){if(spare!=null||preparing)return;preparing=true;}
        Thread t=new Thread(new Runnable(){public void run(){
            P256.Spare next=null;
            try{next=new P256.Spare(random);}
            finally{synchronized(spareLock){spare=next;preparing=false;}}
        }},"N-RTC-prepare");
        t.setDaemon(true);t.setPriority(Thread.MIN_PRIORITY);t.start();
    }
    private static P256.Spare take(SecureRandom random){
        P256.Spare s;
        synchronized(spareLock){s=spare;spare=null;}
        prepare(random);
        return s!=null?s:new P256.Spare(random);
    }
    /** Handshake timing for diagnostics: whole handshake, first flight and key agreement. */
    String timing(){return "dtls "+totalMs+"ms hello "+helloMs+"ms agree "+agreeMs+"ms";}

    Dtls(Identity identity,Wire wire,App app,SecureRandom random){
        this.identity=identity;this.wire=wire;this.app=app;this.random=random;
    }

    boolean open(){return state==3;}

    /** Returns decrypted application payloads; the caller handles them outside this lock. */
    synchronized List<byte[]> receive(byte[] d,int len)throws IOException{
        List<byte[]> appData=new ArrayList<byte[]>();
        int at=0;
        try{
            while(at+13<=len&&state!=4){
                int type=d[at]&255,epoch=u16(d,at+3),n=u16(d,at+11);
                if(at+13+n>len)break;
                byte[] seqBytes=P256.slice(d,at+3,8);
                byte[] body;
                if(epoch==0)body=P256.slice(d,at+13,n);
                else if(epoch==1&&readKey!=null){
                    if(n<24){at+=13+n;continue;}
                    byte[] nonce=new byte[12];System.arraycopy(readIv,0,nonce,0,4);System.arraycopy(d,at+13,nonce,4,8);
                    byte[] aad=aad(seqBytes,type,n-24);
                    body=readKey.open(nonce,aad,d,at+21,n-8);
                    if(body==null){at+=13+n;continue;}
                }else{at+=13+n;continue;}
                at+=13+n;
                if(type==HANDSHAKE)handshake(body,epoch);
                else if(type==CHANGE_CIPHER){/* keys switch on ClientKeyExchange */}
                else if(type==ALERT){
                    if(body.length>=2&&(body[0]==2||body[1]==0)){state=4;app.closed();}
                }else if(type==APPLICATION&&epoch==1&&state==3)appData.add(body);
            }
        }catch(GeneralSecurityException e){throw new IOException(e);}
        return appData;
    }

    synchronized void send(byte[] payload)throws IOException{
        if(state!=3)throw new IOException("DTLS not open");
        wire.send(record(APPLICATION,1,payload));
    }

    synchronized void close(){
        if(state==3){try{wire.send(record(ALERT,1,new byte[]{1,0}));}catch(IOException ignored){}}
        state=4;
    }

    private void handshake(byte[] body,int epoch)throws IOException,GeneralSecurityException{
        int at=0;
        while(at+12<=body.length){
            int type=body[at]&255,length=u24(body,at+1),seq=u16(body,at+4),off=u24(body,at+6),n=u24(body,at+9);
            if(at+12+n>body.length||off+n>length||length>16384)return;
            if(seq<nextReceive){ // the browser repeated its last flight: ours was lost
                if(RtcServer.debug!=null)RtcServer.trace("dtls repeat type "+type+" seq "+seq+" state "+state);
                if(state==1&&seq==0&&type==CLIENT_HELLO)resendFlight();
                else if(state==3&&type==FINISHED)resendFinal();
                at+=12+n;continue;
            }
            byte[] whole=fragments.get(seq);
            if(whole==null){whole=new byte[12+length];fragments.put(seq,whole);filled.put(seq,new boolean[length]);
                whole[0]=(byte)type;put24(whole,1,length);put16(whole,4,seq);put24(whole,9,length);}
            System.arraycopy(body,at+12,whole,12+off,n);
            boolean[] f=filled.get(seq);for(int i=0;i<n;i++)f[off+i]=true;
            at+=12+n;
            while(fragments.containsKey(nextReceive)&&complete(filled.get(nextReceive))){
                byte[] msg=fragments.remove(nextReceive);filled.remove(nextReceive);nextReceive++;
                process(msg,epoch);
            }
        }
    }

    private static boolean complete(boolean[] f){for(boolean b:f)if(!b)return false;return true;}

    private void process(byte[] msg,int epoch)throws IOException,GeneralSecurityException{
        int type=msg[0]&255;
        if(RtcServer.debug!=null)RtcServer.trace("dtls state "+state+" got "+type+" seq "+(((msg[4]&255)<<8)|(msg[5]&255))+" epoch "+epoch);
        if(state==0&&type==CLIENT_HELLO){clientHello(msg);return;}
        if(state==1&&type==CLIENT_KEY){clientKey(msg);return;}
        if(state==2&&type==FINISHED&&epoch==1){finished(msg);return;}
        alert(10);
    }

    private void clientHello(byte[] msg)throws IOException,GeneralSecurityException{
        helloAt=System.nanoTime();
        int at=12;
        at+=2; // client_version
        clientRandom=P256.slice(msg,at,32);at+=32;
        at+=1+(msg[at]&255);           // session id
        at+=1+(msg[at]&255);           // cookie
        int suites=u16(msg,at);at+=2;
        boolean ok=false;
        for(int i=0;i<suites;i+=2){int s=u16(msg,at+i);if(s==SUITE)ok=true;if(s==0x00FF)renegotiation=true;}
        at+=suites;
        at+=1+(msg[at]&255);           // compression
        boolean p256=false;
        if(at+2<=msg.length){
            int end=at+2+u16(msg,at);at+=2;
            while(at+4<=end){
                int type=u16(msg,at),n=u16(msg,at+2);at+=4;
                if(type==0x0017)ems=true;
                else if(type==0xff01)renegotiation=true;
                else if(type==0x000b)pointFormats=true;
                else if(type==0x000a){for(int i=2;i<n;i+=2)if(u16(msg,at+i)==23)p256=true;}
                at+=n;
            }
        }else p256=true;
        if(!ok||!p256){alert(40);return;}
        transcript.write(msg);

        serverRandom=new byte[32];random.nextBytes(serverRandom);
        ByteArrayOutputStream ext=new ByteArrayOutputStream();
        if(renegotiation)ext.write(new byte[]{(byte)0xff,1,0,1,0});
        if(ems)ext.write(new byte[]{0,0x17,0,0});
        if(pointFormats)ext.write(new byte[]{0,0x0b,0,2,1,0});
        ByteArrayOutputStream sh=new ByteArrayOutputStream();
        sh.write(new byte[]{(byte)0xfe,(byte)0xfd});sh.write(serverRandom);sh.write(0);
        sh.write(SUITE>>8);sh.write(SUITE&255);sh.write(0);
        if(ext.size()>0){sh.write(ext.size()>>8);sh.write(ext.size()&255);sh.write(ext.toByteArray());}

        ByteArrayOutputStream cert=new ByteArrayOutputStream();
        int total=identity.cert.length+3;
        cert.write(total>>16);cert.write(total>>8);cert.write(total);
        cert.write(identity.cert.length>>16);cert.write(identity.cert.length>>8);cert.write(identity.cert.length);
        cert.write(identity.cert);

        P256.Spare spare=take(random);
        ephemeral=spare.ephemeral;
        byte[] point=spare.point;
        ByteArrayOutputStream params=new ByteArrayOutputStream();
        params.write(3);params.write(0);params.write(23);params.write(65);params.write(point);
        ByteArrayOutputStream signed=new ByteArrayOutputStream();
        signed.write(clientRandom);signed.write(serverRandom);signed.write(params.toByteArray());
        byte[] sig=spare.sign(identity.key,signed.toByteArray(),random);
        helloMs=(System.nanoTime()-helloAt)/1000000;
        ByteArrayOutputStream ske=new ByteArrayOutputStream();
        ske.write(params.toByteArray());ske.write(4);ske.write(3);ske.write(sig.length>>8);ske.write(sig.length&255);ske.write(sig);

        flight=new ArrayList<byte[]>();
        flight.add(message(SERVER_HELLO,sh.toByteArray()));
        flight.add(message(CERTIFICATE,cert.toByteArray()));
        flight.add(message(KEY_EXCHANGE,ske.toByteArray()));
        flight.add(message(HELLO_DONE,new byte[0]));
        for(byte[] m:flight)transcript.write(m);
        state=1;
        resendFlight();
    }

    private void clientKey(byte[] msg)throws IOException,GeneralSecurityException{
        int n=msg[12]&255;
        byte[] peer=P256.slice(msg,13,n);
        byte[] pre;
        long agreeAt=System.nanoTime();
        try{pre=P256.agree(ephemeral,peer);}catch(IllegalArgumentException e){alert(47);return;}
        agreeMs=(System.nanoTime()-agreeAt)/1000000;
        transcript.write(msg);
        if(ems)master=prf(pre,"extended master secret",sha(transcript.toByteArray()),48);
        else master=prf(pre,"master secret",cat(clientRandom,serverRandom),48);
        byte[] block=prf(master,"key expansion",cat(serverRandom,clientRandom),40);
        readKey=new Gcm(P256.slice(block,0,16));writeKey=new Gcm(P256.slice(block,16,16));
        readIv=P256.slice(block,32,4);writeIv=P256.slice(block,36,4);
        state=2;
    }

    private void finished(byte[] msg)throws IOException,GeneralSecurityException{
        byte[] expect=prf(master,"client finished",sha(transcript.toByteArray()),12);
        if(msg.length!=24||!MessageDigest.isEqual(expect,P256.slice(msg,12,12))){alert(51);return;}
        transcript.write(msg);
        finalFinished=message(FINISHED,prf(master,"server finished",sha(transcript.toByteArray()),12));
        state=3;
        totalMs=(System.nanoTime()-helloAt)/1000000;
        resendFinal();
        app.connected();
    }

    private void resendFlight()throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        for(byte[] m:flight)out.write(record(HANDSHAKE,0,m));
        wire.send(out.toByteArray());
    }

    private void resendFinal()throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write(record(CHANGE_CIPHER,0,new byte[]{1}));
        out.write(record(HANDSHAKE,1,finalFinished));
        wire.send(out.toByteArray());
    }

    private void alert(int description)throws IOException{
        wire.send(record(ALERT,readKey!=null&&state>=3?1:0,new byte[]{2,(byte)description}));
        state=4;app.closed();
    }

    private byte[] message(int type,byte[] body){
        byte[] m=new byte[12+body.length];
        m[0]=(byte)type;put24(m,1,body.length);put16(m,4,nextSend++);put24(m,6,0);put24(m,9,body.length);
        System.arraycopy(body,0,m,12,body.length);
        return m;
    }

    private byte[] record(int type,int epoch,byte[] payload)throws IOException{
        long seq=writeSeq[epoch]++;
        byte[] seqBytes=new byte[8];put16(seqBytes,0,epoch);
        for(int i=0;i<6;i++)seqBytes[2+i]=(byte)(seq>>>(40-8*i));
        byte[] fragment;
        if(epoch==0)fragment=payload;
        else try{
            byte[] nonce=new byte[12];System.arraycopy(writeIv,0,nonce,0,4);System.arraycopy(seqBytes,0,nonce,4,8);
            byte[] sealed=writeKey.seal(nonce,aad(seqBytes,type,payload.length),payload,0,payload.length);
            fragment=cat(seqBytes,sealed);
        }catch(GeneralSecurityException e){throw new IOException(e);}
        byte[] r=new byte[13+fragment.length];
        r[0]=(byte)type;r[1]=(byte)0xfe;r[2]=(byte)0xfd;
        System.arraycopy(seqBytes,0,r,3,8);put16(r,11,fragment.length);
        System.arraycopy(fragment,0,r,13,fragment.length);
        return r;
    }

    private static byte[] aad(byte[] seq,int type,int length){
        byte[] a=new byte[13];System.arraycopy(seq,0,a,0,8);
        a[8]=(byte)type;a[9]=(byte)0xfe;a[10]=(byte)0xfd;a[11]=(byte)(length>>8);a[12]=(byte)length;
        return a;
    }

    static byte[] prf(byte[] secret,String label,byte[] seed,int n)throws GeneralSecurityException{
        Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret,"HmacSHA256"));
        byte[] ls;
        try{ls=cat(label.getBytes("US-ASCII"),seed);}catch(java.io.UnsupportedEncodingException e){throw new IllegalStateException(e);}
        byte[] out=new byte[n],a=ls;
        for(int at=0;at<n;){
            a=mac.doFinal(a);
            mac.update(a);byte[] block=mac.doFinal(ls);
            int k=Math.min(block.length,n-at);System.arraycopy(block,0,out,at,k);at+=k;
        }
        return out;
    }
    private static byte[] sha(byte[] b)throws GeneralSecurityException{return MessageDigest.getInstance("SHA-256").digest(b);}
    static byte[] cat(byte[] a,byte[] b){byte[] o=new byte[a.length+b.length];System.arraycopy(a,0,o,0,a.length);System.arraycopy(b,0,o,a.length,b.length);return o;}
    static int u16(byte[] b,int at){return ((b[at]&255)<<8)|(b[at+1]&255);}
    static int u24(byte[] b,int at){return ((b[at]&255)<<16)|((b[at+1]&255)<<8)|(b[at+2]&255);}
    static void put16(byte[] b,int at,int v){b[at]=(byte)(v>>8);b[at+1]=(byte)v;}
    static void put24(byte[] b,int at,int v){b[at]=(byte)(v>>16);b[at+1]=(byte)(v>>8);b[at+2]=(byte)v;}
}
