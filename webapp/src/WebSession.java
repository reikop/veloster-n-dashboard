package com.veloster.dashboard;

import android.app.*;
import android.content.*;
import android.os.*;
import com.veloster.vehicle.VehicleDash;
import com.veloster.vehicle.ShiftGuide;
import java.io.*;

/** Persistent local listener. A new PAN lease gets a fresh token and new sockets. */
public final class WebSession extends Service implements Stream.Source,Stream.Actions,Runnable {
    private static volatile Bundle state=new Bundle();
    private static volatile Stream listening;
    static boolean inUse(){
        Stream s=listening;
        return s!=null&&(s.watching()||s.following());
    }
    public static Bundle status(){return state;}
    public static void ensure(Context c){
        try{c.startService(new Intent(c,WebSession.class));}
        catch(RuntimeException unavailable){android.util.Log.w("NWeb","Web service not started",unavailable);}
    }
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final HandlerThread worker=new HandlerThread("N-Web-monitor");
    private Handler monitor;
    private VehicleDataClient vehicle;
    private WebSettings settings;
    private volatile Readings readings;
    private Stream stream;
    private PanName name;
    private PanAddress lease;
    private byte[] qr;
    private volatile boolean closed;
    private boolean viewer,following;
    public String circuit(){
        return com.veloster.vehicle.CircuitSession.LIVE.json(System.nanoTime()/1000000L);
    }
    private void follow(final boolean active){
        if(following==active)return;
        following=active;
        ui.post(new Runnable(){public void run(){
            if(!closed)VehicleDash.webCircuit(getApplicationContext(),active);
        }});
    }

    public IBinder onBind(Intent i){return null;}
    public void onCreate(){
        super.onCreate();
        Notification notice=new Notification.Builder(this).setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("N Web").setContentText("휴대폰 연결 · veloster.local:8787")
            .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,DashboardActivity.class),0))
            .setOngoing(true).setPriority(Notification.PRIORITY_MIN).build();
        startForeground(8787,notice);
        vehicle=VehicleDataClient.shared(this);
        settings=new WebSettings(this);
        worker.start();monitor=new Handler(worker.getLooper());monitor.post(this);
    }
    public int onStartCommand(Intent intent,int flags,int id){Wake.ensure(this);return START_STICKY;}
    public String sample(){return readings.line(SystemClock.elapsedRealtime());}
    public String odometer(){
        String s=readings.navState(SystemClock.elapsedRealtime());
        if(!"READY".equals(s))return s;
        String km=Odometer.read(getApplicationContext());
        s=readings.navState(SystemClock.elapsedRealtime());
        return "READY".equals(s)?km:s;
    }
    public String call(String cmd){
        if(closed)return "OFFLINE";
        if(cmd.equals("vehicle")){
            com.hkmc.micom.DriveMode m=vehicle.feedback();
            return m!=null&&readings.fresh(SystemClock.elapsedRealtime())?
                ModeFeedback.read(m.mIsValid,m.mCurrentDrviceMode,m.mIndividualModeFeedback):ModeFeedback.UNKNOWN;
        }
        if(cmd.equals("backup")||cmd.startsWith("restore ")){
            String s=readings.navState(SystemClock.elapsedRealtime());
            if(!"READY".equals(s))return s;
        }
        return settings.call(cmd);
    }
    private void open(PanAddress p)throws IOException{
        ByteArrayOutputStream page=new ByteArrayOutputStream();
        InputStream in=getAssets().open("nweb/index.html");
        try{
            byte[] b=new byte[8192];int n;
            while((n=in.read(b))!=-1)page.write(b,0,n);
        }finally{in.close();}
        if(readings==null)readings=new Readings(VehicleDash.webTelemetry());
        stream=new Stream(p.local,p.gateway,8787,page.toByteArray(),this,new NaviDestination(this,readings));
        stream.receipt=new Stream.ReceiptAsset(){
            public InputStream open()throws IOException{return getAssets().open("nweb/receipt.js.gz");}
        };
        lease=p;qr=LocalQr.encode(stream.url);stream.settings=this;
        listening=stream;
        new Thread(stream,"N-Web").start();
        try{name=new PanName(p,stream);new Thread(name,"N-Web-name").start();}
        catch(IOException|RuntimeException unavailable){name=null;}
    }
    private void viewer(final boolean active){
        if(active==viewer)return;
        viewer=active;
        ui.post(new Runnable(){public void run(){
            if(!closed)vehicle.webViewer(active,DashboardActivity.resumed||FloatService.wanted);
        }});
    }
    public void run(){
        if(closed)return;
        Bundle next=new Bundle();
        try{
            PanAddress p=PanAddress.current();
            if(p!=null&&!AutoPan.accepts(this,p))p=null;
            if(stream!=null&&(!lease.same(p)||!stream.running()))disconnect();
            if(p!=null){
                if(stream==null)open(p);
                readings.shiftTarget=ShiftGuide.clamp(getSharedPreferences("pit_vehicle_ui",0).getInt("shift_target",ShiftGuide.DEFAULT));
                viewer(stream.watching());follow(stream.following());
                next.putBoolean("online",true);
                next.putInt("web",viewer?3:2);
                next.putBoolean("signal",readings.fresh(SystemClock.elapsedRealtime()));
                next.putString("url",stream.url);
                next.putString("alias",name!=null&&name.ready()?stream.alias:"");
                next.putByteArray("qr",qr);
            }else{
                next.putString("stage",PanAddress.iface==null?"WAIT":"PAN_DHCP");
                next.putString("detail",PanAddress.stage);
            }
        }catch(IOException|RuntimeException error){disconnect();next.putString("stage","RETRY");}
        if(!closed){state=next;monitor.postDelayed(this,stream==null?2500:1000);}
    }
    private void disconnect(){
        if(name!=null){name.stop();name=null;}
        if(stream!=null){if(listening==stream)listening=null;stream.stop();stream=null;}
        lease=null;qr=null;viewer(false);follow(false);
    }
    public void onDestroy(){
        closed=true;state=new Bundle();
        VehicleDash.webCircuit(getApplicationContext(),false);
        vehicle.webViewer(false,DashboardActivity.resumed||FloatService.wanted);
        monitor.removeCallbacks(this);
        monitor.post(new Runnable(){public void run(){disconnect();worker.quit();}});
        stopForeground(true);super.onDestroy();
    }
}
