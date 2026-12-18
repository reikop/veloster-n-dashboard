package com.veloster.dashboard;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** 800 x 390 블루투스 패치 face, drawn like the OTA screen: steps on top, a dial, the step list and one status line. */
final class BtPatchFace extends View {
    enum Mode { BUSY, ERROR, DONE, REMOVED, OFFER, ACTIVE, STUCK, BLOCKED }
    private static final int SOFT=0xffacc1d5,QUIET=0xff7e98b1,EDGE=0xff263c50,RED=0xffff4858;
    private static final String[] STEPS={"백업","만들기","설치","연결"},BACK={"백업","번호","제거","연결"};
    private static final String[] ROWS={"블루투스 데이터 백업","순정 블루투스에서 패치 만들기","서명하고 설치","블루투스 다시 켜고 확인"};
    private static final String[] BACK_ROWS={"블루투스 데이터 백업","순정 버전 번호로 바꾸기","패치 제거","블루투스 다시 켜고 확인"};
    private static final String[] NOTES={"USB 저장소","약 3분","블루투스 꺼짐","통화·음악 복귀"},BACK_NOTES={"USB 저장소","데이터 유지","블루투스 꺼짐","통화·음악 복귀"};
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF bounds=new RectF();
    private final Path path=new Path();
    private final Typeface digits;
    private final Shader shade=new LinearGradient(24,75,698,326,0xff152d43,0xff101d2a,Shader.TileMode.CLAMP);
    private final Shader halo=new RadialGradient(153,199,136,0xff264865,0x00162635,Shader.TileMode.CLAMP);
    Mode mode=Mode.OFFER;
    boolean removing;
    /** 0 준비, 1..4 the step under way, 5 all done (BluetoothPatchService.phase). */
    int phase,percent=-1,version;
    long started;
    String headline="",detail="",note="";
    /** ACTIVE / STUCK: the facts shown instead of the steps. */
    String[][] facts;
    private float shown,from,to;
    private long start;
    BtPatchFace(Context c){
        super(c);
        com.veloster.vehicle.Fonts.load(c);
        digits=com.veloster.vehicle.Fonts.BOLD;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    void refresh(){
        float next=mode==Mode.BUSY?Math.max(0,percent)/100f:mode==Mode.DONE||mode==Mode.REMOVED||mode==Mode.ACTIVE?1f:mode==Mode.ERROR?shown:0f;
        if(to!=next){from=shown;to=next;start=SystemClock.uptimeMillis();}
        setContentDescription(headline+"  "+(mode==Mode.BUSY?percent+"%  ":"")+note);
        invalidate();
    }
    private int accent(){
        return mode==Mode.DONE||mode==Mode.REMOVED||mode==Mode.ACTIVE?OtaFace.MINT:mode==Mode.ERROR||mode==Mode.STUCK||mode==Mode.BLOCKED?OtaFace.AMBER:OtaFace.ICE;
    }
    private void color(int value,float width){
        paint.setStyle(width==0?Paint.Style.FILL:Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(width);paint.setColor(value);
    }
    private void box(Canvas c,float x,float y,float w,float h,float r,int value,float stroke){
        bounds.set(x,y,x+w,y+h);color(value,stroke);c.drawRoundRect(bounds,r,r,paint);
    }
    private void line(Canvas c,float x,float y,float x2,float y2,int value,float stroke){
        color(value,stroke);c.drawLine(x,y,x2,y2,paint);
    }
    private void text(Canvas c,String s,float x,float cy,float size,int value,int style,Paint.Align align,float room){
        color(value,0);paint.setTextAlign(align);paint.setTextSize(size);
        paint.setTypeface(style==2?digits:style==1?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
        float w=paint.measureText(s);
        if(w>room)paint.setTextSize(size*room/w);
        c.drawText(s,x,cy-(paint.ascent()+paint.descent())*.5f,paint);
    }
    private void left(Canvas c,String s,float x,float y,float size,int value,int style,float room){text(c,s,x,y,size,value,style,Paint.Align.LEFT,room);}
    private void mid(Canvas c,String s,float x,float y,float size,int value,int style,float room){text(c,s,x,y,size,value,style,Paint.Align.CENTER,room);}
    private void right(Canvas c,String s,float x,float y,float size,int value,int style,float room){text(c,s,x,y,size,value,style,Paint.Align.RIGHT,room);}
    private void stripe(Canvas c,float x,float y,int value){
        color(value,0);path.reset();path.moveTo(x,y);path.lineTo(x+7,y);path.lineTo(x+16,y-23);
        path.lineTo(x+9,y-23);path.close();c.drawPath(path,paint);
    }
    private void tick(Canvas c,float x,float y,float r,int value){
        line(c,x-r,y,x-r*.27f,y+r*.68f,value,r*.31f);
        line(c,x-r*.27f,y+r*.68f,x+r,y-r*.68f,value,r*.31f);
    }
    /** Where the step list stands: done below this index, current at it (−1 none). */
    private int current(){
        if(mode==Mode.DONE||mode==Mode.REMOVED)return 4;
        if(mode==Mode.BUSY||mode==Mode.ERROR)return Math.max(0,Math.min(4,phase-1));
        return -1;
    }
    private boolean steps(){return mode==Mode.BUSY||mode==Mode.ERROR||mode==Mode.DONE||mode==Mode.REMOVED||mode==Mode.OFFER;}
    private void header(Canvas c){
        stripe(c,25,48,OtaFace.ICE);stripe(c,36,48,0xff4985b2);stripe(c,47,48,RED);
        left(c,"블루투스 패치",76,36,23,OtaFace.WHITE,1,150);
        line(c,236,26,236,47,EDGE,1);
        left(c,"PAN",253,37,17,SOFT,2,50);
        if(!steps())return;
        String[] names=removing?BACK:STEPS;
        int at=current();
        for(int i=0;i<4;i++){
            int x=352+i*110;
            if(i>0)line(c,x-31,36,x-19,36,i<=at?OtaFace.MINT:EDGE,2);
            boolean past=i<at,on=i==at&&mode!=Mode.OFFER;
            int fill=past?OtaFace.MINT:on?(mode==Mode.ERROR?OtaFace.AMBER:OtaFace.ICE):EDGE;
            color(fill,0);c.drawCircle(x,36,13,paint);
            if(past)tick(c,x,36,6,OtaFace.BG);
            else mid(c,on&&mode==Mode.ERROR?"!":""+(i+1),x,36,15,on?OtaFace.BG:SOFT,2,18);
            left(c,names[i],x+20,36,17,past?OtaFace.MINT:on?OtaFace.WHITE:QUIET,on?1:0,58);
        }
    }
    private String clock(){
        long s=Math.max(0,(System.currentTimeMillis()-started)/1000);
        return (s/60)+":"+(s%60<10?"0":"")+(s%60);
    }
    private void dial(Canvas c){
        float x=153,y=201;int accent=accent();
        color(OtaFace.WHITE,0);paint.setShader(halo);c.drawCircle(x,y,126,paint);paint.setShader(null);
        color(0xff0c1b29,0);c.drawCircle(x,y,93,paint);
        color(0xff436079,1);c.drawCircle(x,y,89,paint);
        bounds.set(x-98,y-98,x+98,y+98);
        color(0xff294358,7);c.drawArc(bounds,130,280,false,paint);
        if(shown>0){color(accent,7);c.drawArc(bounds,130,280*shown,false,paint);}
        c.save();c.rotate(130,x,y);
        for(int i=0;i<=56;i++){
            boolean major=i%7==0;
            line(c,x+105,y,x+(major?114:109),y,i<=shown*56&&shown>0?accent:0xff45617b,major?2.4f:1);
            c.rotate(5,x,y);
        }
        c.restore();
        if(mode==Mode.BUSY){
            // a short arc running round the inner ring while the work goes on
            float turn=(SystemClock.uptimeMillis()%1600)/1600f*360;
            bounds.set(x-80,y-80,x+80,y+80);color(0x669adaff,3);c.drawArc(bounds,turn,46,false,paint);
            String[] names=removing?BACK:STEPS;
            mid(c,phase>=1&&phase<=4?names[phase-1]+" 중":"준비 중",x,y-37,16,SOFT,1,135);
            mid(c,Math.max(0,percent)+"%",x,y+2,44,OtaFace.WHITE,2,146);
            mid(c,"경과 "+clock(),x,y+41,15,accent,2,130);
        }else if(mode==Mode.DONE||mode==Mode.REMOVED||mode==Mode.ACTIVE){
            color(0xff153e3c,0);c.drawCircle(x,y-16,34,paint);
            color(accent,2);c.drawCircle(x,y-16,34,paint);
            tick(c,x,y-16,17,accent);
            mid(c,mode==Mode.REMOVED?"순정":"v"+version,x,y+36,24,OtaFace.WHITE,2,125);
        }else if(mode==Mode.OFFER){
            mid(c,"인터넷 공유",x,y-37,16,SOFT,1,135);
            mid(c,"OFF",x,y+2,40,OtaFace.WHITE,2,146);
            mid(c,"순정 블루투스",x,y+41,15,accent,1,130);
        }else{
            mid(c,mode==Mode.ERROR?"확인 필요":"인터넷 공유",x,y-37,16,SOFT,1,135);
            mid(c,"!",x,y+2,44,OtaFace.AMBER,2,146);
            mid(c,"PAN",x,y+41,15,accent,2,130);
        }
        stripe(c,134,301,OtaFace.ICE);stripe(c,145,301,0xff4985b2);stripe(c,156,301,RED);
    }
    private void rows(Canvas c){
        String[] titles=removing?BACK_ROWS:ROWS,notes=removing?BACK_NOTES:NOTES;
        int at=current();
        float spin=(SystemClock.uptimeMillis()%1200)/1200f*360;
        for(int i=0;i<4;i++){
            int y=174+i*38;
            if(i>0)line(c,290,y-19,748,y-19,EDGE,1);
            boolean past=i<at,on=i==at&&(mode==Mode.BUSY||mode==Mode.ERROR);
            int tone=past?OtaFace.MINT:on?(mode==Mode.ERROR?OtaFace.AMBER:OtaFace.ICE):QUIET;
            if(past){color(0xff153e3c,0);c.drawCircle(305,y,11,paint);tick(c,305,y,6,OtaFace.MINT);}
            else if(on&&mode==Mode.BUSY){
                color(EDGE,2.5f);c.drawCircle(305,y,10,paint);
                bounds.set(295,y-10,315,y+10);color(OtaFace.ICE,2.5f);c.drawArc(bounds,spin,100,false,paint);
            }else if(on){color(OtaFace.AMBER,2);c.drawCircle(305,y,10,paint);mid(c,"!",305,y,14,OtaFace.AMBER,2,8);}
            else{color(EDGE,2);c.drawCircle(305,y,10,paint);}
            left(c,titles[i],328,y,19,past||on?OtaFace.WHITE:SOFT,on?1:0,290);
            right(c,past?"완료":on&&mode==Mode.BUSY?"진행 중":on?"멈춤":notes[i],748,y,16,tone,past||on?1:0,120);
        }
    }
    private void factRows(Canvas c){
        if(facts==null)return;
        for(int i=0;i<facts.length&&i<4;i++){
            int y=174+i*38;
            if(i>0)line(c,290,y-19,748,y-19,EDGE,1);
            left(c,facts[i][0],292,y,18,SOFT,0,180);
            boolean warn=facts[i].length>2&&facts[i][2]!=null;
            right(c,facts[i][1],748,y,18,warn?OtaFace.AMBER:OtaFace.WHITE,1,270);
        }
    }
    private void status(Canvas c){
        boolean caution=mode==Mode.BUSY||mode==Mode.ERROR||mode==Mode.STUCK||mode==Mode.BLOCKED;
        int color=caution?OtaFace.AMBER:mode==Mode.DONE||mode==Mode.REMOVED||mode==Mode.ACTIVE?OtaFace.MINT:OtaFace.ICE;
        if(caution){
            color(color,2);path.reset();path.moveTo(42,341);path.lineTo(54,363);path.lineTo(30,363);path.close();c.drawPath(path,paint);
            mid(c,"!",42,355,16,color,2,8);
        }else{
            color(color,2);path.reset();path.moveTo(42,341);path.lineTo(52,345);path.lineTo(52,352);
            path.quadTo(51,360,42,364);path.quadTo(33,360,32,352);path.lineTo(32,345);path.close();c.drawPath(path,paint);
            tick(c,42,352,5,color);
        }
        left(c,note,68,353,17,caution?OtaFace.AMBER:SOFT,0,700);
    }
    protected void onDraw(Canvas canvas){
        float ms=SystemClock.uptimeMillis()-start;
        float t=Math.min(1f,ms/420f);
        shown=from+(to-from)*(1-(1-t)*(1-t));
        canvas.save();canvas.scale(getWidth()/800f,getHeight()/390f);
        header(canvas);
        color(OtaFace.WHITE,0);paint.setShader(shade);bounds.set(24,73,776,324);
        canvas.drawRoundRect(bounds,18,18,paint);paint.setShader(null);
        box(canvas,24,73,752,251,18,EDGE,1);
        dial(canvas);
        left(canvas,headline,290,detail.isEmpty()?118:107,26,mode==Mode.DONE||mode==Mode.REMOVED?OtaFace.MINT:mode==Mode.ERROR?OtaFace.AMBER:OtaFace.WHITE,1,461);
        if(!detail.isEmpty())left(canvas,detail,290,134,15,SOFT,0,461);
        if(steps())rows(canvas);else factRows(canvas);
        status(canvas);
        canvas.restore();
        if(t<1||mode==Mode.BUSY)postInvalidateDelayed(mode==Mode.BUSY?80:32);
    }
}
