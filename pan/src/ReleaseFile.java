package com.veloster.dashboard;

import com.veloster.carplayhub.usb.UsbBundle;
import com.veloster.carplayhub.usb.UsbUpdateKey;
import java.io.*;
import java.util.*;

/** Reads just the two signed index records from the project's ZIP_STORED layout.
 * Names never become arbitrary paths. Each APK range is authenticated independently. */
final class ReleaseFile {
    static final int PREFIX=4096;
    static final String PRODUCT="jsn_kr";
    static final int SDK=17;
    interface Stop { boolean stopped(); }
    interface Source {
        void get(String release,long start,int length,OutputStream out,Stop stop)throws Exception;
    }
    interface Meter { void received(long bytes); }
    static final class Failure extends IOException {
        final String code;
        Failure(String code){super(code);this.code=code;}
    }
    static void need(boolean valid,String code)throws Failure{if(!valid)throw new Failure(code);}
    static void active(Stop stop)throws Failure{need(!stop.stopped(),"STOP");}
    final UsbBundle bundle;
    final byte[] data,signature;
    private final long first;
    /** Plans to rebuild an APK from the installed one (ApkDelta), by SHA-256. */
    private final Map<String,ApkDelta> deltas=Collections.synchronizedMap(new HashMap<String,ApkDelta>());
    private ReleaseFile(UsbBundle b,byte[] data,byte[] signature,int first){
        this.bundle=b;this.data=data;this.signature=signature;this.first=first;
    }
    private static int u16(byte[] a,int pos){return (a[pos]&255)|((a[pos+1]&255)<<8);}
    private static int u32(byte[] a,int pos){return u16(a,pos)|(u16(a,pos+2)<<16);}
    private static int header(String name){return 30+UsbBundle.FOLDER.length()+1+name.length();}
    private static int record(byte[] a,int pos,String name,int max)throws Exception{
        need(pos>=0&&pos+header(name)<=a.length,"FORMAT");
        int n=u32(a,pos+18);
        need(u32(a,pos)==0x04034b50&&u16(a,pos+6)==0&&u16(a,pos+8)==0
            &&n>0&&n<=max&&u32(a,pos+22)==n&&u16(a,pos+28)==0,"FORMAT");
        String expected=UsbBundle.FOLDER+"/"+name;
        need(u16(a,pos+26)==expected.length()&&expected.equals(new String(a,pos+30,expected.length(),"US-ASCII")),"FORMAT");
        return n;
    }
    static ReleaseFile parse(byte[] a)throws Exception{
        need(a.length==PREFIX,"FORMAT");
        int m=record(a,0,UsbBundle.MANIFEST,UsbBundle.MAX_MANIFEST);
        int p=header(UsbBundle.MANIFEST);
        byte[] data=Arrays.copyOfRange(a,p,p+m);
        p+=m;
        int n=record(a,p,UsbBundle.SIGNATURE,256);
        p+=header(UsbBundle.SIGNATURE);
        byte[] sig=Arrays.copyOfRange(a,p,p+n);
        p+=n;
        UsbBundle b;
        try{b=UsbBundle.verify(data,sig,UsbBundle.key(UsbUpdateKey.DER));}
        catch(Exception e){throw new Failure("SIGNATURE");}
        b.checkDevice(PRODUCT,SDK);
        need(b.apps.size()==2&&"dashboard.apk".equals(b.apps.get(0).file)&&"hub.apk".equals(b.apps.get(1).file),"FORMAT");
        need(record(a,p,"dashboard.apk",UsbBundle.MAX_APK)==b.apps.get(0).bytes,"FORMAT");
        return new ReleaseFile(b,data,sig,p);
    }
    static ReleaseFile latest(Source source,Stop stop)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream(PREFIX);
        source.get(null,0,PREFIX,out,stop);
        active(stop);
        return parse(out.toByteArray());
    }
    long offset(UsbBundle.App app)throws Failure{
        long at=first;
        for(UsbBundle.App known:bundle.apps){
            at+=header(known.file);
            if(known.sha256.equals(app.sha256)&&known.packageName.equals(app.packageName)&&known.bytes==app.bytes)return at;
            at+=known.bytes;
        }
        throw new Failure("FORMAT");
    }
    /** Plans a rebuild of app from the installed APK; reads the new APK's last 64 KB. Null when not worth it. */
    ApkDelta plan(final Source source,UsbBundle.App app,File installed,final Stop stop)throws Exception{
        final long start=offset(app);
        ApkDelta d=ApkDelta.plan(installed,app.bytes,fetch(source,start,stop));
        if(d==null)deltas.remove(app.sha256);else deltas.put(app.sha256,d);
        return d;
    }
    private ApkDelta.Fetch fetch(final Source source,final long start,final Stop stop){
        return new ApkDelta.Fetch(){public void get(long at,int length,OutputStream out)throws Exception{
            source.get(bundle.release,start+at,length,out,stop);
        }};
    }
    /** Bytes to fetch for app. */
    long cost(UsbBundle.App app){
        ApkDelta d=deltas.get(app.sha256);
        return d==null?app.bytes:Math.max(1,d.remote);
    }
    /** Fetched-byte progress for a partial file of the given size. */
    long progress(UsbBundle.App app,long file){
        ApkDelta d=deltas.get(app.sha256);
        return d==null?file:Math.min(cost(app),d.progress(file));
    }
    private static void write(File f,byte[] bytes)throws IOException{
        FileOutputStream stream=new FileOutputStream(f);
        try{stream.write(bytes);stream.getFD().sync();}finally{stream.close();}
    }
    File prepare(File root)throws Exception{
        need(root.isDirectory()||root.mkdirs(),"SPACE");
        File folder=new File(root,bundle.apps.get(0).sha256+"-"+bundle.apps.get(1).sha256);
        need(folder.isDirectory()||folder.mkdir(),"SPACE");
        write(new File(folder,UsbBundle.MANIFEST),data);
        write(new File(folder,UsbBundle.SIGNATURE),signature);
        return folder;
    }
    // Only our own fixed names in the private OTA directory. No archive path extraction.
    static void clean(File root,File keep){
        File[] list=root.listFiles();
        if(list==null)return;
        for(File dir:list){
            if(dir.equals(keep)||!dir.getName().matches("[0-9a-f]{64}-[0-9a-f]{64}"))continue;
            for(String n:new String[]{"manifest.txt","manifest.sig","hub.apk","dashboard.apk","hub.apk.part","dashboard.apk.part"})
                new File(dir,n).delete();
            dir.delete();
        }
    }
    void download(Source source,File folder,final UsbBundle.App app,final Stop stop,final Meter meter)throws Exception{
        long start=offset(app);
        File done=new File(folder,app.file),part=new File(folder,app.file+".part");
        if(done.isFile()){
            if(done.length()==app.bytes&&UsbBundle.sha256(done).equals(app.sha256)){meter.received(cost(app));return;}
            need(done.delete(),"SPACE");
        }
        if(part.length()>app.bytes)need(part.delete(),"SPACE");
        final long at=part.length();
        final ApkDelta delta=deltas.get(app.sha256);
        if(delta!=null&&!delta.valid()){deltas.remove(app.sha256);download(source,folder,app,stop,meter);return;}
        active(stop);meter.received(progress(app,at));
        if(at<app.bytes&&delta!=null){
            final FileOutputStream file=new FileOutputStream(part,true);
            try{
                delta.write(at,new OutputStream(){
                    long size=at;
                    public void write(int n)throws IOException{write(new byte[]{(byte)n},0,1);}
                    public void write(byte[] buffer,int offset,int length)throws IOException{
                        active(stop);need(size+length<=app.bytes,"RANGE");
                        file.write(buffer,offset,length);size+=length;meter.received(delta.progress(size));
                    }
                },fetch(source,start,stop),stop);
                file.getFD().sync();
            }catch(Failure e){
                if(!"LOCAL".equals(e.code))throw e;
            }finally{file.close();}
            active(stop);
            if(part.length()==app.bytes&&UsbBundle.sha256(part).equals(app.sha256)){need(part.renameTo(done),"SPACE");return;}
            // The installed APK did not give the release's bytes: fetch it whole instead.
            deltas.remove(app.sha256);
            need(!part.exists()||part.delete(),"SPACE");
            download(source,folder,app,stop,meter);return;
        }
        if(at<app.bytes){
            final FileOutputStream file=new FileOutputStream(part,true);
            try{
                OutputStream sink=new OutputStream(){
                    long size=at;
                    public void write(int n)throws IOException{write(new byte[]{(byte)n},0,1);}
                    public void write(byte[] buffer,int offset,int length)throws IOException{
                        active(stop);need(size+length<=app.bytes,"RANGE");
                        file.write(buffer,offset,length);size+=length;meter.received(size);
                    }
                };
                source.get(bundle.release,start+at,(int)(app.bytes-at),sink,stop);
                file.getFD().sync();
            }finally{file.close();}
        }
        active(stop);
        if(part.length()!=app.bytes||!UsbBundle.sha256(part).equals(app.sha256)){
            part.delete();throw new Failure("INTEGRITY");
        }
        need(part.renameTo(done),"SPACE");
    }
}
