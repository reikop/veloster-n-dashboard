package com.veloster.vehicle;

public final class DashMotionTest {
    public static void main(String[] args){
        DashMotion m=new DashMotion();
        m.select(0,92,100,1000);
        assert m.left()==92&&!m.active(1000);
        m.select(1,198,72,1001);
        assert m.left()==92&&m.active(1001);
        m.select(1,198,72,1090);
        assert m.left()>92&&m.left()<198&&m.width()>72&&m.width()<100;
        float x=m.left();
        m.select(2,276,84,1091);
        assert m.left()==x;
        m.select(2,276,84,1400);
        assert m.left()==276&&!m.active(1400);
        assert m.gauge(0,.2f,1500)==.2f;
        assert m.gauge(0,.8f,1600)==.2f;
        float f=m.gauge(0,.8f,1640);
        assert f>.2f&&f<.8f&&m.active(1640);
        assert m.gauge(0,.3f,1640)==f;
        assert Float.isNaN(m.gauge(0,Float.NaN,1650));
        assert m.gauge(0,.9f,1660)==.9f;
        assert !m.active(1800);
        m.select(0,92,100,2000);
        assert m.gauge(0,.1f,2001)==.1f;
        assert !m.advance(0,2100)&&m.phase()==1;
        m.enter(1);
        assert !m.advance(0,3200)&&m.entering(1);
        assert m.advance(1,6200)&&m.phase()==0; // waiting for the first drawable frame takes no time off the effect
        m.select(1,198,72,6200);
        m.select(1,198,72,6500);
        assert m.advance(1,6200+DashMotion.ENTRY_MS/2)&&m.phase()==.5f;
        m.enter(0);
        assert !m.advance(1,6800)&&m.advance(0,6800)&&m.phase()==0;
        assert m.advance(0,6800+DashMotion.ENTRY_MS-1);
        assert !m.advance(0,6800+DashMotion.ENTRY_MS)&&m.phase()==1&&!m.entering(0);
        m.enter(2);
        m.cancelEntry();
        assert !m.advance(2,8000)&&m.phase()==1;
        m.enter(DashboardPage.TAXI);
        assert m.advance(DashboardPage.TAXI,9000)&&m.phase()==0;
        assert m.advance(DashboardPage.TAXI,9000+DashMotion.TAXI_ENTRY_MS/2)&&m.phase()==.5f;
        assert !m.advance(DashboardPage.TAXI,9000+DashMotion.TAXI_ENTRY_MS)&&m.phase()==1;
        assert DashMotion.sweep(0)==0&&DashMotion.sweep(.54f)==1&&DashMotion.sweep(1)==0;
        assert DashMotion.sweep(.27f)<DashMotion.sweep(.4f)&&DashMotion.sweep(.77f)>DashMotion.sweep(.96f);
        assert DashMotion.remaining(.1f,.2f,.3f)==1&&DashMotion.remaining(.6f,.2f,.3f)==0;
        OverviewLayout layout=new OverviewLayout();
        boolean[] seen=new boolean[Telemetry.LABELS.length];
        assert layout.count()==20&&layout.hit(127,43)==-1&&layout.hit(202,95)==-1;
        for(int n=0;n<layout.count();n++){
            int i=layout.signalAt(n),style=layout.style(i);
            assert !seen[i];seen[i]=true;
            float l=layout.left(i),t=layout.top(i),r=l+layout.width(i),b=t+layout.height(i);
            assert l>=0&&t>=52&&r<=800&&b<=480;
            assert layout.hit(l,t)==i&&layout.hit(r-1,b-1)==i&&layout.hit(l,b-1)==i&&layout.hit(r-1,t)==i;
            layout.cycle(i);assert (layout.style(i)==style)==layout.grouped(i);
            layout.cycle(i);layout.cycle(i);assert layout.style(i)==style;
        }
        System.out.println("PASS: page entrances, tab and gauge motion, unknown readings and all 20 overview touch targets");
    }
}
