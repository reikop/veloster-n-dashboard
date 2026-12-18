package com.veloster.dashboard;

import android.app.IntentService;
import android.content.Context;
import android.content.Intent;
import java.io.*;
import java.security.MessageDigest;
import static com.veloster.dashboard.ReleaseFile.*;

/**
 * 설정 → 사운드 → 음원팩 받기: the NEMESIS recording pack (AGPL-3.0, its license and source manifest inside) from the
 * fixed v1.19.6 release over the phone link, the same GitHub path and checks as the app update. Only the pinned bytes
 * are unpacked (EnginePackZip). Never started by a broadcast or a web request.
 */
public final class EnginePackService extends IntentService {
    public static final String ACTION_STATUS="com.veloster.dashboard.ENGINE_PACK_STATUS";
    static final String RELEASE="1.19.6";
    static final int BYTES=2063281;
    static final String SHA256="1854f5eb175a274b55133362caab8f504fa5a102b2ef25fc32dadb18664ff7d4";
    /** Size shown before the download. */
    public static final String SIZE="2.1 MB";
    static volatile boolean running;
    private static volatile int percent=-1;
    /** "" idle, BUSY, DONE, or an error code (OFFLINE, NETWORK, TLS, DNS, INTEGRITY, SPACE, FAILED). */
    private static volatile String state="";
    public EnginePackService(){super("enginepack");}

    public static boolean busy(){return running;}
    public static String state(){return state;}
    public static int percent(){return percent;}
    public static void start(Context c){
        if(running)return;
        running=true;state="BUSY";percent=0;   // shown at once; the service clears it when it ends
        try{c.startService(new Intent(c,EnginePackService.class));}catch(RuntimeException e){running=false;state="FAILED";}
    }

    @Override protected void onHandleIntent(Intent intent){
        running=true;report("BUSY",0);
        String result="DONE";
        try{
            File folder=com.veloster.vehicle.EngineSamplePack.folder(getFilesDir());
            need(getFilesDir().getUsableSpace()>BYTES*3L+16L*1024*1024,"SPACE");
            if(Ota.address==null)throw new Failure("OFFLINE");
            ReleaseHttp http=Ota.linkClient();
            final ByteArrayOutputStream body=new ByteArrayOutputStream(BYTES);
            OutputStream counted=new FilterOutputStream(body){
                long done;int shown;
                @Override public void write(byte[] b,int off,int len)throws IOException{
                    body.write(b,off,len);done+=len;
                    int p=(int)(done*95/BYTES);
                    if(p>=shown+5){shown=p;report("BUSY",p);}
                }
                @Override public void write(int b)throws IOException{write(new byte[]{(byte)b},0,1);}
            };
            http.fetch(RELEASE,ReleaseHttp.PACK,BYTES,counted,new Stop(){public boolean stopped(){return Ota.address==null;}});
            byte[] zip=body.toByteArray();
            need(zip.length==BYTES&&SHA256.equals(hex(MessageDigest.getInstance("SHA-256").digest(zip))),"INTEGRITY");
            report("BUSY",97);
            com.veloster.vehicle.EnginePackZip.install(zip,folder);
            com.veloster.vehicle.VehicleDash.enginePackInstalled();
            android.util.Log.i("VehicleDash","Engine recording pack installed");
        }catch(Failure f){result=f.code;}
        catch(Exception e){android.util.Log.w("VehicleDash","Engine recording pack",e);result="FAILED";}
        finally{running=false;report(result,"DONE".equals(result)?100:-1);}
    }
    private void report(String s,int p){
        state=s;percent=p;
        Intent i=new Intent(ACTION_STATUS);i.setPackage(getPackageName());
        sendBroadcast(i);
    }
    private static String hex(byte[] b){
        StringBuilder s=new StringBuilder();
        for(byte v:b){s.append(Character.forDigit((v>>4)&15,16));s.append(Character.forDigit(v&15,16));}
        return s.toString();
    }
}
