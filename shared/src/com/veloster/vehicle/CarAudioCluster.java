package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Typeface;
import java.util.Calendar;

/** Independent receiver presets. Transport is delegated to the current OEM player. */
final class CarAudioCluster extends CarAudioFace {
    private static final int[] MODES={10,5,6,12,2,4};
    private static final int COUNT=MODES.length,NO_HOLD=8,LEVEL_SHIFT=4,SPEC_OFF=64;
    private static final Key MX_SCREEN=new Key(400,305,174,25);
    private NightwaveDisplay nightwave;
    private KenwoodDisplay dpx;
    private PioneerDisplay oel;
    private long clockMinute=-1;
    private String clock,date;
    private int hour,minute;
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
    private int command=NAmpCluster.NONE;
    private long settings;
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
    int session(){
        // Skip text-only pages. NIGHTWAVE with SPEC off and the MX406
        // clock both keep their meters visible.
        if(!playing||skin==PIONEER&&mode==4||skin==ALPINE&&mode!=0
                ||skin==KENWOOD&&mode==KenwoodDisplay.OFF||skin==BREMEN&&mode>=2)return 0;
        return AmpSpectrum.session(input);
    }
    int consume(){int next=command;command=NAmpCluster.NONE;return next;}
    long layout(){return settings;}

    // v2 stores the selected deck, peak, gain and SPEC in byte 0. Each subsequent
    // byte holds that deck's display (low nibble) and illumination (high nibble).
    private static int shift(int index){return 8*(index+1);}
    static long legacyLayout(int old){
        if((old>>>28)>=3||(old&7)>=COUNT)return 0;
        long next=(old&7)|((old>>>27)<<3);
        for(int i=0;i<COUNT;i++){
            int pair=(old>>>(3+i*4))&15;
            if(pair==15)continue;
            // v1 mirrored bars become ICE or SPEANA 3. Retain meters where available.
            int display=0;
            if(i==SILVER)display=pair%3==2?3:pair%3;
            if(i==PIONEER)display=pair%3;
            if(i==KENWOOD&&pair%3==1)display=2;
            next|=(long)(display|((pair/3)<<4))<<shift(i);
        }
        return next;
    }
    void restore(long packed){
        if((packed>>>shift(COUNT))!=0||(packed&7)>=COUNT||((packed>>>LEVEL_SHIFT)&3)==3)packed=0;
        for(int i=0;i<COUNT;i++){
            int n=shift(i);
            if(((packed>>>n)&15)>=MODES[i])packed&=~(15L<<n);
            if(((packed>>>(n+4))&15)>=COLORS.length)packed&=~(240L<<n);
        }
        if(panel!=null&&packed==settings)return;
        int index=(int)packed&7,preset=(int)(packed>>>shift(index))&255;
        int display=preset&15,illumination=preset>>>4;
        boolean peakHold=(packed&NO_HOLD)==0;
        boolean rebuild=skin!=index||light!=illumination||(index==SILVER&&hold!=peakHold);
        if(rebuild)clearFace();
        else if(mode!=display||((settings^packed)&SPEC_OFF)!=0)resetPatterns();
        settings=packed;skin=index;deck=DECKS[skin];
        mode=display;light=illumination;hold=peakHold;
        gain=(int)(packed>>>LEVEL_SHIFT)&3;
        ink=light==0||backlit()||skin==PIONEER||skin==ALPINE?deck.phosphor:COLORS[light];
        lamp=light==0?deck.lamp:COLORS[light];
        pressed=null;
    }
    private void customise(int display,int illumination){
        int n=shift(skin);
        restore((settings&~(255L<<n))|((long)(display|(illumination<<4))<<n));
    }
    private void resetPatterns(){
        if(nightwave!=null)nightwave.reset();
        if(dpx!=null)dpx.reset();
        if(oel!=null)oel.reset();
    }
    @Override void clearFace(){
        super.clearFace();
        resetPatterns();
        nightwave=null;dpx=null;oel=null;
    }
    @Override void trim(){
        super.trim();clearFace();knob.reset();volume(-1,false);spectrum=null;previousFrame=-1;
        playing=false;input=title=artist="";playback.reset();command=NAmpCluster.NONE;
    }
    private void selectDeck(int index){restore((settings&~7L)|index);}
    void nextSkin(){selectDeck((skin+1)%COUNT);}
    boolean swipe(float dx,float dy){
        if(Math.abs(dx)<64||Math.abs(dx)<1.6f*Math.abs(dy))return false;
        if(dx<0)nextSkin();
        else selectDeck((skin+COUNT-1)%COUNT);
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
        for(int i=0;i<COUNT;i++)if(deck.presets[i].hit(x,y)){
            selectDeck(i);return true;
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
        if(skin==SILVER){
            if(deck.display.hit(x,y)){restore(settings^SPEC_OFF);return true;}
            if(deck.analyzer(x,y)){
                if((settings&SPEC_OFF)!=0)restore(settings&~SPEC_OFF);
                else{
                    int pattern=NightwaveDisplay.patternAt(x,y);
                    customise(pattern>=0?pattern:(mode+1)%MODES[skin],light);
                }
                return true;
            }
        }
        if(deck.illum!=null&&deck.illum.hit(x,y)||skin==BREMEN&&BREMEN_MENU.hit(x,y)){
            customise(mode,(light+1)%COLORS.length);return true;
        }
        if(deck.display.hit(x,y)||deck.analyzer(x,y)||skin==KENWOOD&&KEN_DISP.hit(x,y)
                ||skin==MCINTOSH&&MX_SCREEN.hit(x,y)){
            customise((mode+1)%MODES[skin],light);return true;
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
            playback.reset();previousFrame=-1;resetPatterns();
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
        String status=scale!=null?null:input.length()==0?"STANDBY":!playing?"PAUSE":session()==0?"EXT INPUT":"NO SIGNAL";
        switch(skin){
            case SILVER:
                if((settings&SPEC_OFF)==0){
                    if(nightwave==null)nightwave=new NightwaveDisplay();
                    nightwave.draw(this,c,mode,bars,caps,scale,status);
                }
                night(c);break;
            case PIONEER:
                if(oel==null)oel=new PioneerDisplay();
                if(mode==4){readClock();oel.clock(this,c,hour,minute,clock,date);}
                else oel.draw(this,c,mode,bars,caps,db,scale,status);
                pioneer(c);break;
            case ALPINE:bioLite(c,status);alpine(c);break;
            case KENWOOD:
                if(dpx==null)dpx=new KenwoodDisplay();
                dpx.draw(this,c,mode,bars,caps,source(),status);
                kenwood(c);break;
            case MCINTOSH:
                needle(c,0,rms.value(),!Float.isNaN(db[0]));
                needle(c,1,peak.value(),!Float.isNaN(db[1]));
                mcintosh(c);break;
            case BREMEN:bremenDisplay(c,status);bremen(c);break;
        }
        knob.draw(c,skin,volume,now);
        if(pressed!=null&&now<pressedUntil){
            Key k=pressed;
            round(c,k.x-k.w+1,k.y-k.h+4,k.x+k.w-1,k.y+k.h-4,6,alpha(lamp,85));
        }
        c.restore();
    }
    private void readClock(){
        long wall=System.currentTimeMillis();
        if(clockMinute==wall/60000)return;
        clockMinute=wall/60000;
        Calendar cal=Calendar.getInstance();
        cal.setTimeInMillis(wall);
        hour=cal.get(Calendar.HOUR_OF_DAY);minute=cal.get(Calendar.MINUTE);
        clock=HeaderClock.digits(hour,minute,false);
        int m=cal.get(Calendar.MONTH)+1,d=cal.get(Calendar.DAY_OF_MONTH);
        date=cal.get(Calendar.YEAR)+(m<10?".0":".")+m+(d<10?".0":".")+d;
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
    private static final String[] TITLES={"LIVE","SONG","ARTIST","ALBUM","CLOCK"};
    private static final String[] DIS={"PLAY TIME","TOTAL TIME","CLOCK","ALL INFO"};
    private String album(){
        return music==null||music.album.length()==0?"NO TEXT":music.album;
    }
    // CDA-9887R TITLE pages. The extra LIVE panel is a dashboard extension.
    private void bioLite(Canvas c,String status){
        if(mode==5)return;
        fill(c,76,55,723,73,alpha(ink,78));
        fill(c,76,55,155,73,ink);
        text(c,source(),115,69,15,BLACK,C,LED);
        state(c,168,64,ink);
        text(c,TITLES[mode],194,69,15,ink,L,LED);
        text(c,volumeLabel,710,69,15,ink,R,LED);
        if(mode==0){
            if(status!=null)mono(c,status,288,114,21,ink,C);
            else{
                for(int i=0;i<16;i++){
                    int x=82+i*26;
                    float h=Math.max(bars[2*i],bars[2*i+1]);
                    float peak=Math.max(caps[2*i],caps[2*i+1]);
                    int n=Math.round(h*13),cap=Math.round(peak*13);
                    fill(c,x,82,x+21,134,alpha(ink,26));
                    if(n>0)fill(c,x,134-4*n,x+21,134,ink);
                    if(hold&&cap>n)fill(c,x,134-4*cap,x+21,136-4*cap,WHITE);
                }
                for(int y=81;y<=133;y+=4)fill(c,81,y,494,y+1,BLACK);
            }
            fill(c,507,80,509,134,alpha(ink,140));
            float size=Math.min(35,200/elapsed.length());
            text(c,elapsed,522,114,size,ink,L,LED);
            mono(c,length,716,112,Math.min(16,98/length.length()),ink,R);
            progress(c,523,128,193,ink);
        }else if(mode==1){
            text(c,"♪",99,116,34,ink,C,Typeface.DEFAULT);
            marquee(c,track(),127,116,440,33,ink,LED,38);
            mono(c,elapsed,714,116,27,ink,R);
            progress(c,82,130,634,ink);
        }else{
            if(mode==4)readClock();
            String info=mode==2?(artist.length()==0?"NO TEXT":artist):mode==3?album():date;
            if(mode==2){
                dot(c,97,85,6,ink);round(c,86,93,108,101,4,ink);
            }else{
                ring(c,97,90,10,2,ink);
                if(mode==3)ring(c,97,90,3,2,ink);
                else{
                    line(c,97,90,px(97,5,hour*30+minute*.5f),py(90,5,hour*30+minute*.5f),2,ink);
                    line(c,97,90,px(97,8,minute*6),py(90,8,minute*6),2,ink);
                }
            }
            marquee(c,info,126,100,mode==4?390:584,26,ink,LED,35);
            if(mode==4)text(c,clock,714,100,27,ink,R,LED);
            text(c,"♪",97,131,26,ink,C,Typeface.DEFAULT);
            marquee(c,track(),126,132,584,26,ink,LED,38);
        }
        pixels(c,76,55,647,82);
    }

    // Bremen DIS pages. Elapsed and total refer only to the current track.
    private void bremenDisplay(Canvas c,String status){
        fill(c,114,43,253,64,ink);
        text(c,DIS[mode],184,60,18,BLACK,C,LED);
        state(c,118,81,ink);
        text(c,source(),140,88,20,ink,L,LED);
        text(c,volumeLabel,251,115,18,ink,R,LED);
        fill(c,269,41,271,117,alpha(ink,98));
        if(mode==3){
            marquee(c,track(),288,62,398,24,ink,LED,34);
            marquee(c,artist.length()==0?"NO TEXT":artist,288,90,398,21,ink,LED,31);
            marquee(c,album(),288,115,398,20,ink,LED,31);
            pixels(c,287,36,401,84);
        }else{
            if(mode==2)readClock();
            String digits=mode==0?elapsed:mode==1?length:clock;
            if(digits.length()<=5)seg7(c,digits,497,48,63,ink,alpha(ink,26),false);
            else mono(c,digits,497,97,Math.min(42,322/digits.length()),ink,R);
            if(mode==2)mono(c,date,602,88,24,ink,C);
            else if(status!=null)mono(c,status,601,87,17,ink,C);
            else{
                // Seven small amber banks share the space with the radio clock.
                for(int i=0;i<7;i++){
                    float v=0,p=0;
                    for(int j=i*32/7;j<(i+1)*32/7;j++){
                        v=Math.max(v,bars[j]);p=Math.max(p,caps[j]);
                    }
                    int x=531+22*i,n=Math.round(v*10),peak=Math.round(p*10);
                    for(int j=0;j<10;j++){
                        int y=104-j*6;
                        fill(c,x,y,x+17,y+4,j<n||hold&&j==peak-1?ink:alpha(ink,33));
                    }
                }
            }
        }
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
        int y=119;
        state(c,138,y-7,LCD);
        marquee(c,track(),154,y,226,21,LCD,LED,35);
        marquee(c,artist,389,y,104,17,LCD,LED,28);
        text(c,volumeLabel,540,y,16,LCD,C,LED);
        mono(c,elapsed,661,y,21,LCD,R);
        progress(c,140,y+4,520,LCD);
        pixels(c,135,98,532,27);
    }
    private void mcintosh(Canvas c){
        int color=light==0?0xff54f1fa:lamp;
        if(mode==1){
            readClock();
            mono(c,source(),236,301,14,lamp,L);
            text(c,volumeLabel,236,320,14,lamp,L,LED);
            seg7(c,clock,437,289,34,color,alpha(color,18),false);
            mono(c,date,561,310,16,color,R);
            pixels(c,233,285,334,44);
            return;
        }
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
