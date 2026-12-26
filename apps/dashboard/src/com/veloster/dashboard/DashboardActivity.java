package com.veloster.dashboard;

import android.app.Activity;
import android.os.Bundle;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import com.veloster.vehicle.VehicleDash;
import com.veloster.i18n.LanguageSettings;

/** Own package, own task and own data subscriptions. Never starts the OEM NMode app. */
public final class DashboardActivity extends Activity {
    static final String FROM_FLOAT="com.veloster.dashboard.FROM_FLOAT";
    private VehicleDataClient client;
    /** The navigation's OSDs (speed cameras, guidance) on the dashboard while it is on screen. */
    private NaviOsd naviOsd;
    /** The navigation's next turn in the corner while route guidance runs. */
    private NaviTurnCard naviTurn;
    private LogCleanup logs;
    private boolean startupOffered;
    /** On screen: the floating window (FloatService) stays down while true. */
    static volatile boolean resumed;
    private RearPip rear;

    public void toggleRear(){
        if(rear!=null){rear.nextSize();return;}
        if(!hasWindowFocus()||VehicleDash.rearCovered())return;
        try{
            rear=new RearPip(this,new RearPip.Host(){
                public boolean covered(){return VehicleDash.rearCovered();}
                public boolean yieldCamera(){return !client.cameraPower()||VehicleDash.factoryCamera();}
                public void released(){
                    rear=null;
                    VehicleDash.rearIndicator(DashboardActivity.this,false);
                }
            });
            VehicleDash.rearIndicator(this,true);
        }catch(RuntimeException e){
            android.widget.Toast.makeText(this,com.veloster.i18n.UiText.t("후방 영상을 사용할 수 없습니다"),
                    android.widget.Toast.LENGTH_SHORT).show();
        }
    }
    @Override public void onWindowFocusChanged(boolean focus){
        if(!focus&&rear!=null)rear.close();
        super.onWindowFocusChanged(focus);
    }
    protected void onCreate(Bundle saved){
        super.onCreate(saved);
        DriveSync.attach(this);
        LanguageSettings.init(this);
        LapSync.attach(this);   // laps timed from here on are kept for the circuit rankings
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(new FrameLayout(this));
        VehicleDash.attachStandalone(this);
        shortcut(getIntent());
        naviTurn=NaviTurnCard.attach(this);
        naviOsd=NaviOsd.attach(this,naviTurn);
        logs=new LogCleanup(this);
        naviTurn.follow(naviOsd);   // Neon Drive: the turn right under the alert
        // One car data client for the app: the floating window keeps it running while the dashboard is away.
        client=VehicleDataClient.shared(this);
        WebSession.ensure(this);
        Ota.verifyRestart(this);
    }
    private void shortcut(android.content.Intent intent){
        if(intent!=null&&intent.getBooleanExtra(FROM_FLOAT,false))VehicleDash.returnFromShortcut(this);
    }
    @Override protected void onNewIntent(android.content.Intent intent){
        super.onNewIntent(intent);shortcut(intent);
    }
    // My Apps can leave a compact shortcut for the long press without laying a wide label across the gauges.
    private void dashboardVisible(boolean visible){
        try{sendBroadcast(new android.content.Intent("com.veloster.carplayhub.DASHBOARD_VISIBLE")
            .setPackage(FloatService.HUB).putExtra("visible",visible));}
        catch(RuntimeException ignored){/* the shortcut is optional */}
    }
    protected void onResume(){super.onResume();resumed=true;dashboardVisible(true);FloatService.stop(this);LanguageSettings.init(this);VehicleDash.resumeStandalone(this);client.start();naviOsd.start();naviTurn.start();logs.resume();}
    @Override protected void onPostResume(){
        super.onPostResume();
        if(!startupOffered){startupOffered=true;VehicleDash.offerStartup(this);}
    }
    protected void onPause(){
        if(rear!=null)rear.close();
        resumed=false;dashboardVisible(false);logs.pause();naviOsd.stop();naviTurn.stop();VehicleDash.pauseStandalone(this);FloatService.startIfOn(this);if(!FloatService.wanted)client.stop();super.onPause();
    }
    @Override protected void onStop(){VehicleDash.stopStandalone(this);super.onStop();}
    @Override public void onBackPressed(){
        if(rear!=null){rear.close();return;}
        if(!VehicleDash.back(this))super.onBackPressed();
    }
    protected void onDestroy(){if(client!=null&&!FloatService.wanted&&!resumed)client.stop();super.onDestroy();}
}
