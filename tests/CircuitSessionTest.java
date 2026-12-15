package com.veloster.vehicle;

/** A 1 Hz synthetic drive on every bundled centreline, including both KIC layouts. */
public final class CircuitSessionTest {
    static int writes;
    static void fix(CircuitSession s,double along,long now){
        double[] origin=Circuits.start(s.circuit),p=s.trackPath.at(along);
        GpsFix.set(origin[0]+p[1]/110540,origin[1]+p[0]/(111320*Math.cos(Math.toRadians(origin[0]))),3);
        GpsFix.at=now;
        s.sync();s.sync(); // a dashboard frame after the GPS callback cannot count it twice
    }
    static void history(int c,boolean reverse){
        CircuitSession s=new CircuitSession();
        s.choose(c);
        int steps=120;
        double step=s.trackPath.length/steps*(reverse?-1:1);
        long t=10000;
        fix(s,-step/2,t);
        fix(s,step/2,t+=1000);
        int[] gates=c==1?CircuitSession.KIC_GATES:CircuitSession.VIRTUAL_GATES;
        assert s.lap.reverse()==reverse;
        for(int n=1;n<=7;n++){
            for(int i=1;i<=steps;i++){
                fix(s,(i+.5)*step,t+=1000+(n-1)*10);
                if(i==70){
                    assert s.lap.firstSplit()>0;
                    assert s.lap.secondSplit()<0;
                }
            }
            assert s.lap.laps==n:s.json(t);
            long[] sectors=s.lap.finishedSectors;
            assert sectors[0]+sectors[1]+sectors[2]==s.lap.last;
            if(n==1){
                assert Math.abs(sectors[0]-120000L*gates[0]/100000.0)<40:s.json(t);
                assert Math.abs(sectors[0]+sectors[1]-120000L*gates[1]/100000.0)<40:s.json(t);
            }
        }
        String json=s.json(t);
        assert json.contains("\"bestRow\":[1, 120000,"):json;
        String recent=json.substring(json.indexOf("\"recent\":"));
        assert recent.startsWith("\"recent\":[[7,")&&recent.contains(",[3,")&&!recent.contains(",[2,"):recent;
        assert s.lap.firstSplit()==-1&&s.lap.secondSplit()==-1;
        for(int i=1;i<=70;i++)fix(s,(i+.5)*step,t+=1000);
        assert s.lap.firstSplit()>0;
        fix(s,72*step,t+=6000);
        assert s.lap.firstSplit()<0&&s.lap.state()==CircuitLap.WAIT;
        assert s.json(t).contains("\"bestRow\":[1, 120000,");
        s.reset();
        fix(s,step,t+=1000);
        assert s.json(t).contains("\"bestRow\":null,\"recent\":[]");
    }
    private static void corners(int c,boolean reverse){
        CircuitSession s=new CircuitSession();
        s.choose(c);
        double length=s.trackPath.length;
        int[] edges=CornerPeaks.windows(Circuits.id(c));
        int[] peaks=new int[edges.length/2],previous=peaks.clone(),older=peaks.clone();
        java.util.Arrays.fill(previous,-1);java.util.Arrays.fill(older,-1);
        // The reference drive advances 25 m per fix. A brief negative spike
        // between fixes must survive even though the most recent value is low.
        double step=length/Math.ceil(length/25)*(reverse?-1:1);
        int steps=(int)Math.round(length/Math.abs(step));
        long t=10000;
        fix(s,-step/2,t);
        fix(s,step/2,t+=1000);
        for(int lap=1;lap<=3;lap++){
            java.util.Arrays.fill(peaks,-1);
            for(int n=0;n<steps;n++){
                for(int i=0;i<peaks.length;i++){
                    double center=(edges[i*2]+edges[i*2+1])/2.0;
                    double f=(reverse?length-center:center)/Math.abs(step)-n-.5;
                    if(f<0||f>=1)continue;
                    int g=75+i+lap*5;
                    s.lateral(-g/100f,t+Math.round(1000*f));
                    s.lateral(Float.NaN,t+Math.round(1000*f));
                    s.lateral(.1f,t+Math.round(1000*f));
                    peaks[i]=g;
                }
                if(n==steps-1){
                    for(int peak:peaks)assert peak>0;
                    String expected="\"cornerG\":["+java.util.Arrays.toString(peaks)+","+java.util.Arrays.toString(previous)+","+java.util.Arrays.toString(older)+"]";
                    assert s.json(t).contains(expected):c+" "+reverse+" "+expected+" "+s.json(t);
                }
                fix(s,(n+1.5)*step,t+=1000);
            }
            older=previous;previous=peaks.clone();
        }
        assert s.lap.laps==3;
        s.expire();assert !s.json(t).contains("cornerG");
        s.reset();fix(s,-step/2,t+=1000);fix(s,step/2,t+=1000);
        assert !s.json(t).contains(java.util.Arrays.toString(previous));
    }
    static void cornerBounds(){
        double[] o=Circuits.start(0);
        CornerPeaks g=new CornerPeaks("inje",new TrackPath(Circuits.outline(0,o[0],o[1])));
        g.fix(450,1000,false,false);
        g.sample(2f,1100); // straight
        g.sample(.73f,1750); // inside C01
        g.sample(Float.POSITIVE_INFINITY,1800);
        g.fix(500,2000,false,false);
        g.sample(-.98f,2180);g.sample(.25f,2200);
        g.fix(540,3000,false,false);
        g.sample(.83f,3900); // next bend, during the same fix interval
        g.fix(610,4000,false,false);
        assert g.json().startsWith(",\"cornerG\":[[98, 83,"):g.json();
        g.sample(1.21f,4300);g.fix(620,7100,false,false); // unreliable gap
        g.sample(1.31f,7400);g.fix(600,8100,false,false); // moving backwards
        g.sample(1.41f,8200);g.fix(1000,9100,false,false); // impossible jump
        assert g.json().startsWith(",\"cornerG\":[[98, 83, -1,"):g.json();
        g.interrupt();g.sample(1.61f,9400);g.fix(500,11000,false,false);
        assert g.json().startsWith(",\"cornerG\":[[-1, -1,");
        Telemetry data=new Telemetry();
        assert Float.isNaN(data.gforce(null,1000));
        byte[] b={(byte)0x99,0,0,0,(byte)0x80,0,0,0};
        assert data.gforce(b,1100)>.8f;
        b[2]=1;assert Float.isNaN(data.gforce(b,1120));
        b[2]=0;b[0]=b[1]=(byte)255;assert Float.isNaN(data.gforce(b,1140));
    }
    public static void main(String[] args){
        Records.store(new Records.Store(){
            public String get(String k){return "";}
            public void put(String k,String l){writes++;}
            public void clear(){}
        });
        for(int c=0;c<Circuits.count();c++){
            CircuitSession s=new CircuitSession();
            assert s.json(1).equals("{\"state\":\"wait\"}");
            s.choose(c);
            int steps=120,initial=writes;
            double step=s.trackPath.length/steps;
            long t=10000;
            fix(s,-step/2,t);
            assert s.json(t).contains("\"line\""):s.json(t);
            for(int i=0;i<=steps;i++){
                t+=1000;
                fix(s,(i+.5)*step,t);
                if(i==0)assert s.json(t).contains("\"timing\""):s.json(t);
                s.speed(i==0?192:120);
                if(i==steps/2)assert s.json(t).contains("\"position\":50417"):s.json(t);
            }
            String lap=s.json(t+200);
            assert lap.contains("\"index\":"+c+",")&&lap.contains("\"lap\":2,"):lap;
            assert lap.contains("\"last\":120000,")&&lap.contains("\"best\":120000,"):lap;
            assert lap.contains("\"lastTop\":192")&&lap.contains("\"top\":120,"):lap;
            assert !lap.contains("latitude")&&!lap.contains("longitude")&&!lap.contains("\"x\""):lap;
            fix(s,step*1.5,t+=1300);
            assert s.lap.gap>250&&s.lap.gap<350:s.json(t);
            assert writes==initial+1;
            assert s.json(t+5000).equals("{\"state\":\"lost\"}");
            fix(s,-step/2,t+=30000);
            assert s.lap.state()==CircuitLap.WAIT&&s.lap.last==120000;
            fix(s,step/2,t+=1000);
            assert s.lap.state()==CircuitLap.TIMING&&writes==initial+1;
            s.feed(37.5,127,t+=1000);
            assert s.json(t).equals("{\"state\":\"away\"}");
            assert s.lap.state()==CircuitLap.WAIT;
            s.reset();assert s.lap.laps==0;
        }
        for(int c=0;c<Circuits.count();c++)history(c,false);
        history(5,true);
        cornerBounds();
        for(int c=0;c<Circuits.count();c++)corners(c,false);
        corners(5,true);
        System.out.println("Corner peaks OK: 3 laps on all six layouts, reverse, bad data and GPS gaps");
        System.out.println("Sector timing OK: six circuits, reverse, GPS loss, five most recent plus separate best");
        CircuitSession auto=new CircuitSession();
        double[] start=Circuits.start(0);
        auto.feed(start[0],start[1],100);
        assert auto.circuit>=0&&auto.json(100).contains("\"line\"");
        System.out.println("CircuitSession OK: "+Circuits.count()+" tracks including GPS loss, timing, delta, shared records and privacy");
    }
}
