package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/** Shared controls in the 800 x 480 menu coordinate space. No bitmap or font resources. */
final class MenuArt {
    static final int TEXT=0xfff0f4fa,SUB=0xffacb7c7,BG=0xff0e1117,PANEL=0xff1c2129,LINE=0xff363e4b,KEY=0xff282f39;
    static final int DISPLAY=40,PALETTE=41,WINDOW=42,TYPE=43,DRIVE=44,NAV=45,AUDIO=46,LOG=47,
        SAVE=48,LANG=49,INFO=50,REAR=51,HOME=52,PHONE=53,GEAR=54,EYE=55;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box=new RectF();
    private final Path path=new Path();
    private Theme theme;
    private int fg,ink;
    MenuArt(){p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
    private void sync(){
        Theme next=Theme.current();
        if(next==theme)return;
        theme=next;
        int a=theme.accent;
        fg=Theme.contrast(a,PANEL)>=4.5?a:0xff000000|((a&0xfefefe)>>1)+0x7f7f7f;
        ink=Theme.contrast(a,0xff070c11)>Theme.contrast(a,0xffffffff)?0xff070c11:0xffffffff;
    }
    int accent(){return Theme.current().accent;}
    int light(){sync();return fg;}
    int ink(){sync();return ink;}
    void fill(Canvas c,float x,float y,float w,float h,int color){
        p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawRect(x,y,x+w,y+h,p);
    }
    void surface(Canvas c,float x,float y,float w,float h,float r,int color,int border){
        box.set(x+.5f,y+.5f,x+w-.5f,y+h-.5f);p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawRoundRect(box,r,r,p);
        if(border!=0){p.setColor(border);p.setStrokeWidth(1);p.setStyle(Paint.Style.STROKE);c.drawRoundRect(box,r,r,p);}
    }
    void text(Canvas c,String s,float x,float baseline,float size,float max,int color,boolean center,boolean bold){
        if(s==null||max<=0)return;
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextSize(size);p.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
        p.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);
        float w=p.measureText(s);if(w>max)p.setTextSize(size*max/w);
        c.drawText(s,x,baseline,p);
    }
    void key(Canvas c,String label,float x,float y,float w,float h,boolean on,float size){
        surface(c,x,y,w,h,6,on?accent():KEY,on?0:LINE);
        text(c,label,x+w/2,y+h/2+size*.35f,size,w-12,on?ink():TEXT,true,true);
    }
    void slash(Canvas c,float l,float t,float w,float h,float slant,int color){
        path.reset();path.moveTo(l+slant,t);path.lineTo(l+w,t);path.lineTo(l+w-slant,t+h);path.lineTo(l,t+h);path.close();
        p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawPath(path,p);
    }
    void line(Canvas c,float a,float b,float x,float y,int color,float weight){
        p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(weight);c.drawLine(a,b,x,y,p);
    }
    void check(Canvas c,float x,float y,int color){
        line(c,x-6,y,x-2,y+4,color,2.5f);line(c,x-2,y+4,x+6,y-5,color,2.5f);
    }
    void star(Canvas c,float x,float y,float r,boolean on,int color){
        path.reset();
        for(int i=0;i<10;i++){
            double a=i*Math.PI/5-Math.PI/2;float d=(i&1)==0?r:r*.48f,px=x+d*(float)Math.cos(a),py=y+d*(float)Math.sin(a);
            if(i==0)path.moveTo(px,py);else path.lineTo(px,py);
        }
        path.close();p.setColor(color);p.setStyle(on?Paint.Style.FILL:Paint.Style.STROKE);p.setStrokeWidth(1.6f);c.drawPath(path,p);
    }
    private void ln(Canvas c,int x,int y,int r,int b){c.drawLine(x,y,r,b,p);}
    private void ring(Canvas c,float x,float y,float r){c.drawCircle(x,y,r,p);}
    private void frame(Canvas c,int x,int y,int w,int h){box.set(x,y,x+w,y+h);c.drawRoundRect(box,2,2,p);}
    /** Stroke icons, in a 24-unit square. Page IDs keep the legacy gap. */
    void icon(Canvas c,int id,float cx,float cy,float size,int color){
        c.save();c.translate(cx-size/2,cy-size/2);c.scale(size/24,size/24);
        p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.65f);
        switch(id){
            case DashboardPage.OVERVIEW:
                frame(c,2,3,8,10);frame(c,14,3,8,10);ln(c,3,17,9,17);ln(c,15,17,21,17);ln(c,3,21,7,21);ln(c,15,21,19,21);break;
            case DashboardPage.F1:
                ln(c,2,6,18,6);ln(c,2,10,12,10);ln(c,12,10,3,19);ln(c,18,6,6,19);ln(c,22,6,11,19);break;
            case DashboardPage.GRAPHS:case LOG:case DashboardPage.SHOW:
                ln(c,3,3,3,21);ln(c,3,21,22,21);
                if(id==LOG){ln(c,8,16,8,10);ln(c,13,16,13,4);ln(c,18,16,18,12);}
                else{ln(c,6,15,11,9);ln(c,11,9,15,13);ln(c,15,13,22,4);}break;
            case DashboardPage.PERFORMANCE:
                slash(c,1,5,13,14,8,color);slash(c,10,5,13,14,8,color);break;
            case DashboardPage.TAXI:case DashboardPage.CAR3D:
                frame(c,2,10,20,9);ln(c,3,10,6,5);ln(c,18,5,21,10);ln(c,6,5,18,5);ln(c,6,14,8,14);ln(c,16,14,18,14);
                ln(c,5,19,5,21);ln(c,19,19,19,21);if(id==DashboardPage.TAXI)ln(c,10,2,14,2);break;
            case DashboardPage.RECORDS:
                frame(c,5,2,14,20);ln(c,9,7,14,7);ln(c,9,12,15,12);ln(c,9,17,13,17);break;
            case DashboardPage.CASSETTE:case DashboardPage.CAR_AUDIO:
                frame(c,2,4,20,16);ring(c,8,11,2);ring(c,16,11,2);ln(c,8,17,16,17);break;
            case DashboardPage.RACE:case DashboardPage.RACER:case DashboardPage.CIRCUIT:
                ln(c,4,3,4,22);frame(c,4,3,17,12);ln(c,12,3,12,15);ln(c,4,9,21,9);break;
            case DashboardPage.APEX:case DashboardPage.GCIRCLE:
                ring(c,12,12,8);ln(c,12,1,12,23);ln(c,1,12,23,12);ring(c,15,9,2);break;
            case DISPLAY:case DashboardPage.HUD:case DashboardPage.RETRO:
                frame(c,2,4,20,15);ln(c,3,9,21,9);ln(c,9,9,9,18);ln(c,8,22,16,22);break;
            case PALETTE:
                ring(c,12,12,9.8f);ring(c,7,12,1);ring(c,10,7,1);ring(c,16,8,1);ring(c,15,16,3);break;
            case WINDOW:frame(c,2,4,17,12);surface(c,10,11,13,10,2,PANEL,color);break;
            case TYPE:ln(c,2,19,9,4);ln(c,9,4,16,19);ln(c,5,14,13,14);ln(c,15,9,22,9);ln(c,19,9,19,19);break;
            case DRIVE:ring(c,12,12,10);ring(c,12,12,2.5f);ln(c,3,9,21,9);ln(c,12,15,12,21);break;
            case NAV:case DashboardPage.NEON:case DashboardPage.WARP:
                ln(c,3,21,12,2);ln(c,12,2,21,21);ln(c,21,21,12,17);ln(c,12,17,3,21);break;
            case AUDIO:case DashboardPage.NAMP:
                ln(c,2,10,2,14);ln(c,7,6,7,18);ln(c,12,2,12,22);ln(c,17,8,17,16);ln(c,22,5,22,19);break;
            case SAVE:frame(c,3,3,18,18);frame(c,7,12,10,9);ln(c,8,3,8,8);ln(c,8,8,15,8);break;
            case LANG:ring(c,12,12,10);ln(c,2,12,22,12);box.set(8,2,16,22);c.drawArc(box,0,360,false,p);break;
            case INFO:ring(c,12,12,10);ln(c,12,11,12,17);ln(c,12,7,12,8);break;
            case REAR:frame(c,2,7,20,12);ln(c,12,3,12,7);ln(c,9,3,15,3);ln(c,7,19,10,13);ln(c,17,19,14,13);break;
            case HOME:ln(c,2,11,12,2);ln(c,12,2,22,11);ln(c,5,10,5,21);ln(c,5,21,19,21);ln(c,19,10,19,21);ln(c,12,16,12,21);break;
            case PHONE:frame(c,5,2,14,20);ln(c,10,19,14,19);break;
            case GEAR:ring(c,12,12,7);ring(c,12,12,3);
                for(int i=0;i<8;i++){ln(c,12,2,12,5);c.rotate(45,12,12);}break;
            case EYE:box.set(2,5,22,19);c.drawArc(box,0,360,false,p);ring(c,12,12,3);break;
            default:box.set(2,3,22,23);c.drawArc(box,150,240,false,p);ln(c,3,18,21,18);ln(c,12,14,17,8);ring(c,12,14,1.3f);
        }
        c.restore();
    }
}
