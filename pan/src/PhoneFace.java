package com.veloster.dashboard;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** 800 x 480 휴대폰 연결 face in the OTA screen's style: header, dial, four rows (tappable where marked), one status line. */
final class PhoneFace extends View {
    interface Tap { void row(int index); }
    static final int SOFT=0xffacc1d5,QUIET=0xff7e98b1,EDGE=0xff263c50,RED=0xffff4858;
    /** One line of the card: a name, its value and how it reacts. */
    static final class Row {
        String name="",value="";int color=OtaFace.WHITE;
        /** 0 plain, 1 opens something (›), 2 an on/off switch. */
        int kind;boolean on;
        Row set(String n,String v,int c,int k){name=n;value=v;color=c;kind=k;return this;}
    }
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF bounds=new RectF();
    private final Path path=new Path();
    private final Typeface digits;
    private final Shader shade=new LinearGradient(24,75,698,326,0xff152d43,0xff101d2a,Shader.TileMode.CLAMP);
    private final Shader halo=new RadialGradient(153,199,136,0xff264865,0x00162635,Shader.TileMode.CLAMP);
    final Row[] rows={new Row(),new Row(),new Row(),new Row()};
    int count;
    String headline="",detail="",caption="",value="",sub="",note="";
    int accent=OtaFace.ICE,detailColor=OtaFace.ICE;
    boolean warn,busy;
    /** The dial's share, 0..1. */
    float level;
    Tap tap;
    private float shown,from;
    private long start;
    private int pressed=-1;
    PhoneFace(Context c){
        super(c);
        com.veloster.vehicle.Fonts.load(c);
        digits=com.veloster.vehicle.Fonts.BOLD;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    void refresh(){
        if(level!=target){from=Math.max(0,shown);target=level;start=SystemClock.uptimeMillis();}
        StringBuilder d=new StringBuilder(headline).append("  ").append(detail);
        for(int i=0;i<count;i++)d.append("  ").append(rows[i].name).append(" ").append(rows[i].value);
        setContentDescription(d.append("  ").append(note));
        invalidate();
    }
    private float target=-1;
    private void color(int value,float width){
        paint.setStyle(width==0?Paint.Style.FILL:Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(width);paint.setColor(value);
    }
    private void line(Canvas c,float x,float y,float x2,float y2,int value,float stroke){color(value,stroke);c.drawLine(x,y,x2,y2,paint);}
    private void text(Canvas c,String s,float x,float cy,float size,int value,int style,Paint.Align align,float room){
        color(value,0);paint.setTextAlign(align);paint.setTextSize(size);
        paint.setTypeface(style==2?digits:style==1?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
        float w=paint.measureText(s);
        if(w>room)paint.setTextSize(size*room/w);
        c.drawText(s,x,cy-(paint.ascent()+paint.descent())*.5f,paint);
    }
    private float width(String s,float size,int style){
        paint.setTextSize(size);paint.setTypeface(style==1?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);return paint.measureText(s);
    }
    private void stripe(Canvas c,float x,float y,int value){
        color(value,0);path.reset();path.moveTo(x,y);path.lineTo(x+7,y);path.lineTo(x+16,y-23);
        path.lineTo(x+9,y-23);path.close();c.drawPath(path,paint);
    }
    private void tick(Canvas c,float x,float y,float r,int value){
        line(c,x-r,y,x-r*.27f,y+r*.68f,value,r*.31f);
        line(c,x-r*.27f,y+r*.68f,x+r,y-r*.68f,value,r*.31f);
    }
    private void dial(Canvas c){
        float x=153,y=201;
        color(OtaFace.WHITE,0);paint.setShader(halo);c.drawCircle(x,y,126,paint);paint.setShader(null);
        color(0xff0c1b29,0);c.drawCircle(x,y,93,paint);
        color(0xff436079,1);c.drawCircle(x,y,89,paint);
        bounds.set(x-98,y-98,x+98,y+98);
        color(0xff294358,7);c.drawArc(bounds,130,280,false,paint);
        if(shown>0){color(accent,7);c.drawArc(bounds,130,280*shown,false,paint);}
        c.save();c.rotate(130,x,y);
        for(int i=0;i<=56;i++){
            boolean major=i%7==0;
            line(c,x+105,y,x+(major?114:109),y,shown>0&&i<=shown*56?accent:0xff45617b,major?2.4f:1);
            c.rotate(5,x,y);
        }
        c.restore();
        if(busy){
            float turn=(SystemClock.uptimeMillis()%1600)/1600f*360;
            bounds.set(x-80,y-80,x+80,y+80);color(0x669adaff,3);c.drawArc(bounds,turn,46,false,paint);
        }
        if("✓".equals(value)){
            color(0xff153e3c,0);c.drawCircle(x,y-14,32,paint);
            color(accent,2);c.drawCircle(x,y-14,32,paint);
            tick(c,x,y-14,16,accent);
            text(c,sub,x,y+38,18,OtaFace.WHITE,2,Paint.Align.CENTER,140);
        }else{
            text(c,caption,x,y-37,16,SOFT,1,Paint.Align.CENTER,135);
            text(c,value,x,y+2,value.length()>3?32:40,warn?OtaFace.AMBER:OtaFace.WHITE,value.length()>3?1:2,Paint.Align.CENTER,150);
            text(c,sub,x,y+41,15,accent,2,Paint.Align.CENTER,130);
        }
        stripe(c,134,301,OtaFace.ICE);stripe(c,145,301,0xff4985b2);stripe(c,156,301,RED);
    }
    private static int rowY(int i){return 174+i*38;}
    private void row(Canvas c,int i){
        Row r=rows[i];int y=rowY(i);
        if(i>0)line(c,290,y-19,748,y-19,EDGE,1);
        if(pressed==i){bounds.set(284,y-18,754,y+18);color(0xff1d3245,0);c.drawRoundRect(bounds,8,8,paint);}
        text(c,r.name,292,y,18,SOFT,0,Paint.Align.LEFT,190);
        float right=748;
        if(r.kind==1){
            line(c,742,y-6,748,y,QUIET,2);line(c,742,y+6,748,y,QUIET,2);right=732;
        }else if(r.kind==2){
            bounds.set(704,y-12,748,y+12);color(r.on?0xff1f5a4e:0xff22313f,0);c.drawRoundRect(bounds,12,12,paint);
            color(r.on?OtaFace.MINT:QUIET,0);c.drawCircle(r.on?736:716,y,8,paint);right=694;
        }
        text(c,r.value,right,y,18,r.color,1,Paint.Align.RIGHT,right-300-Math.min(190,width(r.name,18,0)));
    }
    private void status(Canvas c){
        int color=warn?OtaFace.AMBER:OtaFace.ICE;
        if(warn){
            color(color,2);path.reset();path.moveTo(42,341);path.lineTo(54,363);path.lineTo(30,363);path.close();c.drawPath(path,paint);
            text(c,"!",42,355,16,color,2,Paint.Align.CENTER,8);
        }else{
            color(color,2);path.reset();path.moveTo(42,341);path.lineTo(52,345);path.lineTo(52,352);
            path.quadTo(51,360,42,364);path.quadTo(33,360,32,352);path.lineTo(32,345);path.close();c.drawPath(path,paint);
            tick(c,42,352,5,color);
        }
        text(c,note,68,353,17,warn?OtaFace.AMBER:SOFT,0,Paint.Align.LEFT,700);
    }
    public boolean onTouchEvent(MotionEvent e){
        float x=e.getX()*800f/getWidth(),y=e.getY()*480f/getHeight();
        int hit=-1;
        for(int i=0;i<count;i++)if(rows[i].kind>0&&x>=284&&x<=760&&Math.abs(y-rowY(i))<=19)hit=i;
        int action=e.getAction();
        if(action==MotionEvent.ACTION_DOWN){pressed=hit;invalidate();return hit>=0;}
        if(action==MotionEvent.ACTION_UP){int was=pressed;pressed=-1;invalidate();if(was>=0&&was==hit&&tap!=null)tap.row(was);return true;}
        if(action==MotionEvent.ACTION_CANCEL||(action==MotionEvent.ACTION_MOVE&&hit!=pressed)){pressed=-1;invalidate();}
        return true;
    }
    protected void onDraw(Canvas canvas){
        float ms=SystemClock.uptimeMillis()-start;
        float t=Math.min(1f,ms/420f);
        shown=from+(Math.max(0,target)-from)*(1-(1-t)*(1-t));
        canvas.save();canvas.scale(getWidth()/800f,getHeight()/480f);
        stripe(canvas,25,48,OtaFace.ICE);stripe(canvas,36,48,0xff4985b2);stripe(canvas,47,48,RED);
        text(canvas,"휴대폰 연결",76,36,23,OtaFace.WHITE,1,Paint.Align.LEFT,150);
        line(canvas,220,26,220,47,EDGE,1);
        text(canvas,"PAN",237,37,17,SOFT,2,Paint.Align.LEFT,50);
        color(OtaFace.WHITE,0);paint.setShader(shade);bounds.set(24,73,776,324);
        canvas.drawRoundRect(bounds,18,18,paint);paint.setShader(null);
        bounds.set(24,73,776,324);color(EDGE,1);canvas.drawRoundRect(bounds,18,18,paint);
        dial(canvas);
        text(canvas,headline,290,107,26,OtaFace.WHITE,1,Paint.Align.LEFT,461);
        text(canvas,detail,290,136,16,detailColor,1,Paint.Align.LEFT,461);
        for(int i=0;i<count;i++)row(canvas,i);
        status(canvas);
        canvas.restore();
        if(t<1||busy)postInvalidateDelayed(busy?80:32);
    }
}
