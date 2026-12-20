package com.veloster.dashboard;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** ApkDelta rebuilds the new APK byte for byte from the installed one plus fetched ranges. */
public class ApkDeltaTest {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}

    /** Writes entries the way Python's zipfile does in scripts/build.py: fixed time, no extra, no descriptors. */
    static byte[] zip(Object... pairs)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream(),cd=new ByteArrayOutputStream();
        int count=0;
        for(int i=0;i<pairs.length;i+=2){
            String name=(String)pairs[i];byte[] data=(byte[])pairs[i+1];
            boolean deflate=name.endsWith(".dex");
            byte[] packed=data;
            if(deflate){
                Deflater d=new Deflater(9,true);d.setInput(data);d.finish();
                ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];
                while(!d.finished())b.write(buf,0,d.deflate(buf));
                packed=b.toByteArray();
            }
            CRC32 crc=new CRC32();crc.update(data);
            byte[] n=name.getBytes("UTF-8");
            int offset=out.size();
            le(out,0x04034b50,4);fields(out,deflate,crc.getValue(),packed.length,data.length,n.length);le(out,0,2);
            out.write(n);out.write(packed);
            le(cd,0x02014b50,4);le(cd,20,2);fields(cd,deflate,crc.getValue(),packed.length,data.length,n.length);
            le(cd,0,2);le(cd,0,2);le(cd,0,2);le(cd,0,2);le(cd,0,4);le(cd,offset,4);cd.write(n);
            count++;
        }
        int at=out.size();cd.writeTo(out);
        le(out,0x06054b50,4);le(out,0,2);le(out,0,2);le(out,count,2);le(out,count,2);le(out,cd.size(),4);le(out,at,4);le(out,0,2);
        return out.toByteArray();
    }
    static void fields(ByteArrayOutputStream o,boolean deflate,long crc,int packed,int size,int name){
        le(o,20,2);le(o,0,2);le(o,deflate?8:0,2);le(o,0x6000,2);le(o,0x5021,2);
        le(o,crc,4);le(o,packed,4);le(o,size,4);le(o,name,2);
    }
    static void le(ByteArrayOutputStream o,long v,int n){for(int i=0;i<n;i++)o.write((int)(v>>>(8*i))&255);}
    static byte[] noise(int n,int seed){byte[] b=new byte[n];new Random(seed).nextBytes(b);return b;}
    static File file(byte[] b)throws IOException{
        File f=File.createTempFile("apkdelta",".apk");f.deleteOnExit();
        FileOutputStream o=new FileOutputStream(f);try{o.write(b);}finally{o.close();}
        return f;
    }

    static final class Server implements ApkDelta.Fetch {
        final byte[] apk;long bytes;int requests;
        Server(byte[] apk){this.apk=apk;}
        public void get(long start,int length,OutputStream out)throws IOException{
            check(start>=0&&length>0&&start+length<=apk.length,"range inside the APK");
            out.write(apk,(int)start,length);bytes+=length;requests++;
        }
    }
    static final ReleaseFile.Stop GO=new ReleaseFile.Stop(){public boolean stopped(){return false;}};

    /** Every resume point from the given list rebuilds exactly the new APK. */
    static void rebuilds(ApkDelta d,byte[] apk,Server s,long... starts)throws Exception{
        for(long start:starts){
            if(start<0||start>apk.length)continue;
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            out.write(apk,0,(int)start);
            d.write(start,out,s,GO);
            check(Arrays.equals(out.toByteArray(),apk),"rebuilt from "+start);
            check(d.progress(start)<=d.remote&&d.progress(apk.length)==d.remote,"progress");
        }
    }

    public static void main(String[] args)throws Exception{
        byte[] font=noise(900000,1),art=noise(400000,2),dex=noise(300000,3),small=noise(5000,4);
        byte[] old=zip("AndroidManifest.xml",noise(1800,5),"classes.dex",dex,"assets/a.ttf",font,"assets/s.bin",small,
            "assets/art.bin",art,"META-INF/CERT.SF",noise(6000,6));
        byte[] dex2=noise(310000,7);
        byte[] fresh=zip("AndroidManifest.xml",noise(1850,8),"classes.dex",dex2,"assets/a.ttf",font,"assets/new.bin",noise(20000,9),
            "assets/s.bin",small,"assets/art.bin",art,"META-INF/CERT.SF",noise(6100,10));
        File installed=file(old);
        Server s=new Server(fresh);
        ApkDelta d=ApkDelta.plan(installed,fresh.length,s);
        check(d!=null,"plan");
        check(s.requests==1&&s.bytes==ApkDelta.TAIL,"one tail request");
        // Changed manifest + dex + new entry are fetched; the font, art and the 5 KB entry between are copied.
        check(d.remote<400000&&d.remote>=310000,"fetches only the changed entries: "+d.remote);
        check(d.ranges<=2,"merged ranges: "+d.ranges);
        List<Long> starts=new ArrayList<Long>(Arrays.asList(0L,1L,29L,30L,31L,100L,1850L+60,fresh.length-ApkDelta.TAIL-1L,
            (long)fresh.length-ApkDelta.TAIL,fresh.length-ApkDelta.TAIL+1L,fresh.length-1L,(long)fresh.length));
        for(int i=0;i<40;i++)starts.add((long)new Random(i).nextInt(fresh.length));
        long[] at=new long[starts.size()];for(int i=0;i<at.length;i++)at[i]=starts.get(i);
        s.bytes=0;s.requests=0;
        rebuilds(d,fresh,s,0);
        check(s.bytes==d.remote&&s.requests==d.ranges,"fetches exactly the planned ranges");
        rebuilds(d,fresh,s,at);

        // Entries with data descriptors (java.util.zip) are never copied, and the result is still exact.
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        ZipOutputStream z=new ZipOutputStream(b);
        z.putNextEntry(new ZipEntry("classes.dex"));z.write(dex2);z.closeEntry();
        z.putNextEntry(new ZipEntry("assets/a.ttf"));z.write(font);z.closeEntry();
        z.close();
        byte[] described=b.toByteArray();
        Server s2=new Server(described);
        ApkDelta d2=ApkDelta.plan(installed,described.length,s2);
        check(d2==null,"nothing reusable: fetch whole");

        // A central directory beyond the first 64 KB read: one more request.
        List<Object> many=new ArrayList<Object>();
        for(int i=0;i<1500;i++){many.add("assets/icons/very/long/folder/name/icon_"+i+".png");many.add(noise(700,100+i));}
        byte[] manyOld=zip(many.toArray());
        many.set(1,noise(700,99));
        byte[] manyNew=zip(many.toArray());
        Server s3=new Server(manyNew);
        ApkDelta d3=ApkDelta.plan(file(manyOld),manyNew.length,s3);
        check(d3!=null&&s3.requests==2,"second request for the central directory");
        rebuilds(d3,manyNew,s3,0,1,manyNew.length/2,manyNew.length-1);

        // Too small, missing or unrelated installed APKs: fetch whole.
        check(ApkDelta.plan(installed,ApkDelta.MIN-1,s)==null,"small");
        check(ApkDelta.plan(new File(installed.getPath()+".absent"),fresh.length,s)==null,"absent");
        check(ApkDelta.plan(file(noise(5000,11)),fresh.length,s)==null,"not a zip");

        // A stop request ends the write.
        try{
            d.write(0,new ByteArrayOutputStream(),s,new ReleaseFile.Stop(){public boolean stopped(){return true;}});
            check(false,"stop");
        }catch(ReleaseFile.Failure e){check("STOP".equals(e.code),"stop code");}

        // A replaced installed APK invalidates the plan.
        check(d.valid(),"valid");
        FileOutputStream o=new FileOutputStream(installed,true);o.write(1);o.close();
        check(!d.valid(),"changed installed APK");
        System.out.println("ApkDeltaTest OK");
    }
}
