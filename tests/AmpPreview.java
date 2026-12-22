package com.veloster.vehicle;
import android.graphics.Canvas;
import com.veloster.i18n.UiText;

public final class AmpPreview {
    private static final Telemetry data=new Telemetry();
    private static void sample(int id,float value)throws Exception{
        java.lang.reflect.Method put=Telemetry.class.getDeclaredMethod("put",int.class,float.class,boolean.class,long.class);
        put.setAccessible(true);put.invoke(data,id,value,true,1000L);
    }
    private static Canvas frame(PitRenderer r,MediaState state,int height,long time){
        Canvas c=new Canvas(800,height);
        r.draw(c,800,height,false,data,time,6500,false,state.snapshot(time));
        return c;
    }
    private static void check(boolean ok){if(!ok)throw new AssertionError("N-Amp");}
    public static void render(String folder)throws Exception{
        UiText.configure("ko","ko");
        PitRenderer r=new PitRenderer();
        r.setPage(DashboardPage.NAMP);DashboardPage.setCurrent(DashboardPage.NAMP);
        r.setTabScroll(DashboardPage.reveal(DashboardPage.NAMP,0));
        MediaState state=new MediaState();
        Canvas blank=frame(r,state,480,800);blank.write(folder+"/namp-idle.png");
        check(blank.texts.contains("재생 중인 곡 없음")&&r.amp.session()==0);
        check(blank.texts.contains("N앰프"));
        check(blank.texts.contains("--")&&blank.texts.contains("WAVE"));
        check(r.screenTap(DashboardPage.NAMP,78,153)&&frame(r,state,480,900).texts.contains("FFT"));
        check(r.screenTap(DashboardPage.NAMP,78,153));
        sample(0,3580);sample(7,86);sample(9,58);sample(10,0);sample(Telemetry.BOOST,.86f);
        sample(Telemetry.POWER,146);sample(Telemetry.TORQUE,286);sample(1,96);sample(2,89);sample(Telemetry.INTAKE,29);
        sample(Telemetry.ESC,0);sample(Telemetry.TCS,0);sample(Telemetry.ABS,0);
        for(int j=0;j<4;j++){sample(Telemetry.TPMS_FL+j,35+j);sample(Telemetry.TIRE_TEMP_FL+j,24+j);}
        state.update(2,true,"Night Drive",true,"네온시티",true,93000,true,228000,false,1000);
        state.playback(2,1);
        frame(r,state,480,1000);
        r.amp.next=new String[]{"유리빛 도로","After Hours","새벽 두 시","Neon Boulevard","Low Light","하늘을 달려","Summer Tape","오래된 카세트"};
        r.amp.spectrum=new AmpSpectrum(15);
        byte[] fft=new byte[1024];
        for(int k=1;k<430;k++)fft[2*k]=(byte)(1+(int)(Math.pow(.5+.5*Math.sin(Math.log(k)*3.65+.6),2)*45));
        byte[] wave=new byte[1024];
        for(int k=0;k<wave.length;k++)wave[k]=(byte)(128+32*Math.cos(k*.037)+17*Math.sin(k*.18));
        r.amp.spectrum.accept(fft,wave,44100,1050);
        Canvas live=frame(r,state,480,1100);
        check(live.texts.contains("유리빛 도로")&&live.texts.contains("iPod")&&r.amp.session()==15);
        check(live.texts.contains("3580")&&live.texts.contains("엔진 회전수"));
        live.write(folder+"/namp.png");
        check(r.screenTap(DashboardPage.NAMP,78,154));
        Canvas bars=frame(r,state,480,1110);
        check(bars.pixel(40,165)!=live.pixel(40,165));
        bars.write(folder+"/namp-bars.png");
        check(r.screenTap(DashboardPage.NAMP,78,154));
        check(frame(r,state,480,1111).pixel(40,165)==live.pixel(40,165));
        check(r.screenTap(DashboardPage.NAMP,211,396));
        sample(Telemetry.BOOST,.23f);
        Canvas boost=frame(r,state,480,1115);
        check(boost.texts.contains("부스트")&&boost.texts.contains("bar")&&boost.texts.contains("0.23"));
        check(r.amp.tap(108,310));
        Canvas peak=frame(r,state,480,1120);
        check(peak.texts.contains("0.86")&&!peak.texts.contains("0.23"));
        peak.write(folder+"/namp-peak.png");
        check(r.amp.tap(423,310)&&frame(r,state,480,1125).texts.contains("0.23"));
        check(r.screenTap(DashboardPage.NAMP,530,443)&&frame(r,state,480,1125).texts.contains("개입 없음"));
        sample(Telemetry.ESC,1);
        check(frame(r,state,480,1125).texts.contains("작동"));
        check(r.screenTap(DashboardPage.NAMP,749,447));
        Canvas tyres=frame(r,state,480,1126);
        check(tyres.texts.contains("psi")&&tyres.texts.contains("38"));
        tyres.write(folder+"/namp-psi.png");
        check(r.screenTap(DashboardPage.NAMP,749,447));
        Canvas temp=frame(r,state,480,1127);
        check(temp.texts.contains("°C")&&temp.texts.contains("27"));
        temp.write(folder+"/namp-temp.png");
        check(r.screenTap(DashboardPage.NAMP,749,447));
        check(!r.screenTap(DashboardPage.NAMP,446,222)&&r.amp.consume()==NAmpCluster.NONE);
        check(r.amp.tap(41,221)&&r.amp.consume()==-1);
        check(r.amp.tap(214,221)&&r.amp.consume()==1);
        check(r.amp.tap(135,221)&&r.amp.consume()==0);
        check(r.amp.tap(401,165));
        frame(r,state,425,1130).write(folder+"/namp-big.png");
        check(r.amp.tap(401,165));
        state.playback(2,0);
        frame(r,state,480,1150);
        check(r.amp.session()==0&&r.amp.rate==0);
        state.mode(0x36);state.update(1,true,"첫 번째 곡",true,"밴드",true,41000,true,160000,false,1200);
        state.playback(1,1);frame(r,state,425,1200);
        state.update(1,true,"새 트랙",true,"두 번째 밴드",true,0,true,200000,false,1300);
        Canvas bt=frame(r,state,425,1300);
        check(bt.texts.contains("다음 곡 정보 없음")&&!bt.texts.contains("유리빛 도로")&&bt.texts.contains("밴드 - 첫 번째 곡")&&r.amp.session()==13);
        bt.write(folder+"/namp-bt.png");
        // Android Bluetooth can leave playing_state false across many position broadcasts.
        state.playback(1,0);
        frame(r,state,480,1400);
        check(r.amp.session()==0);
        state.update(1,false,null,false,null,true,1000,false,0,false,2300);
        frame(r,state,480,2300);
        check(r.amp.session()==13);
        r.amp.spectrum=new AmpSpectrum(13);
        r.amp.spectrum.accept(fft,wave,48000,2400);
        Canvas recovered=frame(r,state,480,2450);
        check(!recovered.texts.contains("WAVE")&&r.amp.rate==48000);
        recovered.write(folder+"/namp-bt-recovered.png");
        frame(r,state,480,4300);check(r.amp.session()==13);
        state.update(1,false,null,false,null,true,1000,false,0,false,5000);
        frame(r,state,480,6000);
        check(r.amp.session()==0&&r.amp.rate==0);
        // A large seek while paused is not playback.
        state.update(1,false,null,false,null,true,99000,false,0,false,6200);
        frame(r,state,480,6200);check(r.amp.session()==0);
        state.update(1,false,null,false,null,true,100000,false,0,false,7200);
        state.playback(1,0);
        frame(r,state,480,7200);check(r.amp.session()==13);
        state.update(1,true,"Next",false,null,true,101000,false,0,false,8200);
        frame(r,state,480,8200);check(r.amp.session()==0);
        // A pause and its final position update can arrive together.
        state.playback(1,1);
        frame(r,state,480,8250);check(r.amp.session()==13);
        state.playback(1,0);
        state.update(1,false,null,false,null,true,102000,false,0,false,9200);
        frame(r,state,480,9200);check(r.amp.session()==0);
        // Some phones only send position. A repeated timestamp cannot keep the capture alive.
        state.playback(1,-1);
        state.update(1,false,null,false,null,true,103000,false,0,false,10200);
        frame(r,state,480,10200);check(r.amp.session()==13);
        frame(r,state,480,13800);check(r.amp.session()==0);
        state.mode(0x31);
        state.update(0,true,"USB track",false,null,true,1000,false,0,false,14300);
        state.playback(0,0);frame(r,state,480,14300);
        state.update(0,false,null,false,null,true,2000,false,0,false,15300);
        frame(r,state,480,15300);check(r.amp.session()==0);
        check(frame(r,state,480,100000).texts.contains("--"));
        data.clear();r.setListOpen(true);
        Canvas menu=frame(r,state,480,1400);
        check(java.util.Collections.frequency(menu.texts,"N앰프")==2);
        menu.write(folder+"/namp-menu.png");
        UiText.configure("en","en");
        Canvas english=frame(r,state,480,1500);
        check(java.util.Collections.frequency(english.texts,"N-Amp")==2);
        english.write(folder+"/namp-menu-en.png");
        r.trim(-1);
        DashboardPage.setCurrent(DashboardPage.OVERVIEW);UiText.configure("en","en");
    }
}
