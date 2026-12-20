package com.veloster.vehicle;

import java.util.ArrayList;
import java.util.List;

/** 기록 → 분석: each finished lap leaves a trace (distance against time, then the channels) and trap speeds. */
public final class CircuitTraceTest {
    public static void main(String[] a){
        final List<String> traces=new ArrayList<String>(),lines=new ArrayList<String>();
        LapLog.attach(new LapLog.Sink(){public void add(String line,String name,String trace){lines.add(line);traces.add(name+"\n"+trace);}});
        CircuitSession s=new CircuitSession();
        s.choose(0);
        int steps=120;
        double step=s.trackPath.length/steps;
        long t=10000;
        s.speed(100);
        CircuitSessionTest.fix(s,-step/2,t);
        CircuitSessionTest.fix(s,step/2,t+=1000);
        s.channels(t-5000,100,50,0,0.1f);   // before the lap: not kept
        for(int n=1;n<=2;n++)for(int i=1;i<=steps;i++){
            // the channels at 20 Hz between fixes (only every 100 ms is kept)
            for(int k=0;k<20;k++)s.channels(t+k*50,100+n,60,k%10==0?20:0,0.5f);
            s.speed(n==1?120:130);
            CircuitSessionTest.fix(s,(i+.5)*step,t+=1000);
        }
        assert traces.size()==2:traces.size();
        String[] p=traces.get(1).split("\n");
        assert p[0].matches("\\d+-[a-z_]+-L2"):p[0];
        assert p[1].matches("VNLAP1 [a-z_]+ 2 \\d+ (est|map|ac1):\\d+,\\d+ \\d+ [rf]"):p[1];
        String[] fixes=p[2].substring(2).split(";");
        double last=-1;
        for(String f:fixes){double d=Double.parseDouble(f.split(",")[1]);assert d>=last:"distance only grows";last=d;}
        assert fixes.length>=steps-2:fixes.length;
        assert Math.abs(last-s.trackPath.length)<1:"ends at the line: "+last;
        String[] ch=p[3].substring(2).split(";");
        long lapMs=Long.parseLong(p[1].split(" ")[3]);
        assert ch.length>=lapMs/100-3&&ch.length<=lapMs/100+2:"10 a second: "+ch.length+" in "+lapMs;
        for(String c:ch){String[] v=c.split(",");assert v.length==5;long ms=Long.parseLong(v[0]);assert ms>=0&&ms<=lapMs;assert v[1].equals("102.0")||v[1].equals("101.0"):c;}
        // trap speeds: at the S1 / S2 lines and the finish, in the CSV and the session's rows
        String[] csv=lines.get(1).split(",");
        assert csv[8].equals("130")&&csv[9].equals("130")&&csv[10].equals("130"):lines.get(1);
        assert csv[11].equals(p[0]):"the CSV names its trace";
        assert s.json(t).contains("[2, "):s.json(t);
        LapLog.attach(null);
        System.out.println("PASS lap trace: distance against time, channels at 10 Hz inside the lap, trap speeds at the lines");
    }
}
