package com.veloster.carplayhub;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.veloster.vehicle.DayPhase;
import java.util.Calendar;
import java.util.Locale;
import static com.veloster.carplayhub.Look.*;

final class BrightnessPanel implements Runnable {
    private final Context context;
    private final TextView stock,custom,status,schedule;
    private final String[] names={word("대낮","Daylight"),word("낮에 미등 켬","Day · lights on"),word("야간","Night")};
    private final LinearLayout[] rows=new LinearLayout[3];
    private AlertDialog confirm;

    BrightnessPanel(Context c,LinearLayout content){
        context=c;
        LinearLayout modes=new LinearLayout(c);
        content.addView(modes,new LinearLayout.LayoutParams(-1,54));
        stock=button(c,word("순정 설정","Factory settings"));
        custom=button(c,word("상황별 밝기","Three brightness levels"));
        modes.addView(stock,cell(-1,0,0));
        modes.addView(custom,cell(-1,10,0));
        tap(stock,new Runnable(){public void run(){
            if(BrightnessService.enabled(context)||BrightnessService.pending(context))BrightnessService.choose(context,false);
        }});
        tap(custom,new Runnable(){public void run(){enable();}});
        status=label(c,"",16,ICE,true);
        status.setGravity(Gravity.CENTER_VERTICAL);
        status.setPadding(6,0,6,0);
        content.addView(status,new LinearLayout.LayoutParams(-1,46));
        for(int i=0;i<rows.length;i++)addRow(content,i);
        schedule=note(c,"");
        schedule.setPadding(6,3,6,0);
        content.addView(schedule);
        BrightnessService.observe(this);
        run();
    }

    private void enable(){
        if(BrightnessService.pending(context))return;
        if(BrightnessService.enabled(context)){
            BrightnessService.restore(context);
            return;
        }
        confirm=dialog(context).setTitle(word("내비 전체에 적용할까요?","Apply to the whole display?"))
            .setMessage(word("순정 화면 밝기를 수동으로 전환합니다. 내 앱을 닫거나 내비를 다시 켜도 모든 화면에 적용됩니다.\n\n서울 기준 일출·일몰 추정 시각과 순정 조명 신호를 사용합니다. ‘순정 설정’을 누르면 원래 밝기 모드로 돌아갑니다.",
                "This switches the head unit to manual brightness for all apps, even after a restart. It uses estimated sunrise and sunset in Seoul and the car’s illumination signal. Select Factory settings to restore the original mode."))
            .setNegativeButton(word("취소","Cancel"),null)
            .setPositiveButton(word("적용","Apply"),new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface dialog,int which){BrightnessService.choose(context,true);}
            }).show();
    }

    private void addRow(LinearLayout content,final int index){
        LinearLayout row=rows[index]=new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(18,0,12,0);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,62);
        params.bottomMargin=6;
        content.addView(row,params);
        row.addView(label(context,names[index],18,TXT,true),new LinearLayout.LayoutParams(165,-2));
        final SeekBar slider=new SeekBar(context);
        slider.setContentDescription(names[index]);
        slider.setMax(BrightnessProfiles.MAX-BrightnessProfiles.MIN);
        slider.setProgress(BrightnessService.value(context,index)-BrightnessProfiles.MIN);
        final TextView number=label(context,String.valueOf(slider.getProgress()+BrightnessProfiles.MIN),23,ICE,true);
        number.setGravity(Gravity.CENTER);
        TextView less=button(context,"−"),more=button(context,"+");
        less.setContentDescription(names[index]+word(" 낮추기"," decrease"));
        more.setContentDescription(names[index]+word(" 높이기"," increase"));
        row.addView(less,new LinearLayout.LayoutParams(60,50));
        row.addView(slider,cell(56,0,0));
        row.addView(more,new LinearLayout.LayoutParams(60,50));
        row.addView(number,new LinearLayout.LayoutParams(76,-2));
        tap(less,new Runnable(){public void run(){slider.incrementProgressBy(-1);}});
        tap(more,new Runnable(){public void run(){slider.incrementProgressBy(1);}});
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            private boolean dragging;
            public void onStartTrackingTouch(SeekBar bar){dragging=true;}
            public void onProgressChanged(SeekBar bar,int progress,boolean user){
                number.setText(String.valueOf(progress+BrightnessProfiles.MIN));
                if(!dragging)BrightnessService.adjust(context,index,progress+BrightnessProfiles.MIN);
            }
            public void onStopTrackingTouch(SeekBar bar){
                dragging=false;
                BrightnessService.adjust(context,index,bar.getProgress()+BrightnessProfiles.MIN);
            }
        });
    }

    private static String time(int minute){return String.format(Locale.US,"%02d:%02d",minute/60,minute%60);}
    private void select(TextView view,boolean selected){
        view.setSelected(selected);
        view.setTextColor(selected?BG:TXT);
        view.setBackgroundDrawable(look(selected?ICE:CARD,selected?ICE:LINE,11));
    }

    public void run(){
        boolean enabled=BrightnessService.enabled(context),pending=BrightnessService.pending(context);
        select(stock,!enabled&&!pending);
        select(custom,enabled);
        custom.setEnabled(!pending);
        stock.setText(pending?word("순정 복원 재시도","Retry restore"):word("순정 설정","Factory settings"));
        int active=BrightnessService.profile;
        for(int i=0;i<rows.length;i++)rows[i].setBackgroundDrawable(shape(i==active?0xff103238:CARD,i==active?ON:LINE,12));
        status.setTextColor(RED);
        switch(BrightnessService.status){
            case ACTIVE:
                status.setTextColor(ON);
                status.setText(word("내비 전체 적용 중","System display")+"   ·   "+names[active]+"   "+BrightnessService.level);
                break;
            case UNAVAILABLE:
                status.setText(word("순정 밝기 신호를 확인할 수 없습니다. 상황별 밝기를 눌러 다시 시도하세요.","Display unavailable. Tap Three brightness levels to retry."));
                break;
            case FAILED:
                status.setText(word("밝기를 적용하지 못해 원래 모드로 돌아갔습니다.","Could not apply brightness. Original mode restored."));
                break;
            case RESTORE_FAILED:
                status.setText(word("복원 실패 · 재시도하거나 순정 설정 → 디스플레이에서 밝기를 확인하세요.","Restore failed. Retry or check Settings → Display on the head unit."));
                break;
            case OVERRIDDEN:
                status.setTextColor(ICE);
                status.setText(word("순정 화면 밝기가 변경되어 상황별 밝기를 껐습니다.","Factory brightness changed. Custom levels are off."));
                break;
            default:
                status.setTextColor(ICE);
                status.setText(word("순정 설정 사용 중   ·   아래 값을 미리 조절한 뒤 상황별 밝기를 켜세요.","Factory settings active. Adjust levels below, then select Three brightness levels."));
        }
        int month=Calendar.getInstance().get(Calendar.MONTH)+1;
        String hours=time(DayPhase.sunrise(month))+" – "+time(DayPhase.sunset(month));
        schedule.setText(word("이달의 낮   "+hours+"   ·   서울 일출·일몰 추정 시각\n낮에는 미등 신호에 따라 전환하고, 야간에는 미등과 관계없이 야간 밝기를 사용합니다.",
            "Daytime   "+hours+"   ·   Estimated sunrise and sunset in Seoul\nLights select the daytime level. Night brightness applies regardless of the lights."));
    }
    void stop(){
        BrightnessService.unobserve(this);
        if(confirm!=null)confirm.dismiss();
    }
}
