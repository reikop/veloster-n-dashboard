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
    private static void noVehicleGauges(Canvas c){
        for(String name:new String[]{"RPM","km/h","PS","N·m","OIL","ECT","IAT","LIVE","PEAK","RESET","엔진 회전수","3580"})
            check(!c.texts.contains(name));
    }
    private static final class Sound implements AmpEq.Port {
        volatile int[] value=EqCurve.PRESETS[1];
        volatile boolean active=true;
        public AmpEq.State exchange(int[] next,String output){
            if(next!=null)value=next;
            if(output!=null)active="on".equals(output);
            return new AmpEq.State(value,null,active?EqCurve.ACTIVE:EqCurve.OFF,5,true,15);
        }
    }
    private static void awaitEq(AmpEq tone)throws Exception{
        for(int i=0;i<500&&(tone.state()==null||tone.state().code==EqCurve.APPLYING);i++)Thread.sleep(5);
        check(tone.state()!=null&&tone.state().code==EqCurve.ACTIVE);
    }
    private static void cassette(String folder,byte[] fft,byte[] wave)throws Exception{
        MediaState state=new MediaState();
        state.update(2,true,"Night Drive",true,"네온시티",true,93000,true,228000,false,1000);
        state.playback(2,1);
        AmpSpectrum input=new AmpSpectrum(15,AmpSpectrum.Mode.CASSETTE);
        input.accept(fft,wave,44100,1050);
        PitRenderer deck=new PitRenderer();
        deck.setPage(DashboardPage.CASSETTE);DashboardPage.setCurrent(DashboardPage.CASSETTE);
        deck.setTabScroll(DashboardPage.reveal(DashboardPage.CASSETTE,0));
        deck.loadDeck(new android.content.Context());
        deck.deck().spectrum=input;
        Canvas running=frame(deck,state,480,1100);
        check(deck.deck().session()==15&&running.texts.contains("RMS")&&running.texts.contains("HOLD"));
        check(!running.texts.contains("— dB")&&deck.amp==null);
        running.write(folder+"/cassette-ko.png");
        UiText.configure("en","en");
        state.update(2,false,null,true,"Neon City",false,-1,false,-1,false,1100);
        frame(deck,state,480,1100).write(folder+"/cassette-en.png");
        UiText.configure("ko","ko");
        // A short transient lights only the peak lamp, even after the waveform falls back.
        state.update(2,false,null,true,"네온시티",false,-1,false,-1,false,1110);
        byte[] transientWave=wave.clone();
        transientWave[7]=(byte)244;
        input.accept(fft,transientWave,44100,1120);
        frame(deck,state,480,1120);
        input.accept(fft,wave,44100,1170);
        Canvas peak=frame(deck,state,480,1170);
        check(peak.pixel(760,101)==0xffff4322&&peak.pixel(574,101)==running.pixel(574,101));
        peak.write(folder+"/cassette-peak.png");
        input.accept(fft,wave,44100,1220);
        check(frame(deck,state,480,1220).pixel(760,101)==running.pixel(760,101));
        // A sustained -2.5 dB signal lights RMS only, even with repeated captures.
        byte[] loud=new byte[1024];
        for(int i=0;i<loud.length;i++)loud[i]=(byte)((i&1)==0?32:224);
        input.accept(fft,loud,44100,1250);
        input.accept(fft,loud,44100,1300);
        Canvas strong=frame(deck,state,480,1300);
        check(strong.pixel(574,101)==0xffff4322&&strong.pixel(760,101)==running.pixel(760,101));
        for(int i=0;i<loud.length;i++)loud[i]=(byte)((i&1)==0?8:248);
        input.accept(fft,loud,44100,1350);
        Canvas both=frame(deck,state,480,1350);
        check(both.pixel(574,101)==0xffff4322&&both.pixel(760,101)==0xffff4322);
        Canvas stale=frame(deck,state,480,1700);
        check(stale.pixel(760,101)==running.pixel(760,101)&&stale.pixel(574,101)==running.pixel(574,101));
        check(stale.texts.contains("— dB")&&stale.pixel(441,321)!=running.pixel(441,321));
        deck.deck().spectrum=new AmpSpectrum(11);
        deck.deck().spectrum.accept(fft,wave,44100,1710);
        check(frame(deck,state,480,1720).texts.contains("— dB"));
        deck.deck().spectrum=input;
        input.accept(fft,wave,44100,1730);
        state.playback(2,0);
        check(frame(deck,state,480,1740).texts.contains("— dB")&&deck.deck().session()==0);
        deck.trim(-1);
        check(deck.deck().spectrum==null);
        cassetteResponse();
        spectro(folder);
        hingedExchange(folder);
        bluetoothExchange();
        exchange(folder);
        DashboardPage.setCurrent(DashboardPage.NAMP);
    }
    private static void cassetteResponse(){
        PitRenderer r=new PitRenderer();
        r.setPage(DashboardPage.CASSETTE);
        r.loadDeck(new android.content.Context());
        MediaState media=new MediaState();
        media.update(2,true,"Night Drive",true,"Band",true,93000,true,228000,false,1000);
        media.playback(2,1);
        // First bass cell on each face, or the RMS strip on the KX-W602.
        int[][] pixels={{441,321},{258,222},{283,225},{289,220},{101,204},{401,246},{531,158}};
        byte[] fft=new byte[1024],pcm=new byte[1024];
        AmpSpectrum input=new AmpSpectrum(15,AmpSpectrum.Mode.CASSETTE);
        r.deck().spectrum=input;
        for(int i=0;i<pixels.length;i++){
            r.deck().restore(i);
            long now=2000+500*i;
            int x=pixels[i][0],y=pixels[i][1];
            fft[2]=fft[3]=0;
            java.util.Arrays.fill(pcm,(byte)128);
            check(input.accept(fft,pcm,44100,now));
            Canvas quiet=frame(r,media,480,now);
            if(i==6)java.util.Arrays.fill(pcm,(byte)32);
            else fft[2]=fft[3]=127;
            check(input.accept(fft,pcm,44100,now+12));
            Canvas hit=frame(r,media,480,now+13);
            check(hit.pixel(x,y)!=quiet.pixel(x,y));
            fft[2]=fft[3]=0;
            java.util.Arrays.fill(pcm,(byte)128);
            check(input.accept(fft,pcm,44100,now+108));
            check(frame(r,media,480,now+109).pixel(x,y)==quiet.pixel(x,y));
        }
        r.trim(-1);
    }
    private static void spectro(String folder)throws Exception{
        PitRenderer renderer=new PitRenderer();
        int page=DashboardPage.CASSETTE;
        renderer.setPage(page);
        renderer.setTabScroll(DashboardPage.reveal(page,0));
        renderer.loadDeck(new android.content.Context());
        CassetteCluster deck=renderer.deck();
        check(deck.skin()==0&&!deck.swipe(-63,0)&&!deck.swipe(90,70));
        AmpSpectrum input=new AmpSpectrum(15,AmpSpectrum.Mode.CASSETTE);
        deck.spectrum=input;
        MediaState state=new MediaState();
        state.update(2,true,"Night Drive",true,"네온시티",true,93000,true,228000,false,1000);
        state.album(2,"Night");
        byte[] fft=new byte[1024],pcm=new byte[1024];
        for(int i=1;i<410;i++)fft[2*i]=(byte)(2+92*Math.pow(.5+.5*Math.sin(Math.log(i)*2.1+.4),3));
        for(int i=0;i<1024;i++)pcm[i]=(byte)(128+72*Math.sin(i*.05)+22*Math.cos(i*.11));
        // Independent coordinates, in the order previous, play, next, stop, pause, inactive key.
        int[][] keys={{498,332,562,332,530,332,594,332,658,332,626,332},
                {560,328,644,328,686,328,518,328,728,328,602,328},
                {485,338,565,338,525,338,605,338,685,338,645,338},
                {707,144,727,184,744,144,727,226,707,309,715,269},
                {596,122,650,165,650,122,602,216,656,216,657,261},
                {504,227,568,227,631,227,568,272,504,272,631,272}};
        int[][] pixels={{258,222},{283,225},{289,220},{101,204},{401,246},{531,158}};
        int[][] covers={{58,407},{112,418},{231,412},{168,406},{164,411},{61,413}};
        android.graphics.Bitmap cover=android.graphics.Bitmap.createBitmap(48,24,android.graphics.Bitmap.Config.ARGB_8888);
        cover.eraseColor(0xff0066dd);
        int[] commands={-1,0,1,5,5,0};
        android.graphics.Bitmap panel=null;
        for(int i=0;i<keys.length;i++){
            long time=2000+2000*i;
            check(deck.swipe(-160,24)&&deck.skin()==i+1);
            check(panel==null||panel.isRecycled());
            state.playback(2,1);input.accept(fft,pcm,44100,time);
            Canvas active=frame(renderer,state,480,time);
            panel=EntryChecks.checkLayer(renderer,"cassette","panel",android.graphics.Bitmap.Config.RGB_565);
            check(panel.getWidth()==800&&panel.getHeight()==428);
            check(active.texts.contains("Night Drive")&&active.texts.contains("PLAY"));
            check(i==5?deck.bank==null:deck.bank.levels.length==(i==0?7:5));
            check(active.texts.contains("네온시티")&&active.texts.contains("C 60"));
            // One decode on entry. The moving components reuse the cached faceplate.
            int reads=android.graphics.BitmapFactory.reads;
            frame(renderer,state,480,time+20);
            check(android.graphics.BitmapFactory.reads==reads);
            check(!renderer.screenTap(page,318,442));
            active.write(folder+"/cassette-"+deck.face.model+".png");
            UiText.configure("en","en");
            try {
                frame(renderer,state,480,time+21).write(folder+"/cassette-"+deck.face.model+"-en.png");
            } finally {
                UiText.configure("ko","ko");
            }
            int[] key=keys[i];
            check(!renderer.screenTap(page,key[2],key[3],key[0],key[1]));
            for(int k=0;k<6;k++){
                check(renderer.screenTap(page,key[k*2],key[k*2+1])==(k!=5));
                check(CassetteCluster.consumeKeyCmd()==commands[k]);
            }
            check(!renderer.screenTap(page,45,90));
            Canvas stale=frame(renderer,state,480,time+301);
            int x=pixels[i][0],y=pixels[i][1];
            check(stale.pixel(x,y)!=active.pixel(x,y));
            input.accept(fft,pcm,44100,time+350);
            state.playback(2,0);
            Canvas paused=frame(renderer,state,480,time+360);
            check(paused.pixel(x,y)==stale.pixel(x,y)&&paused.texts.contains("PAUSE"));
            check(renderer.screenTap(page,key[6],key[7])&&CassetteCluster.consumeKeyCmd()==0);
            check(renderer.screenTap(page,key[2],key[3])&&CassetteCluster.consumeKeyCmd()==2);
            check(deck.needsFrame());
            frame(renderer,state,480,time+600);check(!deck.needsFrame());
            // Wide artwork fits without stretching. An outgoing or missing image leaves no tile.
            int cx=covers[i][0],cy=covers[i][1];
            renderer.setArtwork(cover);
            Canvas illustrated=frame(renderer,state,480,time+650);
            check(illustrated.pixel(cx,cy)==0xff0066dd&&illustrated.pixel(cx,cy-17)!=0xff0066dd);
            renderer.setArtwork(cover,true);
            check(frame(renderer,state,480,time+700).pixel(cx,cy)!=0xff0066dd);
            renderer.setArtwork(null);
            check(frame(renderer,state,480,time+750).pixel(cx,cy)!=0xff0066dd&&!cover.isRecycled());
        }
        check(deck.swipe(135,8)&&deck.skin()==5);
        // Flip sides while switching models without losing the mounted tape.
        state.playback(2,1);
        state.update(2,true,"Reprise",true,"네온시티",true,0,true,180000,false,12500);
        state.album(2,"Night");
        frame(renderer,state,480,12500);
        check(deck.swipe(135,8)&&deck.skin()==4);
        check(frame(renderer,state,480,12800).texts.contains("B"));
        check(deck.swipe(-150,0)&&frame(renderer,state,480,13100).texts.contains("SIDE B"));
        renderer.trim(-1);
        check(deck.skin()==5&&deck.spectrum==null);
        renderer.loadDeck(new android.content.Context());
        check(frame(renderer,state,480,14000).texts.contains("Reprise"));
        renderer.setArtwork(new android.graphics.Bitmap(200,200));
        check(frame(renderer,state,480,14040).texts.contains("Reprise"));
        renderer.setArtwork(null);
        check(deck.swipe(-120,0)&&deck.skin()==6&&deck.bank==null);
        check(deck.swipe(-120,0)&&deck.skin()==0&&deck.bank==null);
        check(frame(renderer,state,480,14100).texts.contains("HOLD"));
        check(deck.swipe(74,0)&&deck.skin()==6);
        deck.restore(-1);check(deck.skin()==0);
        deck.restore(1);deck.restore(7);check(deck.skin()==0);
        // One tap on the mounted cassette advances one model without a transport key or sound.
        int[][] tapes={{209,180},{594,211},{624,185},{584,190},{554,203},{201,188},{290,190}};
        CassetteCluster.cue=0;
        for(int i=0;i<tapes.length;i++){
            int x=tapes[i][0],y=tapes[i][1];
            check(!renderer.screenTap(page,715,410)&&deck.skin()==i);
            check(renderer.screenTap(page,x+2,y-1,x,y)&&deck.skin()==(i+1)%tapes.length);
            check(CassetteCluster.consumeKeyCmd()==0&&CassetteCluster.cue==0);
            check(frame(renderer,state,480,14200+i*40).texts.contains("Reprise"));
            check(deck.takeTransportCue()==0);
        }
        renderer.trim(-1);CassetteCluster.cue=0;
    }
    private static void hinge(Canvas frame,int[] bounds,int layers){
        check(frame.meshes.size()==layers);
        float[] door=frame.meshes.get(layers-1);
        int end=door.length;
        // At 45 degrees the projected top edge clears about 29% of the recess.
        float gap=(door[1]-bounds[1])/(bounds[3]-bounds[1]);
        check(door[0]<bounds[0]&&gap>.28f&&gap<.31f);
        check(door[end-2]==bounds[2]&&door[end-1]==bounds[3]);
        for(int k=0;k<end;k+=2)if(door[k+1]==bounds[3]){
            check(door[k]==bounds[0]);return;
        }
        throw new AssertionError("missing hinge");
    }
    // The Bluetooth widget can send a title, a default picture and the actual cover separately.
    private static void bluetoothExchange(){
        PitRenderer r=new PitRenderer();
        r.setPage(DashboardPage.CASSETTE);
        r.loadDeck(new android.content.Context());r.deck().restore(4);
        MediaState s=new MediaState();
        android.graphics.Bitmap red=new android.graphics.Bitmap(24,24),blue=new android.graphics.Bitmap(24,24);
        red.eraseColor(0xffcd262b);blue.eraseColor(0xff2467dd);
        s.update(1,true,"First",true,"Band",true,35000,true,200000,false,1000);
        s.playback(1,0);r.setArtwork(red);frame(r,s,480,1000);
        s.update(1,true,"Second",true,"Band",true,0,true,180000,false,1100);
        s.artwork(1,false,null,null,true);r.setArtwork(null);
        frame(r,s,480,1100);frame(r,s,480,1400);
        check(r.tapeNeedsFrame()&&r.deck().takeTransportCue()==0);
        s.artwork(1,false,null,new byte[]{1},false);r.setArtwork(blue);
        frame(r,s,480,1550);
        check(r.deck().takeTransportCue()==ShiftBeep.EJECT);
        check(frame(r,s,480,2030).meshes.size()==2&&r.deck().takeTransportCue()==ShiftBeep.WITHDRAW);
        frame(r,s,480,2510);frame(r,s,480,2750);frame(r,s,480,3790);
        // A confirmed album match still reverses even with no image for the next song.
        s.album(1,"Sky");frame(r,s,480,4000);
        s.update(1,true,"Third",true,"Band",true,0,true,180000,false,4050);
        r.setArtwork(null);frame(r,s,480,4050);
        s.album(1,"Sky");frame(r,s,480,4150);
        check(frame(r,s,480,4310).meshes.isEmpty()&&r.deck().takeTransportCue()==ShiftBeep.REVERSE);
        frame(r,s,480,4700);
        // Album name only. No picture broadcast must not leave the door open forever.
        s.update(1,true,"Fourth",true,"Band",true,0,true,180000,false,5000);
        s.album(1,"Sea");frame(r,s,480,5000);
        check(r.deck().takeTransportCue()==ShiftBeep.EJECT);
        check(frame(r,s,480,5480).meshes.size()==2);
        frame(r,s,480,5960);frame(r,s,480,6200);
        check(frame(r,s,480,7240).meshes.isEmpty()&&!r.tapeNeedsFrame());
        // No album or cover, and a pause in widget title delivery during the skip.
        s.update(1,true,"",false,null,false,0,false,0,true,7400);
        frame(r,s,480,7400);frame(r,s,480,8300);
        s.update(1,true,"Fifth",true,"Other",true,0,true,180000,false,8500);
        frame(r,s,480,8500);frame(r,s,480,9300);
        check(r.deck().takeTransportCue()==ShiftBeep.EJECT);
        check(frame(r,s,480,9780).meshes.size()==2);
        r.trim(-1);
    }
    private static void hingedExchange(String folder)throws Exception{
        int[][] doors={{479,129,709,301},{484,108,762,276},{458,106,710,267},
                {438,124,671,318},{89,109,313,279},{110,115,471,352}};
        for(int i=0;i<doors.length;i++){
            PitRenderer r=new PitRenderer();
            int page=DashboardPage.CASSETTE;
            r.setPage(page);r.setTabScroll(DashboardPage.reveal(page,0));
            r.loadDeck(new android.content.Context());r.deck().restore(i+1);
            MediaState state=new MediaState();
            state.update(2,true,"One",true,"Band",true,42000,true,190000,false,1000);
            state.album(2,"Sky");state.playback(2,0);
            android.graphics.Bitmap red=new android.graphics.Bitmap(24,24),blue=new android.graphics.Bitmap(24,24);
            red.eraseColor(0xffcd262b);blue.eraseColor(0xff2467dd);
            r.setArtwork(red);
            check(frame(r,state,480,1000).meshes.isEmpty());
            int reads=android.graphics.BitmapFactory.reads;
            state.update(2,true,"Two",true,"Band",true,0,true,160000,false,1100);
            state.album(2,"Sky");
            frame(r,state,480,1100);
            frame(r,state,480,1239);check(r.deck().takeTransportCue()==0);
            frame(r,state,480,1260);
            check(r.deck().takeTransportCue()==ShiftBeep.REVERSE&&r.deck().takeTransportCue()==0);
            frame(r,state,480,1300);check(r.deck().takeTransportCue()==0);
            Canvas reverse=frame(r,state,480,1350);
            check(reverse.meshes.isEmpty()&&reverse.texts.contains(i==1?"B":"SIDE B")&&r.deck().takeTransportCue()==0);
            frame(r,state,480,1700);
            state.update(2,true,"Three",true,"Band",true,0,true,220000,false,2000);
            state.album(2,"Sea");r.setArtwork(null,true);
            frame(r,state,480,2000);
            check(r.deck().takeTransportCue()==ShiftBeep.EJECT&&r.deck().takeTransportCue()==0);
            Canvas opened=frame(r,state,480,2380);hinge(opened,doors[i],2);
            check(r.deck().takeTransportCue()==0);
            frame(r,state,480,2480);
            check(r.deck().takeTransportCue()==ShiftBeep.WITHDRAW);
            Canvas raised=frame(r,state,480,2760);hinge(raised,doors[i],2);
            float[] seated=opened.meshes.get(0),lifted=raised.meshes.get(0);
            check(lifted[1]<doors[i][1]&&lifted[lifted.length-1]<raised.meshes.get(1)[1]);
            check(lifted[lifted.length-2]-lifted[0]>seated[seated.length-2]-seated[0]);
            r.setArtwork(blue);
            Canvas empty=frame(r,state,480,2960);hinge(empty,doors[i],1);
            check(r.tapeNeedsFrame()); // paused, but the dwell must finish
            hinge(frame(r,state,480,3200),doors[i],1);
            check(r.deck().takeTransportCue()==0);
            frame(r,state,480,3360);
            check(r.deck().takeTransportCue()==ShiftBeep.INSERT);
            Canvas inserting=frame(r,state,480,3440);hinge(inserting,doors[i],2);
            check(inserting.texts.contains(i==1?"A":"SIDE A"));
            check(r.deck().takeTransportCue()==0);
            frame(r,state,480,4000);
            check(r.deck().takeTransportCue()==ShiftBeep.SHUT);
            Canvas shut=frame(r,state,480,4240);
            check(shut.meshes.isEmpty()&&!r.tapeNeedsFrame()&&shut.texts.contains("Three"));
            check(android.graphics.BitmapFactory.reads==reads);
            // Both ends must be inside the bezel, including on decks with the keys directly below.
            int x=doors[i][0]+5,y=doors[i][3];
            check(!r.screenTap(page,x,y-2,x,y+2)&&!r.screenTap(page,x,y+2,x,y-2));
            check(r.deck().skin()==i+1);
            check(r.screenTap(page,x,y-2)&&r.deck().skin()==(i+2)%7);
            r.deck().restore(i+1);
            if(i==5){
                raised.write(folder+"/cassette-hinged-out.png");
                empty.write(folder+"/cassette-hinged-open.png");
                inserting.write(folder+"/cassette-hinged-in.png");
                // A new album takes over halfway through insertion, even after a face change.
                state.album(2,"Left");r.setArtwork(red);frame(r,state,480,5000);
                frame(r,state,480,5960);frame(r,state,480,6200);
                r.deck().restore(1);hinge(frame(r,state,480,6620),doors[0],2);
                state.album(2,"Right");r.setArtwork(red,true);
                hinge(frame(r,state,480,6630),doors[0],2);
                frame(r,state,480,7590);hinge(frame(r,state,480,9500),doors[0],1);
                state.artwork(2,false,null,null,true);r.setArtwork(null);
                check(r.deck().takeTransportCue()==0);
                frame(r,state,480,9600);
                frame(r,state,480,9760);check(r.deck().takeTransportCue()==ShiftBeep.INSERT);
                frame(r,state,480,10400);check(r.deck().takeTransportCue()==ShiftBeep.SHUT);
                check(frame(r,state,480,10640).meshes.isEmpty()&&!r.tapeNeedsFrame());
            }
            r.trim(-1);check(!red.isRecycled()&&!blue.isRecycled());
        }
    }
    private static void fixedShell(Canvas before,Canvas during){
        // Four corner screws and the lower guide stay put while the label and reels change.
        for(int x:new int[]{42,210,378})for(int y:new int[]{93,281})
            for(int i=x-4;i<=x+4;i++)check(before.pixel(i,y)==during.pixel(i,y));
    }
    private static void exchange(String folder)throws Exception{
        PitRenderer deck=new PitRenderer();
        deck.setPage(DashboardPage.CASSETTE);
        deck.setTabScroll(DashboardPage.reveal(DashboardPage.CASSETTE,0));
        deck.loadDeck(new android.content.Context());
        android.graphics.Bitmap red=new android.graphics.Bitmap(32,32),blue=new android.graphics.Bitmap(32,32);
        red.eraseColor(0xffdf2332);blue.eraseColor(0xff1554de);
        MediaState state=new MediaState();
        state.update(2,true,"First",true,"Band",true,60000,true,200000,false,1000);
        state.album(2,"A");state.playback(2,0);
        deck.setArtwork(red);
        Canvas first=frame(deck,state,480,1000);
        state.update(2,true,"Second",true,"Band",true,0,true,180000,false,1100);
        state.album(2,"a");deck.setArtwork(null,true);
        Canvas same=frame(deck,state,480,1100);
        // Auto-reverse changes sides while the reels are stopped. No lift or squeeze.
        check(same.texts.contains("First")&&same.texts.contains("A")&&deck.tapeNeedsFrame());
        deck.setArtwork(red);
        Canvas hold=frame(deck,state,480,1300);
        check(hold.texts.contains("First")&&hold.texts.contains("A"));
        Canvas switched=frame(deck,state,480,1330);
        check(switched.texts.contains("Second")&&switched.texts.contains("B")&&deck.tapeNeedsFrame());
        for(Canvas stage:new Canvas[]{same,hold,switched,frame(deck,state,480,1400)})fixedShell(first,stage);
        Canvas second=frame(deck,state,480,1620);
        check(second.texts.contains("Second")&&second.texts.contains("B")&&!second.texts.contains("A")
            &&second.pixel(54,129)==first.pixel(54,129)&&!deck.tapeNeedsFrame());
        // A different album preempts a pending reversal and ejects the original B side.
        state.update(2,true,"Interlude",true,"Band",true,0,true,180000,false,1640);
        state.album(2,"A");
        check(frame(deck,state,480,1640).texts.contains("B")&&deck.tapeNeedsFrame());
        state.update(2,true,"Skip",true,"Group",true,0,true,180000,false,1800);
        state.album(2,"B");deck.setArtwork(null,true);
        frame(deck,state,480,1800);
        Canvas rising=frame(deck,state,480,1940);
        check(deck.tapeNeedsFrame()&&rising.texts.contains("B")&&rising.texts.contains("Second")
            &&!rising.texts.contains("Interlude")&&!rising.texts.contains("Skip"));
        Canvas empty=frame(deck,state,480,2120);
        check(!empty.texts.contains("Second")&&!empty.texts.contains("Skip"));
        empty.write(folder+"/cassette-empty.png");
        state.update(2,true,"Third",true,"Group",true,0,true,180000,false,2200);
        state.album(2,"C");
        state.artwork(2,true,"image",null,false);
        frame(deck,state,480,2200);
        // A stale bitmap retained by the decoder must not be used, even after a long wait.
        deck.setArtwork(red,true);
        check(!frame(deck,state,480,5700).texts.contains("Third"));
        deck.setArtwork(blue);
        frame(deck,state,480,5800);
        Canvas lowering=frame(deck,state,480,6080);
        check(deck.tapeNeedsFrame()&&lowering.texts.contains("Third")&&!lowering.texts.contains("Skip"));
        Canvas inserted=frame(deck,state,480,6360);
        check(!deck.tapeNeedsFrame()&&inserted.texts.contains("Third")&&inserted.texts.contains("A")
            &&inserted.pixel(54,129)!=first.pixel(54,129));
        // The lamp, guides and head belong to the deck and stay lit behind the full-size tape.
        check((empty.pixel(209,73)>>16&255)>220);
        for(Canvas stage:new Canvas[]{first,same,rising,lowering,inserted}){
            for(int[] box:new int[][]{{180,66,236,80},{15,110,30,260},{391,110,405,260},{187,300,232,315}})
                for(int y=box[1];y<box[3];y++)for(int x=box[0];x<box[2];x++)
                    check(stage.pixel(x,y)==empty.pixel(x,y));
        }
        inserted.write(folder+"/cassette-inserted.png");
        // Missing album tags and reused iPod image path. Match a fresh decode by its pixels.
        state.update(2,true,"Fourth",true,"Group",true,0,true,180000,false,6400);
        state.artwork(2,true,"image",null,false);
        deck.setArtwork(null,true);frame(deck,state,480,6400);
        android.graphics.Bitmap copy=new android.graphics.Bitmap(64,64);
        copy.eraseColor(0xff1554de);deck.setArtwork(copy);
        check(frame(deck,state,480,6500).texts.contains("Third")&&deck.tapeNeedsFrame());
        frame(deck,state,480,6800);
        Canvas fourth=frame(deck,state,480,7100);
        check(fourth.texts.contains("Fourth")&&fourth.texts.contains("B")&&!deck.tapeNeedsFrame()
            &&fourth.pixel(54,129)==inserted.pixel(54,129));
        // Two skips before the switch settle on the latest title, with just one B -> A change.
        state.update(2,true,"Skipped",true,"Group",true,0,true,180000,false,7120);
        state.artwork(2,true,"image",null,false);
        check(frame(deck,state,480,7120).texts.contains("B")&&deck.tapeNeedsFrame());
        state.update(2,true,"Replay",true,"Group",true,0,true,180000,false,7290);
        state.artwork(2,true,"image",null,false);
        check(frame(deck,state,480,7290).texts.contains("Fourth"));
        check(deck.deck().takeTransportCue()==ShiftBeep.REVERSE&&deck.deck().takeTransportCue()==0);
        Canvas reversed=frame(deck,state,480,7550);
        check(reversed.texts.contains("Replay")&&reversed.texts.contains("A")&&!reversed.texts.contains("Skipped"));
        check(deck.deck().takeTransportCue()==0);
        fixedShell(fourth,reversed);
        Canvas replay=frame(deck,state,480,7850);
        fixedShell(fourth,replay);
        check(replay.texts.contains("Replay")&&replay.texts.contains("A")&&!deck.tapeNeedsFrame());
        state.update(2,true,"Fifth",true,"Group",true,0,true,180000,false,7900);
        state.artwork(2,true,"image",null,false);
        deck.setArtwork(red);
        check(frame(deck,state,480,7900).texts.contains("Replay")&&deck.tapeNeedsFrame());
        check(!frame(deck,state,480,8220).texts.contains("Fifth"));
        frame(deck,state,480,8500);
        check(frame(deck,state,480,9060).texts.contains("Fifth")&&!deck.tapeNeedsFrame());
        // A different album with the same title still has to eject. A missing broadcast
        // is not the same as a confirmed no-cover response.
        state.album(2,"First Album");frame(deck,state,480,9100);
        state.album(2,"Another Album");deck.setArtwork(null);
        frame(deck,state,480,9200);
        frame(deck,state,480,9540);
        check(!frame(deck,state,480,13200).texts.contains("Fifth"));
        state.artwork(2,false,null,null,true);
        frame(deck,state,480,13300);
        check(frame(deck,state,480,13860).texts.contains("Fifth"));
        deck.setArtwork(null);deck.trim(-1);
    }
    private static void noSwipe(NAmpCluster amp,float x,float y){
        int before=amp.layout();
        amp.beginGesture(x,y);
        check(!amp.swipe(-160,3,true)&&amp.layout()==before&&amp.consume()==NAmpCluster.NONE);
    }
    private static void retroResponse(){
        PitRenderer r=new PitRenderer();
        r.setPage(DashboardPage.NAMP);
        MediaState media=new MediaState();
        media.update(2,true,"Test",true,"Band",true,1000,true,60000,false,1000);
        media.playback(2,1);
        // The small Winamp scope, both expanded FFT panels, Jet and RealPlayer.
        int[][] screens={{1,41,165},{2,21,460},{4,509,399},{1<<15,55,140},{2<<15|2<<18,366,366}};
        for(int[] screen:screens){
            r.amp().restore(screen[0],0,1);
            AmpSpectrum input=r.amp().spectrum=new AmpSpectrum(15);
            byte[] fft=new byte[1024];
            int x=screen[1],y=screen[2];
            check(input.accept(fft,null,44100,1000));
            int quiet=frame(r,media,480,1000).pixel(x,y);
            fft[2]=fft[3]=127;
            check(input.accept(fft,null,44100,1012));
            check(frame(r,media,480,1013).pixel(x,y)!=quiet);
            fft[2]=fft[3]=0;
            check(input.accept(fft,null,44100,1108));
            check(frame(r,media,480,1109).pixel(x,y)==quiet);
        }
        r.trim(-1);
    }
    private static void skinGestures(){
        NAmpCluster amp=new NAmpCluster();
        for(int i=0;i<RetroAudioFace.SKIN_COUNT;i++){
            check(amp.skin==i);
            noSwipe(amp,305,28);
            noSwipe(amp,i==0?40:amp.transportX()+20,i==0?222:amp.transportY());
            noSwipe(amp,i==0?401:amp.switchesX()+30,i==0?165:amp.switchesY());
            noSwipe(amp,i==0?238:amp.volumeX(),i==0?164:amp.adjustY());
            check(amp.adjustingVolume()&&!amp.adjustingDisplay());
            int left=i==0?205:amp.volumeX();
            check(amp.volumeTarget(left,137)==0);
            check(amp.volumeTarget(left+(i==0?95:64),113)==VehicleVolume.MAX);
            check(amp.volumeTarget(left+(i==0?47:32),125)>=22);
            amp.volume(null);check(amp.volumeTap(left,137)==0);
            amp.volume(new VehicleVolume.Reading(15,21,12,true));check(amp.volumeTap(left,137)==0);
            for(int level=0;level<=45;level++){
                amp.volume(new VehicleVolume.Reading(15,21,level,false));
                int span=i==0?95:i==1?24:64;
                int offset=Math.round(level*span/45f);
                check(amp.volumeTap(left+offset,137-offset)==0);
                if(level==23){
                    check(amp.volumeTap(left,137)==-1);
                    check(amp.volumeTap(left+span,113)==1);
                }
            }
            check(!amp.beginGesture(i==0?122:402,i==0?149:i==1?125:247));
            check(amp.swipe(2,-40,true)&&amp.sensitivity()==.5f&&amp.skin==i);
            check(!amp.beginGesture(i==0?122:402,i==0?149:i==1?125:247));
            check(amp.swipe(2,40,true)&&amp.sensitivity()==0);
            if(i==0)noSwipe(amp,526,450);
            if(i==1){noSwipe(amp,90,160);noSwipe(amp,540,250);}
            // Start on the display, including the Fire and movie areas, and cross other controls.
            check(!amp.beginGesture(392,197));
            check(amp.swipe(-80,5,false)&&amp.swipe(-143,12,false)&&amp.skin==i);
            check(amp.swipe(-330,20,true)&&amp.skin==(i+1)%RetroAudioFace.SKIN_COUNT);
            check(!amp.swipe(-330,20,true)&&amp.consume()==NAmpCluster.NONE);
            NAmpCluster saved=new NAmpCluster();
            saved.restore(amp.layout(),amp.sensitivity(),amp.decay());
            check(saved.skin==amp.skin);
        }
        for(int i=4;i>=0;i--){
            amp.beginGesture(230,106);
            check(amp.swipe(90,2,true)&&amp.skin==i&&amp.consume()==NAmpCluster.NONE);
        }
        amp.beginGesture(325,108);
        check(amp.swipe(40,0,true)&&amp.skin==0);
        amp.beginGesture(325,108);
        check(!amp.swipe(80,75,true)&&amp.skin==0);
        amp.beginGesture(325,108);
        check(amp.swipe(-90,2,false));
        amp.cancelSwipe();
        check(!amp.swipe(-140,3,true)&&amp.skin==0);
        check(amp.toneVisible()&&amp.tap(401,165)&&!amp.toneVisible());
        check(amp.tap(401,165)&&amp.toneVisible());
        noSwipe(amp,40,365);
        amp.beginGesture(300,108);
        check(amp.swipe(-100,0,true)&&amp.skin==RetroAudioFace.JET&&amp.toneVisible());
        noSwipe(amp,100,240);
        amp.beginGesture(251,111);
        check(amp.swipe(100,0,true)&&amp.skin==0&&amp.toneVisible());
    }
    public static void render(String folder)throws Exception{
        skinGestures();
        retroResponse();
        UiText.configure("ko","ko");
        PitRenderer r=new PitRenderer();
        r.setPage(DashboardPage.NAMP);DashboardPage.setCurrent(DashboardPage.NAMP);
        r.setTabScroll(DashboardPage.reveal(DashboardPage.NAMP,0));
        MediaState state=new MediaState();
        Canvas blank=frame(r,state,480,800);blank.write(folder+"/namp-idle.png");
        check(blank.texts.contains("재생 중인 곡 없음")&&r.amp.session()==0);
        check(blank.texts.contains("레트로오디오"));
        check(blank.texts.contains("--")&&blank.texts.contains("WAVE"));
        check(blank.texts.contains("VOL --"));
        r.amp.volume(new VehicleVolume.Reading(15,21,17,true));
        check(frame(r,state,480,900).texts.contains("MUTE"));
        r.amp.volume(new VehicleVolume.Reading(15,21,17,false));
        check(frame(r,state,480,900).texts.contains("VOL 17"));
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
        cassette(folder,fft,wave);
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
        check(live.texts.contains("31")&&live.texts.contains("16K"));noVehicleGauges(live);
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
        check(englishDeck.amp().tap(621,90)&&englishDeck.amp().skin==RetroAudioFace.REAL);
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
        AmpEq tone=r.amp.tone=new AmpEq(new Sound());
        tone.show(true);try{awaitEq(tone);
        check(r.amp.toneVisible());
        Canvas activeEq=frame(r,state,480,1100);
        check(activeEq.texts.contains("iPod 5"));
        activeEq.write(folder+"/winamp-eq.png");
        check(r.amp.beginGesture(37,385));
        r.amp.adjust(40,365,true);
        awaitEq(tone);check(tone.state().curve[0]==5&&tone.state().curve[2]==2);
        check(r.amp.tap(401,165)&&!r.amp.toneVisible());
        noVehicleGauges(frame(r,state,480,1100));
        check(r.amp.tap(401,165)&&r.amp.toneVisible());
        java.lang.reflect.Field face=NAmpCluster.class.getDeclaredField("face");
        face.setAccessible(true);
        NAmpCluster invalid=new NAmpCluster();
        invalid.restore(7<<15,0,1);
        check(invalid.layout()==0);
        int[] logoX={18,728,22,39,21};
        int[] titleX={244,741,86,158,93};
        for(int i=0;i<logoX.length;i++){
            NAmpCluster player=new NAmpCluster();
            player.restore(i<<15,0,1);
            check(player.tap(logoX[i],70)&&player.skin==(i+1)%logoX.length);
            check(player.consume()==NAmpCluster.NONE);
        }
        Canvas titles=new Canvas(800,250);
        titles.drawColor(0xff080f19);
        for(int skin=1;skin<=5;skin++){
            android.graphics.Bitmap old=(android.graphics.Bitmap)face.get(r.amp);
            int titleTop=5+(skin-1)*50;
            titles.save();
            titles.clipRect(0,titleTop,800,titleTop+(r.amp.skin==RetroAudioFace.JET?40:36));
            titles.drawBitmap(old,0,titleTop,new android.graphics.Paint());
            titles.restore();
            int choice=skin%5;
            check(r.screenTap(DashboardPage.NAMP,titleX[skin-1],68));
            check(old.isRecycled());
            Canvas changed=frame(r,state,480,1100);
            check(r.amp.skin==choice&&r.amp.consume()==NAmpCluster.NONE);
            check(changed.texts.contains("네온시티 - Night Drive")&&r.amp.session()==15);
            check(changed.texts.contains("유리빛 도로")== (choice<=2));
            noVehicleGauges(changed);
            if(choice==1)check(r.amp.toneVisible()&&changed.texts.contains("16K"));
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
                check(r.amp.beginGesture(154,choice==1?453:314));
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
            check(changed.texts.contains("VOL 17"));
            check(r.amp.beginGesture(r.amp.volumeX(),r.amp.adjustY())&&r.amp.adjustingVolume());
            r.amp.adjust(r.amp.volumeX()+32,r.amp.adjustY(),true);
            check(r.amp.sensitivity()==0);
            int sx=r.amp.switchesX(),sy=r.amp.switchesY();
            check(r.amp.tap(sx+30,sy));
            int keyY=choice==1?452:choice==2?426:r.amp.dockTop()+170;
            check(r.amp.tap(740,keyY)&&r.amp.tap(740,keyY));
            Canvas mixer=frame(r,state,425,1100);
            check(mixer.texts.contains("°C")&&mixer.texts.contains("16K")&&r.amp.tap(740,keyY));
            noVehicleGauges(mixer);
            mixer.write(folder+"/mixer-"+choice+".png");
            if(choice==1){
                check(r.amp.toneVisible()&&tone.state().curve[0]==5);
                check(r.amp.beginGesture(108,238));
                r.amp.adjust(108,243,true);awaitEq(tone);
                check(tone.state().curve[1]==-2);
                check(r.amp.tap(77,161));awaitEq(tone);
                check(tone.state().preset==1);
                frame(r,state,480,1100).write(folder+"/jet-eq.png");
                check(r.amp.tap(sx+30,sy)&&r.amp.toneVisible());
            }else{
                int y=385+r.amp.mixerY();
                check(r.amp.beginGesture(98,y));
                r.amp.adjust(98,y-8,true);awaitEq(tone);
                check(tone.state().curve[1]==2);
            }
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
        titles.write(folder+"/retro-titles.png");
        }finally{tone.show(false);}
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
        sample(Telemetry.BOOST,.23f);
        noVehicleGauges(frame(r,state,480,1115));
        // Layouts saved before and during v1.20.8 must never restore a vehicle panel.
        int legacy=(1<<4)|(7<<8)|(1<<24)|(1<<25);
        for(int skin=0;skin<5;skin++)for(int flags:new int[]{0,legacy}){
            PitRenderer upgraded=new PitRenderer();
            upgraded.setPage(DashboardPage.NAMP);
            upgraded.amp().restore((skin<<15)|flags,.25f,1.5f);
            if(skin>=2)check(upgraded.amp().tap(upgraded.amp().switchesX()+30,upgraded.amp().switchesY()));
            check(upgraded.amp().toneVisible());
            Canvas eq=frame(upgraded,state,480,1120);
            noVehicleGauges(eq);
            check(eq.texts.contains("31")&&eq.texts.contains("16K"));
            NAmpCluster reopened=new NAmpCluster();
            reopened.restore(upgraded.amp().layout(),.25f,1.5f);
            check(reopened.layout()==upgraded.amp().layout());
            upgraded.trim(-1);
        }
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
        check(r.amp.tap(400,279));
        frame(r,state,425,1130).write(folder+"/namp-big.png");
        check(r.amp.tap(400,279));
        state.playback(2,0);
        frame(r,state,480,1150);
        check(r.amp.session()==0&&r.amp.rate==0);
        state.mode(0x36);state.update(1,true,"첫 번째 곡",true,"밴드",true,41000,true,160000,false,1200);
        state.playback(1,1);frame(r,state,425,1200);
        r.amp.tap(78,154);
        r.amp.tap(400,279);
        r.amp.tap(449,165);
        int layout=r.amp.layout();
        r.setPage(DashboardPage.OVERVIEW);r.trim(DashboardPage.OVERVIEW);
        check(r.amp.layout()==layout);
        NAmpCluster restored=new NAmpCluster();
        restored.restore(layout,.25f,1.5f);
        check(restored.layout()==layout&&restored.sensitivity()==.25f&&restored.decay()==1.5f);
        state.update(1,true,"다른 화면에서 들은 곡",true,"다른 밴드",true,0,true,160000,false,1250);
        r.setPage(DashboardPage.NAMP);
        r.amp.tap(78,154);r.amp.tap(400,279);r.amp.tap(449,165);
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
        check(r.amp.beginGesture(603,260));
        check(r.amp.swipe(-30,4,false)&&r.amp.swipe(-125,22,true)&&r.amp.skin==RetroAudioFace.JET);
        check(r.amp.beginGesture(165,434)&&r.amp.swipe(125,2,true)&&r.amp.skin==RetroAudioFace.WINAMP);
        frame(r,state,480,16130);
        check(r.amp.beginGesture(603,260));
        check(!r.amp.swipe(2,-35,false));
        r.amp.adjust(605,225,false);
        check(!r.amp.swipe(-170,-88,true));
        r.amp.adjust(433,172,true);
        check(frame(r,state,480,16200).texts.contains("Track 317"));
        check(r.amp.beginGesture(787,393));
        check(!r.amp.swipe(-90,0,true));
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
        check(java.util.Collections.frequency(menu.texts,"레트로오디오")==1&&menu.texts.contains("설정"));
        menu.write(folder+"/namp-menu.png");
        UiText.configure("en","en");
        Canvas english=frame(r,state,480,1500);
        check(java.util.Collections.frequency(english.texts,"Retro Audio")==1&&english.texts.contains("Settings"));
        english.write(folder+"/namp-menu-en.png");
        r.trim(-1);
        DashboardPage.setCurrent(DashboardPage.OVERVIEW);UiText.configure("en","en");
    }
}
