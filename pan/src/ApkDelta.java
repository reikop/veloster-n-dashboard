package com.veloster.dashboard;

import java.io.*;
import java.util.*;
import static com.veloster.dashboard.ReleaseFile.*;

/** Rebuilds a release APK from the installed one. The release build is deterministic, so an entry with the same
 * name, CRC, sizes and method holds the same bytes: those are copied from the installed APK, and only the rest
 * (usually classes.dex and the signature files) comes over the phone link. The caller checks the SHA-256. */
final class ApkDelta {
    /** Smaller APKs are fetched whole. */
    static final int MIN=1<<20;
    /** First read from the end: the central directory, and usually the signature files just before it. */
    static final int TAIL=64*1024;
    static final int MAX_CD=4<<20,MAX_RANGES=48;
    /** A reusable run shorter than this is fetched with its neighbours to save a request. */
    static final int JOIN=32*1024;
    /** Byte range of the new APK, relative to its first byte. */
    interface Fetch { void get(long start,int length,OutputStream out)throws Exception; }

    private static final class Part {
        final long at,length;
        final byte[] head;     // copied part: the local header, rebuilt from the central directory
        final long from;       // copied part: data offset in the installed APK, -1 when fetched
        Part(long at,long length,byte[] head,long from){this.at=at;this.length=length;this.head=head;this.from=from;}
        boolean copied(){return from>=0;}
    }
    private static final class Entry {
        int flags,method,nameLength;long crc,packed,size,offset;String name;byte[] head;
    }

    final long size;
    /** Bytes still to fetch while writing; the tail was read while planning. */
    final long remote;
    final int ranges;
    private final File old;
    private final long oldLength,oldModified;
    private final List<Part> parts;
    private final byte[] tail;
    private final long tailAt;

    private ApkDelta(File old,long size,List<Part> parts,byte[] tail,long tailAt){
        this.old=old;oldLength=old.length();oldModified=old.lastModified();
        this.size=size;this.parts=parts;this.tail=tail;this.tailAt=tailAt;
        long r=0;int n=0;
        for(Part p:parts)if(!p.copied()){r+=p.length;n++;}
        remote=r;ranges=n;
    }
    /** Still the same installed file the plan was made from. */
    boolean valid(){return old.isFile()&&old.length()==oldLength&&old.lastModified()==oldModified;}

    private static int u16(byte[] a,int p){return (a[p]&255)|((a[p+1]&255)<<8);}
    private static long u32(byte[] a,int p){return (u16(a,p)|((long)u16(a,p+2)<<16));}
    private static byte[] fetch(Fetch f,long start,int length)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream(length);
        f.get(start,length,out);
        need(out.size()==length,"RANGE");
        return out.toByteArray();
    }
    /** End of central directory in a; -1 when absent. Rejects ZIP64 and split archives. */
    private static int end(byte[] a){
        for(int i=a.length-22;i>=0&&i>=a.length-22-65535;i--)
            if(u32(a,i)==0x06054b50L&&i+22+u16(a,i+20)==a.length)return i;
        return -1;
    }
    private static List<Entry> directory(byte[] a,int p,int count,long limit)throws Failure{
        List<Entry> list=new ArrayList<Entry>(count);
        for(int i=0;i<count;i++){
            need(p+46<=a.length&&u32(a,p)==0x02014b50L,"FORMAT");
            Entry e=new Entry();
            e.flags=u16(a,p+8);e.method=u16(a,p+10);e.crc=u32(a,p+16);e.packed=u32(a,p+20);e.size=u32(a,p+24);
            e.nameLength=u16(a,p+28);e.offset=u32(a,p+42);
            int next=p+46+e.nameLength+u16(a,p+30)+u16(a,p+32);
            need(next<=a.length&&e.offset<limit&&e.packed<limit,"FORMAT");
            try{e.name=new String(a,p+46,e.nameLength,"UTF-8");}catch(UnsupportedEncodingException x){throw new Failure("FORMAT");}
            // The local header our builds write: the central fields from "version needed" to the name length, no extra.
            e.head=new byte[30+e.nameLength];
            e.head[0]=0x50;e.head[1]=0x4b;e.head[2]=3;e.head[3]=4;
            System.arraycopy(a,p+6,e.head,4,24);
            System.arraycopy(a,p+46,e.head,30,e.nameLength);
            list.add(e);p=next;
        }
        return list;
    }
    private static String key(Entry e){return e.name+"\n"+e.crc+"\n"+e.packed+"\n"+e.size+"\n"+e.method;}

    /** Data offsets of the installed APK's plain entries, by name, CRC, sizes and method. */
    private static Map<String,Long> installed(File file)throws IOException{
        RandomAccessFile in=new RandomAccessFile(file,"r");
        try{
            long length=in.length();
            int n=(int)Math.min(length,TAIL);
            byte[] t=new byte[n];in.seek(length-n);in.readFully(t);
            int e=end(t);
            if(e<0)return null;
            int count=u16(t,e+10);long cdSize=u32(t,e+12),cdOff=u32(t,e+16);
            if(u16(t,e+4)!=0||u16(t,e+6)!=0||u16(t,e+8)!=count||cdSize>MAX_CD||cdOff+cdSize!=length-n+e)return null;
            byte[] cd=new byte[(int)cdSize];in.seek(cdOff);in.readFully(cd);
            Map<String,Long> found=new HashMap<String,Long>();
            Set<String> names=new HashSet<String>();
            byte[] local=new byte[30];
            for(Entry x:directory(cd,0,count,cdOff)){
                if(!names.add(x.name)){found.clear();return found;}   // duplicate names: copy nothing
                if((x.flags&1)!=0||(x.method!=0&&x.method!=8))continue;
                in.seek(x.offset);in.readFully(local);
                if(u32(local,0)!=0x04034b50L||u16(local,26)!=x.nameLength)continue;
                long data=x.offset+30+x.nameLength+u16(local,28);
                if(data+x.packed<=cdOff)found.put(key(x),data);
            }
            return found;
        }catch(Failure bad){return null;}
        finally{in.close();}
    }

    /** A plan, or null when the APKs share too little to be worth it (then the caller fetches the APK whole). */
    static ApkDelta plan(File old,long size,Fetch fetch)throws Exception{
        if(size<MIN||old==null||!old.isFile())return null;
        Map<String,Long> have=installed(old);
        if(have==null||have.isEmpty())return null;
        int n=(int)Math.min(size,TAIL);
        byte[] t=fetch(fetch,size-n,n);
        int e=end(t);
        need(e>=0,"FORMAT");
        int count=u16(t,e+10);long cdSize=u32(t,e+12),cdOff=u32(t,e+16);
        need(count>0&&u16(t,e+4)==0&&u16(t,e+6)==0&&u16(t,e+8)==count&&cdSize<=MAX_CD
            &&cdOff+cdSize==size-n+e,"FORMAT");
        long tailAt=size-n;
        if(cdOff<tailAt){
            byte[] more=fetch(fetch,cdOff,(int)(tailAt-cdOff));
            byte[] all=new byte[more.length+t.length];
            System.arraycopy(more,0,all,0,more.length);System.arraycopy(t,0,all,more.length,t.length);
            t=all;tailAt=cdOff;
        }
        List<Entry> entries=directory(t,(int)(cdOff-tailAt),count,cdOff);
        Collections.sort(entries,new Comparator<Entry>(){public int compare(Entry a,Entry b){
            return a.offset<b.offset?-1:a.offset>b.offset?1:0;
        }});
        List<Part> raw=new ArrayList<Part>();
        long pos=0;
        for(int i=0;i<entries.size()&&pos<tailAt;i++){
            Entry x=entries.get(i);
            need(x.offset>=pos,"FORMAT");
            if(x.offset>pos){raw.add(new Part(pos,Math.min(x.offset,tailAt)-pos,null,-1));pos=x.offset;if(pos>=tailAt)break;}
            long next=i+1<entries.size()?entries.get(i+1).offset:cdOff;
            Long from=have.get(key(x));
            boolean copy=from!=null&&(x.flags&9)==0&&next-x.offset==x.head.length+x.packed;
            long end=Math.min(next,tailAt);
            raw.add(new Part(x.offset,end-x.offset,copy?x.head:null,copy?from:-1));
            pos=end;
        }
        if(pos<tailAt)raw.add(new Part(pos,tailAt-pos,null,-1));
        // Merge fetched neighbours, and short copied runs between them.
        List<Part> parts=new ArrayList<Part>();
        for(int i=0;i<raw.size();i++){
            Part p=raw.get(i);
            if(p.copied()&&p.length<JOIN&&i>0&&i+1<raw.size()&&!raw.get(i-1).copied()&&!raw.get(i+1).copied())
                p=new Part(p.at,p.length,null,-1);
            Part last=parts.isEmpty()?null:parts.get(parts.size()-1);
            if(last!=null&&!last.copied()&&!p.copied())parts.set(parts.size()-1,new Part(last.at,last.length+p.length,null,-1));
            else parts.add(p);
        }
        ApkDelta d=new ApkDelta(old,size,parts,t,tailAt);
        if(d.ranges>MAX_RANGES||d.remote>size/2)return null;
        return d;
    }

    /** Network bytes behind file position p, for progress. The tail is already here. */
    long progress(long p){
        long r=0;
        for(Part x:parts){
            if(x.at>=p)break;
            if(!x.copied())r+=Math.min(x.length,p-x.at);
        }
        return r;
    }

    /** Writes the APK from file position start (an earlier partial file ends there). Old-file trouble is "LOCAL". */
    void write(long start,OutputStream out,Fetch fetch,Stop stop)throws Exception{
        need(start>=0&&start<=size,"RANGE");
        RandomAccessFile in;
        try{in=new RandomAccessFile(old,"r");}catch(IOException e){throw new Failure("LOCAL");}
        try{
            byte[] buffer=new byte[32768];
            for(Part x:parts){
                long skip=start-x.at;
                if(skip>=x.length)continue;
                if(skip<0)skip=0;
                active(stop);
                if(!x.copied()){fetch.get(x.at+skip,(int)(x.length-skip),out);continue;}
                if(skip<x.head.length){
                    int k=(int)Math.min(x.head.length,x.length);
                    out.write(x.head,(int)skip,k-(int)skip);skip=k;
                }
                long left=x.length-skip;
                if(left<=0)continue;
                try{in.seek(x.from+skip-x.head.length);}catch(IOException e){throw new Failure("LOCAL");}
                while(left>0){
                    active(stop);
                    int n;
                    try{n=in.read(buffer,0,(int)Math.min(buffer.length,left));}catch(IOException e){throw new Failure("LOCAL");}
                    need(n>0,"LOCAL");
                    out.write(buffer,0,n);left-=n;
                }
            }
            long skip=Math.max(0,start-tailAt);
            out.write(tail,(int)skip,(int)(tail.length-skip));
        }finally{try{in.close();}catch(IOException ignored){}}
    }
}
