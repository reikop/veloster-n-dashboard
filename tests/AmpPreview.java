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
    private static void check(boolean ok){if(!ok)throw new AssertionError("Retro Audio");}
    public static void render(String folder)throws Exception{
        UiText.configure("ko","ko");
        PitRenderer r=new PitRenderer();
        r.setPage(DashboardPage.NAMP);DashboardPage.setCurrent(DashboardPage.NAMP);
        r.setTabScroll(DashboardPage.reveal(DashboardPage.NAMP,0));
        MediaState state=new MediaState();
        Canvas blank=frame(r,state,480,800);blank.write(folder+"/namp-idle.png");
        check(blank.texts.contains("재생 중인 곡 없음")&&r.amp.session()==0);
        check(blank.texts.contains("레트로오디오"));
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
        String[] tracks=new String[]{"Night Drive","유리빛 도로","After Hours","새벽 두 시","Neon Boulevard","Low Light","하늘을 달려","Summer Tape","오래된 카세트"};
        r.amp.setQueue(new AmpQueue(new long[tracks.length],tracks,"Night Drive"));
        r.amp.spectrum=new AmpSpectrum(15);
        byte[] fft=new byte[1024];
        for(int k=1;k<430;k++)fft[2*k]=(byte)(1+(int)(Math.pow(.5+.5*Math.sin(Math.log(k)*3.65+.6),2)*45));
        byte[] wave=new byte[1024];
        for(int k=0;k<wave.length;k++)wave[k]=(byte)(128+32*Math.cos(k*.037)+17*Math.sin(k*.18));
        r.amp.spectrum.accept(fft,wave,44100,1050);
        Canvas live=frame(r,state,480,1100);
        check(live.texts.contains("유리빛 도로")&&live.texts.contains("iPod")&&r.amp.session()==15);
        Telemetry.Sample[] held=new Telemetry.Sample[Telemetry.LABELS.length];
        sample(0,7900);sample(8,2);
        data.displaySnapshot(61000,held);
        check(FloatPanel.value(held,0)==7900&&Float.isNaN(FloatPanel.value(held,0,true)));
        check(Float.isNaN(FloatPanel.shiftLevel(held,VehicleProfile.VELOSTER_N)));
        check(FloatPanel.value(held,FloatPanel.QUAD_P)==35&&Float.isNaN(FloatPanel.value(held,FloatPanel.QUAD_P,true)));
        held[Telemetry.TPMS_FR]=new Telemetry.Sample(36,true,false,true,false,5);
        check(FloatPanel.value(held,FloatPanel.QUAD_P)==35&&FloatPanel.value(held,FloatPanel.QUAD_P,true)==36);
        sample(0,3580);
        check(live.texts.contains("3580")&&live.texts.contains("엔진 회전수"));
        live.write(folder+"/namp.png");
        UiText.configure("en","en");
        PitRenderer englishDeck=new PitRenderer();
        englishDeck.setPage(DashboardPage.NAMP);
        englishDeck.setTabScroll(DashboardPage.reveal(DashboardPage.NAMP,0));
        englishDeck.amp().restore(0,0,1);
        englishDeck.amp().spectrum=new AmpSpectrum(15);
        englishDeck.amp().spectrum.accept(fft,wave,44100,1050);
        MediaState en=new MediaState();
        en.update(2,true,"Night Drive",true,"Neon City",true,93000,true,228000,false,1000);
        en.playback(2,1);
        frame(englishDeck,en,480,1100);
        englishDeck.amp().setQueue(new AmpQueue(new long[tracks.length],new String[]{"Night Drive","Glass Road","After Hours","2 AM","Neon Boulevard","Low Light","Skyline","Summer Tape","Old Cassette"},"Night Drive"));
        frame(englishDeck,en,480,1100).write(folder+"/namp-en.png");
        check(englishDeck.amp().tap(395,68));
        check(englishDeck.amp().skin==RetroAudioFace.JET);
        frame(englishDeck,en,425,1100).write(folder+"/retro-jet-en.png");
        englishDeck.trim(-1);
        UiText.configure("ko","ko");
        // A single short peak between the old 76 sampled points must be visible.
        byte[] impulse=new byte[1024];
        java.util.Arrays.fill(impulse,(byte)128);
        r.amp.spectrum.accept(fft,impulse,44100,1050);
        Canvas silent=frame(r,state,480,1100);
        impulse[3]=(byte)255;
        r.amp.spectrum.accept(fft,impulse,44100,1050);
        check(frame(r,state,480,1100).pixel(40,145)!=silent.pixel(40,145));
        r.amp.spectrum.accept(fft,wave,44100,1050);
        int original=r.amp.layout();
        java.lang.reflect.Field face=NAmpCluster.class.getDeclaredField("face");
        face.setAccessible(true);
        NAmpCluster invalid=new NAmpCluster();
        invalid.restore(7<<15,0,1);
        check(invalid.layout()==0);
        for(int skin=1;skin<=5;skin++){
            android.graphics.Bitmap old=(android.graphics.Bitmap)face.get(r.amp);
            int choice=skin%5;
            check(r.screenTap(DashboardPage.NAMP,skin==1?395:659,68));
            check(old.isRecycled());
            Canvas changed=frame(r,state,480,1100);
            check(r.amp.skin==choice&&r.amp.consume()==NAmpCluster.NONE);
            check(changed.texts.contains("네온시티 - Night Drive")&&r.amp.session()==15);
            check(changed.texts.contains("유리빛 도로")== (choice<=2));
            check(changed.texts.contains("3580")== (choice<=1));
            if(choice==0)break;
            if(choice==2){
                check(changed.texts.contains("Fire"));
                r.amp.spectrum=null;
                Canvas noSignal=frame(r,state,480,1100);
                check(noSignal.pixel(560,320)!=changed.pixel(560,320));
                r.amp.spectrum=new AmpSpectrum(15);
                r.amp.spectrum.accept(fft,wave,44100,1050);
            }
            changed.write(folder+"/retro-audio-"+choice+".png");
            if(choice<=2){
                check(r.amp.beginAdjust(154,choice==1?453:314));
                r.amp.adjust(154,choice==1?411:272,true);
                check(frame(r,state,480,1100).texts.contains("새벽 두 시"));
                check(r.amp.tap(298,choice==1?412:215));
                check(frame(r,state,480,1100).texts.contains("유리빛 도로"));
            }
            NAmpCluster copy=new NAmpCluster();
            copy.restore(r.amp.layout(),0,1);
            check(copy.skin==choice&&copy.layout()==r.amp.layout());
            int ty=r.amp.transportY(),tx=r.amp.transportX();
            boolean desktop=choice==2||choice==3;
            check(r.amp.tap(tx+(desktop?140:20),ty)&&r.amp.consume()==-1);
            check(r.amp.tap(tx+180,ty)&&r.amp.consume()==1);
            check(r.amp.tap(tx+(desktop?60:100),ty)&&r.amp.consume()==0);
            check(r.amp.beginAdjust(r.amp.gainX(),r.amp.adjustY())&&r.amp.adjustingDisplay());
            r.amp.adjust(r.amp.gainX()+32,r.amp.adjustY(),true);
            check(r.amp.sensitivity()==0);
            int sx=r.amp.switchesX(),sy=r.amp.switchesY();
            check(r.amp.tap(sx+30,sy));
            int keyY=choice==1?452:choice==2?426:r.amp.dockTop()+170;
            check(r.amp.tap(740,keyY)&&r.amp.tap(740,keyY));
            Canvas mixer=frame(r,state,425,1100);
            check(mixer.texts.contains("°C")&&mixer.texts.contains("3580")&&r.amp.tap(740,keyY));
            mixer.write(folder+"/mixer-"+choice+".png");
            check(r.amp.tap(sx+96,sy));
            Canvas list=frame(r,state,480,1100);
            check(list.texts.contains("유리빛 도로"));
            list.write(folder+"/playlist-"+choice+".png");
            check(r.amp.tap(sx+96,sy));
            int before=r.amp.layout();
            if(choice==RetroAudioFace.JET){
                check(!r.amp.tap(122,119)&&r.amp.layout()==before);
                // Jet-Audio always renders the same spectrum regardless of the saved scope.
                r.amp.restore(before^1,0,1);
                Canvas other=frame(r,state,480,1100);
                for(int x=54;x<444;x++)for(int y=104;y<150;y++)
                    check(changed.pixel(x,y)==other.pixel(x,y));
                r.amp.restore(before,0,1);
                frame(r,state,425,1100).write(folder+"/retro-bars-1.png");
                continue;
            }
            if(choice>=3){
                for(int i=0;i<4;i++){
                    int saved=r.amp.layout();
                    NAmpCluster restoredFilm=new NAmpCluster();
                    restoredFilm.restore(saved,0,1);
                    check(restoredFilm.layout()==saved);
                    Canvas movie=frame(r,state,480,1100+50*i);
                    if(choice==RetroAudioFace.GOM&&i==3){
                        int left=800,right=0,top=480,bottom=0;
                        for(int y=88;y<352;y++)for(int x=5;x<795;x++){
                            if((movie.pixel(x,y)&0xffffff)==0)continue;
                            left=Math.min(x,left);right=Math.max(x,right);
                            top=Math.min(y,top);bottom=Math.max(y,bottom);
                        }
                        if(right-left+1!=56||bottom-top+1!=29)
                            throw new AssertionError("DVD size "+(right-left+1)+"x"+(bottom-top+1));
                    }
                    movie.write(folder+"/film-"+choice+"-"+i+".png");
                    check(r.amp.tap(400,i%2==0?210:337)&&r.amp.layout()!=saved&&r.amp.consume()==NAmpCluster.NONE);
                }
                check(before==r.amp.layout());
                continue;
            }
            int x=540,y=200;
            check(r.amp.tap(x,y)&&r.amp.layout()!=before);
            if(choice==2)check(r.amp.tap(x,y));
            frame(r,state,425,1100).write(folder+"/retro-bars-"+choice+".png");
            check(r.amp.tap(x,y)&&r.amp.layout()==before);
        }
        check(r.amp.layout()==original);
        check(r.amp.skin==RetroAudioFace.WINAMP);
        RetroScenes tour=new RetroScenes();
        for(int step=0;step<660;step++)check(tour.render(0,step*100,70,3600,.2f));
        NAmpCluster perSkin=new NAmpCluster();
        perSkin.restore(3<<15,0,1);
        check(perSkin.tap(320,200)&&perSkin.tap(650,65)&&perSkin.tap(320,200)&&perSkin.tap(320,200));
        int pair=perSkin.layout();
        check(((pair>>20)&3)==1&&((pair>>22)&3)==2);
        perSkin.restore(pair,0,1);check(perSkin.layout()==pair);
        // The DVD mark remains fully visible through changes of direction and tint.
        RetroScenes dvd=new RetroScenes();
        int lastInk=0,changes=0;
        for(int step=0;step<100;step++){
            dvd.render(7,step*100,0,0,0);
            int ink=0,lit=0;
            for(int pixel:dvd.pixels)if(pixel!=0xff000000){lit++;ink=pixel;}
            check(lit>1200&&dvd.dvdX>=0&&dvd.dvdX<=1&&dvd.dvdY>=0&&dvd.dvdY<=1);
            if(lastInk!=0&&lastInk!=ink)changes++;
            lastInk=ink;
        }
        check(changes>=7);
        for(int n=0;n<8;n++){
            RetroScenes scene=new RetroScenes();
            check(scene.render(n,1100,Float.NaN,Float.NaN,0));
            int[] still=scene.pixels.clone();
            float firstX=scene.dvdX,firstY=scene.dvdY;
            check(!scene.render(n,1110,0,0,0));
            for(int i=1;i<6;i++)check(scene.render(n,1100+i*50,83,3700,.6f));
            if(n==7)check(firstX!=scene.dvdX&&firstY!=scene.dvdY);
            else check(!java.util.Arrays.equals(still,scene.pixels));
        }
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
        r.amp.tap(78,154);
        r.amp.tap(401,165);
        r.amp.tap(449,165);
        int layout=r.amp.layout();
        r.setPage(DashboardPage.OVERVIEW);r.trim(DashboardPage.OVERVIEW);
        check(r.amp.layout()==layout);
        NAmpCluster restored=new NAmpCluster();
        restored.restore(layout,.25f,1.5f);
        check(restored.layout()==layout&&restored.sensitivity()==.25f&&restored.decay()==1.5f);
        state.update(1,true,"다른 화면에서 들은 곡",true,"다른 밴드",true,0,true,160000,false,1250);
        r.setPage(DashboardPage.NAMP);
        r.amp.tap(78,154);r.amp.tap(401,165);r.amp.tap(449,165);
        state.update(1,true,"새 트랙",true,"두 번째 밴드",true,0,true,200000,false,1300);
        Canvas bt=frame(r,state,425,1300);
        check(bt.texts.contains("다음 곡 정보 없음")&&!bt.texts.contains("유리빛 도로")&&bt.texts.contains("밴드 - 첫 번째 곡")&&r.amp.session()==13);
        check(bt.texts.contains("다른 밴드 - 다른 화면에서 들은 곡"));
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
        String[] many=new String[521];
        for(int i=0;i<many.length;i++)many[i]="Track "+i;
        state.mode(0x34);
        state.update(2,true,many[305],true,"Test",true,7000,true,120000,false,16000);
        frame(r,state,480,16000);
        r.amp.setQueue(new AmpQueue(new long[many.length],many,many[305]));
        Canvas full=frame(r,state,480,16100);
        check(full.texts.contains("Track 303")&&full.texts.contains("Test - Track 305")&&full.texts.contains("Track 313"));
        full.write(folder+"/namp-queue.png");
        check(r.amp.tap(561,68)&&frame(r,state,480,16110).texts.contains("최근 재생"));
        check(r.amp.tap(561,68)&&frame(r,state,480,16120).texts.contains("Track 313"));
        check(r.amp.beginAdjust(603,260));
        r.amp.adjust(604,172,true);
        check(frame(r,state,480,16200).texts.contains("Track 317"));
        check(r.amp.beginAdjust(787,393));
        r.amp.adjust(787,393,true);
        r.amp.preview="휠 후보";
        Canvas bottom=frame(r,state,480,16300);
        check(bottom.texts.contains("Track 520")&&bottom.texts.contains("휠 후보")&&!bottom.texts.contains("Track 305"));
        bottom.write(folder+"/namp-end.png");
        r.amp.preview="";
        check(r.amp.tap(558,98)&&frame(r,state,480,16400).texts.contains("Test - Track 305"));
        check(r.amp.consume()==NAmpCluster.NONE);
        state.mode(0x31);
        state.update(0,true,"USB track",false,null,true,1000,false,0,false,17000);
        frame(r,state,480,17000);
        r.amp.setQueue(new AmpQueue(null,many,"USB track"));
        Canvas usb=frame(r,state,480,17100);
        check(usb.texts.contains("USB · 제목순")&&usb.texts.contains("Track 0"));
        usb.write(folder+"/namp-usb.png");
        check(frame(r,state,480,100000).texts.contains("--"));
        data.clear();r.setListOpen(true);
        Canvas menu=frame(r,state,480,1400);
        check(java.util.Collections.frequency(menu.texts,"레트로오디오")==2);
        menu.write(folder+"/namp-menu.png");
        UiText.configure("en","en");
        Canvas english=frame(r,state,480,1500);
        check(java.util.Collections.frequency(english.texts,"Retro Audio")==2);
        english.write(folder+"/namp-menu-en.png");
        r.trim(-1);
        DashboardPage.setCurrent(DashboardPage.OVERVIEW);UiText.configure("en","en");
    }
}
