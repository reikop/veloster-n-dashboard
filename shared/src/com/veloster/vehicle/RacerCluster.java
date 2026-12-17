package com.veloster.vehicle;

import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import com.veloster.i18n.UiText;
import java.io.IOException;

/** Landscape Racer page. Local edits do not change the vehicle or existing dashboard layouts. */
final class RacerCluster {
    private static final String KEY="racer_gauges_v1";
    private static final int WHITE=0xffe8f4ff,MUTED=0xff9bb2c9,ICE=0xffa4dfff,INK=0xff081929,
        TILE=0xff101e2e,LINE=0xff273c52,CHOSEN=0xff19354e;
    private static final int FULL=1,EDIT=2,POWER=3,CLOSE=4,ADD=5,CANCEL=6,APPLY=7,
        PREV=8,NEXT=9,STYLE=10,SCALE=11,OPENING=12,ENDING=13,SLOT=20,REMOVE=30,
        PRODUCT=40,COLOR=50,LIGHT=60,MODE=70,FIELD=80;
    private final RacerDial dial=new RacerDial();
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box=new RectF();
    private final RectF[] hits=new RectF[32];
    private final int[] actions=new int[32];
    private int hitCount;
    private SharedPreferences prefs;
    private AssetManager assets;
    private RacerGauges live=new RacerGauges(),draft;
    private RacerGauges.Tracks tracks;
    private final float[] frame=new float[5],shown=new float[3],closing=new float[3];
    private final int[] variants=new int[4];
    private int slot;
    private final GuideLayout.Dials row=new GuideLayout.Dials();
    int guideAbove,guideBelow;
    private boolean immersive,editing,fields,off,previewEnd,opening,animating;
    private long started=-1,preview=-1,last;
    RacerCluster(){for(int i=0;i<hits.length;i++)hits[i]=new RectF();}
    void bind(AssetManager a,SharedPreferences p){
        assets=a;dial.bind(a);prefs=p;
        try{live=RacerGauges.read(p.getString(KEY,null));}catch(ClassCastException ignored){live=new RacerGauges();}
    }
    private void save(){prefs.edit().putString(KEY,live.encode()).apply();}
    void enter(){
        if(tracks==null&&assets!=null)try{tracks=new RacerGauges.Tracks(assets.open("racer/motion.bin"));}
        catch(IOException e){android.util.Log.e("Racer","Ceremony unavailable",e);}
        dismiss();immersive=true;
        started=preview=-1;last=0;off=false;opening=live.ceremony;
        for(int i=0;i<3;i++)shown[i]=0;
    }
    void trim(){
        dial.trim();draft=null;editing=immersive=animating=opening=off=false;
        started=preview=-1;hitCount=guideAbove=guideBelow=0;
    }
    boolean full(){return immersive;}
    boolean picking(){return draft!=null||editing;}
    boolean animating(){return animating;}
    void dismiss(){draft=null;preview=-1;editing=false;hitCount=0;}
    boolean back(){
        if(draft!=null){draft=null;preview=-1;}
        else if(editing)editing=false;
        else if(immersive)immersive=false;
        else return false;
        hitCount=0;return true;
    }
    void ignition(boolean on){
        dismiss();power(on);
    }
    private void power(boolean on){
        opening=false;off=!on;started=live.ceremony?SystemClock.elapsedRealtime():-1;
        for(int i=0;i<3;i++){
            closing[i]=Float.isNaN(shown[i])?0:shown[i];
            if(on)shown[i]=0;
        }
    }
    private boolean night(RacerGauges g){return !DayNight.pick(g.lighting,DayNight.HOLD.night);}
    private float target(RacerGauges g,int id){
        float v=id<=RacerGauges.HIGH?.76f:id==RacerGauges.OIL?98:id==RacerGauges.WATER?86:id==RacerGauges.VOLTS?14.2f:4850;
        return RacerGauges.target(g.product,id,v);
    }
    void draw(Canvas c,Telemetry.Sample[] samples,long now){
        hitCount=0;animating=false;
        FloatPanel.dayNight(samples,now);
        if(draft!=null){editor(c,now);return;}
        if(opening){started=now;opening=false;}
        boolean running=started>=0&&tracks!=null&&tracks.sample(live.track(),off,now-started,frame);
        if(!running)started=-1;
        animating=running;
        boolean bare=immersive&&!editing;
        pen.setColor(0xff000000);c.drawRect(0,immersive?0:52,800,480,pen);
        int cells=live.count+(editing&&live.count<3?1:0);
        float width=800f/cells;
        row.layout(bare,width,editing?0:guideAbove,editing?0:guideBelow);
        float cy=row.center,r=row.radius;
        long delta=last==0?16:now-last;last=now;
        for(int i=0;i<live.count;i++){
            float x=width*(i+.5f);
            if(running)shown[i]=frame[0]*(off?closing[i]:1);
            else if(off)shown[i]=0;
            else{
                float goal=live.live(i,samples);
                if(Float.isNaN(goal))shown[i]=Float.NaN;
                else{
                    shown[i]=RacerGauges.follow(Float.isNaN(shown[i])?0:shown[i],goal,delta);
                    if(shown[i]!=goal)animating=true;
                }
            }
            dial.draw(c,x,cy,r,live.product,live.color,night(live),live.slots[i],shown[i],
                running?frame:null,off&&!running);
            if(editing){
                hit(SLOT+i,x-r,cy-r,x+r,cy+r);
                if(live.count>1)button(REMOVE+i,c,"×",x+r*.78f-22,cy-r*.78f-22,44,44,false);
            }
        }
        if(editing&&live.count<3){
            float x=width*(cells-.5f);
            pen.setStyle(Paint.Style.STROKE);pen.setColor(LINE);pen.setStrokeWidth(2);
            c.drawCircle(x,cy,r*.9f,pen);pen.setStyle(Paint.Style.FILL);
            label(c,"+",x,cy-11,49,ICE,80);
            label(c,UiText.t("게이지 추가"),x,cy+35,17,MUTED,180);
            hit(ADD,x-r,cy-r,x+r,cy+r);
        }
        if(bare){
            if(off&&!running)label(c,UiText.t("누르면 게이지 켜기"),90,guideBelow>0?24:452,15,MUTED,150);
            return;
        }
        if(editing){
            if(immersive){
                label(c,productName(live),400,35,18,WHITE,320);
                button(POWER,c,UiText.t("끄기"),690,10,92,43,false);
            }
            label(c,UiText.t("게이지를 눌러 설정"),400,445,17,MUTED,360);
            button(CLOSE,c,UiText.t("완료"),662,419,120,49,true);
            button(FULL,c,UiText.t(immersive?"전체 화면 종료":"전체 화면"),18,419,154,49,false);
        }else{
            button(POWER,c,UiText.t(off?"켜기":"끄기"),18,419,80,49,false);
            label(c,productName(live),235,444,19,WHITE,238);
            label(c,UiText.t(night(live)?"야간":"주간"),410,444,16,ICE,82);
            button(EDIT,c,UiText.t("게이지 편집"),482,419,144,49,false);
            button(FULL,c,UiText.t("전체 화면"),638,419,144,49,true);
        }
    }
    private String productName(RacerGauges g){
        return g.product==RacerGauges.N2?"Racer Gauge N2+":"ADVANCE "+RacerGauges.PRODUCTS[g.product];
    }
    private void editor(Canvas c,long now){
        int id=draft.slots[slot];
        boolean dark=night(draft);
        pen.setColor(0xff08111c);c.drawRect(0,immersive?0:52,800,480,pen);
        if(immersive){
            label(c,productName(draft),175,32,19,WHITE,298);
            label(c,UiText.t(DashboardPage.NAMES[DashboardPage.RACER]),570,32,18,ICE,388);
        }
        plate(c,12,62,326,406,0xff000000,LINE);
        boolean running=preview>=0&&tracks!=null&&tracks.sample(draft.track(),previewEnd,now-preview,frame);
        boolean hold=!running&&preview>=0&&tracks!=null&&previewEnd&&now-preview<tracks.duration(draft.track(),true)+650;
        if(!running&&!hold)preview=-1;
        animating=running||hold;
        float goal=target(draft,id);
        dial.draw(c,175,205,130,draft.product,draft.color,dark,id,
            running?frame[0]*(previewEnd?goal:1):hold?0:goal,running?frame:null,hold);
        label(c,UiText.t("미리보기"),175,352,13,MUTED,176);
        button(OPENING,c,UiText.t("오프닝"),27,374,142,40,running&&!previewEnd);
        button(ENDING,c,UiText.t("엔딩"),181,374,142,40,previewEnd&&(running||hold));
        if(draft.count>1){
            button(PREV,c,"‹",24,420,45,42,false);
            button(NEXT,c,"›",281,420,45,42,false);
        }
        label(c,(slot+1)+" / "+draft.count+"   "+UiText.t(RacerGauges.LABEL[id])+"  "+draft.detail(id),175,441,15,WHITE,199);
        button(STYLE,c,UiText.t("스타일"),352,62,214,44,!fields);
        button(SCALE,c,UiText.t("표시 항목"),574,62,214,44,fields);
        if(fields){
            int[] list=RacerGauges.MENU[draft.product];
            for(int i=0;i<list.length;i++){
                int k=list[i];
                button(FIELD+k,c,UiText.t(RacerGauges.LABEL[k])+"  "+draft.detail(k),352+(i%2)*222,118+(i/2)*60,214,52,id==k);
            }
            label(c,UiText.t("터보는 계산된 양압만 표시합니다"),570,377,14,MUTED,425);
        }else style(c,dark);
        button(CANCEL,c,UiText.t("취소"),352,418,153,50,false);
        button(APPLY,c,UiText.t("적용"),514,418,274,50,true);
    }
    private void style(Canvas c,boolean dark){
        for(int i=0;i<4;i++){
            float x=352+i*111;
            boolean selected=draft.product==i;
            plate(c,x,116,103,105,0xff000000,selected?ICE:LINE);
            hit(PRODUCT+i,x,116,x+103,221);
            dial.draw(c,x+51,156,35,i,variants[i],dark,0,.59f,null,false);
            label(c,RacerGauges.PRODUCTS[i],x+51,206,17,selected?ICE:WHITE,91);
        }
        String[] colors=RacerGauges.COLORS[draft.product];
        float dx=444f/colors.length;
        for(int i=0;i<colors.length;i++)
            button(COLOR+i,c,UiText.t(colors[i]),352+dx*i,230,dx-8,45,i==draft.color);
        label(c,UiText.t("조명"),401,308,15,MUTED,94);
        for(int i=0;i<3;i++)button(LIGHT+i,c,UiText.t(i==0?"자동":i==1?"주간":"야간"),454+i*114,285,106,46,draft.lighting==i);
        label(c,UiText.t("세레모니"),401,369,15,MUTED,95);
        boolean flash=draft.product==RacerGauges.N2;
        button(MODE,c,UiText.t("끔"),454,346,70,46,!draft.ceremony);
        button(MODE+1,c,flash?"FLASH":"A · SIMPLE",531,346,flash?257:119,46,draft.ceremony&&(flash||draft.mode==0));
        if(!flash)button(MODE+2,c,draft.product==0?"B · HANABI":"B · SPECIAL",658,346,130,46,draft.ceremony&&draft.mode==1);
    }
    private void label(Canvas c,String text,float x,float y,float size,int color,float max){
        pen.setTypeface(Typeface.DEFAULT_BOLD);pen.setTextAlign(Paint.Align.CENTER);
        pen.setColor(color);pen.setTextSize(size);
        float width=pen.measureText(text);
        if(width>max)pen.setTextSize(size*max/width);
        c.drawText(text,x,y-(pen.ascent()+pen.descent())*.5f,pen);
    }
    private void plate(Canvas c,float x,float y,float w,float h,int fill,int border){
        box.set(x,y,x+w,y+h);
        pen.setColor(fill);c.drawRoundRect(box,12,12,pen);
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(1.5f);
        pen.setColor(border);c.drawRoundRect(box,12,12,pen);pen.setStyle(Paint.Style.FILL);
    }
    private void button(int action,Canvas c,String text,float x,float y,float w,float h,boolean active){
        boolean primary=action==APPLY||action==CLOSE||action==FULL&&active;
        plate(c,x,y,w,h,primary?ICE:active?CHOSEN:TILE,active?ICE:LINE);
        label(c,text,x+w/2,y+h/2,w<=45?26:w<141?15:17,primary?INK:active?ICE:WHITE,w-12);
        hit(action,x,y,x+w,y+h);
    }
    private void hit(int action,float l,float t,float r,float b){
        actions[hitCount]=action;hits[hitCount++].set(l,t,r,b);
    }
    private int at(float x,float y){
        for(int i=hitCount-1;i>=0;i--)if(hits[i].contains(x,y))return actions[i];
        return -1;
    }
    private void replay(boolean end){previewEnd=end;preview=SystemClock.elapsedRealtime();}
    boolean tap(float x,float y,float downX,float downY){
        int a=at(x,y);
        if(a!=at(downX,downY))return false;
        if(a<0){
            if(draft!=null)return true;
            if(off)power(true);
            else if(editing)editing=false;
            else if(immersive)editing=true;
            else immersive=true;
        }else if(a==POWER){editing=false;power(off);}
        else if(a==FULL){immersive=!immersive;editing=false;}
        else if(a==EDIT){if(off)power(true);editing=true;}
        else if(a==CLOSE)editing=false;
        else if(a==ADD&&live.count<3){live.count++;save();}
        else if(a>=REMOVE&&a<REMOVE+3){live.remove(a-REMOVE);save();}
        else if(a>=SLOT&&a<SLOT+3){
            slot=a-SLOT;fields=false;draft=RacerGauges.read(live.encode());
            for(int i=0;i<4;i++)variants[i]=i==live.product?live.color:0;
        }else if(draft!=null){
            if(a==CANCEL)back();
            else if(a==APPLY){
                live=draft;save();dismiss();started=-1;opening=false;
            }else if(a==STYLE||a==SCALE)fields=a==SCALE;
            else if(a==PREV||a==NEXT){
                slot=(slot+draft.count+(a==NEXT?1:-1))%draft.count;preview=-1;
            }else if(a==OPENING||a==ENDING)replay(a==ENDING);
            else if(a>=FIELD){draft.slots[slot]=a-FIELD;preview=-1;}
            else if(a>=MODE){
                draft.ceremony=a!=MODE;
                if(draft.ceremony){
                    if(draft.product!=RacerGauges.N2)draft.mode=a-MODE-1;
                    replay(false);
                }else preview=-1;
            }else if(a>=LIGHT)draft.lighting=a-LIGHT;
            else if(a>=COLOR)draft.color=variants[draft.product]=a-COLOR;
            else if(a>=PRODUCT){draft.select(a-PRODUCT);draft.color=variants[draft.product];preview=-1;}
        }
        hitCount=0;return true;
    }
}
