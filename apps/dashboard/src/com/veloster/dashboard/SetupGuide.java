package com.veloster.dashboard;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.veloster.i18n.LanguageSettings;
import com.veloster.i18n.UiText;

/** Installation-local help. Opening a step never starts a patch, chooses a phone or installs an update. */
public final class SetupGuide extends Activity {
    private static final String PREFS="setup_guide",SEEN="seen";
    private int step;
    private boolean handoff;

    /** Called after the saved-settings offer, once for this installation (including existing users of older apps). */
    public static void offer(Activity owner){
        if(!owner.isFinishing()&&!owner.isChangingConfigurations()&&!owner.getSharedPreferences(PREFS,0).getBoolean(SEEN,false))
            open(owner);
    }
    public static void open(Activity owner){
        owner.startActivity(new Intent(owner,SetupGuide.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
    }

    public void onCreate(Bundle state){
        super.onCreate(state);
        if(state!=null)step=Math.max(0,Math.min(2,state.getInt("step")));
    }
    public void onResume(){
        super.onResume();handoff=false;FloatService.stop(this);LanguageSettings.init(this);draw();
    }
    public void onPause(){
        if(!handoff&&!isFinishing())FloatService.startIfOn(this);
        super.onPause();
    }
    public void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putInt("step",step);}
    public void onBackPressed(){close();}
    private void close(){
        getSharedPreferences(PREFS,0).edit().putBoolean(SEEN,true).apply();
        finish();
    }

    private void draw(){
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(OtaFace.BG);root.setPadding(24,16,24,16);
        root.addView(text(UiText.t("첫 설치 후 안내"),28,OtaFace.WHITE,true));
        root.addView(text(UiText.t("정차하고 시동을 켠 상태에서 순서대로 진행하세요."),18,0xffacc1d5,false));
        LinearLayout tabs=new LinearLayout(this);
        LinearLayout.LayoutParams tabSize=new LinearLayout.LayoutParams(-1,52);tabSize.topMargin=12;
        root.addView(tabs,tabSize);
        String[] names={UiText.t("1 · 블루투스 패치"),UiText.t("2 · 휴대폰 연결"),UiText.t("3 · OTA 업데이트")};
        for(int i=0;i<3;i++){
            final int selected=i;
            button(tabs,names[i],i==step,1,new Runnable(){public void run(){step=selected;draw();}});
        }
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        scroll.setVerticalFadingEdgeEnabled(true);scroll.setFadingEdgeLength(16);
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(14,14,14,10);
        scroll.addView(body);
        LinearLayout.LayoutParams content=new LinearLayout.LayoutParams(-1,0,1);content.topMargin=10;
        root.addView(scroll,content);
        String title,instructions,note,action;
        if(step==0){
            title=UiText.t("휴대폰 인터넷을 쓰려면 블루투스 패치가 필요합니다");
            instructions=UiText.t("계기판 상단 휴대폰 아이콘 → 연결 설정 → 블루투스 패치 → 설치 시작.\n내비의 블루투스를 먼저 켜세요. 이미 패치를 사용 중이면 다음 단계로 넘어가세요.");
            note=UiText.t("약 2~3분 걸리며 통화와 음악이 잠시 끊깁니다. 설치가 끝날 때까지 시동을 켜 두세요.");
            action=UiText.t("패치 화면 열기");
        }else if(step==1){
            title=UiText.t("휴대폰의 인터넷 공유를 켜고 연결할 기기를 선택하세요");
            instructions=UiText.t("순정 블루투스 설정에서 휴대폰을 먼저 페어링하세요.\niPhone: 설정 → 개인용 핫스팟 → 다른 사람의 연결 허용.\nAndroid: 설정 → 핫스팟 및 테더링 → 블루투스 테더링. 메뉴 이름은 기기마다 다를 수 있습니다.\n계기판의 연결 설정에서 페어링된 휴대폰을 선택하고 인터넷 연결됨을 확인하세요.");
            note=UiText.t("선택한 휴대폰은 시동 때 자동 연결합니다. 연결 설정에서 자동 연결을 끌 수 있으며, 휴대폰 데이터 요금이 발생할 수 있습니다.");
            action=UiText.t("휴대폰 선택 열기");
        }else{
            title=UiText.t("OTA는 휴대폰 인터넷으로 받는 앱 업데이트입니다");
            instructions=UiText.t("연결 설정 → 앱 업데이트에서 새 버전과 업데이트 내용을 확인하세요.\n다운로드 또는 이어받기로 파일을 받은 뒤 지금 설치를 직접 누르세요. 자동 받기와 설치는 별개이며 자동으로 설치하지 않습니다.");
            note=UiText.t("설치는 정차하고 시동을 켠 상태에서 끝까지 기다리세요. 인터넷 연결이 어려우면 내 앱 → USB 업데이트를 이용할 수 있습니다.");
            action=UiText.t("앱 업데이트 열기");
        }
        body.addView(text(title,23,OtaFace.WHITE,true));
        TextView how=text(instructions,20,0xffd5e2ef,false);how.setPadding(0,10,0,0);body.addView(how);
        TextView hint=text(note,18,OtaFace.AMBER,false);hint.setPadding(0,8,0,4);root.addView(hint);
        TextView again=text(UiText.t("다시 보기: 설정 → 정보 → 첫 설치 후 안내 · 휴대폰 연결 화면 → 사용 안내"),16,0xffacc1d5,false);
        again.setPadding(0,6,0,8);root.addView(again);
        LinearLayout actions=new LinearLayout(this);root.addView(actions,new LinearLayout.LayoutParams(-1,60));
        button(actions,UiText.t("닫기"),false,1,new Runnable(){public void run(){close();}});
        button(actions,action,true,1.8f,new Runnable(){public void run(){
            Class<?> target=step==0?BtPatchScreen.class:step==1?PanPanel.class:OtaScreen.class;
            handoff=true;startActivity(new Intent(SetupGuide.this,target).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
        }});
        button(actions,UiText.t(step==2?"안내 마치기":"다음"),false,1.1f,new Runnable(){public void run(){
            if(step==2)close();else{step++;draw();}
        }});
        setContentView(root);
    }
    private TextView text(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX,size);t.setLineSpacing(2,1.05f);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    private void button(LinearLayout row,String label,boolean primary,float weight,final Runnable tap){
        TextView t=text(label,20,primary?OtaFace.BG:OtaFace.WHITE,true);
        t.setGravity(Gravity.CENTER);t.setPadding(6,0,6,0);
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},OtaScreen.shape(primary?0xff659bba:0xff32485a));
        GradientDrawable idle=OtaScreen.shape(primary?OtaFace.ICE:0xff101d28);
        if(!primary)idle.setStroke(1,0xff365166);
        states.addState(new int[]{},idle);t.setBackgroundDrawable(states);
        t.setFilterTouchesWhenObscured(true);t.setFocusable(true);
        t.setOnClickListener(new View.OnClickListener(){public void onClick(View v){tap.run();}});
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,-1,weight);
        if(row.getChildCount()>0)size.leftMargin=10;
        row.addView(t,size);
    }
}
