package com.veloster.carplayhub;

import com.veloster.i18n.UiText;
import com.veloster.i18n.LanguageSettings;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import java.lang.ref.WeakReference;

/** Opt-in Android shortcut with OEM display-event handling; never opens an Activity on wake. */
public final class QuickEntryService extends Service {
    private static final String PREFS="quick_entry",CHANNEL="vn_quick_entry",STOP="com.veloster.carplayhub.QUICK_ENTRY_OFF";
    private static final String OEM_SCREEN_OFF="com.mobis.intent.action.SCREEN_OFF",OEM_SCREEN_ON="com.mobis.intent.action.SCREEN_ON";
    private static final String DASHBOARD_VISIBLE="com.veloster.carplayhub.DASHBOARD_VISIBLE";
    private static final int NOTICE=9117;
    /** The edge button is opaque while touched and for FADE_DELAY after, then fades to IDLE_ALPHA (i30 PD look; kept higher
     *  than its 0.06 so a driver who lost ☆ can still find it). */
    private static final float IDLE_ALPHA=0.3f;
    private static final long FADE_DELAY=3000,LONG_PRESS=500;
    private static WeakReference<Runnable> statusObserver=new WeakReference<Runnable>(null);
    // Keep My Apps and USB confirmations clear of the edge button. Its saved style and position stay intact.
    private static WeakReference<QuickEntryService> running=new WeakReference<QuickEntryService>(null);
    private static boolean hubInFront;
    static void hubVisible(boolean visible){
        hubInFront=visible;
        QuickEntryService service=running.get();
        if(service!=null)service.refreshOverlay();
    }
    private SharedPreferences prefs;
    private WindowManager windows;
    private View button;
    private WindowManager.LayoutParams layout;
    private int width,height,buttonW,buttonH,renderedStyle;
    private boolean registered,overlayFailed;
    // Either event source can veto visibility until its own ON event arrives.
    // Keep these across service starts/configuration changes within this instance.
    private boolean androidScreenOff,oemScreenOff,dashboardVisible;
    private String renderedLanguage;
    private final BroadcastReceiver screen=new BroadcastReceiver(){public void onReceive(Context context,Intent intent){
        String action=intent==null?null:intent.getAction();
        if(Intent.ACTION_SCREEN_OFF.equals(action))androidScreenOff=true;
        else if(OEM_SCREEN_OFF.equals(action))oemScreenOff=true;
        else if(Intent.ACTION_SCREEN_ON.equals(action))androidScreenOff=false;
        else if(OEM_SCREEN_ON.equals(action))oemScreenOff=false;
        else if(DASHBOARD_VISIBLE.equals(action)){
            // A visual hint only. Never change the saved style, visibility policy or launch an activity.
            boolean visible=intent.getBooleanExtra("visible",false);
            if(visible==dashboardVisible)return;
            dashboardVisible=visible;
            if(renderedStyle!=QuickEntryPolicy.WIDE)return;
            removeOverlay();
        }else if(!Intent.ACTION_USER_PRESENT.equals(action))return;
        refreshOverlay();
    }};
    private static SharedPreferences prefs(Context context){return context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    public static int mode(Context context){
        try{return QuickEntryPolicy.mode(prefs(context).getInt("mode",QuickEntryPolicy.OFF));}
        catch(ClassCastException e){return QuickEntryPolicy.OFF;}
    }
    static int style(Context context){
        try{return QuickEntryPolicy.style(prefs(context).getInt("style",QuickEntryPolicy.CLASSIC));}
        catch(ClassCastException e){return QuickEntryPolicy.CLASSIC;}
    }
    public static void observe(Runnable observer){statusObserver=new WeakReference<Runnable>(observer);}
    public static void unobserve(Runnable observer){if(statusObserver.get()==observer)statusObserver.clear();}
    public static String status(Context context){
        LanguageSettings.init(context);
        int mode=mode(context);
        String base=mode==QuickEntryPolicy.FLOATING?UiText.t("가장자리 버튼 + 알림"):mode==QuickEntryPolicy.NOTIFICATION?UiText.t("알림만"):UiText.t("사용 안 함");
        if(mode==QuickEntryPolicy.FLOATING)base+=" · "+DashBadge.name(style(context));
        String error;
        try{error=prefs(context).getString("error","");}catch(ClassCastException ignored){error="";}
        return error.length()==0?base:base+"\n"+UiText.t(error);
    }
    private static void error(Context context,String message){
        prefs(context).edit().putString("error",message).commit();
        Runnable observer=statusObserver.get();if(observer!=null)observer.run();
    }
    public static boolean apply(Context context,int wanted){
        return apply(context,wanted,style(context));
    }
    static boolean apply(Context context,int wanted,int style){
        int selected=QuickEntryPolicy.mode(wanted);
        if(!prefs(context).edit().putInt("mode",selected).putInt("style",QuickEntryPolicy.style(style)).putString("error","").commit())return false;
        if(selected==QuickEntryPolicy.OFF){
            try{context.stopService(new Intent(context,QuickEntryService.class));return true;}
            catch(RuntimeException e){error(context,"바로가기 서비스 종료 요청에 실패했습니다.");return false;}
        }
        return restore(context);
    }
    public static boolean restore(Context context){
        if(!QuickEntryPolicy.restore(mode(context)))return true;
        Intent intent=new Intent(context,QuickEntryService.class);
        try{
            if(Build.VERSION.SDK_INT>=26)Context.class.getMethod("startForegroundService",Intent.class).invoke(context,intent);
            else if(context.startService(intent)==null)throw new IllegalStateException("Service unavailable");
            return true;
        }catch(Exception e){
            com.veloster.diagnostics.ErrorLog.record("shortcut_start",e);Log.e("VNQuickEntry","Shortcut service start failed",e);
            error(context,"바로가기 시작 실패. 내 앱을 다시 열어 설정을 확인하세요.");return false;
        }catch(LinkageError e){error(context,"이 시스템에서 바로가기 서비스를 시작할 수 없습니다.");return false;}
    }
    public void onCreate(){
        super.onCreate();running=new WeakReference<QuickEntryService>(this);LanguageSettings.init(this);prefs=prefs(this);windows=(WindowManager)getSystemService(WINDOW_SERVICE);
    }
    public int onStartCommand(Intent intent,int flags,int startId){
        LanguageSettings.init(this);
        int style=style(this);
        if(!UiText.language().equals(renderedLanguage)||renderedStyle!=style){
            removeOverlay();renderedLanguage=UiText.language();renderedStyle=style;
        }
        if(intent!=null&&STOP.equals(intent.getAction())){
            prefs.edit().putInt("mode",QuickEntryPolicy.OFF).commit();error(this,"");
        }
        if(!QuickEntryPolicy.restore(mode(this))){stopForeground(true);stopSelf();return START_NOT_STICKY;}
        overlayFailed=false;error(this,"");
        try{startForeground(NOTICE,notification());}
        catch(Exception e){com.veloster.diagnostics.ErrorLog.record("shortcut_notification",e);Log.e("VNQuickEntry","Notification unavailable",e);error(this,"알림 바로가기를 만들지 못했습니다. 서비스가 중지되었습니다.");stopSelf();return START_NOT_STICKY;}
        if(!registered){
            IntentFilter filter=new IntentFilter();filter.addAction(Intent.ACTION_SCREEN_OFF);filter.addAction(Intent.ACTION_SCREEN_ON);filter.addAction(Intent.ACTION_USER_PRESENT);
            filter.addAction(OEM_SCREEN_OFF);filter.addAction(OEM_SCREEN_ON);filter.addAction(DASHBOARD_VISIBLE);
            try{registerReceiver(screen,filter);registered=true;}
            catch(RuntimeException e){error(this,"화면 잠금 상태를 추적할 수 없어 알림만 표시합니다.");overlayFailed=true;}
        }
        refreshOverlay();return START_STICKY;
    }
    private Intent hubIntent(){return new Intent(this,HubActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);}
    static Intent dashboardIntent(){return new Intent(Intent.ACTION_MAIN).setClassName("com.veloster.dashboard","com.veloster.dashboard.DashboardActivity")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);}
    private void openHub(){try{startActivity(hubIntent());}catch(RuntimeException e){error(this,"앱 화면을 열지 못했습니다. 알림에서 다시 시도하세요.");}}
    private Notification notification()throws Exception{
        NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if(manager==null)throw new IllegalStateException("Notification service unavailable");
        if(Build.VERSION.SDK_INT>=26){
            Class<?> type=Class.forName("android.app.NotificationChannel");
            Object channel=type.getConstructor(String.class,CharSequence.class,Integer.TYPE).newInstance(CHANNEL,"My Apps shortcut",Integer.valueOf(2));
            NotificationManager.class.getMethod("createNotificationChannel",type).invoke(manager,channel);
        }
        int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?0x04000000:0);
        PendingIntent open=PendingIntent.getActivity(this,0,hubIntent(),flags);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,QuickEntryService.class).setAction(STOP),flags);
        Notification.Builder builder=new Notification.Builder(this).setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle(UiText.t("내 앱 / My Apps")).setContentText(UiText.t("눌러서 계기판과 앱 목록 열기"))
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel,UiText.t("바로가기 끄기"),stop);
        if(Build.VERSION.SDK_INT>=26)Notification.Builder.class.getMethod("setChannelId",String.class).invoke(builder,CHANNEL);
        return builder.build();
    }
    private boolean unlockedScreen(){
        if(androidScreenOff||oemScreenOff)return false;
        try{
            PowerManager power=(PowerManager)getSystemService(POWER_SERVICE);
            KeyguardManager keyguard=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);
            return power!=null&&keyguard!=null&&QuickEntryPolicy.visible(mode(this),power.isScreenOn(),keyguard.isKeyguardLocked());
        }catch(RuntimeException e){return false;}
    }
    private float storedY(){try{return QuickEntryPolicy.fraction(prefs.getFloat("relative_y",0.5f));}catch(ClassCastException e){return 0.5f;}}
    private boolean storedRight(){try{return prefs.getBoolean("right",true);}catch(ClassCastException e){return true;}}
    private void dimensions(){
        DisplayMetrics metrics=new DisplayMetrics();windows.getDefaultDisplay().getMetrics(metrics);
        width=Math.max(1,metrics.widthPixels);height=Math.max(1,metrics.heightPixels);
        int style=dashboardVisible&&renderedStyle==QuickEntryPolicy.WIDE?QuickEntryPolicy.MINI:renderedStyle;
        buttonW=Math.max(1,Math.min(width,Math.round(QuickEntryPolicy.buttonWidth(style)*metrics.density)));
        buttonH=Math.max(1,Math.min(height,Math.round(QuickEntryPolicy.buttonHeight(style)*metrics.density)));
    }
    private void refreshOverlay(){
        if(hubInFront||overlayFailed||!unlockedScreen()){removeOverlay();return;}
        if(button!=null)return;
        try{
            if(windows==null)throw new IllegalStateException("Window manager unavailable");
            dimensions();
            layout=new WindowManager.LayoutParams(buttonW,buttonH,Build.VERSION.SDK_INT>=26?2038:WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
            layout.gravity=Gravity.TOP|Gravity.LEFT;layout.x=QuickEntryPolicy.edge(storedRight(),width,buttonW);layout.y=QuickEntryPolicy.y(storedY(),height,buttonH);
            // A small speedometer face (DashBadge, from the i30 PD port): tap = dashboard (My Apps if it cannot open),
            // hold = My Apps, drag = move. The notification still opens My Apps.
            final View created=new View(this){protected void onDraw(Canvas canvas){DashBadge.draw(canvas,getWidth(),getHeight(),isPressed());}};
            final Runnable fade=new Runnable(){public void run(){created.setAlpha(IDLE_ALPHA);}};
            created.setContentDescription(UiText.t("계기판 열기 · 길게 눌러 내 앱 · 끌어서 위치 변경 / Dashboard"));
            created.setOnClickListener(new View.OnClickListener(){public void onClick(View view){
                if(button!=created||!unlockedScreen())return;
                try{startActivity(dashboardIntent().putExtra("com.veloster.dashboard.FROM_FLOAT",true));}catch(RuntimeException e){openHub();}
            }});
            created.setOnTouchListener(new View.OnTouchListener(){
                float downX,downY;int initialX,initialY;boolean dragged,held;
                final int slop=ViewConfiguration.get(QuickEntryService.this).getScaledTouchSlop();
                final Runnable hold=new Runnable(){public void run(){held=true;if(button==created&&unlockedScreen())openHub();}};
                public boolean onTouch(View view,MotionEvent event){
                    if(layout==null||button!=created)return false;
                    int action=event.getActionMasked();
                    if(action==MotionEvent.ACTION_DOWN){
                        downX=event.getRawX();downY=event.getRawY();initialX=layout.x;initialY=layout.y;dragged=false;held=false;
                        created.removeCallbacks(fade);created.setAlpha(1f);created.setPressed(true);created.invalidate();created.postDelayed(hold,LONG_PRESS);return true;
                    }
                    if(action==MotionEvent.ACTION_MOVE){
                        float dx=event.getRawX()-downX,dy=event.getRawY()-downY;
                        if(dx*dx+dy*dy>slop*slop){dragged=true;created.removeCallbacks(hold);}
                        if(dragged){layout.x=QuickEntryPolicy.bound(initialX+Math.round(dx),width,buttonW);layout.y=QuickEntryPolicy.bound(initialY+Math.round(dy),height,buttonH);updateOverlay();}
                        return true;
                    }
                    if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                        created.removeCallbacks(hold);created.setPressed(false);created.invalidate();
                        if(dragged){
                            boolean right=QuickEntryPolicy.right(layout.x,width,buttonW);
                            layout.x=QuickEntryPolicy.edge(right,width,buttonW);
                            prefs.edit().putBoolean("right",right).putFloat("relative_y",QuickEntryPolicy.relativeY(layout.y,height,buttonH)).commit();updateOverlay();
                        }else if(action==MotionEvent.ACTION_UP&&!held)created.performClick();
                        created.postDelayed(fade,FADE_DELAY);
                        return true;
                    }
                    return true;
                }
            });
            windows.addView(created,layout);button=created;created.postDelayed(fade,FADE_DELAY);
        }catch(RuntimeException e){
            com.veloster.diagnostics.ErrorLog.record("shortcut_overlay",e);Log.w("VNQuickEntry","Overlay unavailable; retaining notification",e);removeOverlay();overlayFailed=true;
            error(this,"가장자리 버튼을 표시할 수 없어 알림 바로가기를 유지합니다. 시스템의 다른 앱 위 표시 권한을 확인하세요.");
        }
    }
    private void updateOverlay(){
        try{if(button!=null)windows.updateViewLayout(button,layout);}
        catch(RuntimeException e){removeOverlay();overlayFailed=true;error(this,"버튼 위치를 갱신하지 못해 알림만 유지합니다.");}
    }
    private void removeOverlay(){
        View old=button;button=null;
        if(old!=null&&windows!=null)try{windows.removeView(old);}catch(RuntimeException ignored){}
    }
    public void onConfigurationChanged(Configuration configuration){super.onConfigurationChanged(configuration);removeOverlay();onStartCommand(null,0,0);}
    public void onDestroy(){
        if(running.get()==this)running.clear();
        removeOverlay();if(registered){try{unregisterReceiver(screen);}catch(RuntimeException ignored){}registered=false;}
        stopForeground(true);super.onDestroy();
    }
    public IBinder onBind(Intent intent){return null;}
}
