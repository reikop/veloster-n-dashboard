package com.veloster.dashboard;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import static com.veloster.dashboard.Ota.State;

/** No remote intent can supply a file, package name or installation action. */
public final class OtaScreen extends Activity implements Runnable {
    private final Handler ui=new Handler();
    private final Runnable dismiss=new Runnable(){public void run(){finish();}};
    private State last;
    private String text;
    private int pct=-1;
    private boolean waiting,parked;
    private OtaFace face;
    private LinearLayout actions;

    static GradientDrawable shape(int color){
        GradientDrawable g=new GradientDrawable();g.setCornerRadius(12);g.setColor(color);return g;
    }
    private void button(String label,boolean primary,final Runnable tap){
        int color=last==State.READY?OtaFace.MINT:OtaFace.ICE;
        if(last==State.FETCH)color=0xff273c4f;
        TextView t=new TextView(this);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,22);t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setText(label);t.setGravity(Gravity.CENTER);
        t.setTextColor(primary&&last!=State.FETCH?OtaFace.BG:OtaFace.WHITE);
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},shape(primary?0xff659bba:0xff32485a));
        GradientDrawable idle=shape(primary?color:0xff101d28);
        if(!primary)idle.setStroke(1,0xff365166);
        states.addState(new int[]{},idle);
        t.setBackgroundDrawable(states);t.setFilterTouchesWhenObscured(true);
        t.setFocusable(true);t.setOnClickListener(new View.OnClickListener(){
            public void onClick(View v){if(last==Ota.state)tap.run();}
        });
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,primary?1.85f:1);
        if(actions.getChildCount()>0)p.leftMargin=14;
        actions.addView(t,p);
    }
    public void onCreate(Bundle b){
        super.onCreate(b);waiting=b!=null&&b.getBoolean("waiting");
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(OtaFace.BG);
        face=new OtaFace(this);root.addView(face,new LinearLayout.LayoutParams(-1,0,1));
        actions=new LinearLayout(this);
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,70);
        size.setMargins(24,0,24,20);root.addView(actions,size);
        setContentView(root);
    }
    public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("waiting",waiting);}
    public void onResume(){
        super.onResume();
        VehicleDataClient.shared(this).updateScreen(true,true);
        FloatService.stop(this);   // keeps 지금 설치 clear; the car data stay up for this screen (updateScreen)
        Wake.ensure(this);
        if(waiting){waiting=false;Ota.returned();}
        run();
    }
    public void onPause(){
        ui.removeCallbacks(this);
        if(!isFinishing())FloatService.startIfOn(this);   // first, so the window keeps the car data client
        VehicleDataClient.shared(this).updateScreen(false,DashboardActivity.resumed||FloatService.wanted);
        super.onPause();
    }
    public void onBackPressed(){if(!Ota.busy())super.onBackPressed();}
    public void run(){
        if(Ota.handoff!=null&&!Ota.powered())Ota.systemError("POWER");
        if(Ota.handoff!=null){
            Intent i=Ota.handoff;Ota.handoff=null;
            try{waiting=true;startActivity(i);}
            catch(RuntimeException e){waiting=false;Ota.systemError("INSTALL");}
        }
        boolean allow=Ota.state==State.READY&&Ota.powered();
        boolean changed=last!=Ota.state||allow!=parked;
        parked=allow;
        if(changed||!Ota.message.equals(text)||pct!=Ota.percent){
            last=Ota.state;text=Ota.message;pct=Ota.percent;
            if(changed)buttons();
            face.refresh(changed);
        }
        ui.postDelayed(this,180);
    }
    private void buttons(){
        actions.removeAllViews();
        if(Ota.busy()){
            TextView t=new TextView(this);
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,20);t.setGravity(Gravity.CENTER);
            t.setText("설치가 끝날 때까지 시동을 켜 두세요.");t.setTextColor(OtaFace.AMBER);
            t.setBackgroundDrawable(shape(0xff242425));actions.addView(t,new LinearLayout.LayoutParams(-1,-1));
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            return;
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(last==State.FETCH){
            button("일시 정지",true,new Runnable(){public void run(){Ota.pause();}});return;
        }
        button(last==State.READY||last==State.OFFER?"나중에":"닫기",false,dismiss);
        if(last!=State.READY&&last!=State.DONE)button(Ota.auto()?"자동 받기 켬":"자동 받기 끔",false,new Runnable(){
            public void run(){Ota.auto(!Ota.auto());buttons();}
        });
        if(last==State.OFFER)button(Ota.resume?(Ota.received==Ota.bytes?"파일 확인":"이어받기"):"다운로드",true,new Runnable(){
            public void run(){Ota.download();}
        });
        if(last==State.READY){
            button(parked?"지금 설치":"시동 신호 대기",true,new Runnable(){public void run(){Ota.install();}});
            if(!parked){
                View install=actions.getChildAt(1);install.setEnabled(false);install.setAlpha(.55f);
            }
        }
        if(last==State.WAIT)button("연결 설정",true,new Runnable(){public void run(){
            startActivity(new Intent(OtaScreen.this,PanPanel.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        }});
        if((last==State.ERROR||last==State.CURRENT||last==State.DONE)&&Ota.address!=null)button("다시 확인",true,new Runnable(){public void run(){Ota.check();}});
        if(last==State.DONE)button("계기판 열기",true,new Runnable(){public void run(){
            Intent i=getPackageManager().getLaunchIntentForPackage("com.veloster.dashboard");
            if(i!=null)startActivity(i);finish();
        }});
    }
}
