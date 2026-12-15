package com.veloster.dashboard;

/** A profile callback can precede the kernel device and its DHCP lease. Time each separately. */
final class DriveLoop {
    enum State { NO_IGNITION, OFF, BLUETOOTH, PAIRING, OTHER_PHONE, BACKOFF, CONNECT, WAIT, ADDRESS, ONLINE, TIMEOUT }
    private long retryAt,deadline,lastSleep=-1;
    private int failures,phase;
    boolean owned;
    boolean resumed(long elapsed,long uptime){
        long sleep=elapsed-uptime;
        boolean wake=lastSleep>=0&&sleep-lastSleep>3000;
        lastSleep=sleep;
        if(wake){boolean keep=owned;reset();owned=keep;}
        return wake;
    }
    long delay(long now){return Math.max(0,retryAt-now);}
    long remaining(long now){return Math.max(0,deadline-now);}
    void attempt(long now,boolean initiated){
        owned=initiated;phase=1;deadline=now+15000;
    }
    void reset(){retryAt=deadline=0;failures=phase=0;owned=false;}
    void failed(long now){
        deadline=0;owned=false;phase=0;
        retryAt=now+Math.min(30000L,2000L<<Math.min(4,failures++));
    }
    boolean rejected(long now,boolean disconnected){return phase==1&&owned&&disconnected&&remaining(now)<=12000;}
    void wake(){retryAt=0;}
    static boolean repair(boolean requested,boolean online,boolean sharing,boolean updating,String failure){
        return requested&&online&&!sharing&&!updating&&"NETWORK".equals(failure);
    }
    State step(long now,int ignition,boolean bt,boolean paired,boolean other,boolean connected,boolean ip){
        return step(now,ignition,bt,paired,other,connected,ip,true);
    }
    State step(long now,int ignition,boolean bt,boolean paired,boolean other,boolean connected,boolean ip,boolean device){
        if(ignition<0)return State.NO_IGNITION;
        if(ignition==0)return State.OFF;
        if(!bt)return State.BLUETOOTH;
        if(!paired)return State.PAIRING;
        if(other)return State.OTHER_PHONE;
        // Never hide a recovered connection behind backoff.
        if(connected&&ip){
            deadline=retryAt=0;failures=phase=0;
            return State.ONLINE;
        }
        if(connected){
            if(!device&&now<retryAt)return State.BACKOFF;
            int next=device?3:2;
            if(phase!=next){phase=next;deadline=now+(device?18000:6000);}
            return now>=deadline?State.TIMEOUT:State.ADDRESS;
        }
        if(phase>=2){phase=0;deadline=0;}
        if(now<retryAt)return State.BACKOFF;
        if(deadline!=0)return now>=deadline?State.TIMEOUT:State.WAIT;
        return State.CONNECT;
    }
}
