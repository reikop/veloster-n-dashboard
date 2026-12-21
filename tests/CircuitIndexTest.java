package com.veloster.vehicle;

import java.lang.reflect.Field;

/** Bounds, per-track decoding and automatic selection must agree with the original track lines. */
public final class CircuitIndexTest {
    private static int[][] stored(String name)throws Exception{
        Field f=Circuits.class.getDeclaredField(name);
        f.setAccessible(true);
        return (int[][])f.get(null);
    }
    private static int decoded()throws Exception{
        int n=0;
        for(int[] p:stored("pts"))if(p!=null)n++;
        return n;
    }
    public static void main(String[] args)throws Exception{
        Circuits.setCustom("");
        CircuitSession session=new CircuitSession();
        session.feed(37.5663,126.9779,1000); // no circuit nearby, still pick the nearest
        assert session.circuit>=0&&session.dist[session.circuit]>1000;
        assert session.json(1000).equals("{\"state\":\"away\"}");
        assert session.trackPath==null&&decoded()==0;
        session.prepareTrack(); // drawing the map needs exactly the selected course
        assert session.trackPath!=null&&decoded()==1;
        TrackPath seen=session.trackPath;
        session.feed(37.5663,126.9779,2000);
        session.prepareTrack();
        assert session.trackPath==seen;

        int[][] boxes=stored("BOUNDS");
        assert boxes.length==Circuits.builtIn();
        double[] dist=new double[boxes.length];
        int total=0;
        for(int i=0;i<boxes.length;i++){
            int[] path=TaxiZones.polyline(CircuitData.TRACKS[i][4]);
            int south=path[0],west=path[1],north=south,east=west;
            for(int j=0;j<path.length;j+=2){
                int y=path[j],x=path[j+1];
                south=Math.min(south,y);north=Math.max(north,y);
                west=Math.min(west,x);east=Math.max(east,x);
                double lat=y/1e5,lon=x/1e5;
                for(int k=0;k<dist.length;k++)dist[k]=Circuits.distanceFast(k,lat,lon);
                assert dist[i]<1e-6;
                assert Circuits.pick(lat,lon,i,dist)==i;
                assert Circuits.pick(lat,lon,-1,dist)==Circuits.pick(lat,lon,-1);
                total++;
            }
            assert java.util.Arrays.equals(boxes[i],new int[]{south,west,north,east});
        }
        // A fix at the same auto-selected circuit must start timing without a map ever being opened.
        CircuitSession auto=new CircuitSession();
        auto.feed(37.5663,126.9779,1000);
        int nearest=auto.circuit;
        double[] start=Circuits.start(nearest);
        assert auto.trackPath==null;
        auto.feed(start[0],start[1],2000);
        assert auto.circuit==nearest&&auto.trackPath!=null&&auto.json(2000).contains("\"state\":\"line\"");
        System.out.println("PASS automatic circuit selection, lazy map and "+total+" track points");
    }
}
