package com.veloster.dashboard;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import com.veloster.carplayhub.usb.UsbBundle;
import static com.veloster.dashboard.Ota.State;

/** 800 x 390 information area above the native controls. Animates only while the dial changes. */
final class OtaFace extends View {
    static final int BG=0xff080f18,ICE=0xff9adaff,MINT=0xff84ebc2,WHITE=0xfff2f7ff,AMBER=0xffffbf83;
    private static final int SOFT=0xffacc1d5,QUIET=0xff7e98b1,EDGE=0xff263c50,RED=0xffff4858;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF bounds=new RectF();
    private final Path path=new Path();
    private final Typeface digits;
    private final Shader shade=new LinearGradient(24,75,698,326,0xff152d43,0xff101d2a,Shader.TileMode.CLAMP);
    private final Shader halo=new RadialGradient(153,199,136,0xff264865,0x00162635,Shader.TileMode.CLAMP);
    private static final String[] STAGES={"다운로드","설치","완료"};
    static final String DATA_NOTICE="휴대폰 데이터 요금이 발생할 수 있습니다.";
    private static boolean showDataNotice(State s){
        return s==State.WAIT||s==State.CHECK||s==State.CURRENT||
            ((s==State.OFFER||s==State.FETCH)&&Ota.received<Ota.bytes);
    }
    private long start;
    private float from,to,shown;
    private int accent;
    OtaFace(Context c){
        super(c);
        com.veloster.vehicle.Fonts.load(c);
        digits=com.veloster.vehicle.Fonts.BOLD;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    void refresh(boolean changed){
        State s=Ota.state;
        accent=s==State.READY||s==State.DONE?MINT:s==State.ERROR?AMBER:ICE;
        float next=s==State.FETCH||s==State.INSTALL?Ota.percent/100f:
            s==State.WAIT||s==State.CHECK?0f:s==State.OFFER&&Ota.resume&&Ota.bytes>0?(float)Ota.received/Ota.bytes:1f;
        if(changed||to!=next){
            from=changed?0:shown;to=next;start=SystemClock.uptimeMillis();
        }
        setContentDescription(Ota.message+(Ota.file==null?"":"  "+Ota.file.bundle.release)
            +(s==State.FETCH||s==State.INSTALL?"  "+Ota.percent+"%":"")
            +(showDataNotice(s)?"  "+DATA_NOTICE:""));
        invalidate();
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
    private void left(Canvas c,String s,float x,float y,float size,int value,int style,float room){
        text(c,s,x,y,size,value,style,Paint.Align.LEFT,room);
    }
    private void mid(Canvas c,String s,float x,float y,float size,int value,int style,float room){
        text(c,s,x,y,size,value,style,Paint.Align.CENTER,room);
    }
    private void stripe(Canvas c,float x,float y,int value){
        color(value,0);path.reset();path.moveTo(x,y);path.lineTo(x+7,y);path.lineTo(x+16,y-23);
        path.lineTo(x+9,y-23);path.close();c.drawPath(path,paint);
    }
    private void tick(Canvas c,float x,float y,float r,int value){
        line(c,x-r,y,x-r*.27f,y+r*.68f,value,r*.31f);
        line(c,x-r*.27f,y+r*.68f,x+r,y-r*.68f,value,r*.31f);
    }
    private void header(Canvas c,State s){
        stripe(c,25,48,ICE);stripe(c,36,48,0xff4985b2);stripe(c,47,48,RED);
        left(c,"앱 업데이트",76,36,23,WHITE,1,131);
        line(c,213,26,213,47,EDGE,1);
        left(c,"OTA",230,37,17,SOFT,2,50);
        int phase=s==State.DONE?3:s==State.INSTALL||s==State.SYSTEM||s==State.READY?1:0;
        for(int i=0;i<3;i++){
            int x=i==0?425:i==1?565:683;
            if(i>0)line(c,x-46,36,x-23,36,EDGE,2);
            boolean past=i<phase,on=i==phase;
            color(past?MINT:on?accent:EDGE,0);c.drawCircle(x,36,13,paint);
            if(past)tick(c,x,36,6,BG);else mid(c,""+(i+1),x,36,15,on?BG:SOFT,2,18);
            left(c,STAGES[i],x+21,36,17,past?MINT:on?WHITE:QUIET,on?1:0,73);
        }
    }
    private void dial(Canvas c,State s){
        float x=153,y=201;
        color(WHITE,0);paint.setShader(halo);c.drawCircle(x,y,126,paint);paint.setShader(null);
        color(0xff0c1b29,0);c.drawCircle(x,y,93,paint);
        color(0xff436079,1);c.drawCircle(x,y,89,paint);
        bounds.set(x-98,y-98,x+98,y+98);
        color(0xff294358,7);c.drawArc(bounds,130,280,false,paint);
        if(shown>0){
            color(accent,7);c.drawArc(bounds,130,280*shown,false,paint);
        }
        c.save();c.rotate(130,x,y);
        for(int i=0;i<=56;i++){
            boolean major=i%7==0;
            line(c,x+105,y,x+(major?114:109),y,i<=shown*56?accent:0xff45617b,major?2.4f:1);
            c.rotate(5,x,y);
        }
        c.restore();
        boolean running=s==State.FETCH||s==State.INSTALL||s==State.SYSTEM;
        boolean error=s==State.ERROR;
        if(s==State.DONE||s==State.READY){
            color(0xff153e3c,0);c.drawCircle(x,y-16,34,paint);
            color(accent,2);c.drawCircle(x,y-16,34,paint);
            tick(c,x,y-16,17,accent);
            mid(c,"v"+Ota.file.bundle.release,x,y+36,24,WHITE,2,125);
        }else{
            String caption=error?"확인 필요":running?(s==State.FETCH?"다운로드":"설치 진행"):Ota.betaOffer()?"베타 버전":"정식 버전";
            mid(c,caption,x,y-37,16,SOFT,1,135);
            String value=error?"!":running?Ota.percent+"%":Ota.file==null?"—":Ota.file.bundle.release;
            mid(c,value,x,y+2,running?44:38,WHITE,2,146);
            String sub=error?"OTA":s==State.FETCH?Ota.mb(Ota.received):"VELOSTER  N";
            mid(c,sub,x,y+41,15,accent,2,130);
        }
        stripe(c,134,301,ICE);stripe(c,145,301,0xff4985b2);stripe(c,156,301,RED);
    }
    private void icon(Canvas c,float x,float y,boolean dash){
        box(c,x-21,y-21,42,42,11,dash?0xff203e58:0xff24364f,0);
        if(dash){
            bounds.set(x-12,y-10,x+12,y+14);
            color(ICE,2.5f);c.drawArc(bounds,149,241,false,paint);
            line(c,x,y+3,x+6,y-5,RED,2.8f);color(WHITE,0);c.drawCircle(x,y+3,2.6f,paint);
        }else for(int i=0;i<4;i++)
            box(c,x-10+(i%2)*12,y-10+(i/2)*12,8,8,2,i==1?ICE:0xffc1ccff,0);
    }
    private void row(Canvas c,int index,int y,State s){
        UsbBundle.App a=Ota.file.bundle.apps.get(index);
        boolean update=false;
        for(UsbBundle.App candidate:Ota.offer.apps)if(candidate.packageName.equals(a.packageName))update=true;
        icon(c,311,y,index==0);
        left(c,Ota.label(a),347,y,20,WHITE,1,95);
        String old=Ota.installedNames[index];
        left(c,old,451,y,19,SOFT,"미설치".equals(old)?0:2,73);
        if(update){
            line(c,535,y,552,y,QUIET,2);line(c,546,y-6,552,y,QUIET,2);line(c,546,y+6,552,y,QUIET,2);
            left(c,Ota.file.bundle.release,570,y,21,accent,2,82);
        }
        boolean checked=update&&(s==State.READY||s==State.DONE);
        if(checked)tick(c,691,y,7,MINT);
        String stat=!update?"유지":checked?(s==State.DONE?"완료":"검증"):Ota.mb(Ota.file.cost(a));
        text(c,stat,747,y,17,checked?MINT:SOFT,0,Paint.Align.RIGHT,90);
    }
    private void status(Canvas c,State s){
        boolean caution=s==State.READY||s==State.ERROR;
        int color=caution?AMBER:s==State.DONE?MINT:ICE;
        if(caution){
            color(color,2);path.reset();path.moveTo(42,341);path.lineTo(54,363);path.lineTo(30,363);path.close();c.drawPath(path,paint);
            mid(c,"!",42,355,16,color,2,8);
        }else{
            color(color,2);path.reset();path.moveTo(42,341);path.lineTo(52,345);path.lineTo(52,352);
            path.quadTo(51,360,42,364);path.quadTo(33,360,32,352);path.lineTo(32,345);path.close();c.drawPath(path,paint);
            tick(c,42,352,5,color);
        }
        String note=s==State.READY?"설치가 끝날 때까지 시동을 켜 두세요.":
            s==State.DONE?"설치된 버전과 파일을 확인했습니다.":
            s==State.FETCH?"중단 시 이어받기 가능":
            s==State.OFFER?"정식 서명 확인 완료":
            s==State.CHECK||s==State.CURRENT?"버전 확인 및 다운로드 시":
            Ota.busy()?"설치 후 버전과 파일을 다시 확인합니다.":Ota.message;
        float room=s==State.FETCH||s==State.OFFER?520:679;
        left(c,note,68,353,17,caution?AMBER:SOFT,0,room);
        if(showDataNotice(s)){
            float offset=paint.measureText(note)+15;
            left(c,DATA_NOTICE,68+offset,353,17,AMBER,1,room-offset);
        }
        if(s==State.OFFER||s==State.FETCH){
            String amount=(s==State.FETCH||Ota.resume?"남은 용량  ":"전체 용량  ")+Ota.mb(Math.max(0,Ota.bytes-Ota.received));
            text(c,amount,771,353,18,WHITE,1,Paint.Align.RIGHT,179);
        }
    }
    protected void onDraw(Canvas canvas){
        State s=Ota.state;
        float ms=SystemClock.uptimeMillis()-start;
        float t=Math.min(1f,ms/(from==0?480f:165f));
        shown=from+(to-from)*(1-(1-t)*(1-t));
        canvas.save();canvas.scale(getWidth()/800f,getHeight()/390f);
        header(canvas,s);
        color(WHITE,0);paint.setShader(shade);bounds.set(24,73,776,324);
        canvas.drawRoundRect(bounds,18,18,paint);paint.setShader(null);
        box(canvas,24,73,752,251,18,EDGE,1);
        dial(canvas,s);
        String h=s==State.OFFER?(Ota.resume?"저장된 업데이트가 있습니다":"새 버전이 있습니다"):
            s==State.READY?"설치 준비가 끝났습니다":s==State.DONE?"업데이트 완료":
            s==State.ERROR?"업데이트를 진행할 수 없습니다":s==State.WAIT?"인터넷 연결 대기":Ota.message;
        boolean rows=Ota.offer!=null&&Ota.file!=null&&Ota.installedNames.length==2;
        left(canvas,h,290,rows?118:199,26,s==State.DONE?MINT:WHITE,1,461);
        if(rows){
            line(canvas,290,151,748,151,EDGE,1);row(canvas,0,190,s);
            line(canvas,290,228,748,228,EDGE,1);row(canvas,1,266,s);
        }
        status(canvas,s);
        canvas.restore();
        if(t<1)postInvalidateDelayed(32);
    }
}
