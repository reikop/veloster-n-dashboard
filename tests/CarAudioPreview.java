package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import com.veloster.i18n.UiText;

/** Host-only synthetic Visualizer captures. No audio files or device services. */
public final class CarAudioPreview {
    private static final int PAGE=DashboardPage.CAR_AUDIO, SKINS=6;
    private static final Telemetry DATA=new Telemetry();

    // Centers measured on the 800 x 428 panel images, independent of the runtime hit regions.
    // Each row is a deck, starting with NIGHTWAVE. The first number is the row's y coordinate.
    private static final int[][] PRESETS={
        {389,83,134,185,235,286,337},
        {184,146,250,352,452,553,654},
        {385,400,460,512,569,632,699},
        {394,185,264,341,431,516,586},
        {381,248,308,369,429,490,552},
        {160,254,313,372,430,489,548}
    };
    private static final int[] MODES={10,5,6,12,2,4};
    private static final int[][] DISPLAY={{655,389},{769,361},{755,305},{159,345},{629,382},{527,381}};
    private static final int[][] ILLUM={{764,131},{699,322},{348,385},{752,323},{300,120},{649,159}};
    private static final int[][] VOLUME={{94,282},{100,322},{156,306},{35,192},{78,369},{83,363}};
    private static final int[][][] TRANSPORT={
        {{467,389},{530,389},{595,389}},
        {{653,322},{699,322},{745,322}},
        {{252,348},{65,264},{305,348}},
        {{538,345},{727,399},{635,345}},
        {{678,369},{720,369},{758,369}},
        {{365,295},{418,334},{424,295}}
    };
    private static boolean tap(PitRenderer r,int x,int y){return r.screenTap(PAGE,x,y+52);}
    private static boolean tap(PitRenderer r,int[] center){return tap(r,center[0],center[1]);}
    private static boolean preset(PitRenderer r,int skin,int target){
        return tap(r,PRESETS[skin][target+1],PRESETS[skin][0]);
    }

    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError("Car Audio: "+message);
    }

    private static Canvas frame(PitRenderer r,MediaState media,long now,int height){
        Canvas c=new Canvas(800,height);
        r.draw(c,800,height,false,DATA,now,6500,false,media.snapshot(now));
        return c;
    }

    // Sparse real/imaginary bins of a 1024-point FFT plus signed excursions about 128.
    // Two samples put some peak markers slightly above the falling columns.
    private static AmpSpectrum capture(int session,long now){
        int[] bins={1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,18,21,28,32,40,47,57,68,82,101,123,151,178,217,265,310,395};
        int[] gains={3,8,18,34,47,31,12,16,21,14,28,22,29,16,12,8,12,7,6,12,19,37,22,14,6,2,4,9,12,6,3,1};
        byte[] fft=new byte[1024],wave=new byte[1024];
        java.util.Random noise=new java.util.Random(730);
        for(int i=0;i<wave.length;i++)wave[i]=(byte)(128+noise.nextInt(111)-55+noise.nextInt(71)-35);
        AmpSpectrum input=new AmpSpectrum(session,AmpSpectrum.Mode.CAR_AUDIO);
        for(int pass=0;pass<2;pass++){
            for(int i=0;i<bins.length;i++){
                int value=pass==0&&i%3!=1?gains[i]*2:gains[i];
                fft[bins[i]*2]=(byte)value;
                fft[bins[i]*2+1]=(byte)(-value/3);
            }
            input.accept(fft,wave,44100,now-100+100*pass);
        }
        return input;
    }

    private static MediaState track(int source,boolean english){
        MediaState media=new MediaState();
        media.update(source,true,english?"Midnight City":"사건의 지평선",true,english?"M83":"윤하",
                true,83000,true,english?243000:300000,false,1000);
        media.album(source,english?"Hurry Up, We're Dreaming":"END THEORY");
        media.playback(source,1);
        return media;
    }

    private static int differences(Canvas a,Canvas b){
        int count=0;
        for(int y=65;y<411;y+=4)for(int x=16;x<784;x+=4)if(a.pixel(x,y)!=b.pixel(x,y))count++;
        return count;
    }

    private static void displays(PitRenderer r,MediaState media,int skin,long now,String folder)throws Exception{
        CarAudioCluster deck=r.carAudio();
        long original=deck.layout();
        int mode=deck.mode;
        Bitmap panel=deck.panel;
        check(panel!=null&&panel.getConfig()==Bitmap.Config.RGB_565,"cached receiver face");
        check(panel.getWidth()==800&&panel.getHeight()==428,"receiver panel dimensions");
        String path=folder+"/car-audio-"+deck.deck.name+"-mode-";
        Canvas previous=null;
        for(int i=0;i<MODES[skin];i++){
            check(deck.mode==i,"display "+i+" on skin "+skin);
            if(skin==1&&i==1){
                for(int j=6;j>=0;j--){
                    deck.spectrum=capture(13,now-j*60);
                    frame(r,media,now-j*60,480);
                }
            }
            Canvas next=frame(r,media,now,480);
            boolean meter=skin==0||skin==1&&i<4||skin==2&&i==0||skin==3&&i!=10||skin==4||skin==5&&i<2;
            check(deck.session()==(meter?13:0),"capture only for visible meters "+skin+"/"+i);
            if(previous!=null)check(differences(previous,next)>15,"distinct display "+i+" on skin "+skin);
            if((skin==2||skin==5)&&i==3)check(next.texts.contains("END THEORY"),"album page");
            if(skin==4&&i==1){
                for(int x=96;x<704;x+=4)for(int y=86;y<178;y+=4)
                    check(previous.pixel(x,y)==next.pixel(x,y),"MPM meters remain in place");
            }
            check(panel==deck.panel&&!panel.isRecycled(),"display switch keeps cached face");
            next.write(path+i+".png");
            // A different media session must not leak the old bars into any pattern.
            deck.spectrum=capture(11,now);
            Canvas foreign=frame(r,media,now,480);
            deck.spectrum=null;
            Canvas missing=frame(r,media,now,480);
            check(differences(missing,foreign)==0,"lost signal on skin "+skin+" mode "+i);
            if(meter&&skin!=4)
                check(missing.texts.contains("NO SIGNAL"),"no signal label on skin "+skin+" mode "+i);
            if(skin==3&&i==10)check(!missing.texts.contains("NO SIGNAL"),"S.A Off stays off");
            deck.spectrum=capture(13,now);
            previous=next;
            check(tap(r,300,120)&&deck.mode==(i+1)%MODES[skin],"cycle display on skin "+skin);
            check(deck.consume()==NAmpCluster.NONE,"display tap cannot control transport");
        }
        check(deck.layout()==original,"display round trip");
        if(skin==0){
            for(int i=9;i>=0;i--)check(tap(r,57,49+11*i)&&deck.mode==i&&deck.light==0,"pattern key "+i);
            check(tap(r,57,115)&&deck.mode==6&&tap(r,DISPLAY[skin]),"SPEC off");
            check(deck.session()==13,"lower RMS/PEAK stay live with SPEC off");
            long off=deck.layout();
            frame(r,media,now,480).write(path+"10.png");
            deck.restore(original);deck.restore(off);
            check(tap(r,DISPLAY[skin])&&deck.mode==6&&deck.layout()!=off,"SPEC restores selection");
            check(tap(r,DISPLAY[skin])&&tap(r,57,49)&&deck.mode==6&&deck.layout()!=off,"blank window resumes selection");
            deck.restore(original);
        }
        if(skin==4){
            check(tap(r,570,79)&&deck.mode==1,"right meter toggles clock");
            check(tap(r,400,303)&&deck.mode==0,"MX406 display returns to track");
        }
        check(deck.illuminationHold(300,skin==3?155:172)&&deck.light==1,"analyzer hold "+skin);
        deck.restore(original);
        boolean hold=skin==1||skin==4;
        boolean changed=hold?deck.illuminationHold(ILLUM[skin][0],ILLUM[skin][1]+52):tap(r,ILLUM[skin]);
        check(changed&&deck.light==1&&deck.consume()==NAmpCluster.NONE,"illumination "+skin);
        int reads=android.graphics.BitmapFactory.reads;
        frame(r,media,now,480).write(folder+"/car-audio-"+skin+"-illum.png");
        check(android.graphics.BitmapFactory.reads==reads+1&&deck.panel.getConfig()==Bitmap.Config.RGB_565,
                "reload one RGB565 panel for illumination "+skin);
        check(tap(r,DISPLAY[skin])&&deck.mode==(skin==0?mode:1),"physical display control "+skin);
        if(skin==0)check(tap(r,DISPLAY[skin])&&tap(r,60,148),"SPEC on and RING selected");
        else for(int i=2;i<MODES[skin];i++)check(tap(r,DISPLAY[skin])&&deck.mode==i,"physical display "+i);
        check(deck.consume()==NAmpCluster.NONE,"physical display keys cannot send media commands");
        long saved=deck.layout();
        // Re-tapping the active tab may change only the deck, never the per-deck presets.
        for(int step=1;step<=SKINS;step++){
            deck.nextSkin();
            int expected=(skin+step)%SKINS;
            check(deck.skin==expected&&deck.layout()==((saved&~7L)|expected),"tab cycle "+skin+" -> "+expected);
            check(deck.consume()==NAmpCluster.NONE,"tab must not control playback");
        }
        check(deck.mode==MODES[skin]-1&&deck.light==1,"tab round trip restores display and lighting");
        check(deck.swipe(-140,0)&&deck.light==0,"other presets keep their colours");
        check(deck.swipe(140,0)&&deck.layout()==saved&&deck.light==1,"return to customised skin");
        deck.restore(original);
        deck.restore(saved);
        check(deck.layout()==saved&&deck.mode==MODES[skin]-1&&deck.light==1,"restore display and illumination");
        deck.restore(original);
    }

    private static void playbackChanges(PitRenderer r,MediaState media){
        CarAudioCluster deck=r.carAudio();
        // NIGHTWAVE BLUE. Inspect the middle of the two lowest columns,
        // clear of the peak dot, on the very first render after a bass hit.
        deck.restore(0);
        deck.spectrum=new AmpSpectrum(13,AmpSpectrum.Mode.CAR_AUDIO);
        byte[] fft=new byte[1024];
        check(deck.spectrum.accept(fft,null,44100,5000),"first receiver frame");
        Canvas quiet=frame(r,media,5000,480);
        fft[2]=fft[3]=127;
        check(deck.spectrum.accept(fft,null,44100,5012),"request bass redraw");
        Canvas hit=frame(r,media,5013,480);
        check(hit.pixel(115,145)!=quiet.pixel(115,145)&&hit.pixel(133,145)==quiet.pixel(133,145),
                "first render shows the new low bin only");
        fft[2]=fft[3]=0;
        check(deck.spectrum.accept(fft,null,44100,5108),"request release redraw");
        check(frame(r,media,5108,480).pixel(115,145)==quiet.pixel(115,145),"receiver release");
        deck.restore(3);
        for(int i=1;i<=11;i++)check(tap(r,DISPLAY[3]),"reach scan");
        for(int i=0;i<=10;i++){
            long now=8000+5000*i;
            deck.spectrum=capture(13,now);
            Canvas live=frame(r,media,now,480);
            check(live.texts.contains("S.A Scan")&&live.texts.contains(i==9?"Seashore":"SPEANA "+(i%10+1)),
                    "Kenwood scan order "+i);
        }
        deck.restore(1);
        check(tap(r,DISPLAY[1])&&deck.mode==1,"select SA-2");
        deck.spectrum=capture(13,60000);
        frame(r,media,60000,480);
        Canvas deep=frame(r,media,60100,480);
        MediaState changed=track(1,true);
        Canvas reset=frame(r,changed,60100,480);
        frame(r,changed,60500,480);
        deck.spectrum=capture(13,60600);
        Canvas fresh=frame(r,changed,60600,480);
        int diff=0;
        for(int y=116;y<180;y+=2)for(int x=80;x<720;x+=2){
            if(reset.pixel(x,y)!=deep.pixel(x,y))diff++;
            check(reset.pixel(x,y)==fresh.pixel(x,y),"SA-2 history clears on track changes and signal loss");
        }
        check(diff>50,"SA-2 uses multiple frames");
        deck.restore(0);
    }

    private static void volume(PitRenderer r,MediaState media,int skin,long now)throws Exception{
        CarAudioCluster deck=r.carAudio();
        ReceiverKnob knob=deck.knob;
        long original=deck.layout();
        int x=VOLUME[skin][0],y=VOLUME[skin][1]+52;
        check(!knob.begin(skin,400,180),"analyzer remains independent");
        if(skin==3){
            check(knob.begin(skin,x,y-24)&&knob.drag(x,y-24,true)==1,"volume rocker up");
            check(knob.begin(skin,x,y+24)&&knob.drag(x,y+24,true)==-1,"volume rocker down");
        }else{
            check(!tap(r,VOLUME[skin]),"no illumination from a volume knob");
            check(knob.begin(skin,x-25,y)&&knob.drag(x-25,y,true)==-1,"left detent");
            check(knob.begin(skin,x+25,y)&&knob.drag(x+25,y,true)==1,"right detent");
            check(knob.begin(skin,x,y)&&knob.drag(x,y-18,false)==1&&knob.drag(x,y-18,true)==0,"shaft drag");
            check(knob.begin(skin,x,y-32)&&knob.drag(x+14,y-30,false)==1,"clockwise");
            check(knob.drag(x,y-32,true)==-1,"anticlockwise");
            check(knob.begin(skin,x-31,y+5)&&knob.drag(x-31,y-6,false)==1,"clockwise across angle boundary");
            check(knob.begin(skin,x-31,y-6)&&knob.drag(x-31,y+5,false)==-1,"anticlockwise across angle boundary");
            knob.cancel();
            check(knob.drag(x-31,y+12,true)==0,"cancel knob");
        }
        deck.volume(0,false);
        Canvas low=frame(r,media,now,480);
        deck.volume(45,false);
        Canvas high=frame(r,media,now+400,480);
        check(low.texts.contains("VOL 00")&&high.texts.contains("VOL 45"),"factory range");
        int changed=0;
        for(int a=x-22;a<=x+22;a++)for(int b=y-31;b<=y+31;b++)if(low.pixel(a,b)!=high.pixel(a,b))changed++;
        check(changed>20,"knob or rocker moves "+skin);
        deck.volume(20,true);
        check(frame(r,media,now+410,480).texts.contains("MUTE"),"mute");
        deck.volume(-1,false);
        check(frame(r,media,now+430,480).texts.contains("VOL --"),"unavailable");
        check(deck.layout()==original&&deck.consume()==NAmpCluster.NONE,"no media key or preset from volume");
    }

    private static void controls(PitRenderer r,int skin){
        CarAudioCluster deck=r.carAudio();
        for(int i=0;i<3;i++){
            check(tap(r,TRANSPORT[skin][i]),"transport "+i+" on skin "+skin);
            check(deck.consume()==i-1&&deck.consume()==NAmpCluster.NONE,"consume transport once");
        }
        long original=deck.layout();
        for(int target=0;target<SKINS;target++){
            deck.restore(skin);
            check(preset(r,skin,target)&&deck.layout()==target,"preset "+skin+" -> "+target);
            check(deck.consume()==NAmpCluster.NONE,"preset must not send a media command");
        }
        deck.restore(original);
        check(!deck.swipe(15,0)&&!deck.swipe(30,160)&&deck.layout()==original,"ignore short and vertical gestures");
        check(deck.swipe(-140,0)&&deck.layout()%8==(skin+1)%SKINS,"swipe forward "+skin);
        check(deck.swipe(140,0)&&deck.layout()==original,"swipe back "+skin);
        check(deck.consume()==NAmpCluster.NONE,"display controls do not send transport");
    }

    public static void render(String folder)throws Exception{
        UiText.configure("ko","ko");
        DashboardPage.setCurrent(PAGE);
        PitRenderer r=new PitRenderer();
        r.setPage(PAGE);
        r.setTabScroll(DashboardPage.reveal(PAGE,0));
        CarAudioCluster deck=r.carAudio();
        deck.load(new android.content.Context().getAssets());
        int old=3|(14<<3)|(13<<15)|(12<<23)|(1<<27)|(2<<28);
        deck.restore(CarAudioCluster.legacyLayout(old));
        check(deck.skin==3&&deck.mode==2&&!deck.hold&&deck.gain==2&&deck.light==4,"v1 Kenwood settings");
        check(preset(r,3,0)&&deck.mode==3&&deck.light==4,"v1 meters become NIGHTWAVE DIAL");
        check(preset(r,0,5)&&deck.mode==0&&deck.light==4,"v1 Bremen colour");
        check(CarAudioCluster.legacyLayout(-1)==0,"reject corrupted v1 settings");
        deck.restore(-1);
        check(deck.layout()==0,"invalid preference falls back to default");
        check(tap(r,765,95)&&deck.layout()!=0,"LEVEL first step");
        long first=deck.layout();
        check(tap(r,765,95)&&deck.layout()!=first&&deck.layout()!=0,"LEVEL second step");
        check(tap(r,765,95)&&deck.layout()==0,"LEVEL wraps after three taps");
        deck.restore(first);
        check(deck.layout()==first,"restore LEVEL");
        deck.restore(0);
        check(tap(r,765,60)&&!deck.hold,"NIGHTWAVE peak hold off");
        check(preset(r,0,3)&&deck.layout()%8==3&&!deck.hold,"peak hold is shared");
        check(tap(r,267,345)&&deck.hold,"Kenwood EQ peak hold on");
        deck.restore(0);
        Canvas idle=frame(r,new MediaState(),900,480);
        check(deck.session()==0&&r.amp==null,"no capture or Retro Audio for an idle receiver");
        idle.write(folder+"/car-audio-idle.png");
        MediaState media=track(1,false);
        for(int skin=0;skin<SKINS;skin++){
            check(deck.layout()%8==skin,"current skin "+skin);
            UiText.configure("ko","ko");
            long now=1100+skin*500;
            volume(r,media,skin,now-450);
            deck.volume(24,false);
            deck.spectrum=capture(13,now);
            Canvas live=frame(r,media,now,480);
            check(deck.session()==13&&live.texts.contains("사건의 지평선")&&live.texts.contains("윤하"),
                    "Bluetooth session and metadata "+skin);
            check(deck.showsMusic()&&deck.ownsMediaToggle(),"no extra media button or track popup");
            live.write(folder+"/car-audio-"+skin+".png");
            UiText.configure("en","en");
            frame(r,track(1,true),now,480).write(folder+"/car-audio-"+skin+"-en.png");
            UiText.configure("ko","ko");
            frame(r,media,now,425).write(folder+"/car-audio-"+skin+"-short.png");
            displays(r,media,skin,now,folder);
            Canvas stale=frame(r,media,now+350,480);
            if(skin==0)stale.write(folder+"/car-audio-stale.png");
            check(differences(live,stale)>100,"expired capture must clear the analyser "+skin);
            deck.spectrum=capture(11,now+350);
            Canvas foreign=frame(r,media,now+350,480);
            check(differences(stale,foreign)==0,"reject another source's capture "+skin);
            controls(r,skin);
            deck.swipe(-140,0);
        }
        deck.spectrum=capture(13,4200);
        media.playback(1,0);
        frame(r,media,4200,480).write(folder+"/car-audio-paused.png");
        check(deck.session()==0,"release capture on pause");
        int[] sessions={11,13,15,0,0}; // USB, Bluetooth, iPod, CarPlay, Android Auto
        for(int i=0;i<sessions.length;i++){
            frame(r,track(i,true),4300+i*10,480);
            check(deck.session()==sessions[i],"playback source "+i);
        }
        playbackChanges(r,track(1,false));
        r.setListOpen(true);
        for(String lang:new String[]{"ko","en"}){
            UiText.configure(lang,lang);
            Canvas menu=frame(r,media,4500,480);
            menu.write(folder+"/car-audio-menu-"+lang+".png");
            String name=lang.equals("ko")?"카오디오":"Car Audio";
            check(java.util.Collections.frequency(menu.texts,name)==1,"only the picker label "+name);
        }
        r.trim(-1);
        check(deck.spectrum==null&&deck.panel==null,"release capture and graphics on trim");
        DashboardPage.setCurrent(DashboardPage.OVERVIEW);
        UiText.configure("en","en");
    }

    public static void main(String[] args)throws Exception{
        render(args[0]);
        System.out.println("PASS: Car Audio skins, controls, playback sessions and signal loss");
    }
}
