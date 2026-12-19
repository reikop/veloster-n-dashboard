package com.veloster.dashboard;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Passive SCTP association over DTLS (RFC 8261) with WebRTC data channels
 * (RFC 8831/8832); the browser initiates. Channels are reliable and ordered,
 * except an unordered channel opened without retransmissions: its messages are
 * never resent and are skipped with FORWARD-TSN (RFC 3758) once overdue.
 */
final class Sctp {
    interface Out { void send(byte[] packet)throws IOException; }
    interface Channels {
        void open(int stream,String label);
        void message(int stream,byte[] data,boolean text);
        void closed(int stream);
        void lost();
    }

    private static final long FAST_AGAIN=150_000_000L;
    private static final int PORT=5000,FRAGMENT=1100,PACKET=1160,WINDOW=128*1024;
    private static final int DCEP=50,STRING=51,BINARY=53,STRING_EMPTY=56,BINARY_EMPTY=57;

    private final Out out;
    private final Channels channels;
    private final int myTag;
    private final byte[] cookie=new byte[16];
    private int peerTag;
    private boolean established,gone;
    private long cumulative;                // last in-order TSN received
    private final TreeMap<Long,byte[]> early=new TreeMap<Long,byte[]>();  // out-of-order DATA chunks
    private final Map<Integer,ByteArrayOutputStream> partial=new HashMap<Integer,ByteArrayOutputStream>();
    private long nextTsn;
    private long peerWindow=WINDOW;
    private final Map<Integer,Integer> ssn=new HashMap<Integer,Integer>();
    private final java.util.Set<Integer> lossy=new java.util.HashSet<Integer>();
    private final LinkedList<Chunk> waiting=new LinkedList<Chunk>();
    private final TreeMap<Long,Chunk> flight=new TreeMap<Long,Chunk>();
    private int inFlight;
    private long rto=400_000_000L;
    private int strikes;
    private long reconfigSeq;

    private static final class Chunk {
        final byte[] bytes;final long tsn;final boolean lossy;long sent;int misses;boolean abandoned;
        Chunk(byte[] bytes,long tsn,boolean lossy){this.bytes=bytes;this.tsn=tsn;this.lossy=lossy;}
    }

    Sctp(Out out,Channels channels,SecureRandom random){
        this.out=out;this.channels=channels;
        int tag;do{tag=random.nextInt();}while(tag==0);
        myTag=tag;random.nextBytes(cookie);
        nextTsn=random.nextInt()&0x3fffffffL; // no wrap within a session
        reconfigSeq=nextTsn;
    }

    boolean established(){return established&&!gone;}

    synchronized void receive(byte[] p)throws IOException{
        if(gone||p.length<16)return;
        int sum=(int)u32(p,8);
        p[8]=p[9]=p[10]=p[11]=0;
        if(Integer.reverseBytes(crc32c(p,0,p.length))!=sum)return;
        int vtag=(int)u32(p,4);
        boolean sack=false;
        int at=12;
        while(at+4<=p.length){
            int type=p[at]&255,flags=p[at+1]&255,len=Dtls.u16(p,at+2);
            if(len<4||at+len>p.length)break;
            if(type==1){if(vtag==0)init(p,at,len);return;}
            if(vtag!=myTag)return;
            switch(type){
                case 0:sack|=data(p,at,len,flags);break;
                case 3:sacked(p,at,len);break;
                case 4:send(chunk(5,0,P256.slice(p,at+4,len-4)));break;
                case 6:gone=true;channels.lost();return;
                case 7:send(chunk(8,0,new byte[0]));break;
                case 10:
                    if(len-4==cookie.length&&java.security.MessageDigest.isEqual(cookie,P256.slice(p,at+4,16))){
                        send(chunk(11,0,new byte[0]));established=true;
                    }break;
                case 14:gone=true;channels.lost();return;
                case 130:reconfig(p,at,len);break;
                case 192:forward(p,at);sack=true;break;
                default:break;
            }
            at+=(len+3)&~3;
        }
        if(sack)send(sackChunk());
    }

    private void init(byte[] p,int at,int len)throws IOException{
        peerTag=(int)u32(p,at+4);
        peerWindow=u32(p,at+8);
        cumulative=(u32(p,at+16)-1)&0xffffffffL;
        early.clear();partial.clear();
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        put32(b,myTag);put32(b,1<<20);put16(b,65535);put16(b,65535);put32(b,(int)nextTsn);
        // State cookie, Forward-TSN supported, supported extensions (FORWARD-TSN, RE-CONFIG)
        put16(b,7);put16(b,4+cookie.length);b.write(cookie,0,cookie.length);
        put16(b,0xC000);put16(b,4);
        put16(b,0x8008);put16(b,6);b.write(0xC0);b.write(0x82);b.write(0);b.write(0);
        send(chunk(2,0,b.toByteArray()));
    }

    private boolean data(byte[] p,int at,int len,int flags)throws IOException{
        if(len<17)return true;
        long tsn=u32(p,at+4);
        long d=(tsn-cumulative)&0xffffffffL;
        if(d==0||d>0x7fffffffL||early.containsKey(tsn))return true;  // duplicate
        byte[] c=P256.slice(p,at,len);
        early.put(tsn,c);
        while(true){
            long next=(cumulative+1)&0xffffffffL;
            byte[] ch=early.remove(next);
            if(ch==null)break;
            cumulative=next;
            deliver(ch);
        }
        return true;
    }

    private void deliver(byte[] c)throws IOException{
        int flags=c[1]&255,stream=Dtls.u16(c,8),ppid=(int)u32(c,12);
        int len=Dtls.u16(c,2);
        ByteArrayOutputStream buf=partial.get(stream);
        if((flags&2)!=0||buf==null){buf=new ByteArrayOutputStream();partial.put(stream,buf);}
        buf.write(c,16,len-16);
        if((flags&1)==0)return;
        partial.remove(stream);
        byte[] msg=buf.toByteArray();
        if(ppid==DCEP){
            if(msg.length>=12&&msg[0]==3){
                int labelLen=Dtls.u16(msg,8);
                String label=new String(msg,12,Math.min(labelLen,msg.length-12),"UTF-8");
                // Unordered with zero retransmissions (DATA_CHANNEL_PARTIAL_RELIABLE_REXMIT_UNORDERED)
                if((msg[1]&255)==0x81&&u32(msg,4)==0)lossy.add(stream);else lossy.remove(stream);
                queue(stream,new byte[]{2},DCEP,true);
                channels.open(stream,label);
            }
        }else if(ppid==STRING||ppid==STRING_EMPTY)channels.message(stream,ppid==STRING?msg:new byte[0],true);
        else if(ppid==BINARY||ppid==BINARY_EMPTY)channels.message(stream,ppid==BINARY?msg:new byte[0],false);
    }

    private void forward(byte[] p,int at)throws IOException{
        long tsn=u32(p,at+4);
        long d=(tsn-cumulative)&0xffffffffL;
        if(d==0||d>0x7fffffffL)return;
        cumulative=tsn;
        Iterator<Long> it=early.keySet().iterator();
        while(it.hasNext()){long t=it.next();if(((t-cumulative)&0xffffffffL)>0x7fffffffL||t==cumulative)it.remove();}
        partial.clear();
    }

    private void reconfig(byte[] p,int at,int len)throws IOException{
        int q=at+4;
        while(q+4<=at+len){
            int type=Dtls.u16(p,q),plen=Dtls.u16(p,q+2);
            if(plen<4)break;
            if(type==13&&plen>=16){ // outgoing SSN reset request from the browser
                long req=u32(p,q+4);
                List<Integer> streams=new ArrayList<Integer>();
                for(int i=q+16;i+2<=q+plen;i+=2)streams.add(Dtls.u16(p,i));
                ByteArrayOutputStream b=new ByteArrayOutputStream();
                put16(b,16);put16(b,12);put32(b,(int)req);put32(b,1);
                send(chunk(130,0,b.toByteArray()));
                for(int s:streams){ssn.remove(s);lossy.remove(s);channels.closed(s);}
            }
            q+=(plen+3)&~3;
        }
    }

    private void sacked(byte[] p,int at,int len)throws IOException{
        long ack=u32(p,at+4);
        peerWindow=u32(p,at+8);
        int gaps=Dtls.u16(p,at+12);
        boolean progress=false;
        while(!flight.isEmpty()){
            long t=flight.firstKey();
            long d=(ack-t)&0xffffffffL;
            if(d>0x7fffffffL)break;
            inFlight-=flight.remove(t).bytes.length;progress=true;
        }
        long highest=ack;
        for(int i=0;i<gaps&&at+16+4*i+4<=at+len;i++){
            long start=(ack+Dtls.u16(p,at+16+4*i))&0xffffffffL,end=(ack+Dtls.u16(p,at+18+4*i))&0xffffffffL;
            for(long t=start;;t=(t+1)&0xffffffffL){
                Chunk c=flight.remove(t);
                if(c!=null){inFlight-=c.bytes.length;progress=true;}
                if(t==end)break;
            }
            highest=end;
        }
        long now=System.nanoTime();
        boolean dropped=false;
        if(gaps>0){
            ByteArrayOutputStream again=new ByteArrayOutputStream();
            for(Chunk c:flight.values()){
                if(((highest-c.tsn)&0xffffffffL)>0x7fffffffL)break;
                if(c.abandoned)continue;
                // Missing in three reports, and not just resent: send it again now.
                if(++c.misses>=3&&now-c.sent>FAST_AGAIN){
                    c.misses=0;c.sent=now;
                    if(c.lossy){c.abandoned=dropped=true;continue;}
                    if(again.size()+c.bytes.length>PACKET){send(again.toByteArray());again.reset();}
                    again.write(c.bytes);
                }
            }
            if(again.size()>0)send(again.toByteArray());
        }
        // The peer's cumulative TSN can move past dropped chunks now.
        if(dropped||progress&&!flight.isEmpty()&&flight.firstEntry().getValue().abandoned)skip(now);
        if(progress){strikes=0;rto=400_000_000L;}
        pump();
    }

    synchronized void send(int stream,byte[] data,boolean text)throws IOException{
        if(!established())throw new IOException("SCTP not established");
        if(data.length==0)queue(stream,new byte[]{0},text?STRING_EMPTY:BINARY_EMPTY,false);
        else queue(stream,data,text?STRING:BINARY,false);
    }

    /** Bytes accepted but not yet acknowledged; lets callers pace bulk sends. */
    synchronized int buffered(){
        int n=inFlight;for(Chunk c:waiting)n+=c.bytes.length;return n;
    }

    /** Bytes accepted but not yet sent once. */
    synchronized int unsent(){
        int n=0;for(Chunk c:waiting)n+=c.bytes.length;return n;
    }

    synchronized boolean lossy(int stream){return lossy.contains(stream);}

    private void queue(int stream,byte[] data,int ppid,boolean dcep)throws IOException{
        boolean unordered=!dcep&&lossy.contains(stream);
        int seq=0;
        if(!unordered){Integer s=ssn.get(stream);seq=s==null?0:s;ssn.put(stream,(seq+1)&0xffff);}
        for(int off=0;off<data.length||off==0;off+=FRAGMENT){
            int n=Math.min(FRAGMENT,data.length-off);
            int flags=(unordered?4:0)|(off==0?2:0)|(off+n>=data.length?1:0);
            ByteArrayOutputStream b=new ByteArrayOutputStream();
            long tsn=nextTsn;nextTsn=(nextTsn+1)&0xffffffffL;
            put32(b,(int)tsn);put16(b,stream);put16(b,seq);put32(b,ppid);b.write(data,off,n);
            waiting.add(new Chunk(chunk(0,flags,b.toByteArray()),tsn,unordered));
            if(off+n>=data.length)break;
        }
        pump();
    }

    private void pump()throws IOException{
        while(!waiting.isEmpty()&&inFlight<Math.min(WINDOW,Math.max(peerWindow,FRAGMENT))){
            ByteArrayOutputStream packet=new ByteArrayOutputStream();
            while(!waiting.isEmpty()&&packet.size()+waiting.peek().bytes.length<=PACKET&&
                  inFlight<Math.min(WINDOW,Math.max(peerWindow,FRAGMENT))){
                Chunk c=waiting.poll();c.sent=System.nanoTime();
                flight.put(c.tsn,c);inFlight+=c.bytes.length;packet.write(c.bytes);
            }
            if(packet.size()==0)break;
            send(packet.toByteArray());
        }
    }

    /** Call about every 100 ms. */
    synchronized void tick()throws IOException{
        if(gone||flight.isEmpty())return;
        Chunk first=flight.firstEntry().getValue();
        long now=System.nanoTime();
        if(now-first.sent<rto)return;
        if(++strikes>10){gone=true;channels.lost();return;}
        long limit=rto;
        rto=Math.min(rto*2,3_000_000_000L);
        // Resend every chunk whose timer expired, up to a burst limit per tick.
        // Overdue lossy chunks are dropped instead; skip() tells the peer.
        ByteArrayOutputStream packet=new ByteArrayOutputStream();
        int packets=0;
        for(Chunk c:flight.values()){
            if(now-c.sent<limit||c.abandoned)continue;
            if(c.lossy){c.abandoned=true;continue;}
            if(packet.size()+c.bytes.length>PACKET){send(packet.toByteArray());packet.reset();if(++packets>=32)break;}
            c.sent=now;c.misses=0;packet.write(c.bytes);
        }
        if(packet.size()>0)send(packet.toByteArray());
        skip(now);
    }

    /**
     * Moves the peer's cumulative TSN past the dropped chunks at the front of
     * the flight. Unordered streams need no stream/SSN entries. Repeated by
     * tick() with the usual backoff until a SACK covers them.
     */
    private void skip(long now)throws IOException{
        long to=-1;
        for(Chunk c:flight.values()){if(!c.abandoned)break;to=c.tsn;}
        if(to<0)return;
        for(Chunk c:flight.values()){if(!c.abandoned)break;c.sent=now;}
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        put32(b,(int)to);
        send(chunk(192,0,b.toByteArray()));
    }

    private byte[] sackChunk(){
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        List<long[]> blocks=new ArrayList<long[]>();
        long start=-1,prev=-1;
        for(long t:early.keySet()){
            long off=(t-cumulative)&0xffffffffL;
            if(off>0xffff)continue;
            if(start>=0&&off==prev+1){prev=off;continue;}
            if(start>=0)blocks.add(new long[]{start,prev});
            start=prev=off;
        }
        if(start>=0)blocks.add(new long[]{start,prev});
        put32(b,(int)cumulative);put32(b,1<<20);put16(b,blocks.size());put16(b,0);
        for(long[] g:blocks){put16(b,(int)g[0]);put16(b,(int)g[1]);}
        return chunk(3,0,b.toByteArray());
    }

    private static byte[] chunk(int type,int flags,byte[] value){
        int len=4+value.length,padded=(len+3)&~3;
        byte[] c=new byte[padded];
        c[0]=(byte)type;c[1]=(byte)flags;c[2]=(byte)(len>>8);c[3]=(byte)len;
        System.arraycopy(value,0,c,4,value.length);
        return c;
    }

    private void send(byte[] chunks)throws IOException{
        byte[] p=new byte[12+chunks.length];
        p[0]=(byte)(PORT>>8);p[1]=(byte)PORT;p[2]=(byte)(PORT>>8);p[3]=(byte)PORT;
        p[4]=(byte)(peerTag>>24);p[5]=(byte)(peerTag>>16);p[6]=(byte)(peerTag>>8);p[7]=(byte)peerTag;
        System.arraycopy(chunks,0,p,12,chunks.length);
        int crc=Integer.reverseBytes(crc32c(p,0,p.length));
        p[8]=(byte)(crc>>24);p[9]=(byte)(crc>>16);p[10]=(byte)(crc>>8);p[11]=(byte)crc;
        out.send(p);
    }

    private static final int[] TABLE=new int[256];
    static{
        for(int i=0;i<256;i++){
            int c=i;for(int k=0;k<8;k++)c=(c&1)!=0?(c>>>1)^0x82F63B78:c>>>1;
            TABLE[i]=c;
        }
    }
    static int crc32c(byte[] b,int off,int len){
        int c=~0;for(int i=off;i<off+len;i++)c=TABLE[(c^b[i])&255]^(c>>>8);return ~c;
    }
    static long u32(byte[] b,int at){
        return ((long)(b[at]&255)<<24)|((b[at+1]&255)<<16)|((b[at+2]&255)<<8)|(b[at+3]&255);
    }
    private static void put16(ByteArrayOutputStream b,int v){b.write(v>>8);b.write(v);}
    private static void put32(ByteArrayOutputStream b,int v){b.write(v>>>24);b.write(v>>>16);b.write(v>>>8);b.write(v);}
}
