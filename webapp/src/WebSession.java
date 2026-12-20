package com.veloster.dashboard;

import android.app.*;
import android.content.*;
import android.os.*;
import com.veloster.vehicle.VehicleDash;
import com.veloster.vehicle.ShiftGuide;
import java.io.*;

/** Persistent local listener. A new PAN lease gets a fresh token and new sockets. */
public final class WebSession extends Service implements Stream.Source,Runnable {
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
    private PanPeer peer;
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
        DriveSync.attach(this);
        Notification notice=new Notification.Builder(this).setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("N Drive").setContentText("휴대폰 연결")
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
        String s=readings.requestState();
        if(!"READY".equals(s)){
            android.util.Log.i("NDriveLedger","odometer="+s);
            return s;
        }
        String km=Odometer.read(getApplicationContext());
        s=readings.requestState();
        String result="READY".equals(s)?km:s;
        // Diagnostic status only, never log the reading or the selected phone.
        android.util.Log.i("NDriveLedger",result.matches("[1-9][0-9]{0,5}")?"odometer=OK":"odometer="+result);
        return result;
    }
    private synchronized String profile(){
        String state=readings.requestState();
        if(!"READY".equals(state))return state;
        // Not part of the exportable gauge preferences. Never persist the manufacturer's value.
        SharedPreferences prefs=getSharedPreferences("nweb_vehicle_private",MODE_PRIVATE);
        String secret=prefs.getString("seed",null);
        if(secret==null){
            byte[] seed=new byte[32];
            new java.security.SecureRandom().nextBytes(seed);
            secret=VehicleIdentity.hex(seed,seed.length);
            if(!prefs.edit().putString("seed",secret).commit())return "UNAVAILABLE";
        }
        String label=VehicleIdentity.read(getApplicationContext(),secret);
        state=readings.requestState();
        return !closed&&"READY".equals(state)?label:"UNAVAILABLE";
    }
    private boolean trusted(Stream source,PanPeer selected){
        return !closed&&source==listening&&AutoPan.trusted(this,selected)&&source==listening&&!closed;
    }
    private synchronized String pair(Stream source,PanPeer selected,String key){
        if(!trusted(source,selected))return "PHONE";
        if(!"READY".equals(readings.requestState()))return "CAMERA";
        String car=profile();
        if(!car.startsWith("CAR "))return "NO_VIN";
        try{
            String km=odometer();
            SharedPreferences prefs=getSharedPreferences("nweb_vehicle_private",MODE_PRIVATE);
            VaultPair.Envelope e=VaultPair.seal(prefs.getString("seed",null),car,km,key);
            if(!car.equals(profile())||!trusted(source,selected))return "OFFLINE";
            // The administrator can enroll this verifier without reading the private seed.
            SharedPreferences binding=getSharedPreferences("nweb_vault_verifier",MODE_PRIVATE);
            String bound=binding.getString("verifier",null);
            if(bound!=null&&!bound.equals(e.verifier))return "CHANGED";
            if(bound==null&&!binding.edit().putString("verifier",e.verifier).commit())return "UNAVAILABLE";
            return trusted(source,selected)&&"READY".equals(readings.requestState())?
                e.reply:"OFFLINE";
        }catch(Exception unavailable){return "UNAVAILABLE";}
    }
    /** 서킷 순위 for N Drive: this car's nickname and claim status, and the sector layout of each circuit. */
    private static String rank(){
        com.veloster.vehicle.LapBoard b=com.veloster.vehicle.LapBoard.LIVE;
        StringBuilder s=new StringBuilder("{\"nick\":\"").append(b.nick().replace("\\","\\\\").replace("\"","\\\""))
            .append("\",\"status\":\"").append(b.status()).append("\",\"layouts\":{");
        String[] ids=com.veloster.vehicle.Circuits.ids();
        for(int i=0;i<ids.length;i++)s.append(i>0?",":"").append('"').append(ids[i]).append("\":\"").append(com.veloster.vehicle.CircuitSession.layout(ids[i])).append('"');
        return s.append("}}").toString();
    }
    private String call(Stream source,PanPeer selected,String cmd){
        if(closed||source!=listening)return "OFFLINE";
        if(cmd.startsWith("driveinfo ")||cmd.startsWith("drivejoin ")||cmd.equals("driveoff")
                ||cmd.equals("draginfo")||cmd.startsWith("dragjoin ")||cmd.equals("dragoff")){
            if(!trusted(source,selected))return "PHONE";
            return DriveSync.command(this,cmd);
        }
        if(cmd.startsWith("pair "))return pair(source,selected,cmd.substring(5));
        if(cmd.equals("where"))return "WHERE "+WhereToken.get(this);
        if(cmd.equals("rank")){LapSync.attach(this);return rank();}
        if(cmd.equals("laps"))return LapSync.recent();
        if(cmd.startsWith("trace "))return LapSync.trace(cmd.substring(6));
        if(cmd.startsWith("nick ")){
            if(!trusted(source,selected))return "PHONE";
            LapSync.attach(this);
            return com.veloster.vehicle.LapBoard.LIVE.want(cmd.substring(5));   // claimed at the next internet check
        }
        if(cmd.startsWith("mileage ")){
            if(!trusted(source,selected))return "PHONE";
            if(!getSharedPreferences("nweb_vault_verifier",MODE_PRIVATE).contains("verifier"))return "UNAVAILABLE";
            try{
                String[] parts=cmd.split(" ");
                String car=profile(),km=odometer();
                if(!car.startsWith("CAR ")||!car.equals(profile())||!trusted(source,selected))return "UNAVAILABLE";
                return VaultPair.mileage(getSharedPreferences("nweb_vehicle_private",MODE_PRIVATE).getString("seed",null),
                    car,km,parts[1],parts[2]);
            }catch(Exception unavailable){return "UNAVAILABLE";}
        }
        if(cmd.matches("nset [0-8] [0-3] [01]")){
            if(!trusted(source,selected))return "PHONE";
            return vehicle.setIndividual(cmd.charAt(5)-'0',cmd.charAt(7)-'0',cmd.charAt(9)=='1');
        }
        if(cmd.equals("vehicle")){
            com.hkmc.micom.DriveMode m=vehicle.feedback();
            return m!=null&&readings.fresh(SystemClock.elapsedRealtime())?
                ModeFeedback.read(m.mIsValid,m.mCurrentDrviceMode,m.mIndividualModeFeedback):ModeFeedback.UNKNOWN;
        }
        if(cmd.equals("backup")||cmd.startsWith("restore ")){
            String s=readings.requestState();
            if(!"READY".equals(s))return s;
        }
        return settings.call(cmd);
    }
    private void open(PanAddress p,final PanPeer selected)throws IOException{
        ByteArrayOutputStream page=new ByteArrayOutputStream();
        InputStream in=getAssets().open("nweb/index.html");
        try{
            byte[] b=new byte[8192];int n;
            while((n=in.read(b))!=-1)page.write(b,0,n);
        }finally{in.close();}
        if(readings==null)readings=new Readings(VehicleDash.webTelemetry());
        stream=new Stream(p.local,p.gateway,8787,page.toByteArray(),this,new NaviDestination(this,readings));
        stream.assets=new Stream.WebAssets(){
            public InputStream open(String name)throws IOException{return getAssets().open("nweb/"+name);}
        };
        lease=p;peer=selected;qr=LocalQr.encode(LocalQr.app(p.local,WhereToken.get(this)));
        final Stream source=stream;
        stream.settings=new Stream.Actions(){
            public String call(String cmd){return WebSession.this.call(source,selected,cmd);}
        };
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
            PanPeer selected=p==null?null:AutoPan.peer(this,p);
            if(selected==null&&!Wake.phone(this).isEmpty())p=null;
            if(stream!=null&&(peer!=selected||!lease.same(p)||!stream.running()))disconnect();
            if(p!=null){
                if(stream==null)open(p,selected);
                readings.shiftTarget=ShiftGuide.clamp(getSharedPreferences("pit_vehicle_ui",0).getInt("shift_target",ShiftGuide.DEFAULT));
                viewer(stream.watching());follow(stream.following());
                next.putBoolean("online",true);
                next.putInt("web",viewer?3:2);
                next.putBoolean("signal",readings.fresh(SystemClock.elapsedRealtime()));
                // The QR opens the installed N Drive with this navi's address, which it then reaches over WebRTC.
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
        lease=null;peer=null;qr=null;viewer(false);follow(false);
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
