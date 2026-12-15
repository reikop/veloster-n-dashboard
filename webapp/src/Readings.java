package com.veloster.dashboard;

import com.veloster.vehicle.Telemetry;
import com.veloster.vehicle.ShiftGuide;

/** Narrow allow-list. No identity, GPS, phone/media info, storage or commands. */
final class Readings {
    // The first seven entries preserve the original order. Only the dashboard
    // picker signals are shared. Never append a new Telemetry field implicitly.
    static final int[] SIGNALS={7,0,8,Telemetry.BOOST,1,2,9,10,Telemetry.STEERING,11,12,
        Telemetry.AMBIENT,Telemetry.INTAKE,Telemetry.BAT_VOLTAGE,Telemetry.BAT_SOC,Telemetry.STEERING_SPEED,
        Telemetry.POWER,Telemetry.TORQUE,Telemetry.TPMS_FL,Telemetry.TPMS_FR,Telemetry.TPMS_RL,Telemetry.TPMS_RR,
        Telemetry.TCS,Telemetry.ESC,Telemetry.ABS,3,4,5,6};
    volatile int shiftTarget=ShiftGuide.DEFAULT;
    final Telemetry data;
    Readings(Telemetry data){this.data=data;}

    // A passenger can send a destination in motion. This does not authorize
    // settings, odometer, pairing or update operations.
    String destinationState(long now){return readiness(now,false);}
    String parkedState(long now){return readiness(now,true);}
    private String readiness(long now,boolean parkedOnly){
        synchronized(data){
            Telemetry.Sample speed=data.sample(7,now);
            if(data.rearCamera())return parkedOnly?"MOVING":"CAMERA";
            if(!speed.valid||speed.ageMs<0||speed.ageMs>=2500)return "WAIT";
            return parkedOnly&&speed.value!=0?"MOVING":"READY";
        }
    }
    boolean fresh(long now){
        for(int i=0;i<2;i++){
            Telemetry.Sample s=data.sample(SIGNALS[i],now);
            if(s.valid && s.ageMs<2000)return true;
        }
        return false;
    }

    String line(long now) {
        StringBuilder b=new StringBuilder(180).append('[');
        synchronized(data) {
            int target=shiftTarget;
            Telemetry.Sample speed=data.sample(7,now),rpm=data.sample(0,now),gear=data.sample(8,now);
            for(int i=0;i<SIGNALS.length;i++) {
                if(i!=0)b.append(',');
                int id=SIGNALS[i];
                Telemetry.Sample s=i==0?speed:i==1?rpm:i==2?gear:data.sample(id,now);
                boolean slow=id==1||id==2||id==Telemetry.AMBIENT||id==Telemetry.INTAKE||
                    (id>=Telemetry.TPMS_FL&&id<=Telemetry.TPMS_RR)||id==Telemetry.BAT_VOLTAGE||id==Telemetry.BAT_SOC;
                if(!s.valid||s.ageMs>=(slow?15000:2000)||Float.isNaN(s.value)||Float.isInfinite(s.value)){
                    b.append("null");continue;
                }
                float v=Telemetry.displayValue(id,s.value);
                if(id==Telemetry.BOOST||id==11||id==12||id==Telemetry.BAT_VOLTAGE)b.append(Math.round(v*100)/100f);
                else if(id==10||id==Telemetry.STEERING)b.append(Math.round(v*10)/10f);
                else b.append(Math.round(v));
            }
            ShiftGuide.Cue cue=ShiftGuide.evaluate(rpm,speed,gear,target);
            b.append(',').append(cue.leds).append(',').append(cue.shift?1:0).append(',').append(target);
        }
        return b.append("]\n").toString();
    }
}
