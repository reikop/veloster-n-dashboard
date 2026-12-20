package com.veloster.vehicle;

/** The graph covers twelve seconds. Shift summaries follow the entire timed run. */
final class DragTrace {
    static final int WINDOW_MS=12000, STEP_MS=50, POINTS=WINDOW_MS/STEP_MS+1;
    private static final int MAX_CHANGES=24;
    final float[] speed=new float[POINTS],rpm=new float[POINTS];
    final int[] time=new int[POINTS],changeTime=new int[MAX_CHANGES];
    final String[] change=new String[MAX_CHANGES],detail=new String[MAX_CHANGES];
    int size,changes;
    float top=140;
    private int shiftCount,previousGear,lastGearAt,lastRpm=-1,lastRpmAt;
    private int launch=-1,peak=-1,topSpeed;
    private final int[] shifts=new int[6*MAX_CHANGES];

    void reset(){
        size=changes=shiftCount=previousGear=0;
        top=140;launch=peak=lastRpm=-1;topSpeed=0;
    }

    void record(long elapsed,float kmh,float revs,Telemetry.Sample gear){
        record(elapsed,kmh,revs,gear,0);
    }
    void record(long elapsed,float kmh,float revs,Telemetry.Sample gear,long rpmAge){
        if(elapsed<0||elapsed>20000)return;
        int ms=(int)elapsed;
        if(ms<=WINDOW_MS){
            // Keep the most recent observation in each bucket. Never bridge a missing RPM sample with zero.
            int at=size-1;
            if(at<0||ms/STEP_MS!=time[at]/STEP_MS)at=size++;
            time[at]=ms;
            speed[at]=kmh;
            rpm[at]=revs;
            if(kmh>top)top+=20*(float)Math.ceil((kmh-top)/20);
        }
        int rpm=Float.isNaN(revs)||rpmAge>500||revs<0||revs>16000?-1:Math.round(revs);
        int sampleAt=rpm<0?-1:ms-(int)rpmAge;
        if(ms<=250&&launch<0&&sampleAt>=-250)launch=rpm;
        peak=Math.max(peak,rpm);topSpeed=Math.max(topSpeed,Math.round(kmh));
        // Neutral during a manual shift is not a change. Time the new forward gear from its
        // packet timestamp, independently of chart sampling and of the advisory shift light.
        if(!gear.valid||gear.ageMs>500||gear.value<1||gear.value>6)return;
        int g=(int)gear.value,received=Math.max(0,ms-(int)gear.ageMs);
        if(previousGear!=0&&previousGear!=g&&received>lastGearAt&&received-lastGearAt<=1500&&shiftCount<MAX_CHANGES){
            int at=shiftCount++*6;
            shifts[at]=previousGear;shifts[at+1]=g;shifts[at+2]=received;
            shifts[at+3]=Math.round(kmh);
            shifts[at+4]=lastRpmAt<received&&received-lastRpmAt<=1000?lastRpm:-1;
            shifts[at+5]=-1;
            if(received<=WINDOW_MS){
                changeTime[changes]=received;
                change[changes]=previousGear+"→"+g;
                detail[changes]=change[changes]+"  "+Fmt.f("%.2f s",received/1000.0);
                changes++;
            }
        }
        if(g!=previousGear)lastRpm=-1;
        if(rpm>=0){
            int i=(shiftCount-1)*6;
            if(i>=0&&shifts[i+5]<0&&shifts[i+1]==g&&sampleAt>=shifts[i+2]&&sampleAt-shifts[i+2]<=500)
                shifts[i+5]=rpm;
            lastRpm=rpm;lastRpmAt=sampleAt;
        }
        previousGear=g;
        lastGearAt=received;
    }

    // Fixed-width groups: five results, launch RPM, peak RPM, peak speed, then
    // [from, to, elapsed ms, speed km/h, last old-gear RPM, first new-gear RPM].
    String summary(int[] values){
        int count=Math.min(shiftCount,8);
        int[] row=new int[8+6*count];
        System.arraycopy(values,0,row,0,5);
        row[5]=launch;row[6]=peak;row[7]=topSpeed;
        System.arraycopy(shifts,0,row,8,count*6);
        return DriveBoard.csv(row);
    }
}
