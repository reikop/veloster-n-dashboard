package com.veloster.carplayhub;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import com.hkmc.setup.VideoSetupManager;
import static com.veloster.carplayhub.BrightnessService.*;

public final class BrightnessRuntimeHarness {
    private static final Context app=new Context();
    private static BrightnessService service;
    private static void dispatch(int expected){
        Intent intent=Context.env.lastStarted;
        assert intent.component==BrightnessService.class;
        if(service==null){
            service=new BrightnessService();
            service.onCreate();
        }
        assert service.onStartCommand(intent,0,Context.env.starts)==expected;
        if(expected==Service.START_NOT_STICKY)destroy();
    }
    private static void destroy(){
        service.onDestroy();
        service=null;
        assert VideoSetupManager.listener==null&&Handler.task==null;
        assert Context.env.receiver==null;
    }
    private static void boot(String action){
        new QuickEntryReceiver().onReceive(app,new Intent(action));
    }

    public static void main(String[] args){
        boot(Intent.ACTION_BOOT_COMPLETED);
        for(int i=0;i<3;i++)adjust(app,i,65);
        assert Context.env.starts==0&&VideoSetupManager.writes==0;
        VideoSetupManager.missing=true;
        choose(app,true);
        dispatch(Service.START_NOT_STICKY);
        assert status==Status.UNAVAILABLE&&!enabled(app)&&!pending(app);
        VideoSetupManager.missing=false;
        choose(app,true);
        dispatch(Service.START_STICKY);
        assert enabled(app)&&status==Status.ACTIVE&&VideoSetupManager.mode==3&&VideoSetupManager.level==650;
        int starts=Context.env.starts;
        adjust(app,(profile+1)%3,50);
        assert Context.env.starts==starts;
        adjust(app,profile,74);
        dispatch(Service.START_STICKY);
        adjust(app,profile,75);
        dispatch(Service.START_STICKY);
        assert VideoSetupManager.writes==1;
        Handler.fire();
        assert VideoSetupManager.level==750&&VideoSetupManager.writes==2;
        for(int i=0;i<10;i++)VideoSetupManager.listener.onIlluminateStatusChanged(true);
        Handler.fire();
        assert VideoSetupManager.writes==2;
        destroy();

        // Reconnect after late OEM startup without replacing the saved pre-control mode.
        VideoSetupManager.missing=true;
        boot("android.intent.action.QUICKBOOT_POWERON");
        dispatch(Service.START_STICKY);
        assert Handler.delay==1500;
        Handler.fire();
        assert Handler.delay==3000;
        VideoSetupManager.missing=false;
        Handler.fire();
        assert enabled(app)&&VideoSetupManager.listener!=null&&VideoSetupManager.writes==2;
        VideoSetupManager.reject=true;
        choose(app,false);
        dispatch(Service.START_NOT_STICKY);
        assert status==Status.RESTORE_FAILED&&pending(app)&&!enabled(app);
        VideoSetupManager.reject=false;
        boot(Intent.ACTION_MY_PACKAGE_REPLACED);
        dispatch(Service.START_NOT_STICKY);
        assert status==Status.STOCK&&VideoSetupManager.mode==0&&!pending(app);
        // Stock auto mode keeps its own manual value (service 500 = slider 50); restore it as well.
        assert VideoSetupManager.level==500&&VideoSetupManager.writes==3;
        starts=Context.env.starts;
        boot(Intent.ACTION_BOOT_COMPLETED);
        assert Context.env.starts==starts;

        // An external mode change must never be followed by a write back to MANUAL.
        choose(app,true);
        dispatch(Service.START_STICKY);
        VideoSetupManager.mode=2;
        VideoSetupManager.listener.onDimChanged(2);
        Handler.fire();
        assert status==Status.OVERRIDDEN&&!enabled(app)&&VideoSetupManager.mode==2;
        destroy();
        System.out.println("PASS: My Apps brightness lifecycle, coalescing, retry, interrupted restore, user override");
    }
}
