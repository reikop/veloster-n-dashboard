package com.veloster.vehicle;

import java.util.Arrays;

public final class TaxiResumeTest {
    private static void same(TaxiMeter a,TaxiMeter b) {
        assert b!=null&&Arrays.equals(a.snapshot(),b.snapshot());
        assert a.state()==b.state()&&a.region()==b.region()&&a.area().equals(b.area());
        assert a.distanceKm()==b.distanceKm()&&a.elapsedMs()==b.elapsedMs();
        int selected=a.region();
        for(int region=0;region<2;region++){
            a.setRegion(region);b.setRegion(region);
            assert a.fare()==b.fare()&&a.slowMs()==b.slowMs()&&a.steps()==b.steps();
            assert a.baseCharged()==b.baseCharged()&&a.stepsCharged()==b.stepsCharged();
            assert a.toNextStepM(23)==b.toNextStepM(23)&&a.rate(12)==b.rate(12);
        }
        a.setRegion(selected);b.setRegion(selected);
    }

    public static void main(String[] args){
        TaxiMeter live=new TaxiMeter();
        live.place(7,"부산");
        live.toggleOutOfCity();
        live.setRegion(TaxiMeter.JAPAN);
        live.toggleOutOfCity();
        live.start(23,1000);
        for(int i=0;i<181;i++)live.update(i%4==0?0:83,1000,23);
        TaxiMeter resumed=TaxiMeter.restore(live.snapshot());
        same(live,resumed);
        assert !resumed.located()&&resumed.startWall()==1000;
        // A later tariff hour must not reprice the base or a charged step.
        for(int i=0;i<1600;i++){
            float kmh=i%3==0?5:61;
            live.update(kmh,100,12);resumed.update(kmh,100,12);
            if(i%31==0)same(live,resumed);
        }
        same(live,resumed);
        resumed.setRegion(TaxiMeter.KOREA);
        resumed.toggleOutOfCity();
        resumed.place(9,"서울");resumed.place(9,"서울");
        assert !resumed.autoOutside();
        resumed=TaxiMeter.restore(resumed.snapshot());
        resumed.place(9,"서울");resumed.place(9,"서울");
        assert !resumed.autoOutside();
        resumed.place(9,"서울");
        assert resumed.autoOutside()&&resumed.area().equals("부산");
        resumed=TaxiMeter.restore(resumed.snapshot());
        assert resumed.autoOutside()&&!resumed.located();
        resumed.stop(900000);
        TaxiMeter paid=TaxiMeter.restore(resumed.snapshot());
        same(resumed,paid);
        assert paid.endWall()==900000&&paid.receiptNo()==1&&!paid.autoStart(20,12);
        assert !paid.autoStart(0,12);
        paid=TaxiMeter.restore(paid.snapshot());
        assert paid.autoStart(20,12);
        paid.reset();
        TaxiMeter empty=TaxiMeter.restore(paid.snapshot());
        assert empty.state()==TaxiMeter.VACANT&&empty.fare()==0&&!empty.autoStart(30,12);
        empty.cycleAvailability();
        same(empty,TaxiMeter.restore(empty.snapshot()));
        empty.cycleAvailability();
        TaxiMeter off=TaxiMeter.restore(empty.snapshot());
        assert off.state()==TaxiMeter.OFF_DUTY&&!off.autoStart(50,12);
        byte[] bytes=live.snapshot();
        for(int i=0;i<bytes.length;i++)assert TaxiMeter.restore(Arrays.copyOf(bytes,i))==null;
        assert TaxiMeter.restore(Arrays.copyOf(bytes,bytes.length+1))==null;
        bytes[0]=0;
        assert TaxiMeter.restore(bytes)==null;
        System.out.println("PASS taxi resume: KR/JP step continuity, origin, receipts, manual states and invalid snapshots");
    }
}
