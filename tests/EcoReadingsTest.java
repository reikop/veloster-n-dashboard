package com.veloster.vehicle;

import static com.veloster.vehicle.EcoReadings.Efficiency.*;

public final class EcoReadingsTest {
    static void near(float a,float b){assert Math.abs(a-b)<.001f : a+" expected "+b;}
    static void efficiency(){
        assert NONE.update(0)==GOOD;
        assert AVERAGE.update(1f/1.10f)==GOOD;
        assert AVERAGE.update(1f/1.09f)==AVERAGE;
        assert GOOD.update(1f/1.09f)==GOOD;
        assert GOOD.update(1f/1.07f)==AVERAGE;
        assert NONE.update(1)==AVERAGE;
        assert AVERAGE.update(1f/.90f)==POOR;
        assert AVERAGE.update(1f/.91f)==AVERAGE;
        assert POOR.update(1f/.91f)==POOR;
        assert POOR.update(1f/.93f)==AVERAGE;
        assert GOOD.update(2)==POOR;
        assert POOR.update(0)==GOOD;
        assert GOOD.update(Float.NaN)==NONE;
    }
    static void gauge(){
        EcoReadings.Frame f=new EcoReadings.Frame();
        f.sessionAverage=10;
        f.value[EcoReadings.SPEED]=60;
        f.value[EcoReadings.RATE]=4;near(f.efficiencyPercent(),150);
        f.value[EcoReadings.RATE]=6;near(f.efficiencyPercent(),100);
        f.value[EcoReadings.RATE]=60f/7;near(f.efficiencyPercent(),70);
        f.value[EcoReadings.RATE]=20;near(f.efficiencyPercent(),30);
        f.sessionAverage=12;
        f.value[EcoReadings.RATE]=0;near(f.relativeConsumption(),0);
        assert f.efficiencyPercent()==Float.POSITIVE_INFINITY;
        f.value[EcoReadings.RATE]=2.5f;near(f.relativeConsumption(),.5f);
        f.value[EcoReadings.RATE]=5;near(f.relativeConsumption(),1);
        f.value[EcoReadings.RATE]=8;near(f.relativeConsumption(),1.6f);
        f.value[EcoReadings.RATE]=15;near(f.relativeConsumption(),2);
        f.value[EcoReadings.SPEED]=4.5f;
        assert Float.isNaN(f.relativeConsumption()) && Float.isNaN(f.efficiencyPercent());
        f.value[EcoReadings.SPEED]=5;
        near(f.relativeConsumption(),2);
        f.sessionAverage=0;
        assert Float.isNaN(f.relativeConsumption()) && Float.isNaN(f.efficiencyPercent());
        f.sessionAverage=Float.NaN;
        assert Float.isNaN(f.relativeConsumption()) && Float.isNaN(f.efficiencyPercent());
        f.sessionAverage=12;
        f.value[EcoReadings.RATE]=Float.NaN;
        assert Float.isNaN(f.relativeConsumption()) && Float.isNaN(f.efficiencyPercent());
    }
    public static void main(String[] args){
        efficiency();
        gauge();
        Telemetry t=new Telemetry();
        EcoReadings.Frame f=new EcoReadings.Frame();
        float[] v=f.value;
        t.ecoFrame(f,0);
        for(float x:v)assert Float.isNaN(x);
        byte[] injection={70,0,0,0,0,0};
        t.hscanJsn(0x80,0x76,injection,20);
        t.hscanJsn(0xc7,0x76,new byte[8],20);
        for(int i=0;i<19;i++)t.hscanJsn(0xc7,0x76,new byte[6],1000);
        t.ecoFrame(f,1000);
        assert Float.isNaN(v[EcoReadings.RATE]);
        for(int i=0;i<101;i++)t.hscanJsn(0xc7,0x76,i%4==0?injection:new byte[6],2000);
        t.hscanJsn(0xc7,0x10,new byte[]{0,0,0,0},2000);
        t.ecoFrame(f,2000);
        near(v[EcoReadings.RATE],.8064f);
        near(f.trend[EcoReadings.RATE][120],.8064f);
        assert Float.isNaN(f.trend[EcoReadings.RATE][119]);
        assert Float.isNaN(f.kmPerLitre());
        t.hscanJsn(0xc7,0x10,new byte[]{0,100,0,0},2000);
        t.hscanJsn(0xc7,0x20,new byte[]{0,0,0,32,0,0,0,0},2000);
        t.hscanJsn(0xc7,0x12,new byte[]{64,30,0,23,5,0,0,0},2000);
        t.hscanJsn(0xc7,0x2d,new byte[]{126,-124,0,0,88,50,1,0},2000);
        t.hscanJsn(0xc7,0x2b,new byte[]{0,0,0,0,0,70,0,0},2000);
        t.hscanJsn(0xc7,0x24,new byte[]{0,0,0,0,0,0,111,0},2000);
        t.hscanJsn(0xc7,0x2c,new byte[]{51,0,0,32,0,0,0,0},2000);
        t.ecoFrame(f,2100);
        near(f.kmPerLitre(),50/.8064f);
        near(v[EcoReadings.RPM],2048);near(v[EcoReadings.RANGE],279);near(v[EcoReadings.AVG],12.1f);
        near(v[EcoReadings.RAIL],30.6f);near(v[EcoReadings.MAP],88);
        near(v[EcoReadings.SHORT],-1.5625f);near(v[EcoReadings.LONG],3.125f);
        near(v[EcoReadings.IDLE],700);near(v[EcoReadings.SPARK],6);near(v[EcoReadings.LOAD],20);
        t.ecoFrame(f,2250);
        near(f.trend[EcoReadings.RAIL][119],30.6f);
        assert Float.isNaN(f.trend[EcoReadings.RAIL][120]);
        t.ecoFrame(f,3500);
        for(float x:v)assert Float.isNaN(x);
        t.hscanJsn(0xc7,0x76,injection,4000);
        t.ecoFrame(f,4000);
        assert Float.isNaN(v[EcoReadings.RATE]);
        for(int i=0;i<100;i++)t.hscanJsn(0xc7,0x76,new byte[6],4100);
        t.ecoFrame(f,4100);
        near(v[EcoReadings.RATE],0);
        assert Float.isNaN(f.kmPerLitre());
        for(int fn:new int[]{0x10,0x12,0x20,0x24,0x2b,0x2c,0x2d,0x73,0x76}){
            byte[] bad=new byte[fn==0x10?4:fn==0x76?6:8];
            java.util.Arrays.fill(bad,(byte)255);
            t.hscanJsn(0xc7,fn,bad,4200);
        }
        t.ecoFrame(f,4200);
        for(float x:v)assert Float.isNaN(x);
        t.ecoFrame(f,34000);
        for(float[] series:f.trend)if(series!=null)for(float x:series)assert Float.isNaN(x);
        // A sample at the same ring position one revolution ago must not reappear.
        t.hscanJsn(0xc7,0x2d,new byte[]{126,-124,0,0,88,50,1,0},35000);
        t.ecoFrame(f,65000);
        near(f.trend[EcoReadings.MAP][0],88);
        t.ecoFrame(f,65250);
        for(float x:f.trend[EcoReadings.MAP])assert Float.isNaN(x);
        t.hscanJsn(0xc7,0x76,injection,66000);
        t.clear();t.ecoFrame(f,66000);
        for(float[] series:f.trend)if(series!=null)for(float x:series)assert Float.isNaN(x);
        assert Float.isNaN(f.sessionAverage);
        // 36 km/h and 4.608 L/h for one second; the renderer may never have been opened.
        byte[] speed={0,72,0,0};
        byte[] flow={100,0,0,0,0,0};
        for(long at=66750;at<=67750;at+=250){
            for(int i=0;i<25;i++)t.hscanJsn(0xc7,0x76,flow,at);
            t.hscanJsn(0xc7,0x10,speed,at);
            t.hscanJsn(0xc7,0x10,speed,at);
        }
        t.hscanJsn(0xc7,0x73,new byte[]{0,0,0,0,0,0,64,0},67750);
        t.ecoFrame(f,67750);
        // Records received after the drawing clock was read stay on screen.
        t.ecoFrame(f,67700);
        near(f.value[EcoReadings.SPEED],36);near(f.value[EcoReadings.PEDAL],25);assert !Float.isNaN(f.value[EcoReadings.RATE]);
        t.ecoFrame(f,67750);
        near(f.sessionAverage,36/4.608f);
        assert f.started && Math.abs(f.litres-.00128)<1e-7 && Math.abs(f.km-.01)<1e-7;
        near(f.efficiencyPercent(),100);
        assert Float.isNaN(f.efficiencyBars[117]);
        near(f.efficiencyBars[118],100);near(f.efficiencyBars[119],100);
        near(f.bars[118],4.608f);near(f.bars[119],4.608f);
        near(f.recentMl,1.28f);assert f.stoppedPercent==0;
        near(f.averageRate,4.608f);near(f.value[EcoReadings.PEDAL],25);
        for(int i=0;i<25;i++)t.hscanJsn(0xc7,0x76,flow,71000);
        t.hscanJsn(0xc7,0x10,speed,71000);
        t.ecoFrame(f,71000);
        assert Math.abs(f.litres-.00128)<1e-7 && Math.abs(f.km-.01)<1e-7;
        assert Float.isNaN(f.bars[117]);
        near(f.sessionAverage,36/4.608f);
        t.ecoFrame(f,188000);
        assert Float.isNaN(f.averageRate)&&Float.isNaN(f.recentMl)&&f.stoppedPercent==-1;
        t.clear();t.ecoFrame(f,188000);
        for(float x:f.efficiencyBars)assert Float.isNaN(x);
        assert !f.started && f.litres==0 && f.km==0;
        assert Float.isNaN(f.sessionAverage);
        // Equal durations, twice the flow while moving. Shares are by fuel volume, not time.
        for(int group=0;group<2;group++){
            for(int sample=0;sample<3;sample++){
                long now=200000+group*2000+sample*500;
                byte[] amount={(byte)(group==0?50:100),0,0,0,0,0};
                for(int i=0;i<100;i++)t.hscanJsn(0xc7,0x76,amount,now);
                t.hscanJsn(0xc7,0x10,group==0?new byte[4]:speed,now);
            }
            t.ecoFrame(f,201000+group*2000);
            assert f.stoppedPercent==(group==0?100:33);
            near(f.sessionAverage,group==0?0:36/(4.608f+2.304f));
        }
        near(f.efficiencyBars[116],0);
        assert Float.isNaN(f.efficiencyBars[117]);
        near(f.efficiencyBars[118],150);
        near(f.efficiencyPercent(),150);
        near(f.recentMl,1.92f);
        // The OEM lifetime average and page changes cannot override this session.
        t.hscanJsn(0xc7,0x12,new byte[]{64,30,0,23,5,0,0,0},203000);
        t.ecoFrame(f,203000);
        near(v[EcoReadings.AVG],12.1f);
        near(f.sessionAverage,36/(4.608f+2.304f));
        near(f.relativeConsumption(),4.608f/(4.608f+2.304f));
        t.ecoFrame(f,320000);
        near(f.recentMl,1.28f);assert f.stoppedPercent==0;
        t.restartSamples();
        t.ecoFrame(f,320000);
        near(f.sessionAverage,36/(4.608f+2.304f));
        assert Float.isNaN(f.relativeConsumption()) && Float.isNaN(f.averageRate);
        for(float x:f.efficiencyBars)assert Float.isNaN(x);
        // Resubscribe within the usual 500 ms integration window. No bridging the gap.
        for(int j=0;j<25;j++)t.hscanJsn(0xc7,0x76,flow,320100);
        t.hscanJsn(0xc7,0x10,speed,320100);
        t.restartSamples();
        for(int j=0;j<25;j++)t.hscanJsn(0xc7,0x76,flow,320200);
        t.hscanJsn(0xc7,0x10,speed,320200);
        t.ecoFrame(f,320200);
        near(f.sessionAverage,36/(4.608f+2.304f));
        assert Math.abs(f.km-.01)<1e-7 && Math.abs(f.litres-.00192)<1e-7;
        t.beginEcoSession();
        t.ecoFrame(f,320000);
        assert Float.isNaN(f.sessionAverage) && f.km==0 && f.litres==0;
        t.clear();t.ecoFrame(f,320000);
        assert f.stoppedPercent==-1 && Float.isNaN(f.recentMl);
        for(int k=0;k<2;k++){
            for(int i=0;i<100;i++)t.hscanJsn(0xc7,0x76,new byte[6],320000+k*250);
            t.hscanJsn(0xc7,0x10,speed,320000+k*250);
        }
        t.ecoFrame(f,320250);
        near(f.recentMl,0);assert f.stoppedPercent==-1;
        System.out.println("PASS ECO field decoding, batching, stale data, reset and history");
    }
}
