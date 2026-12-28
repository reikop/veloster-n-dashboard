package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/** Retro Audio. One shared audio EQ and transport commands for the active OEM player. */
final class NAmpCluster extends RetroAudioFace {
    AmpEq tone;
    boolean toneVisible(){return skin==WINAMP?eq:skin==JET?panel==CLOSED:panel==MIXER;}
    private static final int[] PALETTE={0xff15e738,0xff43f038,0xff71fd24,0xffa2fe14,0xffcdf714,0xfff3ee09,
            0xffffcd08,0xffff9b10,0xffff7213,0xffff5016,0xffff3314,0xffff1514};
    private final float[] levels=new float[32],caps=new float[32],wave=new float[AmpSpectrum.SAMPLES];
    int rate;
    private int pressed=-1,cmd=NONE;
    static final int NONE=9;
    private long lift;
    private final MediaState.Playback playback=new MediaState.Playback();
    private String combinedTime="",clock="",source="",last="",lastArtist="",titleLine="",time="",duration="";
    private long second=Long.MIN_VALUE,total=Long.MIN_VALUE;
    private boolean playing,eq=true,playlist=true,remaining,scope=true;
    private float fall=1;
    private float sensitivity;
    private int volume=-1;
    private boolean muted;
    private String volumeLabel="VOL --";
    void volume(VehicleVolume.Reading level){
        int value=level==null?-1:level.value;
        boolean mute=level!=null&&level.muted;
        if(value==volume&&mute==muted)return;
        volume=value;muted=mute;
        volumeLabel=VehicleVolume.label(value,mute);
    }
    private int volumeOffset(int span){return Math.round(volume*span/(float)VehicleVolume.MAX);}
    int volumeTarget(float x,float y){
        float position=skin==JET?(adjustY()+12-y)/24f:skin==WINAMP?(x-205)/95:(x-volumeX())/64;
        return Math.round(clamp(position,0,1)*VehicleVolume.MAX);
    }
    int volumeTap(float x,float y){
        if(volume<0||muted)return 0;
        // The vertical thumb has fewer pixels of travel than the AV volume has levels.
        float delta=skin==JET?adjustY()+12-volumeOffset(24)-y:
                skin==WINAMP?x-205-volumeOffset(95):x-volumeX()-volumeOffset(64);
        return Math.abs(delta)<=4?0:delta>0?1:-1;
    }
    AmpSpectrum spectrum;
    AmpQueue queue;
    String preview="";

    @Override boolean showsMusic(){return true;}
    @Override boolean ownsMediaToggle(){return true;}
    @Override void trim(){
        cancelSwipe();super.trim();releaseFace();panel=CLOSED;spectrum=null;queue=null;preview="";playing=false;
        source=last=lastArtist=titleLine="";playback.reset();
        resetList();
        rate=rowCount=0;
        selected=pressed=drag=-1;cmd=NONE;music=null;volume(null);
    }
    int consume(){int action=cmd;cmd=NONE;return action;}
    int session(){return playing?AmpSpectrum.session(source):0;}

    private void update(){
        String input=music==null?"":music.source;
        String title=music==null?"":music.title;
        String artist=music==null?"":music.artist;
        if(!source.equals(input)){
            source=input;last=lastArtist=titleLine="";queue=null;
            playback.reset();resetList();
        }
        if(!last.equals(title)||!lastArtist.equals(artist)){
            if(!last.equals(title)){resetList();playback.reset();}
            last=title;lastArtist=artist;
            titleLine=artist.isEmpty()?title:artist+" - "+title;
        }
        long pos=music==null?-1:music.positionMs,len=music==null?-1:music.durationMs;
        playing=playback.playing(music,now);
        long secs=pos<0?-1:(remaining&&len>0?Math.max(0,len-pos):pos)/1000;
        if(second!=secs||total!=len){
            second=secs;total=len;
            time=secs<0?"--:--":(secs<600?"0":"")+MediaState.time(secs*1000);
            duration=len>0?MediaState.time(len):"--:--";
            clock=remaining&&len>0?"-"+time:time;
            combinedTime=clock+" / "+duration;
        }
        if(spectrum!=null)spectrum.fall=fall;
        rate=spectrum!=null&&session()==spectrum.session?spectrum.copy(levels,caps,wave,now):0;
    }

    // The fixed face is printed once at the native head-unit resolution.
    private android.graphics.Bitmap face;
    private void window(Canvas c,int l,int y,int r,int b,String label,boolean active){
        gradient(c,l,y,r,b,0xff3f3e55,0xff27273e);
        rim(c,l,y,r,b,0xff8a889a,EDGE);
        rim(c,l+2,y+2,r-2,b-2,0xff55536a,LO);
        fill(c,l+5,y+5,r-5,y+24,0xff26253c);
        int mid=(l+r)/2,w=(int)width(label,15,Typeface.DEFAULT_BOLD)/2+10;
        stripe(c,l+(active?32:10),y+10,mid-w,active);
        stripe(c,mid+w,y+10,r-(active?54:22),active);
        bold(c,label,mid,y+20,15,active?WHITE:0xffacaabd,Paint.Align.CENTER);
        if(active){
            line(c,l+10,y+17,l+15,y+9,2,GOLD);line(c,l+15,y+9,l+20,y+20,2,GOLD);
            line(c,l+20,y+20,l+25,y+12,2,GOLD);
            fill(c,r-48,y+15,r-38,y+18,GOLD);
            rim(c,r-32,y+10,r-22,y+19,GOLD,0xff896131);
        }
        line(c,r-16,y+10,r-8,y+18,2,GOLD);line(c,r-16,y+18,r-8,y+10,2,GOLD);
    }
    private void printFace(Canvas c){
        fill(c,0,52,800,480,EDGE);
        window(c,2,54,486,265,"WINAMP",true);
        window(c,2,266,486,478,"WINAMP  EQUALIZER",false);
        window(c,487,54,798,478,"WINAMP  PLAYLIST",false);
        well(c,18,93,183,169);
        well(c,193,94,469,119);
        well(c,193,126,256,147);well(c,291,126,327,147);
        bold(c,"SRC",261,142,12,WHITE,Paint.Align.LEFT);
        bold(c,"kHz",332,142,12,WHITE,Paint.Align.LEFT);
        well(c,378,126,469,147);
        for(int j=0;j<5;j++)bold(c,"OAITV".substring(j,j+1),27,106+14*j,10,HI,Paint.Align.CENTER);
        for(int i=0;i<38;i++)for(int j=0;j<7;j++)fill(c,41+3.55f*i,141+4*j,42+3.55f*i,142+4*j,0xff17331b);
        well(c,194,160,311,168);well(c,323,160,373,168);
        button(c,385,155,43,19,"EQ",true);button(c,430,155,40,19,"PL",true);
        well(c,29,183,465,200);fill(c,31,185,463,198,0xff202033);
        for(int i=0;i<6;i++)transport(c,i,false);
        button(c,292,217,76,22,"SHUFFLE",true);
        button(c,371,217,44,22,"",true);
        rim(c,387,223,408,234,INK,INK);
        line(c,395,220,399,223,2,INK);line(c,395,226,399,223,2,INK);
        badge(c);
        button(c,16,301,57,22,"ON",true);button(c,77,301,60,22,"FLAT",true);
        button(c,391,301,77,22,"PRESETS",false);
        well(c,149,297,379,327);
        for(int j=0;j<=4;j++){
            int y=345+j*20;
            fill(c,19,y,469,y+1,0xff565568);
        }
        for(int k=0;k<EqCurve.HZ.length;k++){
            int x=sliderX(k);
            well(c,x-6,335,x+6,436);
            fill(c,x-3,337,x+3,434,0xffb29514);
            fill(c,x-2,337,x+2,434,0xffffdc05);
            fill(c,x-1,337,x,434,0xfffff05d);
            well(c,x-21,439,x+21,458);
        }
        well(c,501,90,778,414);
        well(c,780,90,793,414);fill(c,781,92,792,413,0xff35344b);
    }
    // The same chrome N used at startup, drawn once into the cached face at 36 x 16.
    private void badge(Canvas c){
        c.save();
        c.translate(446,228);
        c.scale(.108f,.108f);
        c.translate(-400,-194);
        new StartupBadge().emblem(c);
        c.restore();
    }
    private void transport(Canvas c,int i,boolean down){
        int l=i==5?241:29+i*40;
        metal(c,l,213,l+39,244,down);
        int x=l+20+(down?1:0),y=228+(down?1:0);
        if(i==0||i==4){
            if(i==0)triangle(c,x+8,y,-1,SHADE);else triangle(c,x-10,y,1,SHADE);
            int a=x+(i==0?-11:7);fill(c,a,y-9,a+3,y+9,SHADE);
        }else if(i==1)triangle(c,x-7,y,1,SHADE);
        else if(i==2){fill(c,x-8,y-8,x-2,y+8,SHADE);fill(c,x+2,y-8,x+8,y+8,SHADE);}
        else if(i==3)fill(c,x-8,y-8,x+8,y+8,SHADE);
        else{
            for(int j=0;j<8;j++)fill(c,x-j-1,y-9+j*1.5f,x+j+1,y-7+j*1.5f,SHADE);
            fill(c,x-9,y+5,x+9,y+9,SHADE);
        }
    }
    @Override protected void draw(Canvas c){
        update();
        if(face==null){
            // The dashboard draws its own 52 px header. Store only the area we blit.
            face=opaqueBitmap(800,428);
            Canvas fixed=new Canvas(face);
            fixed.translate(0,-52);
            if(skin==WINAMP)printFace(fixed);else printAlternative(fixed);
        }
        blit(c,face,0,0,800,428,0,52,800,480);
        if(skin!=WINAMP){
            alternativePlayer(c);
            return;
        }
        player(c);
        button(c,365,269,88,21,eq?"FFT":"EQ",false);
        if(eq)tonePanel(c);else{well(c,15,294,473,467);analyzer(c,20,300,448,162);}
        if(playlist)list(c);else analyzer(c,508,105,262,status<0?296:268);
        statusKeys(c);
    }
    private android.graphics.Bitmap flames;
    private int[] heat;
    private final float[] fireBands=new float[AmpSpectrum.BANDS];
    private void releaseFace(){
        face=recycle(face);
        movie=recycle(movie);scenes=null;
        flames=recycle(flames);
        heat=null;
    }
    private void setSkin(int next){
        if(next>=SKIN_COUNT||next<0)next=WINAMP;
        if(next==skin)return;
        releaseFace();
        skin=next;pressed=-1;drag=-1;panel=CLOSED;
        if(!scrolled&&selected<0)first=-1;
    }
    private void transportTap(int k){
        pressed=k;lift=now+180;
        if(k==5)playlist=!playlist;
        else if(k==0||k==4)cmd=k==0?-1:1;
        else if(k==2||k==1&&!playing||k==3&&playing)cmd=0;
    }
    private void toggleTime(){remaining=!remaining;second=Long.MIN_VALUE;}
    // Each column spans all its samples and connects to the preceding column.
    // Batch the vertical strokes so short peaks survive downsampling on the head unit.
    private final float[] traceLines=new float[740*4];
    private void visual(Canvas c,int x,int y,int w,int h,boolean waveMode){
        if(rate==0)mono(c,waveMode?"WAVE":"FFT",x+w/2,y+h/2+5,13,STEEL,CENTER);
        else if(waveMode){
            int offset=0;
            float prior=wave[0],mid=y+h*.5f,scale=1+.8f*sensitivity;
            for(int col=0;col<w;col++){
                int end=(col+1)*wave.length/w;
                float lo=prior,hi=prior;
                while(offset<end){
                    prior=wave[offset++];
                    lo=Math.min(lo,prior);hi=Math.max(hi,prior);
                }
                int k=4*col;
                traceLines[k]=traceLines[k+2]=x+col+.5f;
                traceLines[k+1]=mid-Math.round(clamp(hi*scale,-1,1)*(h-2)*.5f)-.5f;
                traceLines[k+3]=mid-Math.round(clamp(lo*scale,-1,1)*(h-2)*.5f)+.5f;
            }
            p.setStyle(Paint.Style.STROKE);p.setColor(PAPER);p.setStrokeWidth(1);
            c.drawLines(traceLines,0,w*4,p);
            p.setStyle(Paint.Style.FILL);
        }else analyzer(c,x,y,w,h);
    }
    // A small pixel buffer uses the same 32 live FFT bands. No input means no flames.
    private void fire(Canvas c){
        if(rate==0)return;
        final int w=96,h=40;
        if(flames==null){flames=opaqueBitmap(w,h);heat=new int[w*h];}
        int tick=(int)(now/55);
        float average=0;
        for(float value:levels)average+=value/levels.length;
        for(int k=0;k<levels.length;k++){
            float local=0;
            for(int d=-3;d<=3;d++)local+=levels[Math.max(0,Math.min(31,k+d))]*(4-Math.abs(d))/16;
            fireBands[k]=Math.min(1,(.53f*local+.47f*average)*(1+.8f*sensitivity)*1.8f);
        }
        for(int y=0;y<h;y++){
            int hash=(tick+y)*0x45d9f3b;
            int drift=(hash>>>28)-8;
            for(int x=0;x<w;x++){
                int k=Math.max(0,Math.min(w-1,x+drift*(h-y)/h));
                float a=fireBands[k/3],b=fireBands[Math.min(31,k/3+1)];
                float energy=a+(b-a)*(k%3)/3;
                hash^=hash<<13;hash^=hash>>>17;hash^=hash<<5;
                float f=energy*(.93f+.14f*((hash>>>24)/255f))*(y+6)/h;
                f=Math.min(1,f*f);
                int red=Math.min(255,(int)(f*690)),green=Math.max(0,Math.min(255,(int)((f-.40f)*590)));
                int blue=Math.max(0,(int)((f-.8f)*1275));
                heat[y*w+x]=BLACK|(red<<16)|(green<<8)|blue;
            }
        }
        flames.setPixels(heat,0,w,0,0,w,h);
        blit(c,flames,0,0,w,h,359,197,787,369);
    }
    // Only the two video skins allocate a single low-resolution animation surface.
    private RetroScenes scenes;
    private android.graphics.Bitmap movie;
    private int mediaFilm,gomFilm;
    private void film(Canvas c){
        if(scenes==null){
            scenes=new RetroScenes();
            movie=opaqueBitmap(RetroScenes.W,RetroScenes.H);
        }
        float low=0;
        if(rate>0)for(int k=0;k<8;k++)low+=levels[k]*.125f;
        low=clamp(low*(1+.8f*sensitivity),0,1);
        boolean dvd=skin==GOM&&gomFilm==3;
        int sw=dvd?RetroScenes.DVD_W:RetroScenes.W,sh=dvd?RetroScenes.DVD_H:RetroScenes.H;
        if(scenes.render(skin==GOM?4+gomFilm:mediaFilm,now,
                s[7].stale?Float.NaN:v(7),s[0].stale?Float.NaN:v(0),low))
            movie.setPixels(scenes.pixels,0,RetroScenes.W,0,0,sw,sh);
        int l=skin==GOM?5:25,top=dockTop(),w=800-2*l,h=dockEnd()-top;
        if(dvd){
            int dw=Math.round(w*sw*.30f/RetroScenes.W),dh=Math.round(h*sh*.30f/RetroScenes.H);
            l+=Math.round((w-dw)*scenes.dvdX);top+=Math.round((h-dh)*scenes.dvdY);
            w=dw;h=dh;
        }
        blit(c,movie,0,0,sw,sh,l,top,l+w,top+h);
    }

    // EQ and PL replace the deck contents. The title and transport stay available.
    private static final int CLOSED=0,MIXER=1,LIST=2;
    private int panel;
    private void alternativePlayer(Canvas c){
        int y=adjustY();
        if(skin==JET){
            if(panel==CLOSED){
                if(volume>=0)bevelJet(c,volumeX(),y+12-volumeOffset(24));
                bold(c,volumeLabel,volumeX(),170,13,BLACK,CENTER);
                bevelJet(c,fallX(),y+12-Math.round((fall-.5f)*16));
                mono(c,duration,719,116,14,0xffdddddd,CENTER);
                AmpEq.State state=tone==null?null:tone.state();
                mono(c,state==null?"--":state.output(),719,155,13,0xffdddddd,CENTER);
            }
            for(int i=0;i<5;i++)alternateTransport(c,i,now<lift&&pressed==transportAction(i));
        }else{
            int a=volumeX()+volumeOffset(64),b=fallX()+Math.round((fall-.5f)*64/1.5f);
            if(skin==GOM)bold(c,volumeLabel,volumeX()+32,y+26,12,panelInk(),CENTER);
            else bold(c,volumeLabel,volumeX()-16,y+5,14,panelInk(),RIGHT);
            if(volume>=0)metal(c,a-6,y-9,a+6,y+9,false);
            metal(c,b-6,y-9,b+6,y+9,false);
            if(now<lift&&pressed>=0)for(int i=0;i<5;i++){
                if(transportAction(i)==pressed)alternateTransport(c,i,true);
            }
        }
        String title=titleLine.isEmpty()?t("재생 중인 곡 없음"):titleLine;
        String input=source.isEmpty()?"---":source;
        float progress=music==null?0:music.progress();
        if(skin==JET){
            if(panel==CLOSED){
                analyzer(c,54,103,390,38);
                jetPresets(c);
                tonePanel(c);
            }else analyzer(c,58,406,282,57);
            if(playing)triangle(c,59,334,1,PAPER);else fill(c,60,329,71,340,HI);
            jetDigits(c,clock,91,321,clock.length()>6?16:22);
            jetDigits(c,duration,211,329,14);
            bold(c,input,344,345,13,accent(),RIGHT);
            marquee(c,title,59,371,284,16,PAPER,Typeface.DEFAULT_BOLD,34);
            fill(c,57,375,343,378,0xff443913);fill(c,57,375,57+286*progress,378,accent());
        }else if(skin==REAL){
            marquee(c,title,118,178,630,16,INK,Typeface.DEFAULT,36);
            if(panel==CLOSED&&rate!=0){
                if(realMode==0)fire(c);else{
                    fill(c,359,197,787,369,BLACK);
                    visual(c,365,201,416,166,realMode==1);
                }
            }
            bold(c,realMode==0?"Fire":realMode==1?"Wave":"Spectrum",372,392,15,PAPER,LEFT);
            fill(c,469,384,769,388,0xff414141);fill(c,469,384,469+300*progress,388,GREEN);
            if(playing)triangle(c,21,462,1,GREEN);else fill(c,21,455,33,469,GREEN);
            mono(c,input,49,468,15,GREEN,LEFT);
            mono(c,rate==0?"--":(rate/1000)+" kHz",400,468,15,GREEN,CENTER);
            mono(c,combinedTime,774,468,16,GREEN,RIGHT);
        }else{
            boolean gom=skin==GOM;
            if(panel==CLOSED)film(c);
            int by=gom?375:457;
            bold(c,input,40,by,15,accent(),LEFT);
            marquee(c,title,151,by,418,18,PAPER,Typeface.DEFAULT_BOLD,36);
            mono(c,combinedTime,760,by,16,accent(),RIGHT);
            if(gom){
                int x=24+(int)(752*progress);
                fill(c,24,394,x,400,ORANGE);dot(c,x,397,6,ORANGE);
            }else control(c,28+(int)(721*progress),369,21,22,false);
        }
        if(panel!=CLOSED){
            drawPanel(c,panel==MIXER);
            int left=switchesX()+(panel==MIXER?0:66);
            fill(c,left+5,switchesY()+9,left+55,switchesY()+12,skin==GOM?ORANGE:0xff2daa46);
            if(panel==MIXER){
                tonePanel(c);
                int top=dockTop();
                well(c,498,top+12,767,top+85);
                marquee(c,title,506,top+39,254,16,PAPER,Typeface.DEFAULT_BOLD,32);
                if(skin==REAL)visual(c,507,top+48,249,29,scope);
                else mono(c,combinedTime,632,top+70,17,accent(),CENTER);
                if(skin==REAL){
                    bold(c,input,633,top+123,18,INK,CENTER);
                    mono(c,combinedTime,633,top+155,18,INK,CENTER);
                }
            }
        }
        if(hasList()){
            c.save();c.translate(listX(),listY());list(c);c.restore();
        }
        if(panel==MIXER||skin==JET||skin==REAL){
            c.save();c.translate(keyX()-500,keyY()-425);statusKeys(c);c.restore();
        }
    }
    private int keyX(){return skin==MEDIA||skin==GOM?480:500;}
    private int keyY(){return skin==JET?432:skin==REAL?405:skin==WINAMP?425:dockTop()+153;}
    private boolean hasList(){
        return skin==WINAMP?playlist:panel==LIST||panel==CLOSED&&(skin==JET||skin==REAL);
    }
    private int listX(){return panel==LIST?-469:skin==WINAMP?0:-450;}
    private int listY(){return panel==LIST?dockTop()-88:skin==REAL?110:skin==JET?307:0;}
    private int rows(){return panel==LIST?(dockEnd()-dockTop()-52)/ROW_HEIGHT:skin==WINAMP?11:skin==JET?2:6;}
    private int scrollRange(){return skin==WINAMP?280:rows()*ROW_HEIGHT-9;}
    private boolean panelButton(float x,float y){
        return Math.abs(y-switchesY())<=18&&x>=switchesX()-4&&x<switchesX()+130;
    }
    private boolean transportButton(float x,float y){
        return Math.abs(y-transportY())<=19&&x>=transportX()&&x<transportX()+200;
    }
    private boolean jetPreset(float x,float y){return y>=147&&y<177&&x>=53&&x<443;}
    private boolean playerTap(float x,float y){
        if(panelButton(x,y)){
            int next=x<switchesX()+63?MIXER:LIST;
            if(skin==JET&&next==MIXER)panel=CLOSED;
            else panel=panel==next?CLOSED:next;
            if(!scrolled&&selected<0)first=-1;
            return true;
        }
        if(panel!=CLOSED&&y>=dockTop()&&y<dockEnd()){
            if(panel==LIST)listTap(x-listX(),y-listY());
            else if(x<488)toneTap(x,y);
            else if((skin==MEDIA||skin==GOM)&&y>=keyY()-43&&y<keyY()+40)keyTap(x,y);
            return true;
        }
        if(transportButton(x,y)){
            transportTap(transportAction((int)((x-transportX())/40)));return true;
        }
        if(hasList()&&x>=listX()+498&&x<listX()+795&&y>=listY()+90&&y<=listY()+LIST_TOP+ROW_HEIGHT*rows()+20){
            listTap(x-listX(),y-listY());return true;
        }
        if(skin==REAL&&x<495&&status>=0&&y>=405&&y<445){status=-1;return true;}
        if((skin==REAL&&y>=405&&y<445||skin==JET&&(y>=432||status>=0&&y>=389))&&x>=495){
            keyTap(x,y);return true;
        }
        if(skin==REAL){
            if(x>=355&&y>=194&&y<=401)realMode=(realMode+1)%3;
            else if(y>=446)toggleTime();
            else if(x<49&&y>=194&&y<=401)toggleHistory();
            else return false;
        }else if(skin==JET){
            if(jetPreset(x,y)){
                panel=CLOSED;
                if(tone!=null&&tone.state()!=null)tone.preset(JET_PRESETS[(int)((x-53)/65)]);
            }else if(y>=178&&y<306){
                toneTap(x,y);
            }else if(x<505&&y>=306&&y<391)toggleTime();
            else return false;
        }else if(y>=dockTop()&&y<dockEnd()){
            if(skin==MEDIA)mediaFilm=(mediaFilm+1)%4;
            else gomFilm=(gomFilm+1)%4;
        }else if(skin==MEDIA&&y>=433||skin==GOM&&y>=353&&y<=386)toggleTime();
        else return false;
        return true;
    }
    private void toggleHistory(){if(queue!=null){showHistory=!showHistory;resetList();}}
    private void listTap(float x,float y){
        if(y<90||skin!=WINAMP&&y<LIST_TOP&&x<665)toggleHistory();
        else if(y<LIST_TOP)resetList();
        else if(y<LIST_TOP+rows()*ROW_HEIGHT){
            int row=first+(int)(y-LIST_TOP)/ROW_HEIGHT;
            selected=row>=rowCount||row==selected?-1:row;
        }
    }
    private void keyTap(float x,float y){
        if(y<keyY()){status=-1;return;}
        if(x<keyX()-5||x>keyX()+295)return;
        int key=(int)clamp((x-keyX())/58,0,4);
        if(key==4&&status==4&&!temperatures)temperatures=true;
        else{status=key==status?-1:key;temperatures=false;}
    }
    private void player(Canvas c){
        if(playing)triangle(c,44,113,1,GREEN);
        else if(music!=null&&music.playState==0){fill(c,43,106,48,120,GREEN);fill(c,51,106,56,120,GREEN);}
        else fill(c,43,107,55,119,HI);
        if(remaining&&total>0)fill(c,62,112,70,114,GREEN);
        digits(c,time);
        visual(c,40,140,136,26,scope);
        String title=titleLine.isEmpty()?t("재생 중인 곡 없음"):titleLine;
        marquee(c,title,197,113,267,17,GREEN,Typeface.DEFAULT_BOLD,36);
        bold(c,source.isEmpty()?"---":source,224,142,source.length()>6?11:15,GREEN,Paint.Align.CENTER);
        mono(c,rate==0?"--":Integer.toString(rate/1000),309,142,15,GREEN,Paint.Align.CENTER);
        mono(c,volumeLabel,424,142,15,muted?GOLD:volume<0?HI:GREEN,CENTER);
        if(volume>=0){
            int x=197+volumeOffset(95);
            fill(c,196,162,x+5,166,0xffb64c3c);
            grip(c,x,155);
        }
        grip(c,325+(int)((fall-.5f)*18),155);
        indicator(c,391,163,eq);indicator(c,436,163,playlist);
        int thumb=31+(int)(386*(music==null?0:music.progress()));
        metal(c,thumb,183,thumb+46,200,false);
        fill(c,thumb+3,185,thumb+43,198,0xffae9359);
        rim(c,thumb+5,187,thumb+41,196,0xfffff1b9,0xff6a5520);
        if(now<lift&&pressed>=0)transport(c,pressed,true);
    }
    private void jetDigits(Canvas c,String value,int x,int y,int height){
        int h=height/2,w=h+1;
        for(int j=0;j<value.length();j++){
            char ch=value.charAt(j);
            if(ch==':'){
                fill(c,x+3,y+h/2,x+5,y+h/2+2,PAPER);
                fill(c,x+1,y+h+h/2,x+3,y+h+h/2+2,PAPER);
                x+=8;continue;
            }
            int mask=ch=='-'?64:digitMask[ch-'0'];
            for(int k=0;k<7;k++){
                int ink=(mask&(1<<k))==0?0xff151515:PAPER;
                if(k==0||k==3||k==6){
                    int row=k==0?0:k==3?2:1;
                    fill(c,x+5-2*row,y+h*row,x+4+w-2*row,y+h*row+1,ink);
                }else{
                    boolean bottom=k==2||k==4;
                    int l=x+(k==1||k==2?w:0)+(bottom?2:4),t=y+(bottom?h:0);
                    line(c,l,t+1,l-2,t+h-1,height>15?2:1,ink);
                }
            }
            x+=w+6;
        }
    }
    private void digits(Canvas c,String text){
        float dx=Math.min(21,103f/(text.length()-.55f));
        float x=173-(text.length()-.55f)*dx;
        for(int j=0;j<text.length();j++){
            char ch=text.charAt(j);
            if(ch==':'){fill(c,x+3,106,x+6,109,GREEN);fill(c,x+3,117,x+6,120,GREEN);x+=dx*.45f;continue;}
            int mask=ch=='-'?64:digitMask[ch-'0'];
            float r=x+dx-5;
            for(int i=0;i<7;i++){
                int color=(mask&(1<<i))==0?0xff061507:GREEN;
                if(i==0||i==3||i==6){
                    int y=i==0?100:i==3?123:112;fill(c,x+1,y,r,y+2,color);
                }else{
                    float left=i==1||i==2?r-1:x;int y=i==1||i==5?101:113;
                    fill(c,left,y,left+2,y+11,color);
                }
            }
            x+=dx;
        }
    }
    private static final int[] digitMask={63,6,91,79,102,109,125,7,127,111};
    private void grip(Canvas c,int l,int y){
        metal(c,l,y,l+16,y+18,false);
        for(int k=4;k<14;k+=4)fill(c,l+k,y+3,l+k+1,y+15,INK);
    }
    private void analyzer(Canvas c,int l,int t,int w,int h){
        if(h>60)fill(c,l,t,l+w,t+h,0xff020603);
        float step=w/32f;
        boolean jet=skin==JET&&t==103;
        int slot=jet?13:h>60?12:10;
        float dy=h/(float)slot;
        float scale=1+.8f*sensitivity;
        for(int i=0;i<32;i++){
            int height=rate==0?0:Math.min(slot,Math.round(levels[i]*scale*slot));
            float x=l+(int)(i*step),right=l+(int)((i+1)*step)-1;
            for(int j=0;j<height;j++){
                float y=t+h-j*dy;
                fill(c,x,y-dy+1,right,y,jet?(j>10?0xffb52b17:0xff9b9b9b+j*0x080808):PALETTE[j*12/slot]);
            }
            if(rate!=0&&caps[i]>0){
                float y=t+h-Math.min(h,Math.max(2,caps[i]*h*scale));
                fill(c,x,y,right,y+(jet?1:2),jet?0xffea6c4a:LIGHT);
            }
        }
    }
    private static final String[] FREQUENCY={"31","63","125","250","500","1K","2K","4K","8K","16K"};
    private static final int[] JET_PRESETS={1,2,3,4,0,5};
    private void jetPresets(Canvas c){
        AmpEq.State s=toneVisible()&&tone!=null?tone.state():null;
        for(int i=0;i<JET_PRESETS.length;i++){
            int x=53+65*i,k=JET_PRESETS[i];
            boolean lit=s!=null&&s.preset==k;
            fill(c,x,155,x+63,168,lit?0xff83f342:0xff008000);
            bold(c,k==5?"USER":EqCurve.NAMES[k],x+31,165,11,BLACK,CENTER);
        }
    }
    private int toneX(){return skin==WINAMP||skin==JET?0:15;}
    private int toneY(){return skin==WINAMP||skin==JET?0:mixerY();}
    private void tonePanel(Canvas c){
        c.save();c.translate(toneX(),toneY());
        boolean jet=skin==JET;
        AmpEq.State state=tone==null?null:tone.state();
        boolean on=state!=null&&state.confirmed();
        String name=state==null?"MY APPS":state.name();
        String output=state==null?"--":state.output();
        if(jet){
            jetKeys(c,"ON","FLAT","PRESET","10 BAND   /   GRAPHIC EQ");
            indicator(c,518,252,on);
            fill(c,523,376,573,379,0xff007808);
            bold(c,name,523,217,16,PAPER,LEFT);
            mono(c,output,764,217,16,on?GREEN:GOLD,RIGHT);
        }else{
            if(skin==WINAMP){
                button(c,16,301,57,22,"ON",true);
                button(c,77,301,60,22,"FLAT",true);
                button(c,391,301,77,22,"PRESETS",false);
            }
            indicator(c,22,310,on);
            indicator(c,83,310,state!=null&&state.preset==0);
            bold(c,name,156,317,13,GOLD,LEFT);
            mono(c,output,372,317,13,on?GREEN:WHITE,RIGHT);
            for(int k=0;k<10;k++)fill(c,229+k*9,300,230+k*9,324,0xff343343);
            fill(c,228,312,311,313,0xff727282);
        }
        int lastY=312;
        for(int k=0;k<10;k++){
            int x=jet?61+47*k:sliderX(k);
            int db=state==null?0:state.curve[k];
            String value=state==null?"--":db>0?"+"+db:Integer.toString(db);
            if(jet){
                bold(c,FREQUENCY[k],x,196,13,BLACK,CENTER);
                bevelJet(c,x,238-Math.round(db*2.5f));
                jetReadout(c,x,value);
            }else{
                int cy=312-db;
                if(k>0)line(c,220+9*k,lastY,229+9*k,cy,2,0xfffce043);
                lastY=cy;
                int y=385-4*db;
                if(skin==WINAMP)metal(c,x-10,y-9,x+10,y+9,false);
                else control(c,x-10,y-9,20,18,false);
                fill(c,x-7,y-2,x+7,y+2,INK);
                fill(c,x-7,y,x+7,y+1,WHITE);
                mono(c,value,x,454,14,on?GREEN:STEEL,CENTER);
                bold(c,FREQUENCY[k],x,472,12,WHITE,CENTER);
            }
        }
        c.restore();
    }
    private void toneTap(float x,float y){
        if(tone==null)return;
        x-=toneX();y-=toneY();
        if(skin==JET){
            if(y>=233&&y<=275&&x>=508)tone.button(x<584?0:x<680?1:2);
        }else if(y>=294&&y<330){
            if(x<144)tone.button(x<75?0:1);
            else if(x>=381)tone.button(2);
        }
    }

    private static final int[] JET_GRIP={0x66,0xb2,0xff,0x5f,0x5f,0x5f,0x5f,0x77,0x77,0x86,0x96,
            0x4d,0xb2,0x86,0x96,0x96,0xa0,0xa0,0xb2,0xb2,0x86,0x33,0x04};
    private void bevelJet(Canvas c,int x,int y){
        fill(c,x-10,y-10,x+11,y+12,0xff777777);
        for(int j=0;j<JET_GRIP.length;j++){
            int value=JET_GRIP[j];
            fill(c,x-9,y-11+j,x+9,y-10+j,0xff000000|value*0x10101);
        }
        fill(c,x-8,y-8,x-6,y+10,0xffeeeeee);
        fill(c,x+6,y-9,x+8,y+10,0xff5f5f5f);
        fill(c,x+8,y-10,x+9,y+11,0xff040404);
        fill(c,x,y-11,x+1,y+11,0xff1c1c1c);
    }
    private void jetReadout(Canvas c,int x,String value){
        mono(c,value,x,294,value.length()>4?12:14,BLACK,CENTER);
    }
    private static final int LIST_TOP=118, ROW_HEIGHT=22;
    private int selected=-1,rowCount,nowRow,first=-1;
    private int dragFirst;
    private float dragY;
    private boolean scrolled,showHistory;
    // UI choices only. Keep signal values, artwork and track names out of preferences.
    // Bits 0..14 belong to the existing layout. Old installations select Winamp.
    private int realMode; // Fire, waveform, spectrum
    int layout(){
        return (scope?0:1)|(eq?0:2)|(playlist?0:4)|(remaining?8:0)
                |(temperatures?32:0)|(showHistory?64:0)|((status+1)<<12)|(skin<<15)|(realMode<<18)
                |(mediaFilm<<20)|(gomFilm<<22);
    }
    float sensitivity(){return sensitivity;}
    float decay(){return fall;}
    void restore(int layout,float gain,float speed){
        setSkin((layout>>>15)&7);second=Long.MIN_VALUE;
        mediaFilm=(layout>>>20)&3;gomFilm=(layout>>>22)&3;
        // Old gauge, peak and gauge/EQ selection bits no longer select a vehicle panel.
        realMode=(layout>>>18)&3;if(realMode>2)realMode=0;
        scope=(layout&1)==0;eq=(layout&2)==0;playlist=(layout&4)==0;
        remaining=(layout&8)!=0;showHistory=(layout&64)!=0;
        status=((layout>>12)&7)-1;if(status>=KEYS.length)status=-1;
        temperatures=status==4&&(layout&32)!=0;
        sensitivity=clamp(gain,-1,1);fall=clamp(speed,.5f,2);
        resetList();
    }
    private String range="";
    private int rangeStart=-1,rangeTotal=-1,rangeEnd=-1;
    private void resetList(){
        first=selected=rangeStart=-1;scrolled=false;
    }
    void setQueue(AmpQueue value){
        if(value!=queue){queue=value;resetList();}
    }
    private int maxFirst(){return Math.max(0,rowCount-rows());}
    private void list(Canvas c){
        boolean historyOnly=showHistory||queue==null;
        int recent=music==null?0:music.recent.length;
        rowCount=historyOnly?Math.max(1,recent):queue.titles.length;
        nowRow=historyOnly?(recent>0&&last.isEmpty()?-1:rowCount-1):queue.current;
        if(first<0)first=Math.max(0,nowRow-Math.min(2,rows()-2));
        first=Math.min(first,maxFirst());
        int end=Math.min(rowCount,first+rows());
        if(rangeStart!=first||rangeTotal!=rowCount||rangeEnd!=end){
            rangeEnd=end;
            rangeStart=first;rangeTotal=rowCount;
            range=(first+1)+"–"+end+" / "+rowCount;
        }
        String label=historyOnly?t("최근 재생"):queue.ids==null?t("USB · 제목순"):
                nowRow<0?t("iPod · 위치 미확인"):t("iPod · 재생 목록");
        int extra=panel==LIST?432:0;
        boolean paper=skin==MEDIA;
        int heading=paper?0xff001677:skin==REAL?WHITE:skin==GOM?ORANGE:GOLD;
        bold(c,label,510,110,13,heading,Paint.Align.LEFT);
        mono(c,range,770+extra,110,range.length()>15?11:13,paper?INK:STEEL,Paint.Align.RIGHT);
        fill(c,505,114,774+extra,115,0xff333744);
        int focus=selected<0?nowRow:selected;
        int left=rowCount>=10000?562:rowCount>=1000?552:rowCount>=100?544:536;
        for(int i=first;i<end;i++){
            int y=LIST_TOP+(i-first)*ROW_HEIGHT;
            boolean chosen=i==focus;
            if(chosen)fill(c,504,y,775+extra,y+ROW_HEIGHT,skin==JET?0xff735019:skin==GOM?0xffaa4300:skin==REAL?0xff1b4d88:BLUE);
            int ink=paper?(chosen?PAPER:INK):i==nowRow?PAPER:skin==JET?0xffffe8b5:skin==GOM?WHITE:GREEN;
            String name,len;
            if(i==nowRow){
                name=titleLine.isEmpty()?t("재생 중인 곡 없음"):titleLine;len=duration;
            }else if(historyOnly){
                MediaState.Played entry=music.recent[i];
                name=entry.line;len=entry.time;
            }else{
                name=queue.titles[i];len="";
                if(name==null){name="--";ink=HI;}
            }
            mono(c,(i+1)+".",left-5,y+16,i>=99999?11:14,ink,Paint.Align.RIGHT);
            float w=(len.isEmpty()?768:723)+extra-left;
            if(chosen)marquee(c,name,left,y+16,w,15,ink,Typeface.DEFAULT,25);
            else{
                c.save();c.clipRect(left,y,left+w,y+ROW_HEIGHT);
                text(c,name,left,y+16,15,ink,Paint.Align.LEFT,Typeface.DEFAULT);c.restore();
            }
            if(!len.isEmpty())mono(c,len,771+extra,y+16,14,ink,Paint.Align.RIGHT);
        }
        int by=LIST_TOP+rows()*ROW_HEIGHT+16;
        if(!preview.isEmpty()){
            if(skin==JET&&panel==CLOSED){by=110;fill(c,505,96,775,114,BLACK);}
            bold(c,t("휠 미리보기"),509,by,13,heading,Paint.Align.LEFT);
            marquee(c,preview,608,by,160+extra,14,heading,Typeface.DEFAULT,25);
        }else if(queue==null&&(end-first<rows()||skin!=JET||panel==LIST))
            text(c,t("다음 곡 정보 없음"),510,134+ROW_HEIGHT*(end-first),14,paper?0xff555555:0xff808f87,Paint.Align.LEFT,Typeface.DEFAULT);
        int y=94+Math.round(scrollRange()*first/(float)Math.max(1,maxFirst()));
        if(skin!=WINAMP){control(c,780+extra,y,12,32,false);return;}
        fill(c,781,y,792,y+32,0xff93763d);
        rim(c,781,y,792,y+32,0xffffe290,0xff5b4424);
        fill(c,784,y+3,788,y+28,0xffd3b66d);
    }

    // These keys inspect the existing read-only channels. Intervention flags and fault lamps differ.
    private static final String[] WHEEL={"FL","FR","RL","RR"};
    private static final String[] KEYS={"ESC","TCS","ABS","BRK","TPMS"};
    private static final int[] CHANNELS={Telemetry.ESC,Telemetry.TCS,Telemetry.ABS,10};
    private int status=-1;
    private boolean temperatures;
    private void statusKeys(Canvas c){
        int lamps=model==null?0:model.displayWarningLamps();
        for(int i=0;i<KEYS.length;i++){
            int x=500+58*i;
            boolean chosen=status==i;
            float value=i<4?v(CHANNELS[i]):Float.NaN;
            boolean known=!Float.isNaN(value),active=i==3?value>Telemetry.BRAKING_BAR:value>0;
            boolean warning=i==1&&(lamps&Telemetry.TCS_OFF)!=0||i==2&&(lamps&Telemetry.ABS_WARN)!=0;
            if(i==4){
                for(int j=0;j<4;j++){
                    float psi=v(Telemetry.TPMS_FL+j);
                    known|=!Float.isNaN(psi);
                    warning|=psi<30;
                }
            }
            if(skin!=JET)control(c,x,425,55,39,chosen);
            int ink=warning?0xffff6331:active?0xffffc01c:known?0xff174534:0xff414651;
            if(skin==JET){
                fill(c,x+22,432,x+33,439,BLACK);
                fill(c,x+23,433,x+32,438,chosen?0xff00ff00:ink);
            }else{
                fill(c,x+8,431,x+47,439,EDGE);
                fill(c,x+10,433,x+45,437,ink);
            }
            bold(c,KEYS[i],x+27,456,13,keyInk(chosen),Paint.Align.CENTER);
            if(!chosen)continue;
            c.save();
            if(skin==REAL){
                fill(c,9,427,491,463,SILVER);
                c.translate(-400,49);
            }
            fill(c,504,382,775,411,0xff0a1014);
            fill(c,504,382,775,383,RIM);
            if(i==4){
                bold(c,temperatures?"°C":"psi",512,403,15,GOLD,Paint.Align.LEFT);
                for(int j=0;j<4;j++){
                    int id=(temperatures?Telemetry.TIRE_TEMP_FL:Telemetry.TPMS_FL)+j;
                    float n=v(id);
                    bold(c,WHEEL[j],546+j*58,402,11,STEEL,Paint.Align.LEFT);
                    mono(c,Float.isNaN(n)?"--":fmt("%.0f",n),583+j*58,404,16,
                            Tiles.level(id,n)>0?GOLD:GREEN,Paint.Align.CENTER);
                }
            }else{
                bold(c,t(Telemetry.LABELS[CHANNELS[i]]),513,403,15,WHITE,Paint.Align.LEFT);
                String detail=warning?(i==1?"TCS OFF":"ABS WARN"):!known?t("신호 없음"):
                        i==3?fmt("%.1f",value)+" bar":active?t("작동"):t("개입 없음");
                bold(c,detail,765,403,15,warning||active?GOLD:WHITE,Paint.Align.RIGHT);
            }
            c.restore();
        }
    }
    private static final int DRAG_VOLUME=0,DRAG_ROW=13;
    private int drag=-1;
    private boolean swipePossible,swiping,gainPossible,gainDrag;
    private float initialGain;
    private boolean onVisual(float x,float y){
        if(skin==WINAMP)return x<185&&y>=134&&y<=176||!eq&&x<480&&y>=294||
                !playlist&&x>=500&&y>=100&&y<380;
        if(skin==JET)return panel==CLOSED&&x>=54&&x<=444&&y>=103&&y<=141;
        return panel==CLOSED&&(skin==REAL?x>=359&&y>=197&&y<=369:y>=dockTop()&&y<dockEnd());
    }
    private boolean mixerButton(float x,float y){
        return y>=294&&y<330&&(x<144||x>=381);
    }
    private boolean onButton(float x,float y){
        if(skin==WINAMP){
            if(x>=487)return y>=417;
            return x>=379&&y>=148&&y<=178 || x>=22&&x<=415&&y>=205&&y<253
                    || x>=352&&y>=266&&y<294 || eq&&mixerButton(x,y);
        }
        if(panelButton(x,y)||transportButton(x,y))return true;
        if((panel==MIXER||skin==JET||skin==REAL)&&x>=keyX()-5&&x<=keyX()+295&&y>=keyY()&&y<keyY()+40)return true;
        if(panel==MIXER&&x<488&&mixerButton(x-15,y-mixerY()))return true;
        return skin==JET&&panel==CLOSED&&(jetPreset(x,y)||x>=507&&y>=233&&y<=275);
    }
    private int toneFader(float x,float y){
        if(!toneVisible())return -1;
        boolean jet=skin==JET;
        int left=(jet?38:14)+toneX(),width=jet?47:46;
        y-=toneY();
        if(x<left||x>=left+width*10||y<(jet?200:333)||y>=(jet?276:438))return -1;
        return (int)((x-left)/width);
    }
    // Only playlist rows share a drag with skin navigation. Faders and scrollbars own it.
    boolean beginGesture(float x,float y){
        int fader=toneFader(x,y);
        boolean adjusting=beginAdjust(x,y,fader);
        swiping=false;
        swipePossible=y>=DashboardPage.BOTTOM+6&&(!adjusting||drag==DRAG_ROW)&&fader<0&&!onButton(x,y);
        gainPossible=swipePossible&&!adjusting&&onVisual(x,y);
        gainDrag=false;initialGain=sensitivity;
        return adjusting;
    }
    void cancelSwipe(){swipePossible=swiping=gainPossible=gainDrag=false;}
    // Lock direction before scrolling the list. Commit once on release, even after a long drag.
    boolean swipe(float dx,float dy,boolean up){
        if(!swipePossible)return false;
        float width=Math.abs(dx),height=Math.abs(dy);
        // Gain remains a visual-only control. A vertical drag on the visualization
        // cannot turn into a skin swipe or a volume request midway through it.
        if(gainDrag||gainPossible&&!swiping&&height>=12&&height>=1.5f*width){
            gainDrag=true;
            sensitivity=clamp(initialGain-dy/80,-1,1);
            if(up)cancelSwipe();
            return true;
        }
        if(!swiping&&(width>=16||height>=12)){
            if(width<16||width<1.5f*height){cancelSwipe();return false;}
            swiping=true;
        }
        boolean consumed=swiping;
        if(up){
            if(swiping&&width>=64&&width>=1.5f*height)
                setSkin((skin+(dx<0?1:SKIN_COUNT-1))%SKIN_COUNT);
            cancelSwipe();
        }
        return consumed;
    }
    private boolean beginAdjust(float x,float y,int fader){
        drag=-1;
        if(fader>=0){
            if(tone!=null&&tone.state()!=null)drag=20+fader;
            return drag>=20;
        }
        if(skin==JET&&panel==CLOSED&&y>=98&&y<156){
            if(Math.abs(x-volumeX())<=28)drag=DRAG_VOLUME;
            else if(Math.abs(x-fallX())<=28)drag=11;
            return drag>=0;
        }
        if(skin!=WINAMP&&skin!=JET&&Math.abs(y-adjustY())<=17){
            if(x>=volumeX()-10&&x<=volumeX()+74)drag=DRAG_VOLUME;
            else if(x>=fallX()-10&&x<=fallX()+74)drag=11;
            return drag>=0;
        }
        if(skin==WINAMP&&x>=187&&x<=315&&y>=151&&y<=177)drag=DRAG_VOLUME;
        else if(skin==WINAMP&&x>=317&&x<=378&&y>=151&&y<=177)drag=11;
        x-=listX();y-=listY();
        int extra=panel==LIST?432:0;
        if(hasList()&&maxFirst()>0&&x>=500&&x<=797+extra&&y>=92&&y<=94+scrollRange()+36){
            if(x>=768+extra)drag=12;
            else if(y>=LIST_TOP&&y<LIST_TOP+rows()*ROW_HEIGHT){
                drag=DRAG_ROW;dragY=y;dragFirst=first;scrolled=false;
            }
        }
        return drag>=0;
    }
    boolean adjustingDisplay(){return drag==11;}
    boolean adjustingVolume(){return drag==DRAG_VOLUME;}
    void adjust(float x,float y,boolean up){
        if(drag>=20){
            if(tone!=null&&toneVisible()){
                float value=skin==JET?(238-y)/2.5f:(385-(y-toneY()))/4;
                tone.level(drag-20,Math.round(clamp(value,-10,10)));
            }
            if(up)drag=-1;
            return;
        }
        if(drag==12){
            first=Math.round(maxFirst()*clamp((y-listY()-110)/scrollRange(),0,1));
            selected=-1;scrolled=true;
            return;
        }
        if(drag==DRAG_ROW){
            x-=listX();y-=listY();
            if(Math.abs(y-dragY)>=12)scrolled=true;
            if(scrolled){
                first=Math.max(0,Math.min(maxFirst(),dragFirst+Math.round((dragY-y)/ROW_HEIGHT)));
                selected=-1;
            }else if(up&&x>=500&&x<(panel==LIST?1200:768))listTap(x,dragY);
            return;
        }
        if(drag!=11)return;
        if(skin==JET)fall=clamp(.5f+(adjustY()+12-y)/16,.5f,2);
        else if(skin!=WINAMP)fall=.5f+1.5f*clamp((x-fallX())/64,0,1);
        else fall=.5f+1.5f*clamp((x-333)/27,0,1);
    }
    @Override boolean tap(float x,float y){
        // Winamp's right-hand playlist title keeps its own history toggle.
        if(y>=52&&y<(skin==JET?JET_HEADER_END:88)&&(skin!=WINAMP||x<487)){
            setSkin((skin+1)%SKIN_COUNT);
            return true;
        }
        if(skin!=WINAMP)return playerTap(x,y);
        if(x>=487){
            if(y>=417)keyTap(Math.min(x,794),Math.max(y,425));
            else if(y>=381&&status>=0)status=-1;
            else if(!playlist)playlist=true;
            else listTap(x,y);
            return true;
        }
        if(x<8)return false;
        if(y>=88&&y<=176&&x<185){if(y<134)toggleTime();else scope=!scope;return true;}
        if(y>=148&&y<=178&&x>=379){
            if(x<429)eq=!eq;else playlist=!playlist;
            return true;
        }
        if(y>=205&&y<253&&x>=22&&x<=283){
            int k=x>=235?5:Math.min(4,(int)((x-29)/40));
            transportTap(k);
            return true;
        }
        if(y>=266&&y<294&&x>=352){eq=!eq;return true;}
        if(y<294)return false;
        if(!eq){eq=true;return true;}
        toneTap(x,y);
        return y>=330||x<144||x>=381;
    }
}
