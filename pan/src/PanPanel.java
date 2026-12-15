package com.veloster.dashboard;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Local opt-in only. Neither a broadcast nor a web request can nominate a phone. */
public final class PanPanel extends Activity implements Runnable {
    private static final String LEGACY="com.veloster.pan";
    private final Handler ui=new Handler();
    private LinearLayout body;
    private TextView stage,info,detail,retry,forget,toggle,usage;
    private String last="";
    private static final int DARK=0xff122334,SILVER=0xffabc3d7;
    public static String phoneName(Context c){return Wake.name(c);}
    public static Bundle summary(Context c,boolean details){
        Bundle b=AutoPan.summary(c,details);
        b.putBoolean("updateReady",Ota.enabled());
        long[] counts=b.getLongArray("traffic");
        if(counts!=null){
            b.putString("total",InternetUsage.format(counts[0]+counts[1]));
            b.putString("received",InternetUsage.format(counts[0]));
            b.putString("sent",InternetUsage.format(counts[1]));
        }
        return b;
    }
    public static void setAutomatic(Context c,boolean on){
        if(!Wake.setAutomatic(c,on))Toast.makeText(c,"자동 연결 설정을 저장하지 못했습니다.",Toast.LENGTH_SHORT).show();
    }
    public static void refresh(Context c){WebSession.ensure(c);AutoPan.refresh(c);}
    private TextView label(LinearLayout parent,String value,int size,int color,int width,int height){
        TextView t=new TextView(this);
        t.setText(value);t.setTextColor(color);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size);
        t.setTypeface(size>=20?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
        t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(t,new LinearLayout.LayoutParams(width,height,width==0?1:0));
        return t;
    }
    private LinearLayout row(int h){
        LinearLayout r=new LinearLayout(this);
        body.addView(r,new LinearLayout.LayoutParams(-1,h));
        return r;
    }
    private TextView button(LinearLayout r,String title,int width,int color,final Runnable click){
        TextView b=label(r,title,19,color==DARK?OtaFace.WHITE:OtaFace.BG,width,-1);
        LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)b.getLayoutParams();
        if(r.getChildCount()>1)p.leftMargin=12;
        p.setMargins(p.leftMargin,6,0,6);
        b.setBackgroundDrawable(OtaScreen.shape(color));b.setGravity(Gravity.CENTER);
        b.setFilterTouchesWhenObscured(true);b.setFocusable(true);
        b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){click.run();}});
        return b;
    }
    private void line(String value,int size,int color,int h){label(body,value,size,color,-1,h);}
    private boolean legacyRunning(){
        try{
            PackageManager pm=getPackageManager();
            if(pm.checkSignatures(getPackageName(),LEGACY)!=PackageManager.SIGNATURE_MATCH)return false;
            ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE);
            for(ActivityManager.RunningServiceInfo service:am.getRunningServices(256)){
                if(LEGACY.equals(service.service.getPackageName())&&service.started)return true;
            }
        }catch(RuntimeException ignored){}
        return false;
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        ScrollView view=new ScrollView(this);view.setBackgroundColor(OtaFace.BG);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(28,14,28,14);
        view.addView(body);setContentView(view);
    }
    public void onResume(){super.onResume();Wake.ensure(this);draw();run();}
    public void onPause(){ui.removeCallbacks(this);super.onPause();}
    private void draw(){
        body.removeAllViews();last=Wake.phone(this);
        LinearLayout top=row(66);
        label(top,"휴대폰 연결 설정",20,OtaFace.ICE,0,-1);
        button(top,"앱 업데이트",166,DARK,new Runnable(){public void run(){
            startActivity(new Intent(PanPanel.this,OtaScreen.class));
        }});
        button(top,"닫기",104,DARK,new Runnable(){public void run(){finish();}});
        if(!last.isEmpty()){
            String name=Wake.name(this);
            LinearLayout choice=row(71);
            label(choice,name.isEmpty()?"선택한 휴대폰":name,27,OtaFace.WHITE,0,-1);
            toggle=button(choice,"",274,DARK,new Runnable(){public void run(){
                setAutomatic(PanPanel.this,!Wake.automatic(PanPanel.this));showStatus();
            }});
            detail=label(body,"",16,SILVER,-1,34);
            stage=label(body,"",21,OtaFace.ICE,-1,47);
            info=label(body,"",17,OtaFace.WHITE,-1,36);
            usage=label(body,"",18,OtaFace.ICE,-1,45);
            line("이번 연결에서 계기판 앱이 사용한 추정치입니다. 웹 계기판 전송은 제외됩니다.",15,SILVER,37);
            LinearLayout actions=row(76);
            forget=button(actions,"기기 선택 해제",225,DARK,new Runnable(){public void run(){
                if(!Ota.busy()&&Ota.state!=Ota.State.FETCH&&Wake.disable(PanPanel.this))draw();
            }});
            retry=button(actions,"",0,OtaFace.ICE,new Runnable(){public void run(){
                if(!Wake.automatic(PanPanel.this)&&AutoPan.running()){
                    if(!Ota.busy()&&Ota.state!=Ota.State.FETCH)stopService(new Intent(PanPanel.this,AutoPan.class));
                }else refresh(PanPanel.this);
            }});
            showStatus();
            return;
        }
        line("자동 연결할 휴대폰",30,OtaFace.WHITE,62);
        line("휴대폰을 선택하면 시동을 걸 때 블루투스로 인터넷에 연결하고 새 버전을 확인합니다.",17,SILVER,35);
        line(OtaFace.DATA_NOTICE+" 다운로드와 설치는 내비에서 직접 선택하세요.",17,OtaFace.AMBER,35);
        BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
        try{
            if(legacyRunning()){
                line("기존 휴대폰 연결 시험 앱에서 자동 연결과 웹 공유를 먼저 해제하세요.",18,OtaFace.AMBER,64);
                button(row(70),"기존 연결 설정 열기",0,DARK,new Runnable(){public void run(){
                    Intent intent=getPackageManager().getLaunchIntentForPackage(LEGACY);
                    if(intent!=null)startActivity(intent);
                }});
            }else if(adapter==null||!adapter.isEnabled())line("내비의 블루투스를 켠 뒤 다시 확인하세요.",19,OtaFace.AMBER,78);
            else if(!AutoPan.supported(this))line("이 내비에서는 블루투스로 인터넷을 공유할 수 없습니다.",18,OtaFace.AMBER,78);
            else{
                Set<BluetoothDevice> paired=adapter.getBondedDevices();
                if(paired==null||paired.isEmpty())line("순정 블루투스에서 휴대폰을 먼저 페어링하세요.",18,OtaFace.AMBER,78);
                else for(final BluetoothDevice d:paired){
                    String name=d.getName(),id=d.getAddress();
                    button(row(74),(name==null?"Bluetooth":name)+"    ·    "+id.substring(id.length()-5),0,OtaFace.ICE,new Runnable(){
                        public void run(){
                            if(!last.isEmpty()||legacyRunning()){draw();return;}
                            try{if(Wake.enable(PanPanel.this,d)){draw();return;}}catch(RuntimeException ignored){}
                            Toast.makeText(PanPanel.this,"휴대폰 페어링 상태를 확인하세요.",Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
        }catch(RuntimeException e){line("블루투스 상태를 확인할 수 없습니다.",18,OtaFace.AMBER,62);}
        button(row(66),"목록 다시 확인",0,DARK,new Runnable(){public void run(){draw();}});
    }
    private void showStatus(){
        Bundle b=summary(this,true);
        boolean auto=b.getBoolean("automatic"),running=b.getBoolean("running");
        boolean pause=Ota.busy()||Ota.state==Ota.State.FETCH;
        toggle.setText(auto?"시동 시 자동 연결    켜짐":"시동 시 자동 연결    꺼짐");
        toggle.setTextColor(auto?OtaFace.MINT:SILVER);
        detail.setText(auto?"휴대폰의 개인용 핫스팟 또는 블루투스 테더링을 켜 주세요.":
            running?"이번 연결은 유지됩니다. 다음 시동부터 직접 연결하세요.":"선택한 휴대폰을 기억합니다. 필요할 때 직접 연결하세요.");
        stage.setText(running?AutoPan.message:auto?"연결 준비 중":"수동 연결 대기");
        info.setText(!running||AutoPan.health.isEmpty()?"휴대폰 연결 후 인터넷을 확인합니다.":
            "NETWORK".equals(Ota.netError)?AutoPan.recoveryHint():AutoPan.health);
        usage.setText("인터넷 사용량    "+b.getString("total","—")+(b.containsKey("total")?
            "      받은 데이터  "+b.getString("received")+"     보낸 데이터  "+b.getString("sent"):""));
        forget.setEnabled(!pause);forget.setAlpha(pause?.45f:1f);
        retry.setText(auto?"연결 다시 확인":!running?"지금 연결":AutoPan.online?"연결 끊기":"연결 취소");
        retry.setEnabled(!pause);retry.setAlpha(pause?.5f:1f);
    }
    public void run(){
        if(!last.equals(Wake.phone(this)))draw();
        else if(!last.isEmpty())showStatus();
        ui.postDelayed(this,750);
    }
}
