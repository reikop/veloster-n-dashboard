package com.veloster.vehicle;

/** The first twelve seconds of one launch. Sampling is independent of the display refresh rate. */
final class DragTrace {
    static final int WINDOW_MS=12000, STEP_MS=50, POINTS=WINDOW_MS/STEP_MS+1;
    private static final int MAX_CHANGES=24;
    final float[] speed=new float[POINTS],rpm=new float[POINTS];
    final int[] time=new int[POINTS],changeTime=new int[MAX_CHANGES];
    final String[] change=new String[MAX_CHANGES],detail=new String[MAX_CHANGES];
    int size,changes;
    float top=140;
    private int previousGear,lastGearAt;

    void reset(){
        size=changes=previousGear=0;
        top=140;
    }

    void record(long elapsed,float kmh,float revs,Telemetry.Sample gear){
        if(elapsed<0||elapsed>WINDOW_MS)return;
        int ms=(int)elapsed;
        // Keep the most recent observation in each bucket. Never bridge a missing RPM sample with zero.
        int at=size-1;
        if(at<0||ms/STEP_MS!=time[at]/STEP_MS)at=size++;
        time[at]=ms;
        speed[at]=kmh;
        rpm[at]=revs;
        if(kmh>top)top+=20*(float)Math.ceil((kmh-top)/20);

        // Neutral during a manual shift is not a change. Time the new forward gear from its
        // packet timestamp, independently of chart sampling and of the advisory shift light.
        if(!gear.valid||gear.ageMs>500||gear.value<1||gear.value>6)return;
        int g=(int)gear.value,received=Math.max(0,ms-(int)gear.ageMs);
        if(previousGear!=0&&previousGear!=g&&received-lastGearAt<=1500&&changes<MAX_CHANGES){
            changeTime[changes]=received;
            change[changes]=previousGear+"→"+g;
            detail[changes]=change[changes]+"  "+Fmt.f("%.2f s",received/1000.0);
            changes++;
        }
        previousGear=g;
        lastGearAt=received;
    }
}
