package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/** N-Amp. Vehicle gauges are read-only. Transport commands go to the active OEM player. */
final class NAmpCluster extends ClusterKit {
    private static final int HI=0xff75758e,LO=0xff161626,
            LIGHT=0xfff1f0e3,GOLD=0xffe4b95a,GREEN=0xff00f414,INK=0xff1a1c2a;
    private static final int[] SIGNAL={0,7,9,10,Telemetry.BOOST,Telemetry.POWER,Telemetry.TORQUE,1,2,Telemetry.INTAKE};
    private static final String[] LABEL={"RPM","km/h","GAS","BRK","BST","PS","N·m","OIL","ECT","IAT"};
    private final float[] maxima=new float[SIGNAL.length];
    private int gauge;
    private boolean peak;
    NAmpCluster(){resetPeaks();}
    private void resetPeaks(){java.util.Arrays.fill(maxima,Float.NaN);}
    private static final int[] PALETTE={0xff15e738,0xff43f038,0xff71fd24,0xffa2fe14,0xffcdf714,0xfff3ee09,
            0xffffcd08,0xffff9b10,0xffff7213,0xffff5016,0xffff3314,0xffff1514};
    private final float[] levels=new float[32],caps=new float[32],wave=new float[76];
    int rate;
    private int pressed=-1,cmd=NONE;
    static final int NONE=9;
    private long lift,movingUntil,positionAt;
    private int lastPlayState=-1;
    private static final int BT_PROGRESS_MS=3500;
    private String source="",last="",lastArtist="",titleLine="",time="",duration="";
    private long second=Long.MIN_VALUE,total=Long.MIN_VALUE,position=-1;
    private boolean playing,eq=true,playlist=true,remaining,scope=true;
    private float fall=1;
    private float sensitivity;
    AmpSpectrum spectrum;
    AmpQueue queue;
    String preview="";

    @Override boolean showsMusic(){return true;}
    @Override boolean ownsMediaToggle(){return true;}
    @Override void trim(){
        super.trim();face=recycle(face);spectrum=null;queue=null;preview="";playing=false;
        source=last=lastArtist=titleLine="";resetProgress();
        resetList();
        rate=rowCount=0;
        selected=-1;drag=-1;cmd=NONE;music=null;
    }
    int consume(){int action=cmd;cmd=NONE;return action;}
    int session(){return playing?AmpSpectrum.session(source):0;}

    private void resetProgress(){
        movingUntil=0;position=positionAt=-1;lastPlayState=-1;
    }
    private void updatePlayback(long pos,long len){
        int state=music==null?-1:music.playState;
        boolean bt="Bluetooth".equals(source);
        long at=music==null||music.timeAgeMs<0?-1:now-music.timeAgeMs;
        // Bluetooth position broadcasts can outlive a stale paused flag. A new pause wins
        // immediately. Only fresh forward progress can reopen this source's visualizer.
        if((!bt&&state>=0)||(state==0&&lastPlayState!=0)||pos<position||at<0){
            movingUntil=0;
        }else if(position>=0&&pos>position){
            boolean seek=bt&&(at<=positionAt||pos-position>at-positionAt+1500);
            movingUntil=seek?0:at+(bt?BT_PROGRESS_MS:1600);
        }
        position=pos;positionAt=at;lastPlayState=state;
        boolean moving=now<movingUntil;
        playing=(state==1||moving)&&(len<=0||pos<len||bt&&moving&&pos>len);
    }

    private void update(){
        String input=music==null?"":music.source;
        String title=music==null?"":music.title;
        String artist=music==null?"":music.artist;
        if(!source.equals(input)){
            source=input;last=lastArtist=titleLine="";queue=null;
            resetProgress();resetList();
        }
        if(!last.equals(title)||!lastArtist.equals(artist)){
            if(!last.equals(title)){resetList();resetProgress();}
            last=title;lastArtist=artist;
            titleLine=artist.isEmpty()?title:artist+" - "+title;
        }
        long pos=music==null?-1:music.positionMs,len=music==null?-1:music.durationMs;
        updatePlayback(pos,len);
        long secs=pos<0?-1:(remaining&&len>0?Math.max(0,len-pos):pos)/1000;
        if(second!=secs){second=secs;time=secs<0?"--:--":(secs<600?"0":"")+MediaState.time(secs*1000);}
        if(total!=len){total=len;duration=len>0?MediaState.time(len):"--:--";}
        if(spectrum!=null)spectrum.fall=fall;
        rate=spectrum!=null&&session()==spectrum.session?spectrum.copy(levels,caps,wave,now):0;
    }

    // The fixed face is printed once at the native head-unit resolution.
    private android.graphics.Bitmap face;
    private static final int EDGE=0xff08080f,RIM=0xff64647c,STEEL=0xffb6c2cb,
            WHITE=0xffe5ecf5,SHADE=0xff687789,BLUE=0xff0000ce;
    private void gradient(Canvas c,int l,int y,int r,int b,int a,int z){
        p.setShader(new android.graphics.LinearGradient(0,y,0,b,a,z,android.graphics.Shader.TileMode.CLAMP));
        fill(c,l,y,r,b,0xffffffff);
        p.setShader(null);
    }
    private void rim(Canvas c,int l,int y,int r,int b,int light,int dark){
        fill(c,l,y,r,y+1,light);fill(c,l,y,l+1,b,light);
        fill(c,l+1,b-1,r,b,dark);fill(c,r-1,y+1,r,b,dark);
    }
    private void well(Canvas c,int l,int y,int r,int b){
        rim(c,l-1,y-1,r+1,b+1,EDGE,RIM);
        rim(c,l,y,r,b,LO,0xff4d4d61);
        fill(c,l+1,y+1,r-1,b-1,0xff000000);
    }
    private void stripe(Canvas c,int l,int y,int r,boolean active){
        fill(c,l-2,y-2,r+2,y+9,EDGE);
        fill(c,l,y,r,y+7,active?0xffb39651:0xff6b5b3c);
        fill(c,l,y,r,y+2,active?0xffffffd3:0xffc2ab75);
        fill(c,l,y+2,r,y+4,active?0xffffdc81:0xff958058);
        fill(c,l+1,y+5,r-1,y+6,active?0xffe2bf69:0xff837046);
    }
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
    private void metal(Canvas c,int l,int y,int r,int b,boolean down){
        fill(c,l-1,y-1,r+1,b+1,EDGE);
        fill(c,l,y,r,b,down?SHADE:STEEL);
        rim(c,l,y,r,b,down?LO:WHITE,down?WHITE:0xff5c6578);
        rim(c,l+1,y+1,r-1,b-1,down?INK:0xffeef5fb,down?RIM:0xff798698);
        fill(c,l+3,b-4,r-3,b-2,down?LO:0xff9cabb9);
    }
    private void button(Canvas c,int x,int y,int w,int h,String name,boolean led){
        metal(c,x,y,x+w,y+h,false);
        if(led)fill(c,x+5,y+h/2-3,x+13,y+h/2+3,0xff0b221b);
        bold(c,name,x+w/2+(led?6:0),y+h/2+4,12,0xff253346,Paint.Align.CENTER);
    }
    private void indicator(Canvas c,int x,int y,boolean on){
        fill(c,x,y,x+6,y+4,on?GREEN:0xff115f22);
    }
    private void printFace(Canvas c){
        fill(c,0,52,800,480,EDGE);
        window(c,2,54,486,265,"NAMP",true);
        window(c,2,266,486,478,"NAMP  EQUALIZER",false);
        window(c,487,54,798,478,"NAMP  PLAYLIST",false);
        well(c,18,93,183,169);
        well(c,193,94,469,119);
        well(c,193,126,256,147);well(c,291,126,327,147);
        bold(c,"SRC",261,142,12,WHITE,Paint.Align.LEFT);
        bold(c,"kHz",332,142,12,WHITE,Paint.Align.LEFT);
        bold(c,"mono",376,141,13,HI,Paint.Align.LEFT);
        // The source widget carries no bitrate, channel count or volume.
        bold(c,"stereo",421,141,14,HI,Paint.Align.LEFT);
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
        button(c,16,301,57,22,"LIVE",true);button(c,77,301,60,22,"PEAK",true);
        button(c,391,301,77,22,"RESET",false);
        well(c,149,297,379,327);
        for(int j=0;j<=4;j++){
            int y=345+j*20;
            fill(c,19,y,469,y+1,0xff565568);
        }
        for(int k=0;k<SIGNAL.length;k++){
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
    private static int sliderX(int k){return 37+46*k;}
    private void triangle(Canvas c,int x,int y,int dir,int ink){
        for(int j=0;j<8;j++){
            int a=dir>0?x+2*j:x-2*j-2;
            fill(c,a,y-8+j,a+2,y+8-j,ink);
        }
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
            printFace(fixed);
        }
        blit(c,face,0,0,800,428,0,52,800,480);
        player(c);
        if(eq)equalizer(c);else{well(c,15,294,473,467);analyzer(c,20,300,448,162);}
        if(playlist)list(c);else analyzer(c,508,105,262,status<0?296:268);
        statusKeys(c);
    }
    private void player(Canvas c){
        if(playing)triangle(c,44,113,1,GREEN);
        else if(music!=null&&music.playState==0){fill(c,43,106,48,120,GREEN);fill(c,51,106,56,120,GREEN);}
        else fill(c,43,107,55,119,HI);
        if(remaining&&total>0)fill(c,62,112,70,114,GREEN);
        digits(c,time);
        if(rate==0)mono(c,scope?"WAVE":"FFT",107,158,12,0xff778886,Paint.Align.CENTER);
        else if(scope){
            for(int j=1;j<wave.length;j++)
                line(c,40+(j-1)*1.79f,153-wave[j-1]*13,40+j*1.79f,153-wave[j]*13,1.7f,WHITE);
        }else analyzer(c,40,140,136,26);
        String title=titleLine.isEmpty()?t("재생 중인 곡 없음"):titleLine;
        marquee(c,title,197,113,267,17,GREEN,Typeface.DEFAULT_BOLD,36);
        bold(c,source.isEmpty()?"---":source,224,142,source.length()>6?11:15,GREEN,Paint.Align.CENTER);
        mono(c,rate==0?"--":Integer.toString(rate/1000),309,142,15,GREEN,Paint.Align.CENTER);
        int x=197+(int)(95*(sensitivity+1)*.5f);
        fill(c,196,162,x+5,166,0xffb64c3c);
        grip(c,x,155);grip(c,325+(int)((fall-.5f)*18),155);
        indicator(c,391,163,eq);indicator(c,436,163,playlist);
        int thumb=31+(int)(386*(music==null?0:music.progress()));
        metal(c,thumb,183,thumb+46,200,false);
        fill(c,thumb+3,185,thumb+43,198,0xffae9359);
        rim(c,thumb+5,187,thumb+41,196,0xfffff1b9,0xff6a5520);
        if(now<lift&&pressed>=0)transport(c,pressed,true);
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
        int slot=h>60?12:10;
        float dy=h/(float)slot;
        float scale=1+.8f*sensitivity;
        for(int i=0;i<32;i++){
            int height=rate==0?0:Math.min(slot,Math.round(levels[i]*scale*slot));
            float x=l+(int)(i*step),right=l+(int)((i+1)*step)-1;
            for(int j=0;j<height;j++){
                float y=t+h-j*dy;
                fill(c,x,y-dy+1,right,y,PALETTE[j*12/slot]);
            }
            if(rate!=0&&caps[i]>0){
                float y=t+h-Math.min(h,Math.max(2,caps[i]*h*scale));
                fill(c,x,y,right,y+2,LIGHT);
            }
        }
    }
    private static float fraction(int id,float value){
        if(id==Telemetry.POWER)return value/350;
        if(id==Telemetry.TORQUE)return value/500;
        return Tiles.fraction(id,value);
    }
    private void equalizer(Canvas c){
        indicator(c,22,310,!peak);indicator(c,83,310,peak);
        for(int k=0;k<SIGNAL.length;k++){
            int id=SIGNAL[k],x=sliderX(k);
            float value=v(id);
            if(!s[id].stale&&!Float.isNaN(value)&&(Float.isNaN(maxima[k])||value>maxima[k]))maxima[k]=value;
            if(peak)value=maxima[k];
            boolean valid=!Float.isNaN(value);
            String number=valid?fmt(id==Telemetry.BOOST?"%.2f":id==10?"%.1f":"%.0f",value):"--";
            int level=Tiles.level(id,value);
            int ink=!valid?HI:level==2?danger():level==1||peak?GOLD:GREEN;
            if(valid){
                int y=425-Math.round(clamp(fraction(id,value),0,1)*80);
                metal(c,x-10,y-9,x+10,y+9,false);
                fill(c,x-7,y-3,x+7,y+3,INK);
                fill(c,x-7,y,x+7,y+1,k==gauge?GREEN:WHITE);
            }else fill(c,x-3,337,x+3,434,0xff706039);
            mono(c,number,x,454,number.length()>4?12:14,ink,Paint.Align.CENTER);
            bold(c,LABEL[k],x,472,12,k==gauge?GOLD:WHITE,Paint.Align.CENTER);
            if(k==gauge){
                rim(c,x-22,438,x+22,459,GOLD,0xff947239);
                String name=t(Telemetry.LABELS[id]);
                bold(c,name,157,318,width(name,15,Typeface.DEFAULT_BOLD)>110?12:15,WHITE,Paint.Align.LEFT);
                mono(c,number,319,318,18,ink,Paint.Align.RIGHT);
                bold(c,Tiles.unit(id),327,318,14,GOLD,Paint.Align.LEFT);
            }
        }
    }

    private static final int VISIBLE_ROWS=11, LIST_TOP=118, ROW_HEIGHT=22;
    private int selected=-1,rowCount,nowRow,first=-1;
    private int dragFirst;
    private float dragY;
    private boolean scrolled,showHistory;
    // UI choices only. Keep signal values, artwork and track names out of preferences.
    int layout(){
        return (scope?0:1)|(eq?0:2)|(playlist?0:4)|(remaining?8:0)|(peak?16:0)
                |(temperatures?32:0)|(showHistory?64:0)|(gauge<<8)|((status+1)<<12);
    }
    float sensitivity(){return sensitivity;}
    float decay(){return fall;}
    void restore(int layout,float gain,float speed){
        scope=(layout&1)==0;eq=(layout&2)==0;playlist=(layout&4)==0;
        remaining=(layout&8)!=0;peak=(layout&16)!=0;showHistory=(layout&64)!=0;
        gauge=(layout>>8)&15;if(gauge>=SIGNAL.length)gauge=0;
        status=((layout>>12)&7)-1;if(status>=KEYS.length)status=-1;
        temperatures=status==4&&(layout&32)!=0;
        sensitivity=clamp(gain,-1,1);fall=clamp(speed,.5f,2);
        resetList();
    }
    private String range="";
    private int rangeStart=-1,rangeTotal=-1;
    private void resetList(){
        first=selected=rangeStart=-1;
    }
    void setQueue(AmpQueue value){
        if(value!=queue){queue=value;resetList();}
    }
    private int maxFirst(){return Math.max(0,rowCount-VISIBLE_ROWS);}
    private void list(Canvas c){
        boolean historyOnly=showHistory||queue==null;
        int recent=music==null?0:music.recent.length;
        rowCount=historyOnly?Math.max(1,recent):queue.titles.length;
        nowRow=historyOnly?(recent>0&&last.isEmpty()?-1:rowCount-1):queue.current;
        if(first<0)first=Math.max(0,nowRow-2);
        first=Math.min(first,maxFirst());
        int end=Math.min(rowCount,first+VISIBLE_ROWS);
        if(rangeStart!=first||rangeTotal!=rowCount){
            rangeStart=first;rangeTotal=rowCount;
            range=(first+1)+"–"+end+" / "+rowCount;
        }
        String label=historyOnly?t("최근 재생"):queue.ids==null?t("USB · 제목순"):
                nowRow<0?t("iPod · 위치 미확인"):t("iPod · 재생 목록");
        bold(c,label,510,110,13,GOLD,Paint.Align.LEFT);
        mono(c,range,770,110,range.length()>15?11:13,STEEL,Paint.Align.RIGHT);
        fill(c,505,114,774,115,0xff333744);
        int focus=selected<0?nowRow:selected;
        int left=rowCount>=10000?562:rowCount>=1000?552:rowCount>=100?544:536;
        for(int i=first;i<end;i++){
            int y=LIST_TOP+(i-first)*ROW_HEIGHT;
            boolean chosen=i==focus;
            if(chosen)fill(c,504,y,775,y+ROW_HEIGHT,BLUE);
            int ink=i==nowRow?WHITE:GREEN;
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
            float w=(len.isEmpty()?768:723)-left;
            if(chosen)marquee(c,name,left,y+16,w,15,ink,Typeface.DEFAULT,25);
            else{
                c.save();c.clipRect(left,y,left+w,y+ROW_HEIGHT);
                text(c,name,left,y+16,15,ink,Paint.Align.LEFT,Typeface.DEFAULT);c.restore();
            }
            if(!len.isEmpty())mono(c,len,771,y+16,14,ink,Paint.Align.RIGHT);
        }
        if(!preview.isEmpty()){
            bold(c,t("휠 미리보기"),509,376,13,GOLD,Paint.Align.LEFT);
            marquee(c,preview,608,376,160,14,GOLD,Typeface.DEFAULT,25);
        }else if(queue==null)text(c,t("다음 곡 정보 없음"),510,134+ROW_HEIGHT*(end-first),14,0xff808f87,Paint.Align.LEFT,Typeface.DEFAULT);
        int y=94+Math.round(280f*first/Math.max(1,maxFirst()));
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
            metal(c,x,425,x+55,464,chosen);
            int ink=warning?0xffff6331:active?0xffffc01c:known?0xff174534:0xff414651;
            fill(c,x+8,431,x+47,439,EDGE);
            fill(c,x+10,433,x+45,437,ink);
            bold(c,KEYS[i],x+27,456,13,chosen?WHITE:INK,Paint.Align.CENTER);
            if(!chosen)continue;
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
        }
    }
    private int drag=-1;
    boolean beginAdjust(float x,float y){
        drag=-1;
        if(x>=187&&x<=315&&y>=151&&y<=177)drag=0;
        else if(x>=317&&x<=378&&y>=151&&y<=177)drag=11;
        else if(playlist&&maxFirst()>0&&x>=500&&x<=797&&y>=92&&y<=411){
            if(x>=768)drag=12;
            else if(y>=LIST_TOP&&y<360){
                drag=13;dragY=y;dragFirst=first;scrolled=false;
            }
        }
        return drag>=0;
    }
    void adjust(float x,float y,boolean up){
        if(drag==12){
            first=Math.round(maxFirst()*clamp((y-110)/280,0,1));
            selected=-1;
            return;
        }
        if(drag==13){
            if(Math.abs(y-dragY)>=12)scrolled=true;
            if(scrolled){
                first=Math.max(0,Math.min(maxFirst(),dragFirst+Math.round((dragY-y)/ROW_HEIGHT)));
                selected=-1;
            }else if(up&&x>=500&&x<768)tap(x,dragY);
            return;
        }
        if(drag<0)return;
        if(drag==11)fall=.5f+1.5f*clamp((x-333)/27,0,1);
        else sensitivity=clamp((x-252)/48,-1,1);
    }
    @Override boolean tap(float x,float y){
        if(x>=487){
            if(y>=417){
                int key=(int)clamp((x-499)/58,0,4);
                if(key==4&&status==4&&!temperatures)temperatures=true;
                else{status=key==status?-1:key;temperatures=false;}
            }else if(y>=381&&status>=0)status=-1;
            else if(!playlist)playlist=true;
            else if(y<90&&queue!=null){showHistory=!showHistory;resetList();}
            else if(y<LIST_TOP)resetList();
            else if(y<360){
                int row=first+(int)(y-LIST_TOP)/ROW_HEIGHT;
                selected=row>=rowCount||row==selected?-1:row;
            }
            return true;
        }
        if(x<8)return false;
        if(y>=88&&y<=176&&x<185){if(y<134)remaining=!remaining;else scope=!scope;return true;}
        if(y>=148&&y<=178&&x>=379){
            if(x<429)eq=!eq;else playlist=!playlist;
            return true;
        }
        if(y>=205&&y<253&&x>=22&&x<=283){
            int k=x>=235?5:Math.min(4,(int)((x-29)/40));
            pressed=k;lift=now+180;
            if(k==5)playlist=!playlist;
            else if(k==0||k==4)cmd=k==0?-1:1;
            else if(k==2||k==1&&!playing||k==3&&playing)cmd=0;
            return true;
        }
        if(y<291)return false;
        if(!eq){eq=true;return true;}
        if(y>=330){gauge=(int)clamp((x-14)/46,0,SIGNAL.length-1);return true;}
        if(x<144){peak=x>=75;return true;}
        if(x>=381){resetPeaks();peak=false;return true;}
        return false;
    }
}
