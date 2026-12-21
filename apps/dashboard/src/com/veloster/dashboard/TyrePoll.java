package com.veloster.dashboard;

import com.veloster.vehicle.Telemetry;

/** One outstanding read at a time. No fallback requests, session changes or retries in a burst. */
final class TyrePoll {
    private final Telemetry data;
    private final long session;
    private long next,deadline;
    private int failures;
    private boolean micom=true,system=true;

    TyrePoll(Telemetry data,long session,long now){
        this.data=data;
        this.session=session;
        next=now+5000;
    }
    synchronized boolean active(){
        return session>=0&&data.tyreSession()==session&&failures<3;
    }
    synchronized void ready(boolean isMicom,boolean ready,long now){
        if(isMicom)micom=ready;else system=ready;
        deadline=0;
        next=Math.max(next,now+5000);
    }
    synchronized boolean due(long now){
        if(deadline!=0&&now>=deadline)miss(now);
        if(!active()||!system||!micom||deadline!=0||now<next||!data.hasTyrePressure(now))return false;
        deadline=now+2500;
        return true;
    }
    private void miss(long now){
        deadline=0;
        failures++;
        next=now+30000;
    }
    synchronized void receive(int device,byte[] packet,long now){
        if(!active()||packet==null||packet.length==0)return;
        if(device==0x30&&deadline!=0&&now<deadline){
            if(data.tyreReply(session,packet,now)){
                deadline=0;
                failures=0;
                next=now+10000;
                return;
            }
            if(packet.length==3&&packet[0]==0x7f&&packet[1]==0x22){
                if((packet[2]&255)!=0x78)miss(now);
                return;
            }
        }
        // Give other diagnostic traffic priority over the next poll.
        next=Math.max(next,now+10000);
    }
}
