package com.veloster.dashboard;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.*;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.*;
import android.widget.*;
import java.io.IOException;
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
    private TextView channel;
    private void channelLabel(){
        channel.setText(Ota.beta()?"베타 켬":"베타 끔");
        channel.setTextColor(Ota.beta()?OtaFace.AMBER:OtaFace.ICE);
        channel.setContentDescription("베타 업데이트 "+(Ota.beta()?"켬":"끔"));
        channel.setEnabled(!Ota.busy());channel.setAlpha(Ota.busy()?.45f:1f);
    }
    private void chooseChannel(){
        if(Ota.busy())return;
        final boolean enable=!Ota.beta();
        new android.app.AlertDialog.Builder(this)
            .setTitle(enable?"베타 업데이트를 받으시겠어요?":"정식 업데이트만 받으시겠어요?")
            .setMessage(enable?"시험 중인 기능은 정상 작동하지 않을 수 있습니다. 휴대폰 인터넷으로 베타도 확인하며 자동 받기 설정을 따릅니다. 설치는 직접 선택합니다."
                :"베타 확인과 받기를 중단합니다. 설치한 버전은 유지되며 더 높은 정식 버전이 나오면 받을 수 있습니다.")
            .setNegativeButton("취소",null)
            .setPositiveButton(enable?"베타 켜기":"베타 끄기",new android.content.DialogInterface.OnClickListener(){
                public void onClick(android.content.DialogInterface dialog,int which){
                    Ota.beta(enable);channelLabel();face.refresh(true);
                }
            }).show();
    }
    private LinearLayout actions;
    private View notesPanel;
    private TextView notesTitle,notesBody;
    private ScrollView notesScroll;

    static GradientDrawable shape(int color){
        GradientDrawable g=new GradientDrawable();g.setCornerRadius(12);g.setColor(color);return g;
    }
    private View button(String label,boolean primary,final Runnable tap){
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
        return t;
    }
    public void onCreate(Bundle b){
        super.onCreate(b);waiting=b!=null&&b.getBoolean("waiting");
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(OtaFace.BG);
        face=new OtaFace(this);root.addView(face,new LinearLayout.LayoutParams(-1,0,1));
        actions=new LinearLayout(this);
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,70);
        size.setMargins(24,0,24,20);root.addView(actions,size);
        FrameLayout frame=new FrameLayout(this);
        frame.addView(root,new FrameLayout.LayoutParams(-1,-1));
        Ota.attach(this);
        channel=new TextView(this);
        channel.setGravity(Gravity.CENTER);channel.setTypeface(Typeface.DEFAULT_BOLD);
        channel.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,18);
        channel.setBackgroundDrawable(shape(0xff203e58));channel.setFilterTouchesWhenObscured(true);
        channel.setOnClickListener(new View.OnClickListener(){public void onClick(View v){chooseChannel();}});
        FrameLayout.LayoutParams ch=new FrameLayout.LayoutParams(112,48);
        ch.leftMargin=282;ch.topMargin=12;frame.addView(channel,ch);channelLabel();
        frame.addView(notesPanel(),new FrameLayout.LayoutParams(-1,-1));
        setContentView(frame);
    }
    private View notesPanel(){
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(OtaFace.BG);panel.setPadding(28,20,28,20);
        panel.setClickable(true);panel.setVisibility(View.GONE);
        notesTitle=new TextView(this);
        notesTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,26);notesTitle.setTypeface(Typeface.DEFAULT_BOLD);
        notesTitle.setTextColor(OtaFace.WHITE);panel.addView(notesTitle);
        notesScroll=new ScrollView(this);notesScroll.setVerticalFadingEdgeEnabled(true);notesScroll.setFadingEdgeLength(24);
        notesBody=new TextView(this);
        notesBody.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,21);notesBody.setTextColor(0xffd5e2ef);
        notesBody.setLineSpacing(0,1.25f);notesBody.setPadding(0,0,14,0);
        notesScroll.addView(notesBody);
        LinearLayout.LayoutParams body=new LinearLayout.LayoutParams(-1,0,1);body.topMargin=12;
        panel.addView(notesScroll,body);
        TextView close=new TextView(this);
        close.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,22);close.setTypeface(Typeface.DEFAULT_BOLD);
        close.setText("닫기");close.setGravity(Gravity.CENTER);close.setTextColor(OtaFace.BG);
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},shape(0xff659bba));
        states.addState(new int[]{},shape(OtaFace.ICE));
        close.setBackgroundDrawable(states);close.setFilterTouchesWhenObscured(true);
        close.setOnClickListener(new View.OnClickListener(){public void onClick(View v){notesPanel.setVisibility(View.GONE);}});
        LinearLayout.LayoutParams bottom=new LinearLayout.LayoutParams(-1,70);bottom.topMargin=14;
        panel.addView(close,bottom);
        return notesPanel=panel;
    }
    private String version(){
        try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(Exception e){return null;}
    }
    /** {version, text}: the found release's notes while it is offered, downloading or ready, else this version's own. */
    private String[] notes(){
        if(Ota.busy())return null;
        String mine=version(),own=mine==null?null:own();
        if(last==State.OFFER||last==State.FETCH||last==State.READY){
            String release=Ota.file==null?null:Ota.file.bundle.release;
            if(release!=null&&Ota.notes!=null)return new String[]{release,Ota.notes};
            return own!=null&&mine.equals(release)?new String[]{mine,own}:null;
        }
        return own==null?null:new String[]{mine,own};
    }
    private String own(){
        try{return ReleaseNotes.read(getAssets().open(ReleaseNotes.ASSET));}catch(IOException|RuntimeException e){return null;}
    }
    /** '## ' headings and **bold**; everything else stays plain text. */
    static CharSequence styled(String text,int heading){
        SpannableStringBuilder b=new SpannableStringBuilder();
        for(String line:text.split("\n",-1)){
            int start=b.length();
            boolean head=line.startsWith("## ");
            if(head){
                line=line.substring(3);
                if(start>0)b.append('\n');start=b.length();
            }
            for(int i=0;;){
                int a=line.indexOf("**",i),z=a<0?-1:line.indexOf("**",a+2);
                if(z<0){b.append(line.substring(i));break;}
                b.append(line.substring(i,a));
                int s=b.length();b.append(line.substring(a+2,z));
                b.setSpan(new StyleSpan(Typeface.BOLD),s,b.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                i=z+2;
            }
            if(head){
                b.setSpan(new StyleSpan(Typeface.BOLD),start,b.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                b.setSpan(new RelativeSizeSpan(1.18f),start,b.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                b.setSpan(new ForegroundColorSpan(heading),start,b.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            b.append('\n');
        }
        return b;
    }
    private void showNotes(String[] n){
        notesTitle.setText("v"+n[0]+" 업데이트 내용");
        notesBody.setText(styled(n[1],OtaFace.ICE));
        notesScroll.scrollTo(0,0);notesPanel.setVisibility(View.VISIBLE);
    }
    public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("waiting",waiting);}
    public void onResume(){
        super.onResume();
        VehicleDataClient.shared(this).updateScreen(true,true);
        FloatService.stop(this);   // keeps 지금 설치 clear; the car data stay up for this screen (updateScreen)
        Wake.ensure(this);
        if(waiting){waiting=false;Ota.returned();}
        run();
        // once, after an update installed: what changed
        SharedPreferences settings=getSharedPreferences("ota_settings",MODE_PRIVATE);
        String after=settings.getString("notes",null);
        if(after!=null){
            settings.edit().remove("notes").apply();
            String own=own();
            if(own!=null&&after.equals(version()))showNotes(new String[]{after,own});
        }
    }
    public void onPause(){
        ui.removeCallbacks(this);
        if(!isFinishing())FloatService.startIfOn(this);   // first, so the window keeps the car data client
        VehicleDataClient.shared(this).updateScreen(false,DashboardActivity.resumed||FloatService.wanted);
        super.onPause();
    }
    public void onBackPressed(){
        if(notesPanel.getVisibility()==View.VISIBLE)notesPanel.setVisibility(View.GONE);
        else if(!Ota.busy())super.onBackPressed();
    }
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
            if(changed){buttons();channelLabel();}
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
        final String[] notes=notes();
        if(last==State.FETCH){
            if(notes!=null)button("업데이트 내용",false,new Runnable(){public void run(){showNotes(notes);}});
            button("일시 정지",true,new Runnable(){public void run(){Ota.pause();}});return;
        }
        button(last==State.READY||last==State.OFFER?"나중에":"닫기",false,dismiss);
        if(notes!=null)button("업데이트 내용",false,new Runnable(){public void run(){showNotes(notes);}});
        if(last!=State.READY&&last!=State.DONE)button(Ota.auto()?"자동 받기 켬":"자동 받기 끔",false,new Runnable(){
            public void run(){Ota.auto(!Ota.auto());buttons();}
        });
        if(last==State.OFFER)button(Ota.resume?(Ota.received==Ota.bytes?"파일 확인":"이어받기"):"다운로드",true,new Runnable(){
            public void run(){Ota.download();}
        });
        if(last==State.READY){
            View install=button(parked?"지금 설치":"시동 신호 대기",true,new Runnable(){public void run(){Ota.install();}});
            if(!parked){install.setEnabled(false);install.setAlpha(.55f);}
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
