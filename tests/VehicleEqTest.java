package com.veloster.carplayhub;

import com.veloster.vehicle.VehicleEq;
import com.veloster.vehicle.EqCurve;
import java.util.Arrays;

public final class VehicleEqTest {
    private static final class Bank implements VehicleEq.Port {
        volatile int[] value={3,0,-5};
        volatile int writes;
        boolean ignore;
        public int[] read(){return value.clone();}
        public boolean write(int[] tone){
            writes++;
            if(!ignore)value=tone.clone();
            return true;
        }
    }
    private static void await(VehicleEq eq,int status)throws InterruptedException{
        long end=System.nanoTime()+2000000000L;
        while(eq.state().status!=status&&System.nanoTime()<end)Thread.sleep(5);
        assert eq.state().status==status:"unexpected EQ status "+eq.state().status;
    }
    public static void main(String[] args)throws Exception{
        int[] rock=EqCurve.PRESETS[1];
        for(int[] preset:EqCurve.PRESETS){
            assert EqCurve.valid(preset);
            for(int i=0;i<10;i++)assert EqCurve.gain(preset,EqCurve.HZ[i]*1000,(short)-1500,(short)1500)==preset[i]*100;
        }
        int[] centres={60000,230000,910000,3600000,14000000},levels={400,0,-100,300,300};
        for(int i=0;i<5;i++)assert EqCurve.gain(rock,centres[i],(short)-1500,(short)1500)==levels[i];
        assert EqCurve.gain(rock,60000,(short)-200,(short)200)==200;
        short low=-1500,high=1500;
        assert Arrays.equals(EqCurve.levels(rock,centres,low,high),new short[]{400,100,-100,200,400});
        int[] nativeTen=new int[10];
        for(int i=0;i<10;i++)nativeTen[i]=EqCurve.HZ[i]*1000;
        for(int band=0;band<10;band++)for(int sign:new int[]{-1,1}){
            int[] edit=new int[10];
            edit[band]=sign*10;
            short[] five=EqCurve.levels(edit,centres,low,high);
            for(int j=0;j<5;j++)assert five[j]==(band/2==j?sign*500:0);
            assert EqCurve.levels(edit,nativeTen,low,high)[band]==sign*1000;
            edit[band]=sign;
            assert EqCurve.levels(edit,centres,low,high)[band/2]==sign*100;
        }
        assert EqCurve.levels(rock,centres,(short)-200,(short)200)[0]==200;
        for(int[] bad:new int[][]{{},{0},{100,100},{200,100}}){
            try{EqCurve.levels(rock,bad,low,high);throw new AssertionError("accepted invalid bands");}
            catch(IllegalArgumentException expected){}
        }
        assert !EqCurve.valid(new int[9]);
        int[] invalid=new int[10];invalid[1]=11;assert !EqCurve.valid(invalid);

        Bank bank=new Bank();
        VehicleEq eq=new VehicleEq(bank);
        try{
            eq.show(true);await(eq,VehicleEq.READY);
            assert bank.writes==0;
            bank.value=new int[]{3,7,2}; // external edit after opening
            eq.level(0,6);await(eq,VehicleEq.READY);
            assert Arrays.equals(bank.value,new int[]{6,7,2});
            eq.preset(1);await(eq,VehicleEq.READY);
            assert eq.state().matches(1);
            eq.preset(VehicleEq.NAMES.length);await(eq,VehicleEq.READY);
            assert Arrays.equals(bank.value,new int[]{3,0,-5});
            eq.level(0,11);eq.level(2,-11);
            assert bank.writes==3;
            bank.ignore=true;
            eq.preset(0);await(eq,VehicleEq.FAILED);
            assert eq.state().level(2)==-5;
            eq.show(false);eq.preset(1);
            bank.value=new int[]{11,1,1};
            eq.show(true);await(eq,VehicleEq.UNAVAILABLE);
            eq.preset(2);
            assert bank.writes==4;
        }finally{eq.show(false);}
    }
}
