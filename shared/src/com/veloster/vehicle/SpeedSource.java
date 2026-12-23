package com.veloster.vehicle;

/** Read-only choice of the application's road-speed input. Stored telemetry IDs remain unchanged. */
public final class SpeedSource {
    public static final int EXISTING=0,STOCK=1,REAR=2;
    public static final String PREF="speed_source";
    public static final String[] NAMES={"기존 방식","순정 차속","뒷바퀴 평균"};
    private static final long REAR_FRESH_MS=1500;
    public static int normalize(int mode){return mode>=EXISTING&&mode<=REAR?mode:EXISTING;}

    static Telemetry.Sample rear(Telemetry.Sample left,Telemetry.Sample right,boolean display){
        long age=Math.max(left.ageMs,right.ageMs);
        boolean seen=left.seen&&right.seen;
        boolean stale=age>=REAR_FRESH_MS;
        boolean ok=seen&&left.valid&&right.valid&&(display||!stale);
        float value=seen?(left.value+right.value)*.5f:0;
        return new Telemetry.Sample(value,ok,ok&&!stale&&(left.changed||right.changed),seen,stale,age);
    }
    static Telemetry.Sample select(int mode,boolean travel,Telemetry.Sample stock,
            Telemetry.Sample left,Telemetry.Sample right,boolean display){
        if(mode!=REAR&&!(mode==EXISTING&&travel))return stock;
        Telemetry.Sample rear=rear(left,right,display);
        if(rear.valid&&!rear.stale)return rear;
        if(stock.valid&&!stock.stale)return stock;
        if(display&&rear.valid)return rear;
        return stock;
    }
}
