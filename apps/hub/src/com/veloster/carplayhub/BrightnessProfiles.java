package com.veloster.carplayhub;

import com.veloster.vehicle.DayPhase;
import java.util.Calendar;

/** System display levels, independent of any dashboard window. All levels are OEM manual units. */
final class BrightnessProfiles {
    static final int DAY=0, LIGHTS=1, NIGHT=2, MANUAL=3;
    static final int MIN=10, MAX=100;
    static final int[] DEFAULTS={80,55,30};

    static int clamp(int level){return Math.max(MIN,Math.min(MAX,level));}

    static int select(int month,int minute,boolean daylightSignal){
        if(minute<DayPhase.sunrise(month)||minute>=DayPhase.sunset(month))return NIGHT;
        // The stock illumination setup selects its day setting when the signal is true.
        return daylightSignal?DAY:LIGHTS;
    }

    /** Schedule one transition, including tomorrow's possibly different month. */
    static long nextChange(Calendar now){
        Calendar next=(Calendar)now.clone();
        int month=now.get(Calendar.MONTH)+1,minute=now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE);
        int target;
        if(minute<DayPhase.sunrise(month))target=DayPhase.sunrise(month);
        else if(minute<DayPhase.sunset(month))target=DayPhase.sunset(month);
        else{
            next.add(Calendar.DATE,1);
            target=DayPhase.sunrise(next.get(Calendar.MONTH)+1);
        }
        next.set(Calendar.HOUR_OF_DAY,target/60);
        next.set(Calendar.MINUTE,target%60);
        next.set(Calendar.SECOND,0);
        next.set(Calendar.MILLISECOND,0);
        return next.getTimeInMillis()-now.getTimeInMillis();
    }

    interface Display {
        int mode();
        int minimum();
        int level();
        boolean daylight();
        void setMode(int mode);
        void setLevel(int value);
        void close();
    }

    interface Backup {
        boolean save(int mode,int level);
    }

    enum Result { APPLIED, OVERRIDDEN, UNAVAILABLE, FAILED }
    private int lastApplied=-1;
    int active=-1;

    Result apply(Display display,Backup backup,Calendar now,int[] levels){
        int mode=display.mode(),minimum=display.minimum(),current=display.level();
        if(mode<0||mode>MANUAL||minimum<0||minimum>=MAX||current<0)return Result.UNAVAILABLE;
        // A change made in the stock settings takes precedence over a running profile.
        if(lastApplied>=0&&(mode!=MANUAL||current!=lastApplied))return Result.OVERRIDDEN;
        int profile=select(now.get(Calendar.MONTH)+1,now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE),
                           display.daylight());
        int target=Math.max(minimum,clamp(levels[profile]));
        if(backup!=null){
            // Auto mode can report 500 for an unused manual value. Never replay this sentinel.
            boolean valid=current>=Math.max(minimum,MIN)&&current<=MAX;
            if(mode==MANUAL&&!valid)return Result.UNAVAILABLE;
            if(!backup.save(mode,valid?current:-1))return Result.FAILED;
        }
        if(mode!=MANUAL){
            display.setMode(MANUAL);
            if(display.mode()!=MANUAL)return Result.FAILED;
        }
        if(mode!=MANUAL||current!=target){
            // A rejected/partial write is not an external override. Allow rollback to the backup.
            lastApplied=-1;
            display.setLevel(target);
        }
        if(display.mode()!=MANUAL||display.level()!=target)return Result.FAILED;
        active=profile;
        lastApplied=target;
        return Result.APPLIED;
    }

    /** Leave the OEM day/night adjustments untouched. A different stock mode wins even on exit. */
    boolean restore(Display display,int originalMode,int originalLevel){
        int mode=display.mode();
        if(mode<0||mode>MANUAL||originalMode<0||originalMode>MANUAL)return false;
        if(mode!=MANUAL)return true;
        int current=display.level();
        if(lastApplied>=0&&current>=MIN&&current<=MAX&&current!=lastApplied)return true;
        try{
            if(originalLevel>=MIN&&originalLevel<=MAX&&current!=originalLevel){
                int min=display.minimum();
                if(min>=0&&min<=originalLevel)display.setLevel(originalLevel);
            }
        }finally{
            // Returning to an automatic mode matters even if manual-level restoration failed.
            if(originalMode!=MANUAL)display.setMode(originalMode);
        }
        if(originalMode==MANUAL)return originalLevel>=MIN&&originalLevel<=MAX&&display.level()==originalLevel;
        return display.mode()==originalMode;
    }

    int level(){return lastApplied;}
}
