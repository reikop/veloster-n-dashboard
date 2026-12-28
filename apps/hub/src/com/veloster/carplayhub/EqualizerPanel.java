package com.veloster.carplayhub;

import com.veloster.vehicle.EqCurve;
import com.veloster.vehicle.PlaybackSession;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.veloster.vehicle.MicomTone;
import com.veloster.vehicle.VehicleEq;
import java.util.Arrays;
import static com.veloster.carplayhub.Look.*;

/** A draft curve for Android playback, and a separate, live OEM AV tone bank. */
final class EqualizerPanel {
    private final Context context;
    private final LinearLayout root;
    private final SharedPreferences prefs;
    private final VehicleEq vehicle;
    private final TextView[] presets=new TextView[VehicleEq.NAMES.length];
    private final TextView status;
    private final Faders graph;
    private final int[] draft;
    private boolean av;
    private TextView load,apply,off,restore;
    private final Runnable poll=new Runnable(){
        public void run(){refresh();root.postDelayed(this,250);}
    };

    EqualizerPanel(Context context,LinearLayout root){
        this.context=context;this.root=root;
        prefs=context.getSharedPreferences("eq",Context.MODE_PRIVATE);
        draft=read("draft");
        vehicle=new VehicleEq(new MicomTone(context));
        graph=new Faders(context);
        status=label(context,"",16,MUT,true);
        status.setGravity(Gravity.CENTER);
        show(false);
        root.postDelayed(poll,250);
    }
    void stop(){
        root.removeCallbacks(poll);
        vehicle.show(false);
    }
    private int[] read(String key){return EqualizerProvider.read(prefs,key);}
    private void store(String key){EqualizerProvider.store(prefs,key,draft);}
    private LinearLayout row(int height,int margin){
        LinearLayout line=new LinearLayout(context);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,height);
        params.topMargin=margin;
        root.addView(line,params);
        return line;
    }
    private TextView add(LinearLayout line,String name,boolean accent,Runnable action){
        TextView v=button(context,name);
        if(accent)v.setBackgroundDrawable(look(ACC,ICE,11));
        line.addView(v,cell(-1,line.getChildCount()==0?0:7,0));
        tap(v,action);
        return v;
    }
    private void show(boolean common){
        if(!common)System.arraycopy(read("draft"),0,draft,0,draft.length);
        av=common;
        vehicle.show(av);
        root.removeAllViews();
        LinearLayout tabs=row(46,0);
        add(tabs,word("안드로이드 출력","Android mix")+"   ·   10 BAND",!av,new Runnable(){public void run(){if(av)show(false);}});
        add(tabs,word("차량 공통","Vehicle AV")+"   ·   3 BAND",av,new Runnable(){public void run(){if(!av)show(true);}});
        root.addView(status,-1,34);
        root.addView(graph,new LinearLayout.LayoutParams(-1,145,1));
        LinearLayout sounds=row(45,7);
        for(int i=0;i<presets.length;i++){
            final int index=i;
            presets[i]=add(sounds,VehicleEq.NAMES[i],false,new Runnable(){
                public void run(){
                    if(av)vehicle.preset(index);else edit(EqCurve.PRESETS[index]);
                    refresh();
                }
            });
        }
        LinearLayout actions=row(48,8);
        if(av){
            TextView hint=label(context,word("순정 AV에 즉시 반영 · 10밴드와 별도","Live OEM tone · Separate from the 10-band EQ"),16,MUT,false);
            hint.setGravity(Gravity.CENTER);
            actions.addView(hint,new LinearLayout.LayoutParams(518,-1));
            restore=add(actions,word("처음 값 복원","Restore initial"),false,new Runnable(){
                public void run(){vehicle.preset(presets.length);}
            });
        }else{
            add(actions,word("내 설정 저장","Save preset"),false,new Runnable(){
                public void run(){store("saved");refresh();}
            });
            load=add(actions,word("불러오기","Load preset"),false,new Runnable(){
                public void run(){edit(read("saved"));}
            });
            off=add(actions,word("출력 해제","Turn off"),false,new Runnable(){
                public void run(){EqualizerService.request(context,null);}
            });
            apply=add(actions,word("출력 적용","Apply to mix"),true,new Runnable(){
                public void run(){store("draft");EqualizerService.request(context,draft);}
            });
        }
        refresh();
    }
    private void edit(int[] values){
        System.arraycopy(values,0,draft,0,10);
        commitDraft();refresh();
    }
    private void commitDraft(){
        store("draft");
        int code=EqualizerService.status.code;
        if(code==EqCurve.ACTIVE||code==EqCurve.APPLYING)EqualizerService.request(context,draft);
    }
    private void enable(TextView view,boolean enabled){
        view.setEnabled(enabled);view.setAlpha(enabled?1f:.45f);
    }
    private void refresh(){
        VehicleEq.State state=vehicle.state();
        int color=MUT;
        String info;
        if(av){
            enable(restore,state.available());
            switch(state.status){
                case VehicleEq.READY:info=word("차량 설정 연결됨  ·  −10 ~ +10","Connected to vehicle  ·  −10 to +10");color=ON;break;
                case VehicleEq.READING:info=word("차량 설정 읽는 중","Reading vehicle settings");break;
                case VehicleEq.APPLYING:info=word("차량 설정 적용 중","Applying to vehicle");break;
                case VehicleEq.FAILED:info=word("변경값 확인 실패","Vehicle change unconfirmed");color=RED;break;
                default:info=word("차량 EQ 사용 불가  ·  순정 AV 재생 상태를 확인하세요","Vehicle EQ unavailable  ·  Check OEM AV playback");
            }
        }else{
            if(graph.band<0)System.arraycopy(read("draft"),0,draft,0,draft.length);
            EqualizerService.Status fx=EqualizerService.status;
            boolean active=fx.code==EqCurve.ACTIVE;
            boolean current=active&&Arrays.equals(fx.curve,draft);
            enable(off,active||fx.code==EqCurve.APPLYING);enable(apply,!current&&fx.code!=EqCurve.APPLYING);
            boolean saved=prefs.contains("saved0");
            enable(load,saved);
            switch(fx.code){
                case EqCurve.ACTIVE:
                    info=word("출력 적용 중","Active")+"  ·  "+PlaybackSession.label(fx.session)+"  ·  "+fx.bands+" BAND";
                    if(!current)info+=word("  ·  편집값 미적용","  ·  Pending edits");
                    color=current?ON:ICE;break;
                case EqCurve.APPLYING:info=word("출력 확인 중","Checking output");break;
                case EqCurve.BUSY:info=word("다른 음장 설정 사용 중  ·  편집만 가능","Effect in use  ·  Edit only");break;
                case EqCurve.UNAVAILABLE:info=word("출력 적용 실패  ·  편집 및 저장 가능","Output unavailable  ·  Edit and save only");color=RED;break;
                default:info=word("출력 꺼짐  ·  ±10 dB","Output off  ·  ±10 dB");
            }
            if(saved&&Arrays.equals(draft,read("saved")))info+=word("  ·  내 설정 저장됨","  ·  Preset saved");
        }
        if(!info.contentEquals(status.getText()))status.setText(info);
        if(status.getCurrentTextColor()!=color)status.setTextColor(color);
        for(int i=0;i<presets.length;i++){
            boolean selected=av?state.matches(i):Arrays.equals(draft,EqCurve.PRESETS[i]);
            if(presets[i].getCurrentTextColor()!=(selected?ON:TXT))presets[i].setTextColor(selected?ON:TXT);
            enable(presets[i],!av||state.available());
        }
        graph.invalidate();
    }

    private final class Faders extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private int band=-1;
        private long lastEdit;
        private final String[] labels={"BASS","MID","TREBLE"};
        Faders(Context context){
            super(context);
            p.setTextAlign(Paint.Align.CENTER);
            setBackgroundDrawable(shape(CARD,LINE,12));
        }
        private float y(int db){return 37+(10-db)*(getHeight()-74)/20f;}
        protected void onDraw(Canvas c){
            VehicleEq.State state=vehicle.state();
            int count=av?3:10;
            boolean valid=!av||state.available();
            float step=getWidth()/(float)count,prev=0;
            p.setStrokeWidth(1);
            for(int db=-10;db<=10;db+=5){
                p.setColor(db==0?0xff4b6684:LINE);
                c.drawLine(13,y(db),getWidth()-13,y(db),p);
            }
            for(int i=0;i<count;i++){
                int value=valid?(av?state.level(i):draft[i]):0;
                float x=step*(i+.5f),cy=y(value);
                p.setStrokeWidth(4);p.setColor(BG);
                c.drawLine(x,y(-10),x,y(10),p);
                p.setTextSize(16);p.setFakeBoldText(true);p.setColor(valid?ICE:MUT);
                c.drawText(valid?(value>0?"+":"")+value:"—",x,22,p);
                p.setColor(MUT);p.setFakeBoldText(false);
                int hz=EqCurve.HZ[i];
                c.drawText(av?labels[i]:hz<1000?String.valueOf(hz):hz/1000+"k",x,getHeight()-10,p);
                if(!valid)continue;
                p.setColor(ACC);
                c.drawLine(x,y(0),x,cy,p);
                p.setColor(ON);p.setStrokeWidth(2);
                if(i>0&&!av)c.drawLine(x-step,prev,x,cy,p);
                prev=cy;
                p.setColor(i==band?ON:ICE);
                c.drawRect(x-16,cy-8,x+16,cy+8,p);
                p.setColor(CARD);c.drawLine(x-10,cy,x+10,cy,p);
            }
        }
        public boolean onTouchEvent(MotionEvent event){
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                if(av&&!vehicle.state().available())return false;
                int n=av?3:10;
                band=Math.max(0,Math.min(n-1,(int)(event.getX()*n/getWidth())));
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            if(band<0)return false;
            if(action!=MotionEvent.ACTION_CANCEL){
                int db=Math.round((y(0)-event.getY())*20/(getHeight()-74));
                db=Math.min(10,Math.max(-10,db));
                if(av)vehicle.level(band,db);
                else if(draft[band]!=db){
                    draft[band]=db;
                    if(action!=MotionEvent.ACTION_UP&&event.getEventTime()-lastEdit>=80){
                        commitDraft();lastEdit=event.getEventTime();
                    }
                }
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                band=-1;
                if(!av)commitDraft();
                getParent().requestDisallowInterceptTouchEvent(false);
                refresh();
            }else invalidate();
            return true;
        }
    }
}
