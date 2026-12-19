package com.veloster.dashboard;

import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/** The gauge channel: unordered, never resent, skipped with FORWARD-TSN. */
final class SctpCheck {
    private static final List<byte[]> sent=new ArrayList<byte[]>();
    private static int tag;

    static void run()throws Exception{
        final List<String> opened=new ArrayList<String>();
        Sctp s=new Sctp(new Sctp.Out(){public void send(byte[] p){sent.add(p);}},new Sctp.Channels(){
            public void open(int stream,String label){opened.add(stream+" "+label);}
            public void message(int stream,byte[] data,boolean text){}
            public void closed(int stream){}
            public void lost(){throw new AssertionError("lost");}
        },new SecureRandom());
        long peer=1000;
        s.receive(packet(0,chunk(1,0,cat(i32(77),i32(1<<20),i16(16),i16(16),i32((int)peer)))));
        byte[] ack=last(2);
        tag=(int)Sctp.u32(ack,0);
        long tsn=Sctp.u32(ack,12);
        byte[] cookie=java.util.Arrays.copyOfRange(ack,20,36);
        s.receive(packet(tag,chunk(10,0,cookie)));
        assert s.established();
        s.receive(packet(tag,data(peer++,0,0,50,open(0x00,0,"n-link-v1"))));
        s.receive(packet(tag,data(peer++,2,0,50,open(0x81,0,"n-live-v1"))));
        s.receive(packet(tag,data(peer++,4,0,50,open(0x81,3,"other"))));
        assert opened.toString().equals("[0 n-link-v1, 2 n-live-v1, 4 other]"):opened;
        assert !s.lossy(0)&&s.lossy(2)&&!s.lossy(4);
        sack(s,tsn+2);tsn+=3; // DCEP acks
        sent.clear();

        // Unordered flag on the lossy stream only.
        s.send(0,"R".getBytes("UTF-8"),true);
        assert (dataChunks().get(0)[1]&255)==3;
        s.send(2,"L".getBytes("UTF-8"),true);
        assert (dataChunks().get(1)[1]&255)==7;
        long reliable=tsn++,lossy=tsn++;
        for(int i=0;i<3;i++)s.send(2,"x".getBytes("UTF-8"),true);
        long newest=tsn+2;tsn+=3;
        assert s.unsent()==0;

        // Both missing in three reports: the reliable one is resent, the
        // lossy one is not, and nothing is skipped past the reliable one.
        Thread.sleep(160);
        sent.clear();
        for(int i=0;i<3;i++)sack(s,reliable-1,3,(int)(newest-reliable+1));
        List<byte[]> again=dataChunks();
        assert again.size()==1&&Sctp.u32(again.get(0),4)==reliable:again.size();
        assert forwards().isEmpty();

        // Once the reliable one arrives, the peer is told to skip the lossy one.
        sent.clear();
        sack(s,reliable,2,(int)(newest-reliable));
        assert forwards().size()==1&&forwards().get(0)==lossy:forwards();
        sack(s,newest);
        assert s.buffered()==0:s.buffered();

        // Overdue at the timer: skipped, not resent, and repeated until acknowledged.
        s.send(2,"y".getBytes("UTF-8"),true);
        long lone=tsn++;
        sent.clear();
        Thread.sleep(420);s.tick();
        assert dataChunks().isEmpty()&&forwards().size()==1&&forwards().get(0)==lone;
        Thread.sleep(820);s.tick();
        assert dataChunks().isEmpty()&&forwards().size()==2;
        sack(s,lone);
        assert s.buffered()==0;
        System.out.println("OK: unordered gauge channel, no resend, FORWARD-TSN");
    }

    private static void sack(Sctp s,long cumulative,int... gap)throws Exception{
        byte[] blocks=new byte[0];
        if(gap.length==2)blocks=cat(i16(gap[0]),i16(gap[1]));
        s.receive(packet(tag,chunk(3,0,cat(i32((int)cumulative),i32(1<<20),i16(gap.length/2),i16(0),blocks))));
    }

    private static byte[] open(int type,int reliability,String label)throws Exception{
        byte[] l=label.getBytes("UTF-8");
        return cat(new byte[]{3,(byte)type},i16(0),i32(reliability),i16(l.length),i16(0),l);
    }

    private static byte[] data(long tsn,int stream,int ssn,int ppid,byte[] payload){
        return chunk(0,3,cat(i32((int)tsn),i16(stream),i16(ssn),i32(ppid),payload));
    }

    /** Value of the newest chunk of this type the car sent. */
    private static byte[] last(int type){
        for(int i=sent.size()-1;i>=0;i--)for(byte[] c:chunks(sent.get(i)))if((c[0]&255)==type)return java.util.Arrays.copyOfRange(c,4,c.length);
        throw new AssertionError("no chunk "+type);
    }

    private static List<byte[]> dataChunks(){
        List<byte[]> out=new ArrayList<byte[]>();
        for(byte[] p:sent)for(byte[] c:chunks(p))if(c[0]==0)out.add(c);
        return out;
    }

    private static List<Long> forwards(){
        List<Long> out=new ArrayList<Long>();
        for(byte[] p:sent)for(byte[] c:chunks(p))if((c[0]&255)==192)out.add(Sctp.u32(c,4));
        return out;
    }

    private static List<byte[]> chunks(byte[] p){
        List<byte[]> out=new ArrayList<byte[]>();
        for(int at=12;at+4<=p.length;){
            int len=Dtls.u16(p,at+2);
            out.add(java.util.Arrays.copyOfRange(p,at,at+len));
            at+=(len+3)&~3;
        }
        return out;
    }

    private static byte[] packet(int vtag,byte[] chunks){
        byte[] p=cat(i16(5000),i16(5000),i32(vtag),i32(0),chunks);
        int crc=Integer.reverseBytes(Sctp.crc32c(p,0,p.length));
        System.arraycopy(i32(crc),0,p,8,4);
        return p;
    }

    private static byte[] chunk(int type,int flags,byte[] value){
        int len=4+value.length;
        byte[] c=new byte[(len+3)&~3];
        c[0]=(byte)type;c[1]=(byte)flags;c[2]=(byte)(len>>8);c[3]=(byte)len;
        System.arraycopy(value,0,c,4,value.length);
        return c;
    }

    private static byte[] i16(int v){return new byte[]{(byte)(v>>8),(byte)v};}
    private static byte[] i32(int v){return new byte[]{(byte)(v>>>24),(byte)(v>>>16),(byte)(v>>>8),(byte)v};}
    private static byte[] cat(byte[]... parts){
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        for(byte[] x:parts)b.write(x,0,x.length);
        return b.toByteArray();
    }
}
