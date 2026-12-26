package com.veloster.vehicle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import java.io.IOException;
import java.io.InputStream;

/** The tape follows the transport. The meters and spectrum follow its playback session. */
final class CassetteCluster extends SpectroFace {
    @Override boolean showsMusic(){return true;}   // the label is the track
    private static final int VF=0xff5effc0,VF_OFF=0xff0b2a20,INK=0xff1f3a8a,FACE=0xffefe3c2;
    private static final float LEFT=166,RIGHT=380,AXIS=199;
    private final DeckMotion motion=new DeckMotion();
    private DeckDoor door;
    private boolean hinged,dropPending;
    private void releaseDoor(){
        if(door!=null){door.release();door=null;}
    }
    boolean needsFrame(){return dropPending||now<tapUntil||motion.playing||stage==UP||stage==DOWN||motion.reversing();}
    AmpSpectrum spectrum;
    private final float[] bars=new float[AmpSpectrum.BANDS],caps=new float[AmpSpectrum.BANDS];
    int session(){return motion.playing&&music!=null?AmpSpectrum.session(music.source):0;}
    private android.content.res.AssetManager deckAssets;
    private Bitmap shell,pocket,meter,key,display,meterFace,panel;
    private Bitmap tapeWindow;
    private Canvas tapeCanvas;
    private int leftSize,rightSize;
    float entryPhase=1;
    private final Shader window=new LinearGradient(0,167,0,231,
        new int[]{0xb5000000,0x27ffe1c5,0x00ffffff,0x1bfcd3ad,0x91000000},
        new float[]{0,.22f,.52f,.78f,1},Shader.TileMode.CLAMP);

    // Source artwork is shared by the two meters and all five keys.
    void load(Context context){
        deckAssets=context.getAssets();
        if(shell==null)shell=read("tape");
        if(pocket==null){
            pocket=read("well");
            if(pocket!=null)panel=recycle(panel);
        }
        if(key==null)key=read("key");
        if(display==null)display=read("display");
        if(meter==null)meter=read("vu");
    }
    private Bitmap read(String name){
        if(deckAssets==null)return null;
        boolean transparent="tape".equals(name);
        try{
            InputStream stream=deckAssets.open("deck/"+name+(transparent?".png":".bmp"));
            try{
                return transparent?BitmapFactory.decodeStream(stream):decodeOpaque(stream,false,false);
            }finally{stream.close();}
        }catch(IOException e){android.util.Log.w("Cassette","Cannot load "+name,e);return null;}
    }
    @Override void trim(){
        super.trim();deckAssets=null;releaseDoor();hinged=dropPending=false;transportCue=0;
        pocket=recycle(pocket);shell=recycle(shell);meter=recycle(meter);key=recycle(key);display=recycle(display);
        panel=recycle(panel);meterFace=recycle(meterFace);spectrum=null;
        tapeCanvas=null;tapeWindow=recycle(tapeWindow);
        printed=recycle(printed);palette=null;tapeArt=sampled=null;music=mounted=target=null;
        stage=SEATED_TAPE;lift=0;coverLoading=false;motion.reset();tapUntil=0;tapKey=-1;
    }
    // Touch clicks and mechanical cues are separate. A transient blank title is neither.
    static volatile boolean clickSound=true;
    static volatile int cue;      // ShiftBeep.LATCH/UP/TAP, set by a key press; VehicleDash plays and clears it
    static volatile int keyCmd;   // the media command a pressed key asks VehicleDash to send: -1 prev, 1 next, 2/5 playback toggle
    static int consumeKeyCmd(){int k=keyCmd;keyCmd=0;return k;}
    private long tapUntil;private int tapKey=-1;
    private int skin;
    int skin(){return skin;}
    void restore(int next){
        if(next<0||next>=FACE_COUNT)next=0;
        if(skin==next)return;
        releaseDoor();
        skin=next;
        selectFace(next);
        panel=recycle(panel);
        tapKey=-1;tapUntil=0;
    }
    void nextSkin(){restore((skin+1)%FACE_COUNT);}
    boolean swipe(float dx,float dy){
        if(Math.abs(dx)<64||Math.abs(dx)<1.6f*Math.abs(dy))return false;
        if(dx<0)nextSkin();
        else restore((skin+FACE_COUNT-1)%FACE_COUNT);
        return true;
    }
    // The decoder owns tapeArt. We own only the cached print, never the cover itself.
    private Bitmap tapeArt,printed;
    private TapePalette palette;
    private static final int SEATED_TAPE=0,UP=1,EMPTY=2,DOWN=3;
    private static final long RAISE_MS=320,EMPTY_MS=240;
    // BTAudio broadcasts the title separately, often followed by a temporary default image.
    private static final long BT_SETTLE_MS=650;
    private int stage,transportCue;
    int takeTransportCue(){int value=transportCue;transportCue=0;return value;}
    // Edge triggers in the actual transport motion, including any wait for artwork.
    // Ignore stale events after a long frame. Never schedule a later sound on a timer.
    private int crossing(int previous,float before){
        if(stage==SEATED_TAPE&&music!=null&&!music.title.isEmpty()&&motion.atReverseBrake(now))
            return ShiftBeep.REVERSE;
        if(!hinged||skin==0)return 0;
        if(stage==UP){
            if(previous==SEATED_TAPE&&lift==0)return ShiftBeep.EJECT;
            if(before<.50f&&lift>=.50f&&lift<.63f)return ShiftBeep.WITHDRAW;
        }else if(stage==DOWN){
            if(before>.85f&&lift<=.85f&&lift>.72f)return ShiftBeep.INSERT;
            if(before>.24f&&lift<=.24f&&lift>.12f)return ShiftBeep.SHUT;
        }
        return 0;
    }
    private long stageAt,trackAt;
    private float lift,liftFrom,mountedPack;
    private MediaState.Snapshot mounted,target;
    private Bitmap sampled;
    private final int[] swatch=new int[32*32],mountedPixels=new int[32*32];

    @Override protected void draw(Canvas c){
        boolean known=music!=null&&music.hasProgress();
        boolean has=music!=null&&(!music.title.isEmpty()||music.positionMs>=0||music.playState==1);
        int previous=stage;
        float before=lift;
        updateTape(has?music:null);
        transportCue=crossing(previous,before);
        float entryLift=DeckMotion.insertionLift(entryPhase*DashMotion.ENTRY_MS);
        motion.update(now,has?music:null,entryLift==0&&stage==SEATED_TAPE&&(mounted==music||motion.reversing()));
        if(skin!=0&&panel==null){
            panel=read(face.model);
            if(panel==null)restore(0); // Keep controls and image together if the asset is absent.
        }
        String[] scale=spectrum!=null&&session()==spectrum.session?spectrum.copyDeck(bars,caps,db,now,bank):null;
        if(scale==null)db[0]=db[1]=Float.NaN;
        motion.levels(db[0],db[1]);
        boolean playing=motion.playing;
        int pressed=playing?1:has&&music.playState==0&&(!known||music.progress()<1)?4:-1;
        if(skin!=0){
            blit(c,panel,0,0,800,428,0,52,800,480);
            boolean moving=stage!=SEATED_TAPE&&lift>0;
            if(!moving&&(mounted!=null||stage==SEATED_TAPE)){
                float ratio=face.shellWidth/480f;
                c.save();
                c.clipRect(face.x,face.y,face.x+face.w,face.y+face.h);
                c.translate(face.x+face.w*.5f,face.y+face.h*.5f);
                c.scale(ratio,ratio);
                c.translate(-273,-199-298*entryLift);
                drawTape(c);
                c.restore();
            }
            long pos=known?Math.min(music.positionMs,music.durationMs):has?music.positionMs:-1;
            indicators(c,motion,scale!=null,pos,pos<0?"--:--":mmss(pos),pressed,now<tapUntil?tapKey:-1,has);
            if(moving){
                if(door==null)door=new DeckDoor(this,panel);
                door.draw(c,pocket,lift,palette);
            }
            return;
        }
        if(meter!=null&&meterFace==null)meterFace=dial();
        if(panel==null)panel=faceplate();
        blit(c,panel,0,0,800,428,0,52,800,480);
        cartridge(c,Math.max(entryLift,lift));
        for(int i=0;i<5;i++)key(c,i,i==pressed||i==tapKey&&now<tapUntil);
        vu(c,416,motion.rms.value(),db[0],DeckMotion.Scale.RMS);
        vu(c,602,motion.peak.value(),db[1],DeckMotion.Scale.PEAK);
        analyzer(c,scale);
        counter(c,has,known);
    }

    void drawTape(Canvas c){
        if(shell!=null)blit(c,printed!=null?printed:shell,0,0,480,282,34,67,514,349);
        else{
            round(c,34,67,514,349,12,0xff503c2d);
            round(c,56,89,491,271,18,FACE);
            fill(c,60,89,487,110,0xffd9542b);
            round(c,126,162,421,236,36,0xff221d1a);
        }
        if(skin==0)label(c,mounted);
        else stockLabel(c,motion.sideB,palette);
        reels(c,mounted!=null&&mounted.hasProgress(),mounted==music||motion.reversing()?motion.rightPack:mountedPack);
    }

    private static final int KEY_X=26,KEY_STEP=75,KEY_WIDTH=68;
    private static final int SILVER=0xffdeddd6,AMBER=0xffffba59;
    private static final String[] KEYS={"PREV","PLAY","NEXT","STOP","PAUSE"};
    // Cache the brushed metal, trim, lettering and recessed display in one opaque layer.
    private Bitmap faceplate(){
        Bitmap plate=opaqueBitmap(800,428);
        Canvas c=new Canvas(plate);
        c.translate(0,-52);
        p.setShader(new LinearGradient(0,52,0,480,new int[]{0xff525454,0xff323436,0xff222326,0xff38393b,0xff202123},
                new float[]{0,.17f,.59f,.77f,1},Shader.TileMode.CLAMP));
        fill(c,0,52,800,480,0xffffffff);p.setShader(null);
        for(int y=54;y<477;y+=2)fill(c,0,y,800,y+1,y%6==0?0x07ffffff:0x10000000);
        line(c,0,53,800,53,2,0xff888b8b);
        line(c,0,477,800,477,2,0xff101112);
        line(c,406,325,406,465,1,0xff131517);
        line(c,407,325,407,465,1,0xff555759);
        round(c,8,55,411,324,6,0xff676969);
        round(c,8,55,411,322,6,0xff111214);
        well(c);
        for(int i=0;i<5;i++)
            bold(c,KEYS[i],KEY_X+KEY_STEP*i+KEY_WIDTH/2,339,13,SILVER,Paint.Align.CENTER);
        round(c,18,345,401,459,6,0xff646465);
        round(c,18,344,401,457,6,0xff101113);
        round(c,21,347,398,454,5,0xff050506);
        round(c,414,70,784,202,5,0xff6b6b69);
        round(c,414,69,784,200,5,0xff090908);
        if(display!=null)blit(c,display,0,0,244,158,414,208,784,461);
        else round(c,414,208,784,461,6,0xff06100c);
        bold(c,"SPECTRUM ANALYZER",440,241,13,0xfface5d4,Paint.Align.LEFT);
        bold(c,"32 BAND  /  Hz",758,241,12,0xfface5d4,Paint.Align.RIGHT);
        line(c,440,352,758,352,1,0xff285043);
        return plate;
    }

    // Fit the fixed guides around the original 360 x 211.5 cassette. The lamp
    // and transport stay clear of its edges. This is only painted into the cached panel.
    private void well(Canvas c){
        if(pocket==null){round(c,12,59,407,320,5,0xff151516);return;}
        int[] sx={0,52,120,360,428,480},dx={12,36,116,305,383,407};
        int[] sy={0,28,89,166,218},dy={59,81,149,209,267};
        for(int y=0;y<sy.length-1;y++)for(int x=0;x<sx.length-1;x++)
            blit(c,pocket,sx[x],sy[y],sx[x+1]-sx[x],sy[y+1]-sy[y],
                    dx[x],dy[y],dx[x+1],dy[y+1]);
        // The two pinch rollers share a single centre strip to keep their shape.
        blit(c,pocket,0,218,52,64,12,267,36,320);
        blit(c,pocket,52,218,376,64,36,267,383,320);
        blit(c,pocket,428,218,52,64,383,267,407,320);
    }

    private final Shader lamp=new RadialGradient(209,78,80,
            new int[]{0xaaffdc89,0x42ffad35,0x00ffad30},new float[]{0,.35f,1},Shader.TileMode.CLAMP);
    private void cartridge(Canvas c,float raised){
        float drop=-298*raised;
        float edge=31+.75f*(349+drop);
        if(edge<=81)return;
        c.save();
        c.clipRect(23,81,395,301);
        c.save();
        // Keep the shell, print, label and moving reels in their original coordinates.
        c.translate(5,31);
        c.scale(.75f,.75f);
        c.translate(0,drop);
        fill(c,42,346,506,356,0x44000000);
        fill(c,42,346,506,352,0x66000000);
        drawTape(c);
        c.restore();
        if(pocket!=null){
            // The fixed light falls on the plastic as it passes below the lamp.
            p.setShader(lamp);
            fill(c,129,81,289,Math.min(158,edge),0xffffffff);
            p.setShader(null);
        }
        c.restore();
    }

    private void counter(Canvas c,boolean has,boolean known){
        boolean end=known&&music.positionMs>=music.durationMs;
        boolean paused=has&&music.playState==0&&!end;
        int light=motion.playing?VF:AMBER;
        String status=motion.playing?"PLAY":end?"END":paused?"PAUSE":has?"READY":"STOP";
        if(motion.playing){
            float tail=motion.sideB?452:441,tip=motion.sideB?441:452;
            path.reset();path.moveTo(tail,361);path.lineTo(tip,368);path.lineTo(tail,375);path.close();poly(c,VF);
        }else if(paused){
            fill(c,441,362,445,374,light);fill(c,448,362,452,374,light);
        }else fill(c,441,363,452,374,light);
        bold(c,status,459,374,15,light,Paint.Align.LEFT);
        String source=music==null||music.source.isEmpty()?"TAPE":music.source;
        // The outgoing shell keeps its print. Its artwork must not appear on the new counter.
        Bitmap currentArt=coverLoading?null:mounted==music?tapeArt:motion.reversing()?artwork:null;
        boolean cover=currentArt!=null;
        float right=cover?666:758;
        float sourceSize=15;
        if(has&&stage==SEATED_TAPE){
            bold(c,motion.sideB?"SIDE B":"SIDE A",544,374,13,AMBER,Paint.Align.CENTER);
            // Leave room for the side indicator even with Android Auto and a cover.
            sourceSize=Math.min(15,15*(right-573)/Math.max(1,width(source,15,Typeface.DEFAULT_BOLD)));
        }
        bold(c,source,right,374,sourceSize,0xffa0dace,Paint.Align.RIGHT);
        if(currentArt!=null){
            float scale=78f/Math.max(currentArt.getWidth(),currentArt.getHeight());
            float hw=currentArt.getWidth()*scale/2,hh=currentArt.getHeight()*scale/2;
            r.set(719-hw,400-hh,719+hw,400+hh);
            c.drawBitmap(currentArt,null,r,coverPaint);
            outline(c,719-hw,400-hh,719+hw,400+hh,0,1,0x66ffe5b4);
        }
        // Keep the last received position visible, including during a pause.
        long pos=known?Math.min(music.positionMs,music.durationMs):has?music.positionMs:-1;
        String elapsed=pos<0?"--:--":mmss(pos);
        float height=Math.min(38,(cover?127:180)/(elapsed.length()*.67f-.65f));
        segGlow=2;
        seg7(c,elapsed,440,403-height/2,height,VF,VF_OFF,true);
        segGlow=0;
        bold(c,"REMAIN",right,396,12,AMBER,Paint.Align.RIGHT);
        String remaining=known?"-"+MediaState.time(music.durationMs-pos/1000*1000):"--:--";
        float size=Math.min(21,21*(cover?85:120)/Math.max(1,width(remaining,21,Typeface.DEFAULT_BOLD)));
        bold(c,remaining,right,421,size,AMBER,Paint.Align.RIGHT);
        int segments=cover?32:40;
        int lit=known?(int)(motion.wound*segments):0;
        float step=(right-438)/segments;
        for(int i=0;i<segments;i++){
            float x=440+i*step;
            fill(c,x,431,x+step-2,439,i<lit?VF:0xff17332b);
        }
    }
    private void label(Canvas c,MediaState.Snapshot track){
        boolean has=track!=null;
        int ink=palette==null?INK:palette.ink;
        bold(c,motion.sideB?"B":"A",74,105,16,0xffffffff,Paint.Align.LEFT);
        bold(c,"C-60  ·  TYPE II",474,104,12,0xffffffff,Paint.Align.RIGHT);
        float tx=73;
        String title=has?(track.title.isEmpty()?track.source:track.title):t("재생 중인 곡 없음");
        inscription(c,title,tx,476,145,30,Typeface.DEFAULT_BOLD,ink);
        fill(c,tx,154,475,155,0x55000000|(ink&0xffffff));
        float limit=474;
        if(has&&track.durationMs>0){
            String time=MediaState.time(track.durationMs);
            text(c,time,474,259,19,ink,Paint.Align.RIGHT,Typeface.DEFAULT);
            limit-=width(time,19,Typeface.DEFAULT)+12;
        }
        if(has&&!track.artist.isEmpty())inscription(c,track.artist,73,limit,259,19,Typeface.DEFAULT,ink);
    }
    private void inscription(Canvas c,String s,float start,float end,float y,float size,Typeface face,int ink){
        float w=width(s,size,face);
        if(w<=end-start){text(c,s,start,y,size,ink,Paint.Align.LEFT,face);return;}
        float period=w+42,offset=(float)((now*.04)%period);
        c.save();c.clipRect(start,y-size-3,end,y+size*.32f);
        text(c,s,start-offset,y,size,ink,Paint.Align.LEFT,face);
        text(c,s,start-offset+period,y,size,ink,Paint.Align.LEFT,face);
        c.restore();
    }
    /** A key press drives the media (VehicleDash reads keyCmd) and requests a key click. */
    private int keyAt(float x,float y){
        if(skin!=0)return face.keyAt(x,y);
        if(y>=364&&y<=449)for(int i=0;i<5;i++){
            float kx=KEY_X+i*KEY_STEP;
            if(x>=kx&&x<=kx+KEY_WIDTH)return i;
        }
        return -1;
    }
    @Override boolean tap(float x,float y){return tap(x,y,x,y);}
    boolean tap(float x,float y,float startX,float startY){
        if(DeckDoor.hit(skin,startX,startY)&&DeckDoor.hit(skin,x,y)){
            nextSkin();
            return true;
        }
        int i=keyAt(x,y);
        if(i<0||i!=keyAt(startX,startY))return false;
        tapKey=i;tapUntil=now+180;
        cue=(i==0||i==2)?ShiftBeep.TAP:ShiftBeep.LATCH;
        keyCmd=i==0?-1:i==2?1:i==1?2:5;
        // The vehicle exposes a toggle. Do not let STOP or PAUSE start a stopped player.
        if(skin!=0&&(i==1&&motion.playing||i>=3&&!motion.playing))keyCmd=0;
        return true;
    }
    private static boolean sameTrack(MediaState.Snapshot a,MediaState.Snapshot b){
        return a==b||a!=null&&b!=null&&a.source.equals(b.source)&&a.title.equals(b.title)
                &&a.album.equalsIgnoreCase(b.album);
    }

    // Widget metadata and artwork may arrive in separate broadcasts. The old print, track
    // label and winding stay together until the whole cassette has cleared the opening.
    private void updateTape(MediaState.Snapshot track){
        dropPending=false;
        if(!sameTrack(target,track)){
            trackAt=now;
            if(mounted==target)mountedPack=motion.rightPack;
        }
        target=track;
        Bitmap art=track==null||coverLoading?null:artwork;
        if(track==null||track.title.isEmpty()){
            // Some phones briefly clear the widget between tracks.
            if(mounted!=null&&now-trackAt<("Bluetooth".equals(mounted.source)?2500:800))return;
            stage=SEATED_TAPE;lift=0;motion.newTape();mounted=track;selectTape(null);
            return;
        }
        boolean bt="Bluetooth".equals(track.source);
        boolean named=mounted!=null&&!mounted.album.isEmpty()&&!track.album.isEmpty();
        boolean changed=!sameTrack(mounted,track);
        boolean requested=track.artworkBytes!=null||!track.artworkUri.isEmpty();
        // An explicit default or a finished decode with no image selects plain stock.
        // A source that sends no art fields at all must still work. Never time out a decode.
        boolean ready=art!=null||!coverLoading&&(track.artworkDefault||requested);
        boolean untagged=!named&&!coverLoading&&!requested&&now-trackAt>=2500;
        if(stage==DOWN){
            lift=hinged?Math.max(0,1-(now-stageAt)/(float)DeckDoor.IN_MS):DeckMotion.insertionLift(now-stageAt);
            if(lift==0)stage=SEATED_TAPE;
        }
        if(stage!=UP&&stage!=EMPTY&&mounted!=null&&!mounted.title.isEmpty()){
            boolean different=named&&!mounted.album.equalsIgnoreCase(track.album);
            boolean newSong=!mounted.source.equals(track.source)||!mounted.title.equals(track.title);
            if(bt&&skin!=0&&newSong&&!named){
                boolean comparable=art!=null&&tapeArt!=null;
                // Keep the old print mounted until we can compare tags or decoded covers.
                // An unknown album is not evidence that both tracks belong on the same tape.
                different=comparable&&!sameCover(art);
                if(!different&&(coverLoading||now-trackAt<BT_SETTLE_MS)){
                    dropPending=!coverLoading;
                    return;
                }
                if(!comparable)different=true;
            }else if(changed&&!named&&tapeArt!=null){
                if(!ready&&!untagged)return; // Compare decoded covers, never their reused URIs.
                different=art!=null&&!sameCover(art);
            }
            if(different){
                if(bt)android.util.Log.i("VehicleDash","Cassette BT exchange: "+(named?"album":art!=null&&tapeArt!=null?"cover":"no album information"));
                motion.cancelReverse();
                // Keep one timeline through a face change or another skip mid-insertion.
                if(stage==SEATED_TAPE)hinged=skin!=0;
                if(door!=null)door.invalidateTape();
                stage=UP;
                liftFrom=lift;stageAt=now;
            }else if(stage==SEATED_TAPE){
                // An album tag arriving late for the same title is not a new side.
                if(!motion.selectTrack(now,newSong,mountedPack))return;
            }
        }
        if(stage==UP){
            float f=Math.min(1,(now-stageAt)/(float)(hinged?DeckDoor.OUT_MS:RAISE_MS));
            lift=liftFrom+(1-liftFrom)*(hinged?f:f*f*(3-2*f));
            if(f<1)return;
            stage=EMPTY;stageAt=now;
        }
        if(stage==EMPTY){
            // Bluetooth may never send an image or a default. Finish on plain stock in that case.
            if(bt&&!coverLoading&&!ready){
                if(now-trackAt<BT_SETTLE_MS){dropPending=true;return;}
                ready=true;
            }
            if(!ready)return;
            // Paused playback still needs frames through the mechanical dwell.
            if(now-stageAt<EMPTY_MS||now-trackAt<180){dropPending=true;return;}
            if(door!=null)door.invalidateTape();
            stage=DOWN;stageAt=now;motion.newTape();
        }
        mounted=track;
        if(ready||untagged)selectTape(art);
    }

    private void sample(Bitmap art){
        if(sampled==art)return;
        Bitmap small=Bitmap.createScaledBitmap(art,32,32,true);
        try{small.getPixels(swatch,0,32,0,0,32,32);}
        finally{if(small!=art)small.recycle();}
        sampled=art;
    }
    private boolean sameCover(Bitmap art){
        if(art==tapeArt)return true;
        sample(art);
        // Tolerate small JPEG/scale differences without grouping covers by dominant colour.
        int error=0;
        for(int i=0;i<swatch.length;i++){
            int a=swatch[i],b=mountedPixels[i];
            for(int shift=0;shift<=16;shift+=8)error+=Math.abs((a>>shift&255)-(b>>shift&255));
        }
        return error<=swatch.length*3*4;
    }
    private void selectTape(Bitmap art){
        if(tapeArt==art)return;
        if(door!=null)door.invalidateTape();
        tapeArt=art;
        TapePalette next=null;
        if(art!=null){
            sample(art);
            System.arraycopy(swatch,0,mountedPixels,0,swatch.length);
            if(shell!=null)next=TapePalette.choose(swatch);
        }else sampled=null;
        if(next==null){
            printed=recycle(printed);
            palette=null;
        }else if(!next.samePrint(palette)){
            if(printed==null)printed=bitmap(480,282);
            else printed.eraseColor(0);
            new TapePrint(printed,shell,next);
            palette=next;
        }
    }

    private void reels(Canvas c,boolean known,float wound){
        // Android 4.2 rasterises each different circle at full diameter even behind a small clip.
        // Cache just the 150 x 64 window, rounding the tape radii to half a pixel. The marker and
        // both rotating spindles still follow the unrounded motion on every frame.
        int left=Math.round(DeckMotion.radius(1-wound)*2),right=Math.round(DeckMotion.radius(wound)*2);
        if(tapeWindow==null){
            tapeWindow=opaqueBitmap(150,64);
            tapeCanvas=new Canvas(tapeWindow);
            tapeCanvas.translate(-198,-167);
            leftSize=rightSize=-1;
        }
        if(left!=leftSize||right!=rightSize){
            paintWindow(tapeCanvas,left*.5f,right*.5f);
            leftSize=left;rightSize=right;
        }
        r.set(198,167,348,231);
        c.drawBitmap(tapeWindow,null,r,coverPaint);
        if(known)line(c,223+100*wound,191,223+100*wound,209,3,palette==null?0xffff723a:palette.marker);
        hub(c,LEFT,motion.leftAngle);hub(c,RIGHT,motion.rightAngle);
    }
    private void paintWindow(Canvas c,float left,float right){
        fill(c,198,167,348,231,0xff181412);
        winding(c,LEFT,left);
        winding(c,RIGHT,right);
        p.setShader(window);
        fill(c,198,167,348,231,0xffffffff);
        p.setShader(null);
        for(int i=0;i<=10;i++){
            float x=223+10*i;
            line(c,x,195,x,i%5==0?206:202,1.5f,0xcaffedd3);
        }
    }
    private void winding(Canvas c,float x,float radius){
        dot(c,x,AXIS,radius,0xff5a3829);
        for(float a=radius-4;a>34;a-=5)ring(c,x,AXIS,a,1,0x6023110a);
        ring(c,x,AXIS,radius-1,1,0xffbc8864);
        ring(c,x,AXIS,radius+1,2,0xff0f0d0b);
    }
    private void hub(Canvas c,float x,float angle){
        if(shell==null)dot(c,x,AXIS,29,0xffede1ce);
        dot(c,x,AXIS,22,0xff181513);
        ring(c,x,AXIS,22,1,0xff796a59);
        dot(c,x,AXIS,17,0xff403934);
        dot(c,x,AXIS,12,0xff171615);
        ring(c,x,AXIS,12,1,0xff877867);
        dot(c,x,AXIS,5,0xff302d2b);
        c.save();c.rotate(angle,x,AXIS);
        dot(c,x,AXIS-25,2,0xff524237);
        for(int i=0;i<6;i++){
            round(c,x-4,AXIS-23,x+4,AXIS-13,1.6f,0xffaa9980);
            round(c,x-3.5f,AXIS-23,x+3.5f,AXIS-15,1.6f,0xfffff3d6);
            c.rotate(60,x,AXIS);
        }
        c.restore();
    }

    private void key(Canvas c,int index,boolean down){
        float x=KEY_X+index*KEY_STEP,y=364+(down?5:0),cx=x+KEY_WIDTH/2,cy=y+39;
        if(key!=null)blit(c,key,0,0,78,72,x,y,x+KEY_WIDTH,449);
        else round(c,x,y,x+KEY_WIDTH,449,6,0xffd4cdbd);
        if(down){
            round(c,x+2,y+2,x+KEY_WIDTH-2,444,5,0x66ff850f);
            round(c,cx-18,351,cx+18,360,3,0x354df5a7);
        }
        round(c,cx-14,353,cx+14,358,1,down?0xff63ffb8:0xff343632);
        if(index==0||index==2){
            float dx=index==0?-6:6;
            triangle(c,cx-dx,cy,dx,9);triangle(c,cx+dx,cy,dx,9);
        }else if(index==1)triangle(c,cx+1,cy,9,11);
        else if(index==3)round(c,cx-9,cy-9,cx+9,cy+9,1.3f,0xff221e1a);
        else{
            round(c,cx-8,cy-10,cx-2,cy+10,1,0xff221e1a);
            round(c,cx+2,cy-10,cx+8,cy+10,1,0xff221e1a);
        }
    }
    private void triangle(Canvas c,float x,float y,float dx,float h){
        path.reset();path.moveTo(x-dx,y-h);path.lineTo(x+dx,y);path.lineTo(x-dx,y+h);path.close();
        poly(c,0xff221e1a);
    }

    private static final int BLACK=0xff352314,RED=0xffb2231b;
    private static final float CX=90,CY=113,RAD=59,SWEEP=126;
    private static float angle(float fraction){return (fraction-.5f)*SWEEP;}
    private void analyzer(Canvas c,String[] scale){
        boolean live=scale!=null;
        for(int i=0;i<AmpSpectrum.BANDS;i++){
            float x=440+10*i;
            int lit=live?Math.round(16*bars[i]):0,cap=live?Math.round(16*caps[i]):0;
            fill(c,x,249,x+8,328,0xff102d26);
            if(lit>0)fill(c,x,329-5*Math.min(11,lit),x+8,328,VF);
            if(lit>11)fill(c,x,329-5*Math.min(14,lit),x+8,273,AMBER);
            if(lit>14)fill(c,x,329-5*lit,x+8,258,0xffff5343);
            if(cap>lit)fill(c,x,329-5*cap,x+8,333-5*cap,cap>14?0xffff6657:0xffffcf77);
        }
        for(int i=1;i<16;i++)fill(c,439,328-i*5,759,329-i*5,0xff05110f);
        if(live){
            for(int i=0;i<scale.length;i++)
                mono(c,scale[i],444+50*i,345,12,0xff91c5b4,i==0?Paint.Align.LEFT:Paint.Align.CENTER);
        }
    }
    private Bitmap dial(){
        Bitmap face=opaqueBitmap(360,127);
        Canvas c=new Canvas(face);
        for(DeckMotion.Scale scale:DeckMotion.Scale.values()){
            blit(c,meter,0,0,244,118,0,0,180,127);
            scaleMarks(c,scale);
            c.translate(180,0);
        }
        return face;
    }
    private void scaleMarks(Canvas c,DeckMotion.Scale scale){
        r.set(CX-RAD,CY-RAD,CX+RAD,CY+RAD);
        p.setStyle(Paint.Style.STROKE);
        float red=scale.level(scale.marks[scale.marks.length-2]);
        p.setStrokeWidth(1.5f);p.setColor(BLACK);c.drawArc(r,-90+angle(0),SWEEP*red,false,p);
        p.setStrokeWidth(4);p.setColor(RED);c.drawArc(r,-90+angle(red),SWEEP*(1-red),false,p);
        for(int i=0;i<=36;i++){
            float d=angle(i/36f);
            int color=i/36f>=red?RED:BLACK;
            boolean numbered=i%6==0;
            float end=RAD+(numbered?8:i%3==0?5:3);
            line(c,px(CX,RAD,d),py(CY,RAD,d),px(CX,end,d),py(CY,end,d),numbered?1.7f:1,color);
            if(numbered)bold(c,String.valueOf(scale.marks[i/6]),px(CX,78,d)+(i==0?5:i<12?-4:i<18?-2:0),py(CY,78,d)+(i==0?0:4),11,color,Paint.Align.CENTER);
        }
    }
    private void vu(Canvas c,float x,float n,float reading,DeckMotion.Scale scale){
        c.save();c.translate(x,71);
        boolean peak=scale==DeckMotion.Scale.PEAK;
        int left=peak?180:0;
        if(meterFace!=null)blit(c,meterFace,left,0,180,127,0,0,180,127);
        else{round(c,6,8,174,118,5,FACE);scaleMarks(c,scale);}
        bold(c,peak?"PEAK":"VU",CX,82,17,BLACK,Paint.Align.CENTER);
        bold(c,peak?"HOLD":"RMS",13,104,12,BLACK,Paint.Align.LEFT);
        String sub=Float.isNaN(reading)?"— dB":Float.isInfinite(reading)?"−∞ dB":Fmt.f("%.1f dB",reading);
        bold(c,sub,167,104,12,BLACK,Paint.Align.RIGHT);
        c.clipRect(10,14,170,111);
        float d=angle(n),tx=px(CX,RAD+6,d),ty=py(CY,RAD+6,d);
        line(c,CX+3,CY,tx+3,ty+2,2.5f,0x55321e12);
        line(c,CX,CY,tx,ty,1.8f,0xff211810);
        line(c,px(CX,RAD-11,d),py(CY,RAD-11,d),tx,ty,1.8f,0xffd9381d);
        dot(c,CX,CY,10,BLACK);
        ring(c,CX,CY,8,1,0xffb69166);
        boolean hot=scale.hot(reading);
        if(hot)dot(c,158,30,10,0x4aff3c09);
        dot(c,158,30,5,BLACK);
        dot(c,158,30,3.8f,hot?0xffff4322:0xff762917);
        if(hot)dot(c,157,28,1.2f,0xffffd67e);
        c.restore();
    }
    private static String mmss(long ms){long s=ms/1000;return Fmt.f("%02d:%02d",s/60,s%60);}
}
