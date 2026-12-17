package com.veloster.vehicle;

import java.io.File;
import java.io.FileInputStream;
import java.util.HashSet;
import static com.veloster.vehicle.RacerGauges.*;

public final class RacerGaugesTest {
    private static void near(float value,float expected){
        if(!(Math.abs(value-expected)<.005f))throw new AssertionError(value+" != "+expected);
    }
    public static void main(String[] args)throws Exception{
        File assets=new File(System.getProperty("vn.root"),"apps/dashboard/assets");
        HashSet<String> files=new HashSet<String>();
        RacerGauges g=new RacerGauges();
        for(int p=0;p<PRODUCTS.length;p++){
            g.select(p);
            for(int id:MENU[p])for(int v=0;v<COLORS[p].length;v++)for(int dn=0;dn<2;dn++){
                g.color=v;g.lighting=dn+1;g.slots[0]=id;
                String key=asset(p,v,dn==1,id);
                assert new File(assets,key).length()>1024:key;
                assert read(g.encode()).encode().equals(g.encode());
                files.add(key);
            }
        }
        assert files.size()==102;
        assert read("0,7,9,0,1,0,0,1,2").encode().equals(new RacerGauges().encode());
        assert read("3,1,0,1,1,0,7,1,68").encode().equals("3,1,0,1,1,0,0,3,4");
        g=read("3,0,2,2,1,1,1,6,4");g.select(N2);
        assert g.track()==2&&g.slots[0]==TURBO&&g.slots[1]==RPM&&g.supports(VOLTS);
        g.slots[0]=VOLTS;g.select(RS);
        assert g.track()==1&&g.slots[0]==TURBO&&!g.supports(VOLTS);
        g.remove(1);g.remove(0);g.remove(0);
        assert g.count==1&&g.slots[0]==WATER&&g.slots[1]==TURBO;
        near(target(BF,TURBO,0),1f/3);near(target(A1,HIGH,1),.5f);near(target(BF,LOW,1.2f),1);
        near(target(RS,OIL,100),.5f);near(target(BF,WATER,70),.5f);near(target(N2,WATER,90),.5f);
        near(target(N2,VOLTS,12.5f),.5f);near(target(BF,HIGH_RPM,5500),.5f);near(target(N2,RPM,9900),1);
        near(follow(follow(0,1,75),1,75),.632f);
        Telemetry.Sample[] samples=new Telemetry.Sample[30];
        assert Float.isNaN(g.live(0,samples));
        samples[2]=new Telemetry.Sample(70,true,false,true,false,1999);near(g.live(0,samples),.5f);
        samples[2]=new Telemetry.Sample(70,true,false,true,true,2000);assert Float.isNaN(g.live(0,samples));
        Tracks tracks=new Tracks(new FileInputStream(new File(assets,"racer/motion.bin")));
        float[] f=new float[5];
        for(int mode=0;mode<3;mode++){
            int[] expected={2880,3880,2560};
            int[] end={1920,3150,1950};
            assert tracks.duration(mode,false)==expected[mode]&&tracks.duration(mode,true)==end[mode];
            assert tracks.sample(mode,true,0,f);near(f[0],1);
            assert tracks.sample(mode,true,600,f);near(f[0],0);
            assert !tracks.sample(mode,true,end[mode],f);
        }
        assert tracks.sample(0,false,550,f);near(f[0],2f/3);near(f[1],0);
        assert tracks.sample(1,false,750,f);near(f[3],1);near(f[4],0);
        assert tracks.sample(1,false,1270,f);near(f[3],0);near(f[4],1);
        assert tracks.sample(2,false,1200,f);near(f[0],.34f);near(f[1],0);near(f[3],0);near(f[4],0);
        System.out.println("PASS: 102 native plates, scale ranges, settings, stale data, smoothing and 6 ceremony tracks");
    }
}
