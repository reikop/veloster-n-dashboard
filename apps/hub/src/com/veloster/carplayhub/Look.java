package com.veloster.carplayhub;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.veloster.i18n.UiText;

/** Shared surfaces and controls, in pixels for the 800 x 480 head unit. */
final class Look {
    static final int BG=0xff080f19, CARD=0xff142233, LINE=0xff283b51, TXT=0xfff1f6fc,
        MUT=0xffa1b4c9, ACC=0xff206499, ICE=0xff99d9ff, ON=0xff66eac8, RED=0xffff727b;
    private Look(){}

    static String word(String ko,String en){return "ko".equals(UiText.language())?ko:en;}

    static GradientDrawable shape(int fill,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();
        d.setColor(fill);d.setCornerRadius(radius);
        if(stroke!=0)d.setStroke(1,stroke);
        return d;
    }

    static StateListDrawable look(int fill,int stroke,int radius){
        StateListDrawable s=new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed},shape(0xff275173,ICE,radius));
        s.addState(new int[]{android.R.attr.state_focused},shape(0xff193d5a,ICE,radius));
        s.addState(new int[0],shape(fill,stroke,radius));
        return s;
    }

    static TextView label(Context context,String text,float size,int color,boolean bold){
        TextView v=new TextView(context);
        v.setText(text);v.setTextSize(TypedValue.COMPLEX_UNIT_PX,size);v.setTextColor(color);
        if(bold)v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return v;
    }

    static void icon(TextView v,HubIcon.Kind icon,int color,int size){
        v.setCompoundDrawables(new HubIcon(icon,color,size),null,null,null);
        v.setCompoundDrawablePadding(10);
    }

    static TextView button(Context context,String title){
        TextView v=label(context,title,17,TXT,true);
        v.setGravity(Gravity.CENTER);v.setBackgroundDrawable(look(CARD,LINE,11));
        v.setFocusable(true);v.setSingleLine(true);v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }

    static TextView note(Context context,String text){
        TextView v=label(context,text,16,MUT,false);
        v.setPadding(6,8,6,8);v.setLineSpacing(4,1);
        return v;
    }

    static TextView heading(Context context,String text){
        TextView v=label(context,text,17,ICE,true);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setPadding(3,8,0,8);
        return v;
    }

    static TextView panel(Context context,HubIcon.Kind kind,String text) {
        TextView v=label(context,text,19,TXT,true);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setBackgroundDrawable(shape(0xff152d44,0xff2b5071,12));
        v.setPadding(18,18,18,18);
        icon(v,kind,ICE,32);
        return v;
    }

    static LinearLayout.LayoutParams cell(int height,int left,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,height,1);
        p.leftMargin=left;p.topMargin=top;
        return p;
    }

    static void tap(View v,final Runnable action){
        v.setFocusable(true);
        v.setOnClickListener(new View.OnClickListener(){public void onClick(View view){action.run();}});
    }

    /** Keep the framework's button, cancel, focus and dismissal semantics. */
    static AlertDialog.Builder dialog(Context context){return dialog(context,ICE);}

    static AlertDialog.Builder dialog(final Context context,final int accent){
        return new AlertDialog.Builder(context){
            @Override public AlertDialog.Builder setTitle(CharSequence title){
                TextView v=label(context,title.toString(),22,accent,true);
                v.setBackgroundColor(BG);
                v.setPadding(16,13,16,12);
                return setCustomTitle(v);
            }
            @Override public AlertDialog.Builder setMessage(CharSequence message){
                android.widget.ScrollView body=new android.widget.ScrollView(context);
                TextView v=label(context,message.toString(),17,TXT,false);
                v.setLineSpacing(4,1);v.setPadding(18,16,18,18);
                body.setBackgroundColor(BG);body.addView(v);
                return setView(body);
            }
            @Override public AlertDialog create(){
                final AlertDialog d=super.create();
                d.setOnShowListener(new DialogInterface.OnShowListener(){
                    public void onShow(DialogInterface dialog){
                        d.getWindow().setBackgroundDrawable(shape(BG,LINE,16));
                        int width=context.getResources().getDisplayMetrics().widthPixels;
                        d.getWindow().setLayout(Math.min(width-32,680),-2);
                        for(int id:new int[]{DialogInterface.BUTTON_POSITIVE,DialogInterface.BUTTON_NEGATIVE,DialogInterface.BUTTON_NEUTRAL}){
                            TextView v=d.getButton(id);
                            if(v==null)continue;
                            v.setTextColor(id==DialogInterface.BUTTON_POSITIVE?BG:TXT);
                            v.setBackgroundDrawable(look(id==DialogInterface.BUTTON_POSITIVE?accent:CARD,LINE,8));
                            v.setMinHeight(52);
                            v.setTextSize(TypedValue.COMPLEX_UNIT_PX,17);
                        }
                    }
                });
                return d;
            }
        };
    }
}
