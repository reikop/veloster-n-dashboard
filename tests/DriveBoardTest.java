package com.veloster.vehicle;

import java.util.HashMap;
import java.util.Arrays;

public final class DriveBoardTest {
    static final class Memory implements DriveBoard.Store {
        final HashMap<String,String> entries=new HashMap<String,String>();
        public String read(String key){return entries.get(key);}
        public void write(String key,String value){entries.put(key,value);}
    }
    private static long clock;
    private static void fix(DriveBoard b,DriveRoad r,double d,float accuracy){
        int i=1;
        while(r.along[i]<d)i++;
        double t=(d-r.along[i-1])/(r.along[i]-r.along[i-1]);
        double x=r.x[i-1]+t*(r.x[i]-r.x[i-1]),y=r.y[i-1]+t*(r.y[i]-r.y[i-1]);
        b.fix(r.lat+y/110540,r.lon+x/r.east,accuracy,clock+=1000);
    }
    private static void drive(DriveBoard b,DriveRoad r,int from,int to){
        for(int d=from;Math.abs(d-to)>10;d+=from<to?10:-10)fix(b,r,d,5);
        fix(b,r,to,5);
    }
    private static void check(DriveBoard b,String id,int expected){
        int[] n=b.local(id);
        assert n.length>3;
        for(int count:n)assert count==expected:id+" "+Arrays.toString(n);
    }
    public static void main(String[] args)throws Exception{
        java.lang.reflect.Field loaded=DriveRoad.Info.class.getDeclaredField("loaded");
        loaded.setAccessible(true);
        DriveBoard away=new DriveBoard();
        away.attach(new Memory());
        assert away.pending()==null;
        DriveRoad.prepareNear(37.5663,126.9779);
        away.fix(37.5663,126.9779,4,1000);
        for(DriveRoad.Info info:DriveRoad.LIST){
            assert DriveBoard.size(info.id+"_ab")==info.gateCount;
            assert loaded.get(info)==null:"a remote fix or the ranking poll loaded "+info.name;
        }
        DriveRoad.Info first=DriveRoad.LIST[0];
        DriveRoad.prepareNear(first.lat,first.lon);
        assert loaded.get(first)!=null;
        for(DriveRoad.Info info:DriveRoad.LIST)
            assert info==first||loaded.get(info)==null:"prepared a distant road";

        for(DriveRoad.Info info:DriveRoad.LIST){
            DriveRoad road=info.path();
            assert info.gateCount==road.boundaries.length;
            String ab=DriveBoard.key(road,false),ba=DriveBoard.key(road,true);
            Memory memory=new Memory();
            DriveBoard b=new DriveBoard();
            b.attach(memory);
            drive(b,road,0,road.metres);
            for(int d=0;d<40;d++)fix(b,road,road.metres-d%7,5);
            check(b,ab,1);check(b,ba,0);
            assert ab.equals(b.pending());
            int[] sent=b.local(ab);
            drive(b,road,road.metres,0);
            check(b,ba,1);check(b,ab,1);
            b.received(ba,new DriveBoard.Board(sent.length),b.local(ba));
            drive(b,road,0,road.metres);
            b.received(ab,new DriveBoard.Board(sent.length),sent);
            assert ab.equals(b.pending());
            b=new DriveBoard();b.attach(memory);
            check(b,ab,2);check(b,ba,1);
            b.received(ab,new DriveBoard.Board(sent.length),b.local(ab));
            assert b.pending()==null;
            for(int interruption=0;interruption<6;interruption++){
                b=new DriveBoard();
                drive(b,road,0,150);
                int start=160;
                switch(interruption){
                    case 0: clock+=5000;break;
                    case 1: b.fix(0,0,4,clock+=1000);break;
                    case 2: fix(b,road,155,70);break;
                    case 3: start=400;break;
                    case 4: drive(b,road,150,90);start=90;break;
                    case 5: b=new DriveBoard();break;
                }
                drive(b,road,start,road.metres);
                assert b.count(ab,0)==0&&b.count(ab,1)==0;
                for(int j=2;j<sent.length;j++)assert b.count(ab,j)==1;
                check(b,ba,0);
            }
            b=new DriveBoard();
            int gate=(int)road.along[road.boundaries[1]];
            for(int d=0;d<80;d++)fix(b,road,gate+(d%2==0?-6:6),5);
            check(b,ab,0);check(b,ba,0);
            drive(b,road,gate,0);
            assert b.count(ba,1)==1&&b.count(ba,0)==0;
            check(b,ab,0);
        }
    }
}
