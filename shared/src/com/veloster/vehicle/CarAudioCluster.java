package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Typeface;

/** Independent receiver presets. Transport is delegated to the current OEM player. */
final class CarAudioCluster extends CarAudioFace {
    private static final int COUNT=6,NO_HOLD=1<<27;
    private static final String[] INPUT={"USB","Bluetooth","iPod","Android Auto","CarPlay"};
    private static final int[] METER={0xff44fa9c,0xffffc658,0xffff6255};
    private final float[] bars=new float[32],caps=new float[32],db=new float[2];
    private final MediaState.Playback playback=new MediaState.Playback();
    private final DeckMotion.Needle rms=new DeckMotion.Needle(),peak=new DeckMotion.Needle();
    AmpSpectrum spectrum;
    private boolean playing;
    private String input="",title="",artist="",elapsed="--:--",length="--:--";
    private long second=Long.MIN_VALUE,duration=Long.MIN_VALUE,previousFrame=-1;
    private int command=NAmpCluster.NONE,settings;
    private long pressedUntil;
    private int pressed;

    @Override boolean showsMusic(){return true;}
    @Override boolean ownsMediaToggle(){return true;}
    int session(){return playing?AmpSpectrum.session(input):0;}
    int consume(){int next=command;command=NAmpCluster.NONE;return next;}
    int layout(){return settings;}

    // Low 3 bits: selected receiver. Four per preset: display offset (0..2), lamp (0..4).
    // Fifteen combinations fit in a nibble. Zero restores that receiver's original face.
    private int shift(){return 3+4*skin;}
    private int defaultMode(){return skin==MCINTOSH?DIAL:BARS;}
    void restore(int packed){
        if(packed<0||packed>=(NO_HOLD<<1)||(packed&7)>=COUNT)packed=0;
        for(int i=0;i<COUNT;i++){
            int mask=15<<(3+4*i);
            if((packed&mask)==mask)packed&=~mask;
        }
        if(panel!=null&&packed==settings)return;
        settings=packed;skin=settings&7;deck=DECKS[skin];
        int preset=(settings>>shift())&15;
        mode=(defaultMode()+preset%3)%3;
        light=preset/3;hold=(settings&NO_HOLD)==0;
        ink=light==0?deck.phosphor:COLORS[light];
        lamp=light==0?deck.lamp:COLORS[light];
        clearFace();
    }
    private void customise(int display,int illumination){
        int v=(display+3-defaultMode())%3+3*illumination;
        restore((settings&~(15<<shift()))|(v<<shift()));
    }
    private void clearFace(){
        panel=recycle(panel);column=recycle(column);
        pressedUntil=0;
    }
    @Override void trim(){
        super.trim();clearFace();spectrum=null;previousFrame=-1;
        playing=false;input=title=artist="";playback.reset();command=NAmpCluster.NONE;
    }
    boolean swipe(float dx,float dy){
        if(Math.abs(dx)<64||Math.abs(dx)<1.6f*Math.abs(dy))return false;
        restore((settings&~7)|((skin+(dx<0?1:COUNT-1))%COUNT));
        return true;
    }
    private static boolean hit(float x,float y,int cx,int cy,int w,int h){
        return Math.abs(x-cx)<=w&&Math.abs(y-cy)<=h;
    }
    @Override boolean tap(float x,float y){
        if(y<52||y>=480||x<0||x>=800)return false;
        if(y>=KEY_Y){
            if(x>=PRESET_X&&x<PRESET_X+6*PRESET_W){
                restore((settings&~7)|((int)(x-PRESET_X)/PRESET_W));return true;
            }
            if(x>=TRANSPORT_X&&x<TRANSPORT_X+3*TRANSPORT_W){
                command=(int)(x-TRANSPORT_X)/TRANSPORT_W-1;
                pressed=command+1;pressedUntil=now+190;
                return true;
            }
            return false;
        }
        if((skin==SILVER&&hit(x,y,748,167,40,23))||(skin==KENWOOD&&hit(x,y,749,181,34,28))){
            restore(settings^NO_HOLD);return true;
        }
        if(skin==SILVER&&x>=20&&x<90&&y>=106&&y<178){
            customise((int)(y-106)/24,light);return true;
        }
        if(skin==ALPINE&&x>=20&&x<210&&y>=104&&y<156){
            customise(mode,(int)(x-20)/38);return true;
        }
        boolean dual=skin==MCINTOSH||skin==PIONEER;
        if(hit(x,y,deck.lightX,deck.lightY,dual?60:skin==ALPINE?57:42,dual?63:23)){
            customise(mode,(light+1)%COLORS.length);return true;
        }
        if(hit(x,y,deck.dispX,deck.dispY,60,63)
                ||skin==SILVER&&hit(x,y,748,119,40,23)
                ||x>=deck.x-10&&x<deck.x+deck.w+10&&y>=deck.y-10&&y<deck.y+deck.h+26){
            customise((mode+1)%3,light);return true;
        }
        return false;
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
        rms.follow(DeckMotion.Scale.RMS.level(db[0]),dt);
        peak.follow(DeckMotion.Scale.PEAK.level(db[1]),dt);
        previousFrame=labels==null?-1:now;
        return labels;
    }
    @Override protected void draw(Canvas c){
        if(panel==null){restore(settings);buildPanel();}
        String[] scale=read();
        blit(c,panel,0,0,800,428,0,52,800,480);
        if(mode==DIAL){
            needle(c,0,rms.value());needle(c,1,peak.value());
        }else if(scale!=null)analyzer(c,scale);
        else {
            String status=input.length()==0?"STANDBY":!playing?"PAUSE":session()==0?"EXT INPUT":"NO SIGNAL";
            mono(c,status,deck.x+deck.w/2,deck.y+deck.h/2+8,22,ink,C);
        }
        if(skin==SILVER)silverDisplay(c,scale!=null);
        else display(c,scale!=null);
        int cx=TRANSPORT_X+TRANSPORT_W+53;
        if(playing){
            fill(c,cx-8,432,cx-3,450,lamp);
            fill(c,cx+3,432,cx+8,450,lamp);
        }else arrow(c,cx,441,1,lamp);
        if(now<pressedUntil){
            int x=TRANSPORT_X+pressed*TRANSPORT_W;
            round(c,x+5,421,x+101,461,5,alpha(lamp,92));
        }
    }
    private void analyzer(Canvas c,String[] scale){
        int dx=deck.step,dy=deck.dy;
        for(int i=0;i<32;i++){
            int x=deck.x+i*dx;
            int h=Math.round(bars[i]*deck.rows);
            int peakH=Math.round(caps[i]*deck.rows);
            if(mode==MIRROR){h=(h+1)&~1;peakH=(peakH+1)&~1;}
            int offset=(deck.rows-h)*dy/(mode==MIRROR?2:1);
            int top=deck.y+offset;
            if(h>0)blit(c,column,0,offset,dx,h*dy,x,top,x+dx,top+h*dy);
            if(hold&&peakH>h){
                int cap=(deck.rows-peakH)*dy/(mode==MIRROR?2:1);
                fill(c,x+1,deck.y+cap,x+dx-1,deck.y+cap+2,ink);
                if(mode==MIRROR)fill(c,x+1,deck.y+deck.h-cap-3,x+dx-1,deck.y+deck.h-cap-1,ink);
            }
        }
        for(int i=0;i<scale.length;i++){
            float x=deck.x+(i*5+.5f)*dx;
            mono(c,scale[i],x,deck.y+deck.h+18,14,ink,C);
        }
    }
    private static final String[] DB=scaleText();
    private static String[] scaleText(){
        String[] values=new String[61];
        for(int i=0;i<=60;i++)values[i]=(-i)+" dB";
        return values;
    }
    private static String reading(float value){
        return value < -60?"< -60 dB":DB[Math.round(clamp(-value,0,60))];
    }
    private void needle(Canvas c,int k,float n){
        float w=deck.w*.5f,rad=w*.57f,cx=deck.x+w*(k+.5f),cy=deck.y+rad+31;
        float tx=px(cx,rad+6,angle(n)),ty=py(cy,rad+6,angle(n));
        c.save();c.clipRect(cx-w/2,deck.y,cx+w/2,deck.y+deck.h+6);
        line(c,cx+2,cy,tx+3,ty,3,0x590e2a32);
        line(c,cx,cy,tx,ty,2,0xff081423);
        line(c,px(cx,rad-12,angle(n)),py(cy,rad-12,angle(n)),tx,ty,2,0xffb00214);
        c.restore();
        mono(c,Float.isNaN(db[k])?"--":reading(db[k]),cx,deck.y+deck.h+16,11,ink,C);
        if((k==0?DeckMotion.Scale.RMS:DeckMotion.Scale.PEAK).hot(db[k]))
            dot(c,cx+w*.38f,deck.y+deck.h-3,4,0xfff7332a);
    }
    private void ledScale(Canvas c,int x,float dbValue){
        int n=Float.isNaN(dbValue)?0:Math.round(20*clamp((dbValue+36)/36,0,1));
        for(int k=0;k<n;k++){
            int a=x+k*8;
            int color=METER[k<14?0:k<18?1:2];
            fill(c,a-1,312,a+7,325,alpha(color,60));
            fill(c,a,314,a+6,323,color);fill(c,a+1,316,a+5,320,0xbbffffff);
        }
    }
    private String track(){
        return title.length()>0?title:input.length()>0?input:"NO MEDIA";
    }
    private void progress(Canvas c,int x,int y,int w){
        fill(c,x,y,x+w,y+3,alpha(ink,45));
        if(music!=null&&music.hasProgress()){
            float end=x+w*music.progress();
            fill(c,x,y,end,y+3,ink);
            fill(c,end-2,y-1,end+2,y+4,WHITE);
        }
    }
    private void silverDisplay(Canvas c,boolean live){
        ledScale(c,201,db[0]);ledScale(c,433,db[1]);
        mono(c,live?"LIVE":"----",53,228,13,live?lamp:0xff75889b,C);
        marquee(c,track(),160,360,341,25,ink,LED,34);
        mono(c,elapsed,610,360,23,ink,R);
        marquee(c,artist,160,388,340,18,WHITE,Typeface.DEFAULT,30);
        mono(c,length,610,388,16,SILK,R);
        progress(c,161,395,449);
        for(int i=0;i<INPUT.length;i++)if(INPUT[i].equals(input)){
            int x=652+i%2*61,y=305+i/2*31,w=i==4?120:59;
            round(c,x+3,y+3,x+w-3,y+25,4,tint(lamp,BLACK,.28f));
            fill(c,x+6,y+4,x+w-6,y+6,0xb0ffffff);
            bold(c,SOURCE_LABEL[i],x+w*.5f,y+19,13,BLACK,C);
        }
    }
    private void display(Canvas c,boolean live){
        int x=deck.x,w=deck.w,y=deck.y+deck.h+62;
        if(skin==KENWOOD){x=64;w=519;y=329;}
        if(skin==MCINTOSH){x=163;w=474;y=334;}
        if(skin==BREMEN)y=320;
        int tx=x+w;
        marquee(c,track(),x,y,w-116,skin==BREMEN?32:27,ink,LED,36);
        if(skin==BREMEN||skin==KENWOOD)seg7(c,elapsed,tx,y-27,27,ink,alpha(ink,30),false);
        else mono(c,elapsed,tx,y,24,ink,R);
        int sub=y+(skin==BREMEN?62:skin==MCINTOSH?32:35);
        int small=skin==MCINTOSH?lamp:ink;
        mono(c,input.length()==0?"AUX --":input,x,sub,16,small,L);
        marquee(c,artist,x+126,sub,w-227,18,WHITE,Typeface.DEFAULT,29);
        mono(c,length,tx,sub,17,small,R);
        progress(c,x,skin==BREMEN?338:sub+11,w);
        if(skin==PIONEER||skin==ALPINE){
            int bottom=376;
            bold(c,live?"SIGNAL":"STANDBY",x,bottom,13,live?lamp:SILK,L);
            mono(c,MODES[mode],x+w/2,bottom,14,ink,C);
            mono(c,hold?"PEAK HOLD":"",tx,bottom,13,ink,R);
        }
    }
}
