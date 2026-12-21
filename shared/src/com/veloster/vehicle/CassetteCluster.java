package com.veloster.vehicle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import java.io.IOException;
import java.io.InputStream;

/** The tape and counter follow the audio transport. The two moving-coil meters follow the car. */
final class CassetteCluster extends ClusterKit {
    @Override boolean showsMusic(){return true;}   // the label is the track
    private static final int VF=0xff5effc0,VF_OFF=0xff0b2a20,INK=0xff1f3a8a,FACE=0xffefe3c2;
    private static final float LEFT=166,RIGHT=380,AXIS=199;
    private final DeckMotion motion=new DeckMotion();
    boolean playing(){return motion.playing;}
    private Bitmap shell,meter,key,display,pedalFace,boostFace;
    private Bitmap tapeWindow;
    private Canvas tapeCanvas;
    private int leftSize,rightSize;
    private final Paint coverPaint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private float boostLimit;
    private static final float CONTACT=.46f,SEATED=.56f;
    float entryPhase=1;
    private final Shader window=new LinearGradient(0,167,0,231,
        new int[]{0xb5000000,0x27ffe1c5,0x00ffffff,0x1bfcd3ad,0x91000000},
        new float[]{0,.22f,.52f,.78f,1},Shader.TileMode.CLAMP);

    // Native-size artwork, shared by the two meters and all five keys.
    void load(Context context){
        if(shell==null)shell=read(context,"tape");
        if(key==null)key=read(context,"key");
        if(display==null)display=read(context,"display");
        if(meter==null)meter=read(context,"vu");
    }
    private static Bitmap read(Context context,String name){
        try{
            InputStream stream=context.getAssets().open("deck/"+name+".png");
            // The tape shell keeps its translucent plastic and cut-outs, including when recoloured.
            try{return "tape".equals(name)?BitmapFactory.decodeStream(stream):decodeOpaque(stream,false);}
            finally{stream.close();}
        }catch(IOException e){android.util.Log.w("Cassette","Cannot load "+name,e);return null;}
    }
    @Override void trim(){
        super.trim();
        shell=recycle(shell);meter=recycle(meter);key=recycle(key);display=recycle(display);
        pedalFace=recycle(pedalFace);boostFace=recycle(boostFace);
        tapeCanvas=null;tapeWindow=recycle(tapeWindow);
        printed=recycle(printed);palette=null;tapeArt=null;music=null;printHoldUntil=0;motion.reset();
    }
    /** 카세트 찰칵 소리 switch (설정 → 사운드). The click fires only when a key is pressed on screen — never on play/track
     *  changes coming from the phone (those arrive as 재생 중인 곡 없음 then the new track, which clicked twice and grated). */
    static volatile boolean clickSound=true;
    static volatile int cue;      // ShiftBeep.LATCH/UP/TAP, set by a key press; VehicleDash plays and clears it
    static volatile int keyCmd;   // the media command a pressed key asks VehicleDash to send: -1 prev, 1 next, 2/5 playback toggle
    static int consumeKeyCmd(){int k=keyCmd;keyCmd=0;return k;}
    private long tapUntil;private int tapKey=-1;
    // The decoder owns tapeArt. We own only the cached print, never the cover itself.
    private Bitmap tapeArt,printed;
    private TapePalette palette;
    private long printHoldUntil;
    private final int[] swatch=new int[32*32];

    @Override protected void draw(Canvas c){
        float pedal=v(9),boost=v(Telemetry.BOOST);
        // Telemetry publishes accelerator position as a percentage and computed boost
        // in bar, with vacuum clamped to zero. Both scales must start at zero.
        float tl=Float.isNaN(pedal)?0:pedal/100;
        boolean known=music!=null&&music.hasProgress();
        boolean has=music!=null&&(!music.title.isEmpty()||music.positionMs>=0||music.playState==1);
        if(st!=null)motion.includePeak(st.maxBoost);
        motion.update(now,has?music:null,tl,Float.isNaN(boost)?0:boost,entryPhase>=SEATED);
        float top=motion.boostRange();
        if(boostLimit!=top){
            boostFace=recycle(boostFace);
            boostLimit=top;
        }
        if(meter!=null){
            if(pedalFace==null)pedalFace=dial(true,100);
            if(boostFace==null)boostFace=dial(false,top);
        }
        boolean playing=motion.playing;
        fill(c,0,52,800,480,0xff201f20);
        round(c,11,58,532,467,13,0xff625f5c);
        round(c,13,60,530,465,11,0xff302f2e);
        round(c,29,353,518,455,11,0xff100e0d);
        round(c,20,60,528,356,10,0xff090807);
        outline(c,20,60,528,356,10,2,0xff484440);
        if(entryPhase<SEATED){
            c.save();
            c.clipRect(20,60,528,356);
            float f=Math.min(1,entryPhase/CONTACT);
            float drop=-292*(1-f)*(1-f)*(1+1.2f*f);
            if(entryPhase>CONTACT)drop=-3*(float)Math.sin((entryPhase-CONTACT)*Math.PI/(SEATED-CONTACT));
            well(c,349+drop);
            // A single moving assembly: shell, label, tape packs, window and both hubs.
            c.translate(0,drop);
        }
        selectTape(has?artwork:null,has&&(music.artworkBytes!=null||!music.artworkUri.isEmpty()));
        if(shell!=null)blit(c,printed!=null?printed:shell,0,0,480,282,34,67,514,349);
        else{
            round(c,34,67,514,349,12,0xff503c2d);
            round(c,56,89,491,271,18,FACE);
            fill(c,60,89,487,110,0xffd9542b);
            round(c,126,162,421,236,36,0xff221d1a);
        }
        label(c,has);
        reels(c,known);
        if(entryPhase<SEATED)c.restore();
        int pressed=playing?1:has&&music.playState==0&&(!known||music.progress()<1)?4:-1;
        for(int i=0;i<5;i++)key(c,i,i==pressed||i==tapKey&&now<tapUntil);
        // VU meters
        vu(c,62,pedalFace,true,motion.throttle.value(),tl,t("L · 가속 페달"),fmt("%.0f",pedal)+" %");
        vu(c,188,boostFace,false,motion.boost.value(),boost/top,t("R · 부스트"),fmt("%.2f",boost)+" bar");
        counter(c,has,known);
    }

    /** Only the recessed liner and its guides belong to the empty deck. */
    private void well(Canvas c,float edge){
        round(c,38,69,510,347,13,0xff151516);
        outline(c,39,70,509,346,12,2,0xff343333);
        for(int side=0;side<2;side++){
            float x=side==0?50:486;
            round(c,x,87,x+12,326,5,0xff080809);
            round(c,x+4,96,x+8,315,2,0xff343638);
        }
        round(c,91,323,457,336,5,0xff080809);
        line(c,101,336,447,336,1,0xff393939);
        // Narrow contact shadow follows the leading edge down the slot.
        fill(c,40,edge,508,Math.min(350,edge+12),0x44000000);
        fill(c,40,edge,508,Math.min(350,edge+5),0x66000000);
    }

    private void counter(Canvas c,boolean has,boolean known){
        c.save();c.translate(540,314);
        if(display!=null)blit(c,display,0,0,244,158,0,0,244,158);
        else round(c,0,0,244,158,6,0xff06100c);
        final int amber=0xffffb856;
        boolean end=known&&music.positionMs>=music.durationMs;
        boolean paused=has&&music.playState==0&&!end;
        int light=motion.playing?VF:amber;
        String status=motion.playing?"PLAY":end?"END":paused?"PAUSE":has?"READY":"STOP";
        if(motion.playing){
            path.reset();path.moveTo(23,22);path.lineTo(35,29);path.lineTo(23,36);path.close();poly(c,VF);
        }else if(paused){
            fill(c,23,23,27,35,amber);fill(c,30,23,34,35,amber);
        }else fill(c,23,24,34,35,light);
        bold(c,status,42,34,14,light,Paint.Align.LEFT);
        String source=music==null||music.source.isEmpty()?"TAPE":music.source;
        bold(c,source,221,34,14,0xffa0dace,Paint.Align.RIGHT);
        line(c,22,43,222,43,1,0xff255244);

        // Keep the last received position visible, including during a pause.
        long pos=known?Math.min(music.positionMs,music.durationMs):has?music.positionMs:-1;
        String elapsed=pos<0?"--:--":mmss(pos);
        boolean cover=tapeArt!=null||printHoldUntil!=0;
        if(tapeArt!=null){
            float scale=86f/Math.max(tapeArt.getWidth(),tapeArt.getHeight());
            float hw=tapeArt.getWidth()*scale/2,hh=tapeArt.getHeight()*scale/2;
            r.set(64-hw,92-hh,64+hw,92+hh);
            c.drawBitmap(tapeArt,null,r,coverPaint);
            outline(c,64-hw,92-hh,64+hw,92+hh,0,1,0x66ffe5b4);
        }
        float left=cover?120:22;
        float height=Math.min(cover?36:46,(cover?98:130)/(elapsed.length()*.67f-.65f));
        segGlow=2;
        seg7(c,elapsed,left,(cover?70:77)-height/2,height,VF,VF_OFF,true);
        segGlow=0;
        bold(c,"REMAIN",cover?left:222,cover?110:69,11,amber,cover?Paint.Align.LEFT:Paint.Align.RIGHT);
        String remaining=known?"-"+MediaState.time(music.durationMs-pos/1000*1000):"--:--";
        float size=Math.min(19,19*(cover?55:65)/Math.max(1,width(remaining,19,Typeface.DEFAULT_BOLD)));
        bold(c,remaining,222,cover?111:94,size,amber,Paint.Align.RIGHT);
        int segments=cover?20:32;
        int lit=known?(int)(motion.wound*segments):0;
        float step=(223-left)/segments,y=cover?122:114;
        for(int i=0;i<segments;i++){
            float x=left+i*step;
            fill(c,x,y,x+step-1.5f,y+11,i<lit?(i<segments*.875f?VF:amber):0xff17332b);
        }
        if(!cover)for(int i=0;i<=4;i++){
            float x=23+i*49.5f;
            line(c,x,129,x,133,1,0xff8fba9f);
        }
        c.restore();
    }
    private void label(Canvas c,boolean has){
        int ink=palette==null?INK:palette.ink;
        bold(c,"A",74,105,16,0xffffffff,Paint.Align.LEFT);
        bold(c,"C-60  ·  TYPE II",474,104,12,0xffffffff,Paint.Align.RIGHT);
        float tx=73;
        String title=has?(music.title.isEmpty()?music.source:music.title):t("재생 중인 곡 없음");
        inscription(c,title,tx,476,145,28,Typeface.DEFAULT_BOLD,ink);
        fill(c,tx,154,475,155,0x55000000|(ink&0xffffff));
        float limit=474;
        if(has&&music.durationMs>0){
            String time=MediaState.time(music.durationMs);
            text(c,time,474,259,17,ink,Paint.Align.RIGHT,Typeface.DEFAULT);
            limit-=width(time,17,Typeface.DEFAULT)+12;
        }
        if(has&&!music.artist.isEmpty())inscription(c,music.artist,73,limit,259,17,Typeface.DEFAULT,ink);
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
    /** A key press drives the media (VehicleDash reads keyCmd) and makes the only click. */
    @Override boolean tap(float x,float y){
        if(y<372||y>444)return false;
        for(int i=0;i<5;i++){float kx=44+i*93;if(x>=kx&&x<=kx+78){
            tapKey=i;tapUntil=now+180;
            cue=(i==0||i==2)?ShiftBeep.TAP:ShiftBeep.LATCH;   // ◀◀/▶▶ spring back, ▶/■/❚❚ latch
            keyCmd=i==0?-1:i==2?1:i==1?2:5;   // VehicleDash routes the three transport keys through requestMedia(0)
            return true;}}
        return false;
    }
    private void selectTape(Bitmap art,boolean requested){
        // Track metadata arrives before the asynchronous bitmap. Keep the print and counter layout
        // briefly during decoding, but never put the previous sleeve next to the new track title.
        if(art==null&&requested&&printed!=null){
            tapeArt=null;
            if(printHoldUntil==0)printHoldUntil=now+220;
            if(now<printHoldUntil)return;
        }
        if(tapeArt==art&&printHoldUntil==0)return;
        printHoldUntil=0;
        tapeArt=art;
        TapePalette next=null;
        if(art!=null&&shell!=null){
            Bitmap sample=Bitmap.createScaledBitmap(art,32,32,true);
            try{sample.getPixels(swatch,0,32,0,0,32,32);}
            finally{if(sample!=art)sample.recycle();}
            next=TapePalette.choose(swatch);
        }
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

    private void reels(Canvas c,boolean known){
        // Android 4.2 rasterises each different circle at full diameter even behind a small clip.
        // Cache just the 150 x 64 window, rounding the tape radii to half a pixel. The marker and
        // both rotating spindles still follow the unrounded motion on every frame.
        int left=Math.round(motion.leftRadius()*2),right=Math.round(motion.rightRadius()*2);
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
        if(known)line(c,223+100*motion.wound,191,223+100*motion.wound,209,3,palette==null?0xffff723a:palette.marker);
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
        float x=44+index*93,y=372+(down?5:0),cx=x+39,cy=y+32;
        round(c,x-2,370,x+80,447,6,0xff020202);
        if(key!=null)blit(c,key,0,0,78,72,x,y,x+78,444);
        else round(c,x,y,x+78,444,6,0xffd4cdbd);
        if(down){
            round(c,x+2,y+2,x+76,438,5,0x66ff850f);
            dot(c,cx,364,7,0x244df5a7);
        }
        dot(c,cx,364,4.5f,0xff050605);
        dot(c,cx,364,3.2f,down?0xff63ffb8:0xff343632);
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
    private static final float CX=122,CY=106,RAD=68,SWEEP=126;
    private static float angle(float fraction){return (fraction-.5f)*SWEEP;}
    private Bitmap dial(boolean pedal,float limit){
        Bitmap face=opaqueBitmap(244,118);
        Canvas c=new Canvas(face);
        blit(c,meter,0,0,244,118,0,0,244,118);
        scaleMarks(c,pedal,limit);
        return face;
    }
    private void scaleMarks(Canvas c,boolean pedal,float limit){
        r.set(CX-RAD,CY-RAD,CX+RAD,CY+RAD);
        p.setStyle(Paint.Style.STROKE);
        float red=DeckMotion.RED_FRACTION;
        p.setStrokeWidth(1.5f);p.setColor(BLACK);c.drawArc(r,-90+angle(0),SWEEP*red,false,p);
        p.setStrokeWidth(4);p.setColor(RED);c.drawArc(r,-90+angle(red),SWEEP*(1-red),false,p);
        // Five labeled intervals put a major tick at the start of the red arc.
        int minor=pedal?4:Math.min(5,Math.round(limit*2));
        int count=5*minor;
        for(int i=0;i<=count;i++){
            float fraction=i/(float)count,d=angle(fraction);
            int color=fraction>=red?RED:BLACK;
            boolean numbered=i%minor==0;
            float end=RAD+(numbered?8:4);
            line(c,px(CX,RAD,d),py(CY,RAD,d),px(CX,end,d),py(CY,end,d),numbered?1.7f:1,color);
            if(numbered){
                String mark=pedal?String.valueOf(Math.round(fraction*100)):Fmt.f("%.1f",fraction*limit);
                bold(c,mark,px(CX,86,d),py(CY,86,d)+4,12,color,Paint.Align.CENTER);
            }
        }
        bold(c,pedal?"%":"bar",CX,74,18,BLACK,Paint.Align.CENTER);
    }
    private void vu(Canvas c,float y,Bitmap face,boolean pedal,float n,float reading,String label,String sub){
        c.save();c.translate(540,y);
        if(face!=null)blit(c,face,0,0,244,118,0,0,244,118);
        else{round(c,8,8,236,110,5,FACE);scaleMarks(c,pedal,pedal?100:boostLimit);}
        float labelSize=Math.min(12,12*68/Math.max(1,width(label,12,Typeface.DEFAULT_BOLD)));
        bold(c,label,19,97,labelSize,BLACK,Paint.Align.LEFT);
        bold(c,sub,225,97,12,BLACK,Paint.Align.RIGHT);
        c.clipRect(13,14,231,104);
        float d=angle(n),tx=px(CX,RAD+6,d),ty=py(CY,RAD+6,d);
        line(c,CX+3,CY,tx+3,ty+2,2.5f,0x55321e12);
        line(c,CX,CY,tx,ty,1.8f,0xff211810);
        line(c,px(CX,RAD-11,d),py(CY,RAD-11,d),tx,ty,1.8f,0xffd9381d);
        dot(c,CX,CY,10,BLACK);
        ring(c,CX,CY,8,1,0xffb69166);
        dot(c,218,27,4,BLACK);
        dot(c,218,27,2.7f,reading>=DeckMotion.RED_FRACTION?0xffff4322:0xff762917);
        c.restore();
    }
    private static String mmss(long ms){long s=ms/1000;return Fmt.f("%02d:%02d",s/60,s%60);}
}
