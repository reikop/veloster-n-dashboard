package com.veloster.vehicle;

/** 옵티멀 (the best of each sector added up) and the speed against the best lap at the same point of the track. */
public final class CircuitOptimalTest {
    public static void main(String[] a){
        CircuitSession s=new CircuitSession();
        s.choose(0);
        int steps=120;
        double step=s.trackPath.length/steps;
        long t=10000;
        s.speed(100);
        CircuitSessionTest.fix(s,-step/2,t);
        CircuitSessionTest.fix(s,step/2,t+=1000);
        assert s.optimal()<0:"no sectors yet";
        // lap 1 at 100 km/h; lap 2 slower in the first part, faster after: its best sectors are not the best lap's
        for(int n=1;n<=2;n++)for(int i=1;i<=steps;i++){
            long dt=n==1?1000:i<=steps/2?1100:900;
            float v=n==1?100:i<=steps/2?90:110;
            s.speed(v);
            CircuitSessionTest.fix(s,(i+.5)*step,t+=dt);
            if(n==2&&i==10)assert s.lap.speedGap<-9&&s.lap.speedGap>-11:s.lap.speedGap;   // 90 against 100
            if(n==2&&i==100)assert s.lap.speedGap>9&&s.lap.speedGap<11:s.lap.speedGap;   // 110 against 100
        }
        String json=s.json(t);
        long sum=0;for(long ms:sectorBest(json))sum+=ms;
        assert s.optimal()==sum&&json.contains("\"optimal\":"+sum):json;
        assert s.optimal()<s.lap.best:"the optimal lap beats the best lap here: "+s.optimal()+" "+s.lap.best;
        assert json.contains("\"speedGap\":");
        s.choose(1);
        assert s.optimal()<0&&Float.isNaN(s.lap.speedGap):"a new circuit starts over";
        System.out.println("PASS optimal lap from sector bests, speed against the best lap at the same distance");
    }
    static long[] sectorBest(String json){
        String[] p=json.split("\"sectorBest\":\\[")[1].split("]")[0].split(", *");
        long[] out=new long[p.length];for(int i=0;i<p.length;i++)out[i]=Long.parseLong(p[i].trim());
        return out;
    }
}
