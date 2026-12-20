package com.veloster.vehicle;

/** 내 코스: a recorded loop and a point-to-point course, kept as text, timed, and deleted again. */
public final class CustomCourseTest {
    static final double LAT=37.5,LON=127.0,KX=111320*Math.cos(Math.toRadians(LAT));
    static double[] at(double east,double north){return new double[]{LAT+north/110540,LON+east/KX};}
    static long t=System.nanoTime()/1000000;
    static void fix(CircuitSession s,double east,double north){
        double[] p=at(east,north);GpsFix.set(p[0],p[1],3);GpsFix.at=t;s.sync();t+=1000;
    }
    public static void main(String[] a){
        // encoding round trip
        int[] pts={3750000,12700000,3750010,12700020,3749990,12699970};
        int[] back=TaxiZones.polyline(CourseRecorder.encode(pts));
        assert java.util.Arrays.equals(pts,back):java.util.Arrays.toString(back);
        Circuits.setCustom("");
        int builtIn=Circuits.builtIn();
        CircuitSession s=new CircuitSession();
        // a 200 m x 100 m rectangle, driven at 20 m a second
        fix(s,0,0);
        assert s.startCourse();
        double[][] corners={{200,0},{200,100},{0,100},{0,0}};
        double x=0,y=0;
        for(double[] c:corners){
            while(Math.hypot(c[0]-x,c[1]-y)>1){double d=Math.min(20,Math.hypot(c[0]-x,c[1]-y));double k=d/Math.hypot(c[0]-x,c[1]-y);x+=(c[0]-x)*k;y+=(c[1]-y)*k;fix(s,x,y);}
        }
        assert !CourseRecorder.LIVE.recording():"closed at the start";
        assert Circuits.count()==builtIn+1&&Circuits.id(builtIn).equals("my1")&&!Circuits.sprint(builtIn);
        assert Math.abs(Circuits.lengthM(builtIn)-600)<40:Circuits.lengthM(builtIn);
        assert s.circuit==builtIn:"the new course is chosen";
        String saved=Circuits.customText();
        // the text survives a reload, and bad lines are dropped
        Circuits.setCustom(saved+"my9\tbad\tx\t\tloop\nnot a line\n");
        assert Circuits.count()==builtIn+1&&Circuits.customText().equals(saved);
        // a point-to-point course: 300 m east, then 여기서 끝
        fix(s,1000,1000);
        assert s.startCourse();
        for(int i=1;i<=15;i++)fix(s,1000+i*20,1000);
        assert s.finishCourse();
        int sprint=builtIn+1;
        assert Circuits.count()==builtIn+2&&Circuits.sprint(sprint)&&Circuits.id(sprint).equals("my2");
        // timing on it: from the start line to the far end, then waiting for the start again
        s.choose(sprint);
        fix(s,990,1000);
        for(int run=1;run<=2;run++){
            for(int i=0;i<=16;i++)fix(s,995+i*20,1000);
            assert s.lap.laps==run&&s.lap.state()==CircuitLap.WAIT:"run "+run+": "+s.lap.laps+" "+s.lap.state();
            assert s.lap.last>13000&&s.lap.last<17000:s.lap.last;
            for(int i=16;i>=0;i--)fix(s,995+i*20,1003);   // back to the start (the other way: no run)
            assert s.lap.laps==run;
        }
        assert s.json(t).contains("\"course\":{\"id\":\"my2\"")&&s.json(t).contains("\"sprint\":true"):s.json(t);
        // deleting the first course moves the second down
        s.deleteCourse(builtIn);
        assert Circuits.count()==builtIn+1&&Circuits.id(builtIn).equals("my2");
        s.deleteCourse(builtIn);
        assert Circuits.count()==builtIn&&s.dist.length==builtIn;
        System.out.println("PASS 내 코스: loop closed at the start, point-to-point runs, kept as text, deleted");
    }
}
