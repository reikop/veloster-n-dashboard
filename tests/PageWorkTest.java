package com.veloster.vehicle;

/** A transient tab is not a saved favourite. Only consumers should accumulate telemetry. */
public final class PageWorkTest {
    public static void main(String[] args){
        int[] order={DashboardPage.GAUGES,DashboardPage.TAXI,DashboardPage.ECO};
        DashboardPage.configure(order,0,1);
        DashboardPage.setCurrent(DashboardPage.TAXI);
        assert DashboardPage.tabs().length==2;
        assert DashboardPage.pinnedMask()==1<<DashboardPage.GAUGES;
        assert DashboardPage.startup(DashboardPage.TAXI)==DashboardPage.GAUGES;
        DashboardPage.configure(order,1<<DashboardPage.TAXI,3);
        assert !DashboardPage.pinned(DashboardPage.TAXI);
        assert DashboardPage.startup(DashboardPage.ECO)==DashboardPage.ECO;
        DashboardPage.configure(order,1<<DashboardPage.GAUGES,1);
        assert DashboardPage.pinnedMask()==0;
        assert DashboardPage.startup(DashboardPage.TAXI)==DashboardPage.PICKER;
        DashboardPage.setCurrent(DashboardPage.PICKER);
        assert DashboardPage.tabs().length==0;
        assert !DashboardPage.pinned(DashboardPage.PICKER);
        DashboardPage.configure(order,0,2);
        assert DashboardPage.pinned(DashboardPage.TAXI);

        Telemetry d=new Telemetry(false);
        byte[] g=new byte[8];
        for(int k=0;k<=1500;k++){d.speed(40,k*250);d.gforce(g,k*250);}
        assert d.sample(7,375000).seen;
        assert d.history(7,375000,300000).size()==0;
        assert d.history(11,375000,300000).size()==0;
        d.recording(true,false,false,false);
        for(int k=0;k<=1500;k++)d.gforce(g,400000+k*250);
        assert d.history(11,775000,300000).size()==1201;
        d.recording(false,false,true,false);
        Telemetry.Series shortG=d.history(11,775000,300000);
        assert shortG.size()==17&&shortG.times[0]==771000&&shortG.times[16]==775000;
        d.recording(true,false,true,false);
        assert d.history(11,775000,300000).size()==17;
        d.recording(false,false,true,false);
        for(int k=0;k<=50;k++)d.gforce(g,800000+k*250);
        assert d.history(12,812500,300000).size()==17;
        d.recording(false,true,false,false);
        for(int k=0;k<=50;k++)d.gforce(g,900000+k*250);
        assert d.history(11,912500,300000).size()==9;
        d.recording(false,false,false,false);
        assert d.history(11,912500,300000).size()==0;
        assert d.sample(11,912500).valid;
        d.clear();d.restartSamples();

        MediaState m=new MediaState(false);
        m.update(1,true,"A",false,"",false,0,false,0,false,10);
        assert m.snapshot(10).recent.length==0;
        m.recentEnabled(true);
        assert m.snapshot(10).recent.length==1;
        m.update(1,true,"B",false,"",false,0,false,0,false,20);
        assert m.snapshot(20).recent.length==2;
        m.recentEnabled(false);
        assert m.snapshot(20).recent.length==0&&m.snapshot(20).title.equals("B");

        m.releaseTracks();
        assert m.snapshot(20).title.isEmpty();

        DriveStats s=new DriveStats();
        s.collect(false,false,false);
        assert !s.needsAcceleration()&&!s.needsRpm()&&!s.needsCooling()&&!s.needsPedal();
        s.collect(false,false,true);
        assert s.needsAcceleration()&&!s.needsRpm()&&!s.needsCooling()&&s.needsPedal();
        for(int k=0;k<100;k++)s.update(k*80,k*2,k*80,2000,0,0,0,k*80,60,0);
        assert Float.isNaN(s.last[0])&&!s.warmUp&&s.trailCount()>0;
        s.collect(true,false,false);
        for(int k=0;k<100;k++)s.update(9000+k*80,k*2,9000+k*80,2000,0,0,0,9000+k*80,60,0);
        assert !Float.isNaN(s.last[0])&&s.trailCount()==0;
        s.collect(false,false,true);
        assert !s.running[0]&&Float.isNaN(s.last[0]);

        CircuitSession session=new CircuitSession();
        session.choose(0);
        assert session.track!=null;
        session.deactivate();
        assert session.circuit==-1&&session.track==null&&session.trackPath==null;
        System.out.println("PASS: saved favourites, transient tabs, history limits, records, recent music and circuit teardown");
    }
}
