package com.veloster.vehicle;

public final class SpeedSourceTest {
    private static void near(float expected,float actual){
        assert Math.abs(expected-actual)<.0001f:expected+" != "+actual;
    }
    private static void wheels(Telemetry data,float left,float right,long now){
        byte[] packet=new byte[8];
        float[] speed={120,122,left,right};
        for(int i=0;i<4;i++){
            int raw=speed[i]<0?16383:Math.round(speed[i]*32);
            packet[2*i]=(byte)raw;packet[2*i+1]=(byte)((raw>>8)|0xc0);
        }
        data.hscanJsn(0xc7,0x6e,packet,now);
    }
    private static void fuel(Telemetry data,long now){
        for(int i=0;i<20;i++)data.hscanJsn(0xc7,0x76,new byte[]{100,0,0,0,0,0},now);
    }
    public static void main(String[] args){
        Telemetry t=new Telemetry();
        t.speed(50,1000);
        assert !t.sample(7,1000).valid;
        t.units(new byte[]{0,20,0},1100);
        near(50,t.sample(7,1100).value);
        assert t.sample(7,1100).ageMs==100;
        wheels(t,80,82,1100);
        near(50,t.sample(7,1100).value);
        near(81,t.travelSpeed(1100).value);
        assert t.speedSource(SpeedSource.STOCK,1100);
        near(50,t.travelSpeed(1100).value);
        assert t.speedSource(SpeedSource.REAR,1100);
        near(81,t.sample(7,1200).value);
        near(81,t.snapshot(1200)[7].value);
        near(50,t.stockSpeed(1200).value);
        assert t.sample(7,1200).ageMs==100;
        near(80,t.sample(5,1200).value);
        assert t.activeSpeedSource(1200)==SpeedSource.REAR;
        Telemetry.Series plot=t.history(7,1200,10000);
        assert plot.size()>0;near(81,plot.values[plot.size()-1]);
        t.units(new byte[]{0,21,0},1300);
        assert t.sample(7,1300).ageMs==200;
        assert t.history(7,1300,10000).size()==plot.size();
        near(50,t.sample(7,2600).value);
        assert t.activeSpeedSource(2600)==SpeedSource.STOCK;
        wheels(t,-1,60,2700);
        near(50,t.sample(7,2700).value);
        assert !t.rearSpeed(2700).valid;
        wheels(t,60,62,2800);
        t.units(new byte[]{1,20,0},2900);
        near(61,t.sample(7,2900).value);near(80.4672f,t.stockSpeed(2900).value);
        t.recording(true,false,false,false);
        wheels(t,62,64,3000);
        near(63,t.sample(7,3000).value);
        assert t.sample(7,3000).changed;
        t.restartSamples();
        assert t.speedSource()==SpeedSource.REAR&&!t.sample(7,3001).seen;
        t.speed(0,3100);t.units(new byte[]{0,20,0},3100);
        near(0,t.sample(7,3100).value);
        assert !t.sample(7,64000).valid&&t.displaySample(7,64000).valid;
        assert t.speedSource(99,64000)&&t.speedSource()==SpeedSource.EXISTING;
        Telemetry.Sample old=t.sample(7,64000);
        assert old.ageMs==60900;
        Telemetry absent=new Telemetry();
        absent.speedSource(SpeedSource.REAR,1000);
        assert !absent.sample(7,1000).valid&&!absent.travelSpeed(1000).valid;

        // The selected input must drive ECO distance even when its periodic CLU11 reports another speed.
        Telemetry eco=new Telemetry();
        eco.speedSource(SpeedSource.STOCK,0);
        eco.units(new byte[]{0,20,0},0);eco.speed(80,0);
        for(int at=0;at<=500;at+=100){fuel(eco,at);eco.hscanJsn(0xc7,0x10,new byte[]{0,20,0,0},at);}
        EcoReadings.Frame frame=new EcoReadings.Frame();eco.ecoFrame(frame,500);
        near(80,frame.value[EcoReadings.SPEED]);
        near(80*500/3600000f,(float)frame.km);
        double before=frame.km,litres=frame.litres;
        eco.speedSource(SpeedSource.REAR,600);
        eco.ecoFrame(frame,600);
        assert frame.km==before&&frame.litres==litres;
        for(int at=600;at<=1000;at+=100){
            fuel(eco,at);wheels(eco,40,42,at);
            eco.hscanJsn(0xc7,0x10,new byte[]{0,20,0,0},at);
        }
        eco.ecoFrame(frame,1000);near(41,frame.value[EcoReadings.SPEED]);
        near((float)before+41*400/3600000f,(float)frame.km);
        assert frame.litres>litres;
        DriveStats stats=new DriveStats();
        stats.running[0]=true;stats.best[0]=6;
        stats.speedSourceChanged();
        assert !stats.running[0]&&stats.best[0]==6;
        System.out.println("PASS speed sources, units, timestamps, fallback, history, ECO integration and record continuity");
    }
}
