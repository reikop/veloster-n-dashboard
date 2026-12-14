package com.veloster.dashboard;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.util.Arrays;

/** A single IPv4 host on a two-endpoint PAN. No service list, traffic forwarding or external resolver. */
final class Mdns {
    static final String HOST="veloster.local", GROUP="224.0.0.251";
    static final int PORT=5353, TTL=30, MAX=4096;
    static final int IGNORE=0, MULTICAST=1, UNICAST=2, CONFLICT=3;
    private static final byte[] NAME={8,'v','e','l','o','s','t','e','r',5,'l','o','c','a','l',0};
    private final byte[] ip;
    Mdns(InetAddress address){
        ip=address.getAddress();
        if(ip.length!=4)throw new IllegalArgumentException();
    }

    // Probe three times before claiming the name. An announcement flushes stale DHCP leases.
    byte[] probe()throws IOException{return packet(true,TTL);}
    byte[] answer(int ttl)throws IOException{return packet(false,ttl);}
    private byte[] packet(boolean probe,int ttl)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream(80);
        DataOutputStream out=new DataOutputStream(bytes);
        out.writeShort(0);out.writeShort(probe?0:0x8400);
        out.writeShort(probe?1:0);out.writeShort(probe?0:1);
        out.writeShort(probe?1:0);out.writeShort(probe?0:1);
        out.write(NAME);
        if(probe){
            out.writeShort(255);out.writeShort(0x8001); // ANY, request a unicast reply
            out.writeShort(0xc00c);
        }
        out.writeShort(1);out.writeShort(probe?1:0x8001);
        out.writeInt(ttl);out.writeShort(4);out.write(ip);
        if(!probe){
            // NSEC, same next name, window 0, bit 1 only. Tell dual-stack clients there is no AAAA.
            out.writeShort(0xc00c);out.writeShort(47);out.writeShort(0x8001);out.writeInt(ttl);
            out.writeShort(5);out.writeShort(0xc00c);out.writeByte(0);out.writeByte(1);out.writeByte(0x40);
        }
        return bytes.toByteArray();
    }

    int inspect(byte[] data,int length){
        if(length<12||length>MAX||length>data.length)return IGNORE;
        try{
            Reader r=new Reader(data,length);
            r.number();
            int flags=r.number();
            if((flags&0x780f)!=0)return IGNORE;
            boolean response=(flags&0x8000)!=0;
            int q=r.number(),an=r.number(),ns=r.number(),ar=r.number();
            if(q>64||an+ns+ar>128)return IGNORE;
            int action=IGNORE;
            for(int i=0;i<q;i++){
                boolean match=r.name();
                int type=r.number(),cls=r.number();
                if(match&&(type==1||type==28||type==255)&&(cls&0x7fff)==1){
                    if((cls&0x8000)==0)action=MULTICAST;
                    else if(action==IGNORE)action=UNICAST;
                }
            }
            boolean known=false;
            for(int i=0;i<an+ns+ar;i++){
                boolean ours=r.name();
                int type=r.number(),cls=r.number()&0x7fff;
                long ttl=((long)r.number()<<16)|r.number();
                int size=r.number(),start=r.take(size);
                if(!ours||cls!=1||ttl==0)continue;
                boolean authority=i>=an&&i<an+ns;
                if(type==1&&size==4){
                    boolean same=Arrays.equals(ip,Arrays.copyOfRange(data,start,start+4));
                    if(!same&&(response||authority))return CONFLICT;
                    if(same&&i<an&&ttl>=TTL/2)known=true;
                }else if((type==28||type==5)&&(response||authority))return CONFLICT;
            }
            return response||known||r.pos!=length?IGNORE:action;
        }catch(IOException invalid){return IGNORE;}
    }

    private static final class Reader {
        private final byte[] bytes;
        private final int limit;
        int pos;
        Reader(byte[] data,int length){bytes=data;limit=length;}
        int take(int n)throws IOException{
            if(pos+n>limit)throw new IOException();
            int start=pos;pos+=n;return start;
        }
        int number()throws IOException{
            int at=take(2);return ((bytes[at]&255)<<8)|(bytes[at+1]&255);
        }
        // Match the wire labels themselves, never a string joined with dots. Bound compression hops.
        boolean name()throws IOException{
            int cursor=pos,next=-1,wire=0,hops=0;
            boolean match=true;
            while(cursor<limit){
                int count=bytes[cursor++]&255;
                if((count&192)==192){
                    if(cursor>=limit||++hops>16)throw new IOException();
                    int pointer=((count&63)<<8)|(bytes[cursor++]&255);
                    if(pointer<12||pointer>=cursor-2)throw new IOException();
                    if(next<0)next=cursor;
                    cursor=pointer;continue;
                }
                if(count>63||cursor+count>limit||wire+count+1>255)throw new IOException();
                if(match&&NAME[wire]!=count)match=false;
                wire++;
                if(count==0){pos=next<0?cursor:next;return match&&wire==NAME.length;}
                for(int j=0;j<count;j++){
                    int ch=bytes[cursor++]&255;
                    if(ch>='A'&&ch<='Z')ch+=32;
                    if(match&&NAME[wire]!=ch)match=false;
                    wire++;
                }
            }
            throw new IOException();
        }
    }
}
