package com.veloster.dashboard;

import com.veloster.vehicle.Telemetry;

/** Narrow allow-list. No identity, GPS, phone/media info, storage or commands. */
final class Readings {
    static final int[] SIGNALS={7, 0, 8, Telemetry.BOOST, 1, 2, 9};
    final Telemetry data;
    Readings(Telemetry data){this.data=data;}

    String navState(long now){
        synchronized(data){
            Telemetry.Sample speed=data.sample(7,now);
            if(data.rearCamera())return "MOVING";
            if(!speed.valid||speed.ageMs<0||speed.ageMs>=2500)return "WAIT";
            return speed.value==0?"READY":"MOVING";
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
        StringBuilder b=new StringBuilder("[");
        synchronized(data) {
            for(int i=0;i<SIGNALS.length;i++) {
                if(i!=0)b.append(',');
                Telemetry.Sample s=data.sample(SIGNALS[i],now);
                long ttl=i==4||i==5 ? 15000 : 2000;
                if(!s.valid || s.ageMs>=ttl || Float.isNaN(s.value) || Float.isInfinite(s.value)) b.append("null");
                else if(i==3)b.append(Math.round(s.value*100)/100f);
                else b.append(Math.round(s.value));
            }
        }
        return b.append("]\n").toString();
    }
}
