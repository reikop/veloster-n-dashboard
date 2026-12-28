package com.veloster.vehicle;

/** Pitch prediction shared by both engine renderers. Only the audio thread owns this state.
 * Live timestamps are elapsedRealtime milliseconds. Preview frames use the audio clock. */
final class RpmProjection {
    static final long GENERATED=-1;
    private static final int MAX_GAP_MS=200;
    private static final double MAX_RPM_PER_SECOND=5000,MAX_OFFSET=400;
    private final double rate;
    private long stamp=GENERATED;
    private double raw=Double.NaN,slope,age,interval; // slope in rpm/frame, times in audio frames

    RpmProjection(double rate){this.rate=rate;}

    /** Returns a sharp drop for the shift effect. Never predict through a drop or gear change. */
    boolean update(double rpm,boolean shift,long nowMs,long ageMs){
        if(!(rpm>300)){
            raw=Double.NaN;slope=0;age=0;
            return false;
        }
        boolean generated=nowMs==GENERATED;
        long at=generated?GENERATED:nowMs-ageMs;
        double elapsed=generated?age:(at-stamp)*rate/1000.0;
        age=generated?0:ageMs*rate/1000.0;
        // A held reading can span several writes. A NEW reading with the same value means
        // the engine has levelled out, so compute a zero slope even if pitch hasn't changed.
        if(!generated&&at==stamp&&rpm==raw){
            if(shift||ageMs>MAX_GAP_MS)slope=0;
            return false;
        }
        boolean continuous=!Double.isNaN(raw)&&generated==(stamp==GENERATED)
            &&elapsed>0&&elapsed<=MAX_GAP_MS*rate/1000.0&&ageMs<=MAX_GAP_MS;
        double change=continuous?(rpm-raw)/elapsed:0;
        boolean drop=change*rate < -MAX_RPM_PER_SECOND&&raw>3000;
        slope=shift||Math.abs(change)*rate>MAX_RPM_PER_SECOND?0:change;
        interval=continuous?elapsed:0;
        raw=rpm;stamp=at;
        return drop;
    }

    double target(double leadFrames,int offset){
        if(slope==0||leadFrames<=0)return raw;
        double delta=slope*(leadFrames+Math.min(age+offset,1.5*interval));
        return Math.max(300,raw+Math.max(-MAX_OFFSET,Math.min(MAX_OFFSET,delta)));
    }

    void advance(int frames){age+=frames;}
}
