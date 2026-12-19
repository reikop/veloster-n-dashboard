package com.veloster.dashboard;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.CRC32;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * ICE-lite WebRTC data channel endpoint without signaling. The page builds the
 * answer itself from fixed values: ufrag prefix, password, certificate
 * fingerprint and the candidate address. The browser's own ufrag is learned
 * from its first STUN check.
 */
final class RtcServer implements Runnable {
    interface Peer {
        void open(Link link,int stream,String label);
        void message(Link link,int stream,byte[] data,boolean text);
        void closed(Link link);
    }
    interface Filter { boolean allow(InetAddress address); }

    private static final int MAGIC=0x2112A442;
    private static final long IDLE=30_000_000_000L;

    private final DatagramSocket socket;
    private final Dtls.Identity identity;
    private final String prefix;
    private final byte[] password;
    private final Filter filter;
    private final Peer peer;
    private final SecureRandom random=new SecureRandom();
    private final Map<SocketAddress,Link> links=new HashMap<SocketAddress,Link>();
    private volatile boolean closed;
    /** Optional diagnostics sink (tests and adb logs). */
    static volatile java.io.PrintStream debug;
    /** One line per connection (Stream points this at logcat). */
    static volatile java.io.PrintStream log;
    static void note(String s){java.io.PrintStream l=log;if(l!=null)l.println("N-RTC "+s);}
    static void trace(String s){java.io.PrintStream d=debug;if(d!=null)d.println(System.currentTimeMillis()%100000+" rtc "+s);}

    RtcServer(DatagramSocket socket,Dtls.Identity identity,String prefix,String password,Filter filter,Peer peer)throws IOException{
        this.socket=socket;this.identity=identity;this.prefix=prefix;
        this.password=password.getBytes("US-ASCII");this.filter=filter;this.peer=peer;
        Dtls.prepare(random);
    }

    /** One browser peer connection. Callbacks for a link run on its own thread, in order. */
    final class Link {
        final InetSocketAddress address;
        final String username;
        final Dtls dtls;
        final Sctp sctp;
        private final ExecutorService events=Executors.newSingleThreadExecutor();
        private volatile long seen=System.nanoTime();
        private volatile boolean ended;

        Link(final InetSocketAddress address,String username){
            this.address=address;this.username=username;
            dtls=new Dtls(identity,new Dtls.Wire(){public void send(byte[] d)throws IOException{
                socket.send(new DatagramPacket(d,d.length,address));
            }},new Dtls.App(){
                public void connected(){note("connected "+address+" "+dtls.timing());}
                public void closed(){end();}
            },random);
            sctp=new Sctp(new Sctp.Out(){public void send(byte[] p)throws IOException{dtls.send(p);}},
                new Sctp.Channels(){
                    public void open(final int stream,final String label){post(new Runnable(){public void run(){peer.open(Link.this,stream,label);}});}
                    public void message(final int stream,final byte[] data,final boolean text){post(new Runnable(){public void run(){peer.message(Link.this,stream,data,text);}});}
                    public void closed(int stream){}
                    public void lost(){end();}
                },random);
        }
        void send(int stream,String text)throws IOException{sctp.send(stream,text.getBytes("UTF-8"),true);}
        void send(int stream,byte[] data)throws IOException{sctp.send(stream,data,false);}
        int buffered(){return sctp.buffered();}
        int unsent(){return sctp.unsent();}
        boolean lossy(int stream){return sctp.lossy(stream);}
        boolean open(){return !ended&&sctp.established();}
        void close(){dtls.close();end();}
        private void post(Runnable r){if(!ended)try{events.execute(r);}catch(RuntimeException ignored){}}
        private void end(){
            trace("end "+address+" "+username);
            synchronized(RtcServer.this){if(links.get(address)==this)links.remove(address);}
            if(ended)return;
            ended=true;
            events.execute(new Runnable(){public void run(){peer.closed(Link.this);}});
            events.shutdown();
        }
    }

    public void run(){
        Thread ticker=new Thread(new Runnable(){public void run(){
            while(!closed){
                try{Thread.sleep(100);}catch(InterruptedException e){return;}
                List<Link> all;
                synchronized(RtcServer.this){all=new ArrayList<Link>(links.values());}
                long now=System.nanoTime();
                for(Link l:all){
                    if(now-l.seen>IDLE){l.close();continue;}
                    try{l.sctp.tick();}catch(IOException e){l.close();}
                }
            }
        }},"N-RTC-tick");
        ticker.setDaemon(true);ticker.start();
        byte[] buf=new byte[2048];
        try{
            while(!closed){
                DatagramPacket packet=new DatagramPacket(buf,buf.length);
                socket.receive(packet);
                InetSocketAddress from=(InetSocketAddress)packet.getSocketAddress();
                if(!filter.allow(from.getAddress())){if(debug!=null)trace("refused "+from);continue;}
                int n=packet.getLength(),first=buf[0]&255;
                if(debug!=null)trace("udp "+n+" from "+from+" type "+first);
                try{
                    if(first<4)stun(buf,n,from);
                    else if(first>=20&&first<=63){
                        Link l;
                        synchronized(this){l=links.get(from);}
                        if(l==null)continue;
                        l.seen=System.nanoTime();
                        for(byte[] payload:l.dtls.receive(buf,n))l.sctp.receive(payload);
                    }
                }catch(IOException|RuntimeException e){
                    trace("drop "+from+" "+e);
                    if(debug!=null)e.printStackTrace(debug);
                    Link l;synchronized(this){l=links.get(from);}
                    if(l!=null)l.close();
                }
            }
        }catch(IOException ignored){
        }finally{stop();}
    }

    synchronized void stop(){
        closed=true;socket.close();
        for(Link l:new ArrayList<Link>(links.values()))l.close();
    }

    private void stun(byte[] b,int n,InetSocketAddress from)throws IOException{
        if(n<20||Dtls.u16(b,0)!=0x0001||(int)Sctp.u32(b,4)!=MAGIC||Dtls.u16(b,2)+20!=n)return;
        String username=null;int integrity=-1;
        for(int at=20;at+4<=n;){
            int type=Dtls.u16(b,at),len=Dtls.u16(b,at+2);
            if(at+4+len>n)return;
            if(type==0x0006)username=new String(b,at+4,len,"UTF-8");
            else if(type==0x0008&&len==20){integrity=at;break;}
            at+=4+((len+3)&~3);
        }
        if(username==null||integrity<0){trace("stun missing fields");return;}
        int colon=username.indexOf(':');
        if(colon<=0||!username.substring(0,colon).startsWith(prefix))return;
        byte[] signed=P256.slice(b,0,integrity);
        Dtls.put16(signed,2,integrity+24-20);
        if(!MessageDigest.isEqual(hmac(signed),P256.slice(b,integrity+4,20))){if(debug!=null)trace("stun integrity mismatch "+username);return;}

        Link l;
        synchronized(this){
            l=links.get(from);
            if(l!=null&&!l.username.equals(username)){l.close();l=null;}
            if(l==null){
                if(links.size()>=4)return;
                l=new Link(from,username);links.put(from,l);
            }
        }
        l.seen=System.nanoTime();

        byte[] ip=from.getAddress().getAddress();
        byte[] r=new byte[20+8+ip.length+24+8];
        Dtls.put16(r,0,0x0101);
        System.arraycopy(b,4,r,4,16);
        int at=20;
        Dtls.put16(r,at,0x0020);Dtls.put16(r,at+2,4+ip.length);r[at+5]=(byte)(ip.length==4?1:2);
        Dtls.put16(r,at+6,from.getPort()^(MAGIC>>>16));
        for(int i=0;i<ip.length;i++)r[at+8+i]=(byte)(ip[i]^r[4+i]);
        at+=8+ip.length;
        Dtls.put16(r,2,at+24-20);
        byte[] mac=hmac(P256.slice(r,0,at));
        Dtls.put16(r,at,0x0008);Dtls.put16(r,at+2,20);System.arraycopy(mac,0,r,at+4,20);
        at+=24;
        Dtls.put16(r,2,at+8-20);
        CRC32 crc=new CRC32();crc.update(r,0,at);
        int fp=(int)crc.getValue()^0x5354554e;
        Dtls.put16(r,at,0x8028);Dtls.put16(r,at+2,4);
        r[at+4]=(byte)(fp>>24);r[at+5]=(byte)(fp>>16);r[at+6]=(byte)(fp>>8);r[at+7]=(byte)fp;
        socket.send(new DatagramPacket(r,r.length,from));
    }

    private byte[] hmac(byte[] data){
        try{
            Mac mac=Mac.getInstance("HmacSHA1");mac.init(new SecretKeySpec(password,"HmacSHA1"));
            return mac.doFinal(data);
        }catch(java.security.GeneralSecurityException e){throw new IllegalStateException(e);}
    }
}
