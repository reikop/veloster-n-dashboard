package com.veloster.vehicle;

public final class DragTraceTest {
    private static Telemetry.Sample gear(int value,long age){
        return new Telemetry.Sample(value,value>=1&&value<=6,false,true,false,age);
    }

    public static void main(String[] args){
        DragTrace trace=new DragTrace();
        trace.reset();
        for(int ms=0;ms<=12000;ms+=10)
            trace.record(ms,ms/70f,3000,gear(ms<3160?1:ms<5900?2:3,0));
        assert trace.size==241&&trace.time[240]==12000&&trace.top>=171;
        assert trace.changes==2&&trace.changeTime[0]==3160&&trace.changeTime[1]==5900;
        assert trace.detail[0].equals("1→2  3.16 s");
        trace.record(12001,200,5250,gear(4,0));
        assert trace.changes==2&&trace.time[240]==12000;
        assert trace.summary(new int[5]).endsWith("3,4,12001,200,3000,5250");

        trace.reset();
        assert trace.size==0&&trace.changes==0&&trace.top==140;
        trace.record(0,1,2500,gear(1,80));
        trace.record(300,20,5000,gear(1,0));
        trace.record(500,27,Float.NaN,gear(0,0));
        trace.record(670,29,4000,gear(2,40));
        assert Float.isNaN(trace.rpm[2])&&trace.speed[2]==27;
        assert trace.changes==1&&trace.changeTime[0]==630;
        trace.record(700,30,3800,gear(2,0));
        trace.record(1200,44,4200,gear(3,550));
        assert trace.changes==1;
        trace.record(3000,75,4600,gear(4,0));
        assert trace.changes==1; // Cannot time any intervening shifts through a long gap.
        trace.record(3240,70,5300,gear(3,30));
        assert trace.changes==2&&trace.detail[1].equals("4→3  3.21 s");

        trace.reset();
        trace.record(0,4,2500,gear(2,0));
        assert trace.changes==0;
        trace.reset();
        trace.record(0,0,1980,gear(1,0),0);
        trace.record(1200,42,6350,gear(1,0),30);
        trace.record(1450,44,5200,gear(0,0),20);
        trace.record(1560,45,4600,gear(2,40),60);
        trace.record(1600,46,4200,gear(2,0),10);
        assert trace.summary(new int[5]).endsWith("1980,6350,46,1,2,1520,45,6350,4200");
        trace.reset();
        trace.record(0,0,Float.NaN,gear(1,0),0);
        trace.record(1100,20,Float.NaN,gear(2,0),0);
        assert trace.summary(new int[5]).endsWith("-1,-1,20,1,2,1100,20,-1,-1");
        System.out.println("PASS: drag speed, RPM, gear packet timestamps, neutral, gaps, reset and 12 s at 100 Hz");
    }
}
