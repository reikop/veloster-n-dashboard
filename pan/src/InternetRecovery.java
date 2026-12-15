package com.veloster.dashboard;

/** Count distinct failed network probes, not the UI/connection loop ticks.
 * The budget survives a PAN service reconnect. A verified HTTPS reply clears it. */
final class InternetRecovery {
    private int failures,round;
    private long notBefore;
    void reset(){failures=round=0;notBefore=0;}
    void observed(boolean bothUnreachable){
        if(bothUnreachable)failures=Math.min(2,failures+1);
        else reset();
    }
    void pathLost(){failures=0;}
    boolean pending(){return failures>=2;}
    long remaining(long now){return Math.max(0,notBefore-now);}
    int quietSeconds(long now,boolean ready,boolean live,boolean updating){
        if(!pending()||!ready||live||updating||now<notBefore)return 0;
        int wait=round==0?5:15;
        failures=0;
        notBefore=now+(round==0?90000L:round==1?300000L:900000L);
        if(round<3)round++;
        return wait;
    }
}
