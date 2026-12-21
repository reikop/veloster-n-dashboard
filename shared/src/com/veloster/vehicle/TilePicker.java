package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import com.veloster.i18n.UiText;
import java.util.ArrayList;

/** In-dashboard editor. The same rectangles draw the controls and accept taps in 800 x 480. */
final class TilePicker {
    interface Pick { void pick(int value); }
    private enum Mode { MENU, SIGNAL, STYLE, SLOT, RESET }
    private static final int CLOSE=-2,BACK=-3,DEFAULT=-1,GROUP=3000;
    private static final int WHITE=0xfff0f6fd,DIM=0xffaac0d0,BASE=0xff0a151f,
        CARD=0xff172837,LINE=0xff30475a,RED=0xffff6778;
    private static final class Item {
        final int key,x,y,w,h;
        final String label;
        Item(int key,String label,int x,int y,int w,int h){
            this.key=key;this.label=label;this.x=x;this.y=y;this.w=w;this.h=h;
        }
        boolean contains(float px,float py){return px>=x&&py>=y&&px<x+w&&py<y+h;}
    }
    private static final class Page {
        final Page parent;
        final Mode mode;
        final String title;
        final Pick pick;
        final ArrayList<Item> items=new ArrayList<Item>();
        int current=-1,group=-1,preview;
        int[] groups;
        int[][] members;
        boolean reset;
        Page(Page parent,Mode mode,String title,Pick pick){
            this.parent=parent;this.mode=mode;this.title=title;this.pick=pick;
        }
        void add(int key,String name,int x,int y,int w,int h){items.add(new Item(key,name,x,y,w,h));}
        void header(){
            items.clear();
            if(parent!=null)add(BACK,UiText.t("뒤로"),558,top()+10,91,45);
            add(CLOSE,UiText.t("닫기"),657,top()+10,91,45);
        }
        int top(){return mode==Mode.RESET?103:mode==Mode.SIGNAL||mode==Mode.SLOT?15:59;}
        Item hit(float x,float y){
            for(int i=0;i<items.size();i++)if(items.get(i).contains(x,y))return items.get(i);
            return null;
        }
    }
    private Page page;
    private Item pressed;
    private boolean outside;
    private float downX,downY;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF area=new RectF();
    private GaugeRenderer gauges;
    private DashMotion previewMotion;
    private int accent;

    boolean active(){return page!=null;}
    void dismiss(){page=null;cancel();}
    boolean back(){
        if(page==null)return false;
        page=page.parent;cancel();return true;
    }
    private void start(Mode mode,String title,Pick pick){
        cancel();page=new Page(page,mode,title,pick);page.header();
    }
    void menu(String title,Pick pick){
        start(Mode.MENU,title,pick);
        String[] options={"표시 항목","게이지 모양","다른 칸과 위치 바꾸기","전체 기본 배치로 복원"};
        for(int i=0;i<4;i++)page.add(i,UiText.t(options[i]),52+353*(i%2),142+131*(i/2),343,121);
    }
    void styles(int signal,int current,Pick pick){
        start(Mode.STYLE,UiText.t("게이지 모양"),pick);
        page.preview=signal;page.current=current;
        String[] options={"원형","막대","숫자"};
        for(int i=0;i<3;i++)page.add(i,UiText.t(options[i]),52+235*i,142,226,252);
    }
    void slots(String title,String[] names,int current,Pick pick){
        start(Mode.SLOT,title,pick);page.current=current;
        int cols=names.length>9?4:names.length>4?3:2;
        int rows=(names.length+cols-1)/cols,h=Math.min(174,358/rows),w=705/cols;
        for(int i=0;i<names.length;i++)page.add(i,names[i],52+i%cols*w,92+(358-h*rows)/2+i/cols*h,w-9,h-9);
    }
    void confirm(Pick pick){
        start(Mode.RESET,UiText.t("기본 배치로 복원"),pick);
        page.add(BACK,UiText.t("취소"),190,281,204,64);
        page.add(0,UiText.t("복원"),406,281,204,64);
    }

    // Gauges and graphs use individual picker signals. Tiles can also show bundles and session records.
    void open(String title,VehicleProfile profile,boolean tiles,boolean reset,int current,Pick pick){
        start(Mode.SIGNAL,title,pick);
        page.current=current;page.reset=reset;
        page.groups=Tiles.groups(profile,tiles);
        page.members=new int[page.groups.length][];
        int initial=0;
        for(int i=0;i<page.groups.length;i++){
            int group=page.groups[i];
            boolean tyreCells=!tiles&&reset&&group==Tiles.groupOf(Telemetry.TPMS_FL);
            int[] ids=tyreCells?FloatPanel.group(group,profile):Tiles.group(group,profile,tiles);
            if(!tiles&&!reset){
                int n=0;
                for(int id:ids)if(Telemetry.pickerRow(id)>=0)ids[n++]=id;
                ids=java.util.Arrays.copyOf(ids,n);
            }
            page.members[i]=ids;
            if(page.groups[i]==FloatPanel.groupOf(current))initial=i;
        }
        selectGroup(initial);
    }
    private void selectGroup(int index){
        page.header();page.group=index;
        int step=352/page.groups.length;
        for(int i=0;i<page.groups.length;i++)
            page.add(GROUP+i,UiText.t(Tiles.GROUPS[page.groups[i]]),48,93+i*step,177,step-3);
        int[] ids=page.members[index];
        int rows=(ids.length+1)/2;
        int height=Math.min(96,(page.reset?297:351)/Math.max(1,rows));
        for(int i=0;i<ids.length;i++){
            int id=ids[i];
            page.add(id,UiText.t(id==FloatPanel.QUAD_P?Tiles.label(Tiles.TIRES):id==FloatPanel.QUAD_T?"타이어 온도 (4바퀴 묶음)":Tiles.label(id)),242+i%2*257,93+i/2*height,249,height-6);
        }
        if(page.reset)page.add(DEFAULT,UiText.t("기본값으로 되돌리기"),242,393,506,49);
    }

    private boolean outside(float x,float y){return x<29||x>771||y<page.top()||y>480-page.top();}
    void cancel(){pressed=null;outside=false;}
    void down(float x,float y){
        pressed=page.hit(x,y);outside=outside(x,y);downX=x;downY=y;
    }
    void move(float x,float y){
        if(Math.abs(x-downX)>16||Math.abs(y-downY)>16)cancel();
    }
    boolean up(float x,float y){
        move(x,y);
        Item item=pressed;
        boolean close=outside&&outside(x,y);
        cancel();
        if(close){dismiss();return true;}
        if(item==null||item!=page.hit(x,y))return false;
        int key=item.key;
        if(key==CLOSE)dismiss();
        else if(key==BACK)back();
        else if(key>=GROUP)selectGroup(key-GROUP);
        else{
            Page current=page;
            current.pick.pick(key);
            if(current==page)dismiss();
        }
        return true;
    }

    private void box(Canvas c,float x,float y,float w,float h,float radius,int color){
        area.set(x,y,x+w,y+h);
        paint.setStyle(Paint.Style.FILL);paint.setColor(color);
        c.drawRoundRect(area,radius,radius,paint);
    }
    private void text(Canvas c,String value,float x,float y,float size,float width,int ink,Paint.Align align){
        paint.setStyle(Paint.Style.FILL);paint.setColor(ink);
        paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextAlign(align);paint.setTextSize(size);
        float n=paint.measureText(value);
        if(n>width)paint.setTextSize(size*width/n);
        c.drawText(value,x,y,paint);
    }
    private void line(Canvas c,float x,float y,float x2,float y2,float width,int ink){
        paint.setColor(ink);paint.setStrokeWidth(width);c.drawLine(x,y,x2,y2,paint);
    }
    private void check(Canvas c,float x,float y){
        line(c,x-7,y,x-2,y+5,2.5f,accent);line(c,x-2,y+5,x+8,y-6,2.5f,accent);
    }
    private void symbol(Canvas c,int key,float x,float y,int ink){
        switch(key){
            case 0:
                for(int k=0;k<3;k++){
                    float b=y-11+k*11,l=x-9+(k==0?6:k==1?16:0);
                    line(c,x-17,b,x+17,b,2,ink);box(c,l-3,b-4,7,8,2,ink);
                }
                break;
            case 1:
                DialArt.arc(c,x,y+4,16,145,250,3,ink);
                line(c,x,y+4,x+8,y-4,3,ink);box(c,x-3,y+1,6,6,3,ink);break;
            case 2:
                for(int k=-1;k<=1;k+=2){
                    float end=x+k*17,b=y-k*7;
                    line(c,x-k*16,b,end,b,2.5f,ink);
                    line(c,end,b,end-k*7,b-6,2.5f,ink);line(c,end,b,end-k*7,b+6,2.5f,ink);
                }
                break;
            case 3:
                DialArt.arc(c,x,y,15,-144,293,3,ink);
                line(c,x-13,y-16,x-13,y-7,3,ink);line(c,x-13,y-7,x-3,y-7,3,ink);break;
        }
    }

    void draw(Canvas c,int color,Telemetry.Sample[] samples,DriveStats stats,long now){
        if(page==null)return;
        accent=color;
        int top=page.top();
        box(c,0,0,800,480,0,0xb503070d);
        box(c,28,top,744,480-2*top,19,LINE);
        box(c,29,top+1,742,478-2*top,18,BASE);
        box(c,51,top+21,5,24,2,accent);
        text(c,page.title,69,top+41,23,page.parent==null?567:478,WHITE,Paint.Align.LEFT);
        line(c,48,top+65,752,top+65,1,LINE);
        if(page.mode==Mode.RESET)
            text(c,UiText.t("모든 게이지의 항목과 모양을 초기화합니다."),400,232,22,644,WHITE,Paint.Align.CENTER);
        for(int i=0;i<page.items.size();i++){
            Item item=page.items.get(i);
            int x=item.x,y=item.y,w=item.w,h=item.h,cx=x+w/2,cy=y+h/2,key=item.key;
            boolean group=key>=GROUP;
            boolean chosen=group?key==GROUP+page.group:key>=0&&key==page.current;
            int ink=chosen?accent:WHITE;
            int fill=item==pressed?0xff354b60:chosen?0xff142634:CARD;
            if(chosen){
                box(c,x,y,w,h,9,accent);
                box(c,x+2,y+2,w-4,h-4,7,fill);
            }else box(c,x,y,w,h,9,fill);
            if(group){
                text(c,item.label,x+15,cy+6,17,w-41,ink,Paint.Align.LEFT);
                if(page.groups[key-GROUP]==FloatPanel.groupOf(page.current))box(c,x+w-20,cy-3,6,6,3,accent);
            }else if(key<0){
                text(c,item.label,cx,cy+6,17,w-12,key==DEFAULT?accent:WHITE,Paint.Align.CENTER);
            }else if(page.mode==Mode.SIGNAL){
                int level=FloatPanel.quad(key)?0:Tiles.level(key,Tiles.value(key,samples,stats));
                text(c,item.label,x+14,cy-(h<60?3:5),h<60?15:17,w-42,chosen?accent:DIM,Paint.Align.LEFT);
                // Centre both lines vertically, including the dense ten-reading motion group.
                if(chosen)check(c,x+w-20,cy-9);
                text(c,value(key,samples,stats),x+14,cy+(h<60?18:25),h<60?17:21,w-26,
                    level==2?RED:level==1?0xffffc661:WHITE,Paint.Align.LEFT);
            }else if(page.mode==Mode.STYLE){
                int s=c.save();
                c.translate(x+8,y+13);c.scale(210/252f,210/252f);
                if(gauges==null){gauges=new GaugeRenderer();previewMotion=new DashMotion();}
                gauges.face(c,page.preview,key,samples,now,previewMotion);
                c.restoreToCount(s);
                line(c,x+12,y+182,x+w-12,y+182,1,LINE);
                text(c,item.label,cx,y+224,20,w-38,ink,Paint.Align.CENTER);
                if(chosen)check(c,x+w-23,y+218);
            }else if(page.mode==Mode.MENU){
                symbol(c,key,cx,cy-19,key==3?RED:accent);
                text(c,item.label,cx,cy+29,20,w-25,WHITE,Paint.Align.CENTER);
            }else if(page.mode==Mode.SLOT){
                DialArt.label(c,(key<9?"0":"")+(key+1),cx,cy-6,24,accent,w-18);
                text(c,item.label,cx,cy+23,17,w-16,ink,Paint.Align.CENTER);
                if(chosen)check(c,x+w-22,y+21);
            }else{
                box(c,x,y,w,h,9,item==pressed?0xffff8f9a:RED);
                text(c,item.label,cx,cy+7,20,w-18,BASE,Paint.Align.CENTER);
            }
        }
    }
    private static String value(int id,Telemetry.Sample[] s,DriveStats stats){
        if(FloatPanel.quad(id))return FloatPanel.inline(s,id)+(id==FloatPanel.QUAD_P?" psi":" °C");
        if(id==Tiles.TIRES){
            int fl=Telemetry.TPMS_FL;
            StringBuilder line=new StringBuilder();
            for(int k=0;k<4;k++){
                int wheel=fl+k;
                if(k>0)line.append(k==2?"  /  ":"  ");
                line.append(Tiles.text(wheel,Tiles.value(wheel,s,stats)));
                String heat=Tiles.pairedHeat(wheel,s);
                if(!heat.isEmpty())line.append('·').append(heat);
            }
            return line.append(" psi").toString();
        }
        float v=Tiles.value(id,s,stats);
        if(Float.isNaN(v))return "—";
        String u=Tiles.unit(id,s);
        return Tiles.text(id,v)+(u.isEmpty()?"":" "+u);
    }
}
