package com.veloster.vehicle;

public final class DriveRoadTest {
    public static void main(String[] args){
        assert DriveRoad.LIST.length==6;
        // Gate locations in metres from A. Keep each reviewed set of hairpins intact.
        int[][] gates={{1169,2169,4846},{1599,2846,5453,7133},{1322,4880,6203,8111},
                       {915,1119},{2033,3947,5384},{1222,4333}};
        int index=0;
        for(DriveRoad.Info info:DriveRoad.LIST){
            DriveRoad road=info.path();
            assert info.gateCount==road.boundaries.length;
            DriveRoad.Position pt=new DriveRoad.Position();
            int last=road.x.length-1;
            DriveRoad.Ahead ahead=new DriveRoad.Ahead();
            for(int sign:new int[]{1,-1}){
                for(double metres=0;metres<=road.metres;metres=Math.min(road.metres,metres+37.5)){
                    ahead.project(road,metres,sign<0);
                    assert ahead.end==Math.max(0,Math.min(road.metres,metres+sign*200));
                    assert ahead.start==Math.max(0,Math.min(road.metres,metres-sign*30));
                    assert ahead.x[ahead.origin]==242;
                    for(int q=0;q<ahead.size;q++){
                        assert ahead.x[q]>=39&&ahead.x[q]<=445;
                        assert ahead.y[q]>=134&&ahead.y[q]<=314;
                        assert Math.abs(ahead.nx[q])<14&&Math.abs(ahead.ny[q])<14;
                    }
                    if(metres==road.metres)break;
                }
            }
            assert road.locate(road.lat,road.lon,4,pt);
            assert pt.metres==0 && road.sector(pt.metres,false)==0 && road.courseLeft(0,false)==road.metres;
            int count=road.boundaries.length-1;
            assert count==gates[index].length+1;
            for(int k=1;k<count;k++){
                int i=road.boundaries[k];
                assert Math.abs(road.along[i]-gates[index][k-1])<2;
                assert road.locate(road.lat+road.y[i]/110540,road.lon+road.x[i]/road.east,4,pt);
                assert road.sector(pt.metres,false)==k && road.sector(pt.metres,true)==k-1;
            }
            index++;
            for(int k=0;k<count;k++){
                double start=road.along[road.boundaries[k]],end=road.along[road.boundaries[k+1]];
                assert end>start;
                assert road.sector(start,false)==k && road.sector(end,true)==k;
                assert road.sector(end-1,false)==k && road.sector(start+1,true)==k;
                assert Math.abs(road.sectorLeft(start+25,k,true)-25)<.01;
                assert Math.abs(road.sectorLeft(end-25,k,false)-25)<.01;
                assert Math.abs(road.courseLeft(start,false)+road.courseLeft(start,true)-road.metres)<.01;
            }
            assert road.sectorLeft(0,0,true)==0 && road.sectorLeft(road.metres,count-1,false)==0;
            assert road.sector(road.metres,false)==count-1 && road.sector(0,true)==0;
            assert !road.locate(road.lat,road.lon,100,pt);
            assert !road.locate(37.55,126.97,3,pt);
            double distance=0;
            for(int i=1;i<=last;i++){
                double x=road.x[i],y=road.y[i];
                double step=Math.hypot(x-road.x[i-1],y-road.y[i-1]);
                assert step<500:road.name+" gap "+step;
                distance+=step;
                assert road.locate(road.lat+y/110540,road.lon+x/road.east,5,pt);
                assert Math.hypot(pt.x-x,pt.y-y)<1;
                assert Math.abs(pt.metres-road.along[i])<1:road.name+" "+i;
                int k=road.sector(pt.metres,false);
                assert road.sectorLeft(pt.metres,k,false)<=road.courseLeft(pt.metres,false)+.01;
            }
            assert Math.abs(distance-road.metres)<road.metres*.01;
            // A closing edge would match every point of the chord. Its midpoint
            // alone can be on a real bend (Maltijae).
            boolean gap=false;
            for(int i=1;i<20;i++){
                double t=i/20.0;
                if(!road.locate(road.lat+t*road.y[last]/110540,road.lon+t*road.x[last]/road.east,3,pt))gap=true;
            }
            assert gap:road.name;
        }
        assert Circuits.count()==6;
        System.out.println("PASS open road geometry, endpoints and position filtering");
    }
}
