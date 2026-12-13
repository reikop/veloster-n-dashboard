package com.veloster.dashboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;
import com.veloster.i18n.UiText;
import com.veloster.vehicle.FloatBounds;
import com.veloster.vehicle.FloatPanel;
import com.veloster.vehicle.StartupBadge;

/** The temporary control panel. Keep separate touch and accessibility targets, even at the smallest scale. */
final class FloatTools extends LinearLayout {
    static final int WIDE=0,SAVED=1,MINI=2,PLAYER=3,MINUS=4,PLUS=5,SIZE=6,CONTENT=10,CLOSE=14;
    interface Listener { void choose(int action); }

    private static final int INK=0xfff3f8fc,ICE=0xffa3ddff,MUTED=0xffabbfd2,LINE=0xff2c4052,DARK=0xff071621;
    private final Key[] shapes=new Key[4],choices=new Key[4];
    private final Key info,minus,plus;
    private final Listener listener;

    FloatTools(Context context,Listener callback){
        super(context);
        listener=callback;
        setOrientation(VERTICAL);
        setPadding(5,1,5,1);
        GradientDrawable frame=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xfc192d3e,0xfc0a1521,0xfc09111c});
        frame.setCornerRadius(14);
        frame.setStroke(1,0xff557387);
        setBackground(frame);
        LinearLayout top=row();
        info=key(top,0);
        minus=key(top,52);
        plus=key(top,52);
        key(top,42).bind(CLOSE,UiText.t("닫기"),false,true);
        LinearLayout layouts=row(),options=row();
        for(int i=0;i<4;i++){shapes[i]=key(layouts,0);choices[i]=key(options,0);}
    }
    private LinearLayout row(){
        LinearLayout row=new LinearLayout(getContext());
        addView(row,new LayoutParams(-1,FloatBounds.TOOLS_H/3));
        return row;
    }
    private Key key(LinearLayout row,int width){
        Key key=new Key(getContext());
        row.addView(key,new LayoutParams(width,-1,width==0?1:0));
        return key;
    }
    void update(FloatBounds bounds,boolean saved){
        int shape=FloatPanel.shape,z=FloatPanel.size;
        boolean player=FloatPanel.musicOnly(shape,FloatPanel.count);
        int selected=player?PLAYER:!saved?SAVED:shape==FloatPanel.STRIP?WIDE:MINI;
        info.bind(-1,Math.round(FloatPanel.SIZES[z]*100)+"%   ·   "+bounds.w+" × "+bounds.h,false,true);
        minus.bind(MINUS,UiText.t("크기 줄이기"),false,z>0);
        plus.bind(PLUS,UiText.t("크기 키우기"),false,z<FloatPanel.SIZES.length-1);
        shapes[WIDE].bind(WIDE,UiText.t("가로형"),selected==WIDE,true);
        shapes[SAVED].bind(SAVED,UiText.t(player&&!saved?"기본":"내 모양"),selected==SAVED,true);
        shapes[MINI].bind(MINI,UiText.t("소형"),selected==MINI,true);
        shapes[PLAYER].bind(PLAYER,UiText.t("음악만"),player,true);
        String[] options=player?FloatPanel.SIZE_NAMES:FloatPanel.CONTENT_NAMES;
        for(int i=0;i<choices.length;i++)
            choices[i].bind((player?SIZE:CONTENT)+i,UiText.t(options[i]),i==(player?z:FloatPanel.content),true);
    }

    private final class Key extends View implements View.OnClickListener {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r=new RectF();
        private int action;
        private String label;
        Key(Context c){super(c);p.setTypeface(Typeface.DEFAULT_BOLD);setOnClickListener(this);}
        void bind(int id,String name,boolean active,boolean enabled){
            action=id;label=name;
            setContentDescription(name);setSelected(active);setEnabled(enabled);setClickable(id>=0);invalidate();
        }
        public void onClick(View v){if(action>=0&&isEnabled())listener.choose(action);}
        protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
        private void tile(Canvas c,float l,float t,float right,float bottom,float radius,int color){
            p.setColor(color);r.set(l,t,right,bottom);c.drawRoundRect(r,radius,radius,p);
        }
        protected void onDraw(Canvas c){
            float w=getWidth(),x=w/2,y=getHeight()/2f;
            boolean active=isSelected(),press=isPressed();
            if(action<0){
                StartupBadge.mark(c,9,y-6,30);
                word(c,label,49,y,15,w-54,INK,Paint.Align.LEFT);
            }else if(action==MINUS||action==PLUS||action==CLOSE){
                if(action!=CLOSE||press)tile(c,2,4,w-2,38,8,press?0xff385775:0xff253c50);
                p.setStrokeWidth(2.3f);p.setColor(isEnabled()?INK:0xff567085);
                if(action==CLOSE){
                    p.setColor(MUTED);c.drawLine(x-6,y-6,x+6,y+6,p);c.drawLine(x-6,y+6,x+6,y-6,p);
                }else{
                    c.drawLine(x-8,y,x+8,y,p);
                    if(action==PLUS)c.drawLine(x,y-8,x,y+8,p);
                }
            }else if(action<=PLAYER){
                tile(c,2,2,w-2,40,8,press?0xff78bce5:active?ICE:0xff1b2d3f);
                int ink=active||press?DARK:INK;
                float icon=w>=86?23:0;
                if(icon>0)symbol(c,9,y,active||press?DARK:ICE);
                word(c,label,(w+icon)/2,y,14,w-icon-16,ink,Paint.Align.CENTER);
            }else{
                if(press||active)tile(c,2,2,w-2,39,8,press?0xff304f69:0xff142e42);
                word(c,label,x,y-1,14,w-10,active?ICE:MUTED,Paint.Align.CENTER);
                if(active)tile(c,x-15,36,x+15,39,1.5f,ICE);
            }
        }
        private void word(Canvas c,String s,float x,float y,float size,float room,int ink,Paint.Align align){
            p.setColor(ink);p.setTextAlign(align);p.setTextSize(size);
            float width=p.measureText(s);
            if(width>room)p.setTextSize(size*room/width);
            c.drawText(s,x,y-(p.ascent()+p.descent())/2,p);
        }
        private void symbol(Canvas c,float x,float y,int ink){
            p.setColor(ink);
            if(action==WIDE){
                for(int i=0;i<3;i++)tile(c,x+i*6,y-4,x+i*6+4,y+4,1,ink);
            }else if(action==SAVED){
                for(int i=0;i<4;i++){
                    float l=x+1+i%2*8,t=y-7+i/2*8;
                    tile(c,l,t,l+6,t+6,1,ink);
                }
            }else if(action==MINI){
                tile(c,x,y-5,x+16,y+5,5,ink);p.setColor(isSelected()||isPressed()?ICE:DARK);c.drawCircle(x+5,y,3,p);
            }else{
                tile(c,x+4,y-6,x+6,y+5,1,ink);tile(c,x+13,y-8,x+15,y+3,1,ink);
                p.setStrokeWidth(3);c.drawLine(x+4,y-5,x+15,y-7,p);
                c.drawCircle(x+2.8f,y+5,3.2f,p);c.drawCircle(x+11.8f,y+3,3.2f,p);
            }
        }
    }
}
