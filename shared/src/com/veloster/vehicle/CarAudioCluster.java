package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Typeface;

/** Independent receiver presets. Transport is delegated to the current OEM player. */
final class CarAudioCluster extends CarAudioFace {
    private static final int COUNT=6,NO_HOLD=1<<27,LEVEL_SHIFT=28;
    private static final String[] INPUT={"USB","Bluetooth","iPod","Android Auto","CarPlay"};
    private static final int[] METER={0xff44fa9c,0xffffc658,0xffff6255};
    private final float[] bars=new float[32],caps=new float[32],db=new float[2];
    private final MediaState.Playback playback=new MediaState.Playback();
    private final DeckMotion.Needle rms=new DeckMotion.Needle(),peak=new DeckMotion.Needle();
    AmpSpectrum spectrum;
    private boolean playing,muted;
    private int volume=-1;
    private String volumeLabel="VOL --";
    void volume(int level,boolean mute){
        if(level<0||level>VehicleVolume.MAX){level=-1;mute=false;}
        if(level==volume&&mute==muted)return;
        volume=level;muted=mute;
        volumeLabel=muted?"MUTE":level<0?"VOL --":"VOL "+(level<10?"0":"")+level;
    }
    private String input="",title="",artist="",elapsed="--:--",length="--:--";
    private long second=Long.MIN_VALUE,duration=Long.MIN_VALUE,previousFrame=-1;
    private int command=NAmpCluster.NONE,settings;
    private long pressedUntil;
    private Key pressed;
    private static final Key PEAK_KEY=new Key(764,60,32,17),LEVEL_KEY=new Key(764,95,32,17),
            EQ_KEY=new Key(270,345,37,21),BREMEN_MENU=new Key(472,385,25,23),
            KEN_DISP=new Key(49,323,25,24);
    private static final String[] SHORT={"USB","BT","iPod","AUTO","CARPLAY"};
    private static final String[] LEGEND={"0","3","6","12","18","24","30","36"};
    private static final int[] DISTANCE={192,178,164,136,108,80,52,24};

    @Override boolean showsMusic(){return true;}
    @Override boolean ownsMediaToggle(){return true;}
    int session(){return playing?AmpSpectrum.session(input):0;}
    int consume(){int next=command;command=NAmpCluster.NONE;return next;}
    int layout(){return settings;}

    // Low 3 bits: selected receiver. Four per preset: display offset (0..2), lamp (0..4).
    // Fifteen combinations fit in a nibble. Zero restores that receiver's original face.
    // Bit 27 turns off peak hold, bits 28-29 store NIGHTWAVE display gain only.
    private int shift(){return 3+4*skin;}
    private int defaultMode(){return skin==MCINTOSH?DIAL:BARS;}
    void restore(int packed){
        if(packed<0||(packed>>>LEVEL_SHIFT)>=3||(packed&7)>=COUNT)packed=0;
        for(int i=0;i<COUNT;i++){
            int mask=15<<(3+4*i);
            if((packed&mask)==mask)packed&=~mask;
        }
        if(panel!=null&&packed==settings)return;
        settings=packed;skin=settings&7;deck=DECKS[skin];
        int preset=(settings>>shift())&15;
        mode=(defaultMode()+preset%3)%3;
        light=preset/3;hold=(settings&NO_HOLD)==0;
        gain=settings>>>LEVEL_SHIFT;
        ink=light==0||backlit()||skin==PIONEER||skin==ALPINE?deck.phosphor:COLORS[light];
        lamp=light==0?deck.lamp:COLORS[light];
        pressed=null;clearFace();
    }
    private void customise(int display,int illumination){
        int v=(display+3-defaultMode())%3+3*illumination;
        restore((settings&~(15<<shift()))|(v<<shift()));
    }
    @Override void trim(){
        super.trim();clearFace();knob.reset();volume(-1,false);spectrum=null;previousFrame=-1;
        playing=false;input=title=artist="";playback.reset();command=NAmpCluster.NONE;
    }
    boolean swipe(float dx,float dy){
        if(Math.abs(dx)<64||Math.abs(dx)<1.6f*Math.abs(dy))return false;
        restore((settings&~7)|((skin+(dx<0?1:COUNT-1))%COUNT));
        return true;
    }
    boolean illuminationHold(float x,float y){
        y-=52;
        if(!deck.analyzer(x,y)&&!(skin==PIONEER&&deck.transport[1].hit(x,y)))return false;
        customise(mode,(light+1)%COLORS.length);
        return true;
    }
    @Override boolean tap(float x,float y){
        y-=52;
        if(y<0||y>=428||x<0||x>=800)return false;
        for(int i=0;i<6;i++)if(deck.presets[i].hit(x,y)){
            restore((settings&~7)|i);return true;
        }
        for(int i=0;i<3;i++)if(deck.transport[i].hit(x,y)){
            pressed=deck.transport[i];pressedUntil=now+190;command=i-1;return true;
        }
        if(skin==SILVER&&PEAK_KEY.hit(x,y)||skin==KENWOOD&&EQ_KEY.hit(x,y)){
            restore(settings^NO_HOLD);return true;
        }
        if(skin==SILVER&&LEVEL_KEY.hit(x,y)){
            restore((settings&~(3<<LEVEL_SHIFT))|(((gain+1)%3)<<LEVEL_SHIFT));return true;
        }
        if(skin==SILVER&&x>=38&&x<104&&y>=47&&y<117){
            customise(mode,(int)(y-47)/14);return true;
        }
        if(deck.illum!=null&&deck.illum.hit(x,y)||skin==BREMEN&&BREMEN_MENU.hit(x,y)){
            customise(mode,(light+1)%COLORS.length);return true;
        }
        if(deck.display.hit(x,y)||deck.analyzer(x,y)||skin==KENWOOD&&KEN_DISP.hit(x,y)){
            customise((mode+1)%3,light);return true;
        }
        return false;
    }
    private static float deflection(float db){
        return Float.isNaN(db)?0:clamp((db+50)/50,0,1);
    }
    private String[] read(){
        String source=music==null?"":music.source;
        String name=music==null?"":music.title;
        if(!source.equals(input)||!title.equals(name)){
            playback.reset();previousFrame=-1;
        }
        title=name;input=source;artist=music==null?"":music.artist;
        playing=playback.playing(music,now);
        long pos=music==null?-1:music.positionMs,len=music==null?-1:music.durationMs;
        long sec=pos<0?-1:pos/1000;
        if(second!=sec||duration!=len){
            elapsed=sec<0?"--:--":(sec<600?"0":"")+MediaState.time(pos);
            length=len>0?MediaState.time(len):"--:--";
            second=sec;duration=len;
        }
        String[] labels=spectrum!=null&&session()!=0&&spectrum.session==session()?spectrum.copyDeck(bars,caps,db,now):null;
        if(labels==null)db[0]=db[1]=Float.NaN;
        float dt=previousFrame<0||labels==null?-1:(now-previousFrame)/1000f;
        rms.follow(deflection(db[0]),dt);
        peak.follow(deflection(db[1]),dt);
        previousFrame=labels==null?-1:now;
        return labels;
    }
    @Override protected void draw(Canvas c){
        if(panel==null){restore(settings);buildPanel();}
        String[] scale=read();
        c.save();c.translate(0,52);
        blit(c,panel,0,0,800,428,0,0,800,428);
        if(mode==DIAL){
            needle(c,0,rms.value(),!Float.isNaN(db[0]));needle(c,1,peak.value(),!Float.isNaN(db[1]));
        }else if(scale!=null)analyzer(c,scale);
        else {
            String status=input.length()==0?"STANDBY":!playing?"PAUSE":session()==0?"EXT INPUT":"NO SIGNAL";
            mono(c,status,skin==MCINTOSH?deck.center(0):400,deck.y+deck.h/2+7,20,ink,C);
        }
        switch(skin){
            case SILVER:night(c);break;
            case PIONEER:pioneer(c);break;
            case ALPINE:alpine(c);break;
            case KENWOOD:kenwood(c);break;
            case MCINTOSH:mcintosh(c);break;
            case BREMEN:bremen(c);break;
        }
        knob.draw(c,skin,volume,now);
        if(pressed!=null&&now<pressedUntil){
            Key k=pressed;
            round(c,k.x-k.w+1,k.y-k.h+4,k.x+k.w-1,k.y+k.h-4,6,alpha(lamp,85));
        }
        c.restore();
    }
    private int segments(float value){
        // Levels from AmpSpectrum are logarithmic. Three dB span about .071 of this range.
        if(skin==SILVER&&gain!=0&&value>0)value=clamp(value+(gain==1?.071f:-.071f),0,1);
        int h=Math.round(value*deck.rows);
        return mode==MIRROR?Math.min(deck.rows,(h+1)&~1):h;
    }
    private void analyzer(Canvas c,String[] scale){
        if(skin==KENWOOD&&mode==BARS){
            for(int i=0;i<32;i++){
                int n=Math.round(STEPS*bars[i]),cap=Math.round(STEPS*caps[i]);
                for(int j=0;j<n;j++)lcdBlock(c,i,j,ink);
                if(hold&&cap>n)lcdBlock(c,i,cap-1,ink);
            }
            return;
        }
        int dx=deck.step,dy=deck.dy,div=mode==MIRROR?2:1;
        for(int i=0;i<32;i++){
            int x=deck.left(i),y=deck.y;
            int h=segments(bars[i]),peakH=segments(caps[i]);
            int offset=(deck.rows-h)/div*dy;
            if(h>0)blit(c,column,0,offset,dx,h*dy,x,y+offset,x+dx,y+offset+h*dy);
            if(hold&&peakH>h){
                int cap=(deck.rows-peakH)/div*dy;
                fill(c,x+1,y+cap,x+dx-1,y+cap+2,ink);
                if(mode==MIRROR)fill(c,x+1,y+deck.h-cap-2,x+dx-1,y+deck.h-cap,ink);
            }
        }
        if(skin==KENWOOD)return;
        for(int i=0;i<scale.length;i++){
            if(skin==SILVER&&i==3)continue; // centre legend is the pattern name
            float x=deck.left(i*5)+dx*.5f;
            mono(c,scale[i],x,deck.y+deck.h+14,skin==MCINTOSH?11:13,ink,C);
        }
    }
    private String track(){
        return title.length()>0?title:input.length()>0?input:"NO MEDIA";
    }
    private int sourceIndex(){
        for(int i=0;i<INPUT.length;i++)if(INPUT[i].equals(input))return i;
        return -1;
    }
    private String source(){
        int index=sourceIndex();
        return index<0?"---":SHORT[index];
    }
    private void progress(Canvas c,int x,int y,int w,int color){
        fill(c,x,y,x+w,y+2,alpha(color,47));
        if(music!=null&&music.hasProgress()){
            float end=x+w*music.progress();
            fill(c,x,y,end,y+2,color);
            fill(c,end-1,y-1,end+2,y+3,color);
        }
    }
    private void state(Canvas c,int x,int y,int color){
        if(playing){
            for(int i=0;i<5;i++)fill(c,x+i*2,y-6+i,x+i*2+2,y+6-i,color);
        }else{
            fill(c,x,y-5,x+3,y+5,color);fill(c,x+6,y-5,x+9,y+5,color);
        }
    }
    private void time(Canvas c,int right,int top,int height,int color){
        if(elapsed.length()>5)mono(c,elapsed,right,top+height,14,color,R);
        else seg7(c,elapsed,right,top,height,color,alpha(color,29),false);
    }
    private void ledScale(Canvas c,int k){
        int dir=k==0?-1:1;
        int n=Float.isNaN(db[k])?0:Math.round(22*clamp((db[k]+36)/36,0,1));
        for(int i=0;i<22;i++){
            int x=395+dir*(24+i*8);
            int color=i<16?(light==0?METER[0]:lamp):METER[i<20?1:2];
            if(i<n){
                fill(c,x-5,266,x+5,281,alpha(color,53));
                fill(c,x-3,268,x+3,278,color);fill(c,x-2,270,x+2,276,0xaaffffff);
            }else fill(c,x-3,268,x+3,278,alpha(color,49));
        }
        for(int i=0;i<8;i++)mono(c,LEGEND[i],395+dir*DISTANCE[i],
                290,9,0xffacbcce,C);
    }
    private void night(Canvas c){
        text(c,volumeLabel,96,352,13,0xfff4dfbf,C,LED);
        ledScale(c,0);ledScale(c,1);
        bold(c,"RMS",170,278,10,WHITE,L);bold(c,"PEAK",620,278,10,WHITE,R);
        mono(c,"dB",395,278,12,WHITE,C);
        mono(c,source(),172,315,15,0xffffca84,L);
        marquee(c,track(),244,316,270,23,ink,LED,34);
        time(c,610,296,20,ink);
        marquee(c,artist,244,338,269,16,WHITE,Typeface.DEFAULT,30);
        mono(c,length,612,337,14,WHITE,R);
        state(c,174,332,lamp);
        progress(c,244,342,367,ink);
        pixels(c,171,294,443,47);
        int source=sourceIndex();
        for(int i=0;i<5;i++){
            int x=665+i%2*54,y=235+i/2*37,w=i==4?104:49;
            if(i==4&&source==4){
                round(c,x+2,y+2,x+w-2,y+28,3,BLACK);
                bold(c,"CARPLAY",x+52,y+21,14,lamp,C);
            }
            if(source==i)outline(c,x,y,x+w,y+30,4,2,lamp);
            else round(c,x,y,x+w,y+30,4,0x98000000);
        }
        if(!playing){
            round(c,507,379,554,399,3,0xff02261c);
            // The key offers play when the receiver is paused.
            for(int i=0;i<6;i++)fill(c,525+2*i,382+i,527+2*i,396-i,lamp);
        }
    }
    private void pioneer(Canvas c){
        text(c,volumeLabel,195,326,15,ink,C,LED);
        int x=245;
        fill(c,x,284,x+76,301,ink);
        text(c,source(),x+38,297,14,BLACK,C,LED);
        state(c,333,292,ink);
        mono(c,elapsed,475,298,17,ink,R);
        line(c,x,304,477,304,1,alpha(ink,131));
        marquee(c,track(),x,328,232,22,ink,LED,34);
        marquee(c,artist,x,350,231,17,ink,Typeface.DEFAULT,31);
        progress(c,x,356,230,ink);
        // OEL compact disc icon. Only the radial reflections turn with playback.
        int cx=520,cy=322;
        ring(c,cx,cy,30,1.5f,ink);ring(c,cx,cy,26,1,alpha(ink,162));
        ring(c,cx,cy,10,1,ink);ring(c,cx,cy,5,2,ink);
        float a=playing?now%4800*.075f:45;
        for(int i=0;i<12;i++){
            float angle=a+(i%6)*5+(i/6)*180;
            line(c,px(cx,12,angle),py(cy,12,angle),px(cx,28,angle),py(cy,28,angle),2,alpha(ink,120+i%6*25));
        }
        pixels(c,239,281,320,80);
    }
    private void alpine(Canvas c){
        fill(c,373,260,689,277,ink);
        text(c,source(),379,273,14,BLACK,L,LED);state(c,457,268,BLACK);
        text(c,volumeLabel,533,273,14,BLACK,C,LED);
        mono(c,elapsed,681,273,15,BLACK,R);
        text(c,"♪",389,300,21,ink,C,Typeface.DEFAULT);
        marquee(c,track(),406,300,274,21,ink,LED,36);
        dot(c,389,313,4,ink);round(c,382,318,396,324,3,ink);
        marquee(c,artist,406,323,201,17,ink,Typeface.DEFAULT,27);
        mono(c,length,680,322,14,ink,R);
        progress(c,374,330,314,ink);pixels(c,373,260,316,73);
    }
    private void kenwood(Canvas c){
        int y=mode==DIAL?116:119;
        state(c,138,y-7,LCD);
        marquee(c,track(),154,y,226,21,LCD,LED,35);
        marquee(c,artist,389,y,104,17,LCD,LED,28);
        text(c,volumeLabel,540,y,16,LCD,C,LED);
        mono(c,elapsed,661,y,21,LCD,R);
        progress(c,140,y+4,520,LCD);
        pixels(c,135,98,532,27);
        if(mode==BARS){
            text(c,source(),166,149,13,LCD,C,LED);
            text(c,"S.A",636,149,13,LCD,C,LED);
            if(hold)text(c,"HOLD",636,167,11,LCD,C,LED);
            int level=Math.round(5*deflection(db[0]));
            for(int i=0;i<5;i++)fill(c,145+i*6,182-4*i,149+i*6,188,i<level?LCD:alpha(LCD,42));
        }
    }
    private void mcintosh(Canvas c){
        int color=light==0?0xff54f1fa:lamp;
        marquee(c,track(),235,303,239,20,color,LED,32);
        time(c,560,290,20,color);
        mono(c,source(),236,322,13,lamp,L);
        marquee(c,artist,308,322,103,15,color,Typeface.DEFAULT,27);
        text(c,volumeLabel,459,322,14,lamp,C,LED);
        mono(c,length,561,323,13,lamp,R);
        progress(c,235,326,327,color);
        pixels(c,233,285,334,44);
    }
    private void bremen(Canvas c){
        // Narrow amber LCD, with a second bank of smaller annunciators.
        marquee(c,track(),64,244,143,22,ink,LED,35);
        text(c,volumeLabel,267,241,14,ink,R,LED);
        marquee(c,artist,64,265,79,15,ink,Typeface.DEFAULT,28);
        state(c,148,259,ink);
        mono(c,source(),164,265,12,ink,L);
        if(elapsed.length()<=5)time(c,267,252,14,ink);
        else mono(c,elapsed,267,264,11,ink,R);
        progress(c,64,269,203,ink);
        pixels(c,62,222,211,49);
    }
}
