package com.veloster.dashboard;

import android.content.Context;
import android.os.Handler;
import com.hkmc.bcm.BCMManager;
import com.hkmc.bcm.BCMPowerListener;
import com.hkmc.micom.NModeListener;
import com.hkmc.micom.NModeManager;
import com.hkmc.micom.VehicleInfoListener;
import com.hkmc.micom.VehicleInfoManager;
import com.hkmc.pgs.PgsManager;
import com.hkmc.pgs.PgsStatusListener;
import com.hkmc.setup.VideoSetupListener;
import com.hkmc.setup.VideoSetupManager;
import com.veloster.vehicle.VehicleDash;

/** Framework subscriptions, plus N CUSTOM values sent the way the factory N mode app sends them. No stream commands or OEM app IPC. */
final class VehicleDataClient implements Runnable {
    private final Context context;
    private final Handler handler=new Handler();
    private volatile boolean active,ignition;
    boolean cameraPower(){return active&&ignition;}
    private boolean webViewer,updateScreen;
    synchronized void updateScreen(boolean visible,boolean local){
        updateScreen=visible;
        if(visible)start();else if(!local)stop();
    }
    private volatile com.hkmc.micom.DriveMode feedback;
    com.hkmc.micom.DriveMode feedback(){return active&&ignition?feedback:null;}
    synchronized void webViewer(boolean visible,boolean local){
        webViewer=visible;
        if(visible)start();else if(!local)stop();
    }
    private volatile int generation;
    private int retryMs=2000;
    private volatile HscanDataClient hscan;
    private NModeManager nmode;
    private VehicleInfoManager vehicle;
    private BCMManager power;
    private PgsManager rear;
    private volatile NModeListener nlistener;
    private volatile VehicleInfoListener vlistener;
    private volatile BCMPowerListener plistener;
    private volatile PgsStatusListener rlistener;
    private VideoSetupManager video;
    private volatile VideoSetupListener dlistener;
    VehicleDataClient(Context context){this.context=context;}
    private static VehicleDataClient shared;
    /** One client for the app: the dashboard and the floating window (FloatService) share it, so the car is not asked
     *  twice and values survive the hand-over. Main thread only. */
    static VehicleDataClient shared(Context c){if(shared==null)shared=new VehicleDataClient(c.getApplicationContext());return shared;}
    synchronized void start(){if(active)return;active=true;generation++;retryMs=2000;ignition=false;VehicleDash.resetSamples();VehicleDash.loadSpeedSource(context.getSharedPreferences("pit_vehicle_ui",0));run();}
    private boolean accepts(int token){return active&&token==generation&&ignition;}
    public synchronized void run(){
        if(!active)return;
        handler.removeCallbacks(this);
        final int token=generation;
        if(power==null)try{
            power=(BCMManager)com.hkmc.VehicleInfoManager.getInstance(context).getService(com.hkmc.VehicleInfoManager.BCM_SERVICE);
            if(power==null)throw new IllegalStateException("BCM service unavailable");
            ignition=power.getIGNStatus();
            plistener=new BCMPowerListener(){public void onIgnitionChanged(boolean on){
                synchronized(VehicleDataClient.this){
                if(!active||token!=generation||plistener!=this)return;
                if(ignition!=on){
                    feedback=null;ignition=on;
                    HscanDataClient current=hscan;
                    if(current!=null)current.stop();
                    VehicleDash.ignition(on);
                    if(on&&current!=null)current.start();
                }
                }
            }};
            power.addPowerListener(plistener);
        }catch(RuntimeException e){releasePower();ignition=false;log("power",e);}catch(LinkageError e){releasePower();ignition=false;log("power",e);}
        if(nmode==null)try{
            nmode=new NModeManager(context);
            nlistener=new NModeListener(){
                public void onPowerTorqueTurboBoostReceived(byte[] b){if(nlistener==this&&accepts(token)){VehicleDash.rpm(b);VehicleDash.calculateObserved();}}
                public void onGForceDataReceived(byte[] b){if(nlistener==this&&accepts(token)){VehicleDash.gforce(b);VehicleDash.calculateObserved();}}
                public void onOilCoolantTemperature(byte[] b){if(nlistener==this&&accepts(token))VehicleDash.temperatures(b);}
                public void onSpeedTempUnitTempReceived(byte[] b){if(nlistener==this&&accepts(token))VehicleDash.units(b);}
                public void onNAddInfoReceived(byte[] b){if(nlistener==this&&accepts(token))VehicleDash.additional(b);}
                // Some OEM app subclasses declare this; captured250902 base/proxy lacks dispatch.
                public void onNModeZeroSpeedChanged(byte[] b){if(nlistener==this&&accepts(token))VehicleDash.wheels(b);}
                // Drive mode (read only): the service's notice when the mode changes; the stock N-mode app reads the same field.
                public void onIndividualDriveModeChanged(com.hkmc.micom.DriveMode m){if(nlistener==this&&accepts(token)){feedback=m;if(m!=null)VehicleDash.driveMode(m.mIsValid,m.mCurrentDrviceMode);}}
            };
            nmode.registerNModeListener(nlistener);
            try{com.hkmc.micom.DriveMode m=nmode.getIndividualDriveMode();if(m!=null&&accepts(token)){feedback=m;VehicleDash.driveMode(m.mIsValid,m.mCurrentDrviceMode);}}   // the mode now, once
            catch(RuntimeException e){log("drive mode",e);}catch(LinkageError e){log("drive mode",e);}
        }catch(RuntimeException e){releaseNmode();log("NMode",e);}catch(LinkageError e){releaseNmode();log("NMode",e);}
        if(vehicle==null)try{
            vehicle=new VehicleInfoManager(context);
            vlistener=new VehicleInfoListener(){public void onVehicleSpeedChanged(int speed){if(vlistener==this&&accepts(token))VehicleDash.speed(speed);}};
            vehicle.addListener(vlistener);
        }catch(RuntimeException e){releaseVehicle();log("speed",e);}catch(LinkageError e){releaseVehicle();log("speed",e);}
        if(rear==null)try{
            rear=new PgsManager(context);
            rlistener=new PgsStatusListener(){public void onRVMViewStatusChanged(int view){if(rlistener==this&&accepts(token))VehicleDash.rearView(view);}};
            rear.registerPgsStatusListener(rlistener);
        }catch(RuntimeException e){releaseRear();log("rear view",e);}catch(LinkageError e){releaseRear();log("rear view",e);}
        if(video==null)try{   // read-only: the stock screen mode and illumination, for the floating window's day / night look
            video=new VideoSetupManager(context);
            dlistener=new VideoSetupListener(){
                public void onDimChanged(int dim){if(dlistener==this&&active&&token==generation)com.veloster.vehicle.DayNight.oemDim=dim;}
                public void onIlluminateStatusChanged(boolean on){if(dlistener==this&&active&&token==generation)com.veloster.vehicle.DayNight.oemIllum=on?1:0;}
            };
            video.addListener(dlistener);
            com.veloster.vehicle.DayNight.oemDim=video.getDim();com.veloster.vehicle.DayNight.oemIllum=video.getIlluminateStatus()?1:0;
        }catch(RuntimeException e){releaseVideo();log("video setup",e);}catch(LinkageError e){releaseVideo();log("video setup",e);}
        if(hscan==null)try{
            hscan=new HscanDataClient(new HscanDataClient.Gate(){public boolean accepts(){return VehicleDataClient.this.accepts(token);}});
        }catch(RuntimeException e){hscan=null;log("HSCAN",e);}catch(LinkageError e){hscan=null;log("HSCAN",e);}
        if(hscan!=null&&ignition)hscan.start();
        // Retry every missing subscriber, including PGS and HSCAN construction.
        // Existing registrations stay in place; unavailable services back off.
        if(power==null||nmode==null||vehicle==null||rear==null||hscan==null){
            handler.postDelayed(this,retryMs);retryMs=Math.min(30000,retryMs*2);
        }else retryMs=2000;
    }
    private final Object sending=new Object();
    /** One N CUSTOM item, then wait for the car's feedback like the factory app (5 s, no retry). */
    String setIndividual(int item,int choice,boolean confirmed){
        synchronized(sending){
            com.hkmc.micom.DriveMode m=feedback();
            if(m==null||m.mIsValid==0||m.mIndividualModeFeedback==null)return "OFF";
            String why=NCustom.refuse(item,choice,confirmed,m.mIndividualModeFeedback,m.mFaultStatus);
            if(why!=null)return why;
            if(NCustom.applied(item,choice,m.mIndividualModeFeedback))return "SET";
            NModeManager manager;
            synchronized(this){manager=nmode;}
            if(manager==null)return "OFF";
            try{manager.setIndividualDriveMode(NCustom.TYPE[item],NCustom.raw(item,choice));}
            catch(RuntimeException e){log("N CUSTOM",e);return "REFUSED";}catch(LinkageError e){log("N CUSTOM",e);return "REFUSED";}
            long end=android.os.SystemClock.elapsedRealtime()+5000;
            while(android.os.SystemClock.elapsedRealtime()<end){
                android.os.SystemClock.sleep(100);
                com.hkmc.micom.DriveMode f=feedback();
                if(f!=null&&f.mIsValid!=0&&NCustom.applied(item,choice,f.mIndividualModeFeedback))return "SET";
            }
            return "TIMEOUT";
        }
    }
    synchronized void stop(){
        if(!active||webViewer||updateScreen)return;active=false;feedback=null;generation++;handler.removeCallbacks(this);
        if(hscan!=null){hscan.stop();hscan=null;}
        releaseNmode();releaseVehicle();releasePower();releaseRear();releaseVideo();retryMs=2000;
    }
    private void releaseNmode(){
        NModeManager manager=nmode;NModeListener listener=nlistener;nmode=null;nlistener=null;
        try{if(manager!=null&&listener!=null)manager.unregisterNModeListener(listener);}
        catch(RuntimeException e){log("NMode stop",e);}catch(LinkageError e){log("NMode stop",e);}
    }
    private void releaseVehicle(){
        VehicleInfoManager manager=vehicle;VehicleInfoListener listener=vlistener;vehicle=null;vlistener=null;
        try{if(manager!=null&&listener!=null)manager.removeListener(listener);}
        catch(RuntimeException e){log("speed stop",e);}catch(LinkageError e){log("speed stop",e);}
    }
    private void releasePower(){
        BCMManager manager=power;BCMPowerListener listener=plistener;power=null;plistener=null;
        try{if(manager!=null&&listener!=null)manager.removePowerListener(listener);}
        catch(RuntimeException e){log("power stop",e);}catch(LinkageError e){log("power stop",e);}
    }
    private void releaseRear(){
        PgsManager manager=rear;PgsStatusListener listener=rlistener;rear=null;rlistener=null;
        try{if(manager!=null&&listener!=null)manager.unregisterPgsStatusListener(listener);}
        catch(RuntimeException e){log("rear view stop",e);}catch(LinkageError e){log("rear view stop",e);}
    }
    private void releaseVideo(){
        VideoSetupManager manager=video;VideoSetupListener listener=dlistener;video=null;dlistener=null;
        try{if(manager!=null&&listener!=null)manager.removeListener(listener);}
        catch(RuntimeException e){log("video setup stop",e);}catch(LinkageError e){log("video setup stop",e);}
    }
    private static void log(String source,Throwable error){com.veloster.diagnostics.ErrorLog.record(source,error);android.util.Log.e("NDashboard","Subscription unavailable: "+source,error);}
}
