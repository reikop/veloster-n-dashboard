package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import static com.veloster.vehicle.CarAudioFace.*;

/** NIGHTWAVE KX-990 upper display. All levels, including LOW/HIGH and the
 * two-digit relative level, are derived from the same 32 measured FFT bands. */
final class NightwaveDisplay {
    private static final int BLUE=0,ICE=1,DISC=2,DIAL=3,ECHO=4,FALL=5,DEPTH=6,TRI=7,DIGI=8,RING=9;
    private static final String[] PATTERNS={"BLUE","ICE","DISC","DIAL","ECHO","FALL","DEPTH","TRI","DIGI","RING"};
    private static final String[] BANDS={"BASS","MID","HIGH"}, MARKS={"0","25","50","75","100"};
    private static final String[] LEVELS={"HIGH","MID","LOW"}, DIGITS=new String[100];
    private static final int AQUA=0xff8dfff4,GOLD=0xffffcb37,LILAC=0xffffaeff,SKY=0xff8adfff;
    private static final int[] TINT={AQUA,SKY,AQUA,GOLD,0xff31ffa3,SKY,AQUA,AQUA,LILAC,AQUA};
    private static final int X=106,Y=44,W=576,H=96,DIGI_STEP=13;
    static {
        for(int i=0;i<100;i++)DIGITS[i]=(i<10?"0":"")+i;
    }
    static int patternAt(float x,float y){
        return x>=36&&x<102&&y>=44&&y<154?(int)(y-44)/11:-1;
    }

    private final DeckMotion.Needle[] needles={new DeckMotion.Needle(),new DeckMotion.Needle()};
    private final float[] level=new float[32],peak=new float[32],recent=new float[32],older=new float[32];
    private long last=-1,sampled=-1;
    private int cached=-1;
    private Bitmap grid,strip;

    void reset(){
        grid=recycle(grid);strip=recycle(strip);
        cached=-1;last=sampled=-1;
    }
    private static float adjust(float value,float offset){
        return value>0?clamp(value+offset,0,1):0;
    }
    private static float maximum(float[] a,int start,int end){
        float n=0;
        for(int i=start;i<end;i++)n=Math.max(n,a[i]);
        return n;
    }

    void draw(CarAudioFace f,Canvas c,int mode,float[] bars,float[] caps,String[] labels,String status){
        if(mode!=cached){
            reset();
            cached=mode;
            grid=opaqueBitmap(W,H);
            Canvas bg=new Canvas(grid);
            if(f.panel!=null)f.blit(bg,f.panel,X,Y,W,H,0,0,W,H);
            bg.translate(-X,-Y);
            background(f,bg,mode);
        }
        f.blit(c,grid,0,0,W,H,X,Y,X+W,Y+H);
        legends(f,c,mode,labels,status);
        if(status!=null){
            last=sampled=-1;
            f.fill(c,X,Y,X+W,Y+H,0x99000000);
            f.text(c,status,394,99,18,f.ink,C,LED);
            return;
        }
        // The analyzer's logarithmic scale spans about 42 dB. Gain only
        // affects this display. A silent input always leaves the lamps dark.
        float offset=f.gain==1?.071f:f.gain==2?-.071f:0;
        for(int i=0;i<32;i++){
            level[i]=adjust(bars[i],offset);
            peak[i]=f.hold?adjust(caps[i],offset):0;
        }
        switch(mode){
            case DIAL: dials(f,c);break;
            case DISC: disc(f,c);break;
            case DEPTH: depth(f,c);break;
            case TRI: tri(f,c);break;
            case DIGI: digital(f,c);break;
            case RING: radial(f,c);break;
            case ECHO: echo(f,c);break;
            default: columns(f,c,mode);
        }
        last=f.now;
    }

    private void legends(CarAudioFace f,Canvas c,int mode,String[] labels,String status){
        f.fill(c,100,44,101,156,0xff273637);
        f.fill(c,685,44,686,156,0xff273637);
        for(int i=0;i<10;i++){
            int y=53+11*i,color=i==mode?AQUA:0xff5a797c;
            if(i==mode)f.fill(c,39,y-9,96,y+1,0x2533fff1);
            f.fill(c,41,y-7,44,y-1,color);
            f.text(c,PATTERNS[i],48,y,11,color,L,LED);
        }
        int dim=0xff405763;
        f.mono(c,"ON",703,58,10,f.hold?AQUA:dim,C);
        f.mono(c,"OFF",703,68,10,!f.hold?AQUA:dim,C);
        for(int i=0;i<3;i++)f.mono(c,LEVELS[i],703,88+10*i,10,
                i==(f.gain==0?1:f.gain==1?0:2)?AQUA:dim,C);
        f.mono(c,"FIX",703,135,10,AQUA,C);
        int tint=TINT[mode];
        f.text(c,status==null?"LIVE":"----",394,156,18,tint,C,LED);
        if(mode==DIAL||mode==DIGI||mode==TRI){
            f.mono(c,mode==TRI?"LEVEL":"LOW",223,154,13,mode==TRI?SKY:tint,C);
            f.mono(c,mode==TRI?"PEAK":"HIGH",565,154,13,mode==TRI?SKY:tint,C);
        }else if(labels!=null){
            for(int i=0;i<labels.length;i++)if(i!=3)
                f.mono(c,labels[i],121+90*i,154,12,mode==ECHO||mode==FALL?tint:0xff97bbef,C);
        }
    }

    // Each pattern retains just its dark cells and scales. Straight columns
    // share a single strip of lit cells, also used for reflected ICE columns.
    private void background(CarAudioFace f,Canvas c,int mode){
        if(mode==DIAL){
            for(int k=0;k<2;k++)dialScale(f,c,250+288*k);
        }else if(mode==TRI){
            strip=bitmap(480,24);
            Canvas row=new Canvas(strip);
            for(int i=0;i<48;i++){
                int color=rainbow(i/47f);
                for(int j=0;j<4;j++){
                    int x=i*10,y=j*6;
                    f.fill(row,x+1,y,x+9,y+4,color);
                    for(int k=0;k<3;k++)f.fill(c,189+x,48+32*k+y,197+x,52+32*k+y,alpha(color,38));
                }
            }
            for(int k=0;k<3;k++)f.text(c,BANDS[k],145,65+32*k,14,SKY,C,LED);
        }else if(mode==RING){
            for(int i=0;i<32;i++)spoke(f,c,i,1,0xff153139);
        }else if(mode==DISC||mode==DEPTH){
            for(int i=0;i<32;i++)for(int j=0;j<16;j++)
                tile(f,c,mode,i,j,alpha(mode==DISC?SKY:rainbow(i/31f),30));
            if(mode==DEPTH)for(int k=0;k<2;k++)fan(f,c,k,0);
        }else{
            int step=mode==DIGI?DIGI_STEP:18;
            Canvas column=null;
            if(mode!=ECHO){
                strip=bitmap(step,H);
                column=new Canvas(strip);
            }
            for(int j=0;j<16;j++){
                int y=j*6;
                float t=j/15f;
                int color=mode==BLUE?mix(0xff4dd7cc,0xffd0ffff,t):
                        mode==ICE?mix(0xffeeffff,0xff47a6ff,Math.abs(t*2-1)):
                        mode==DIGI?LILAC:mode==FALL?SKY:0xff07ff88;
                if(column!=null){
                    f.fill(column,0,y,step,y+6,alpha(color,55));
                    f.fill(column,1,y,step-1,y+4,color);
                    f.fill(column,2,y+1,step-2,y+3,0x44ffffff);
                }
                for(int i=0;i<32;i++){
                    int x=columnX(i,step);
                    f.fill(c,x+1,Y+y,x+step-1,Y+y+4,alpha(color,34));
                }
            }
            if(mode==DIGI)f.mono(c,"LEVEL",394,55,12,LILAC,C);
        }
    }
    private static int columnX(int i,int step){
        return X+i*step+(i>=16?W-step*32:0);
    }
    private void columns(CarAudioFace f,Canvas c,int mode){
        for(int i=0;i<32;i++){
            int x=X+i*18;
            int n=Math.round(level[i]*(mode==ICE?8:16)),p=Math.round(peak[i]*(mode==ICE?8:16));
            int y=mode==FALL?0:(mode==ICE?8:16)*6-n*6,h=mode==ICE?n*12:n*6;
            if(h>0)f.blit(c,strip,0,y,18,h,x,Y+y,x+18,Y+y+h);
            if(p>n){
                int top=Y+6*(mode==FALL?p-1:(mode==ICE?8:16)-p);
                f.fill(c,x+1,top,x+17,top+3,WHITE);
                if(mode==ICE)f.fill(c,x+1,89+6*p,x+17,92+6*p,WHITE);
            }
        }
    }
    private void echo(CarAudioFace f,Canvas c){
        // Two delayed measurements, independent of peak hold. Never carry a
        // previous source's echoes through a gap in the audio stream.
        if(sampled<0||f.now-sampled>300){
            System.arraycopy(level,0,older,0,32);
            System.arraycopy(level,0,recent,0,32);
            sampled=f.now;
        }else if(f.now-sampled>=85){
            System.arraycopy(recent,0,older,0,32);
            System.arraycopy(level,0,recent,0,32);
            sampled=f.now;
        }
        for(int i=0;i<32;i++){
            int x=X+18*i+1;
            for(int k=0;k<4;k++){
                int n=Math.round(16*(k==0?older[i]:k==1?recent[i]:k==2?level[i]:peak[i]));
                if(n==0)continue;
                int y=140-6*n;
                f.fill(c,x,y,x+16,y+(k==3?2:4),k==0?0x9000ec55:k==1?0xff00df55:k==2?AQUA:0xff31ff72);
            }
        }
    }
    private void digital(CarAudioFace f,Canvas c){
        for(int i=0;i<32;i++){
            int x=columnX(i,DIGI_STEP),h=Math.round(level[i]*16)*6,p=Math.round(peak[i]*16)*6;
            if(h>0)f.blit(c,strip,0,96-h,DIGI_STEP,h,x,140-h,x+DIGI_STEP,140);
            if(p>h)f.fill(c,x+1,140-p,x+DIGI_STEP-1,143-p,WHITE);
        }
        c.save();c.translate(394,60);c.scale(1.36f,1);
        f.seg7(c,DIGITS[Math.round(maximum(level,0,32)*99)],-48,0,76,LILAC,0xff57225c,true);
        c.restore();
    }

    private static int rainbow(float n){
        return n<.5f?mix(0xff20ff99,0xff24caff,2*n):mix(0xffffb135,0xff20ff99,2*n-1);
    }
    private void tri(CarAudioFace f,Canvas c){
        for(int k=0;k<3;k++){
            int lo=k==0?0:k==1?10:22,hi=k==0?10:k==1?22:32;
            int y=48+32*k,n=Math.round(maximum(level,lo,hi)*48),p=Math.round(maximum(peak,lo,hi)*48);
            if(n>0)f.blit(c,strip,0,0,n*10,24,188,y,188+n*10,y+24);
            if(p>n)f.blit(c,strip,(p-1)*10,0,10,24,178+p*10,y,188+p*10,y+24);
        }
    }
    private void dialScale(CarAudioFace f,Canvas c,int x){
        c.save();c.translate(x,0);c.scale(1.25f,1);
        for(int i=0;i<=48;i++){
            float a=-66+i*2.75f;
            float r=i%6==0?74:78;
            f.line(c,px(0,r,a),py(140,r,a),px(0,84,a),py(140,84,a),i%6==0?2:1.25f,GOLD);
            f.line(c,px(0,71,a),py(140,71,a),px(0,71,a+2.3f),py(140,71,a+2.3f),1.5f,GOLD);
            if(i%12==0)f.mono(c,MARKS[i/12],px(0,60,a),py(140,60,a)+3,10,GOLD,C);
            if(i%3==0&&i<48)f.line(c,px(0,92,a),py(140,92,a),px(0,92,a+7),py(140,92,a+7),4,0xff632e0a);
        }
        c.restore();
    }
    private void dials(CarAudioFace f,Canvas c){
        for(int k=0;k<2;k++){
            int lo=k*16;
            c.save();c.translate(250+288*k,0);c.scale(1.25f,1);
            needles[k].follow(maximum(level,lo,lo+16),last<0?-1:(f.now-last)/1000f);
            float a=-66+132*needles[k].value(),p=maximum(peak,lo,lo+16);
            if(p>0){
                float mark=-66+132*p;
                f.line(c,px(0,92,mark-3),py(140,92,mark-3),px(0,92,mark+3),py(140,92,mark+3),4,GOLD);
            }
            f.line(c,0,138,px(0,78,a),py(140,78,a),5,0x40ff9900);
            f.line(c,0,138,px(0,78,a),py(140,78,a),2,GOLD);
            f.dot(c,0,138,6,0xff763400);
            f.fill(c,-4,136,4,138,GOLD);
            c.restore();
        }
    }

    // DISC recedes diagonally. DEPTH converges towards the back of the display.
    private void tile(CarAudioFace f,Canvas c,int mode,int i,int j,int color){
        float pitch=mode==DISC?13:16-j*.41f;
        float x=mode==DISC?224+pitch*i+2.5f*j:394+(i-16)*pitch;
        int y=134-6*j;
        f.fill(c,x+1,y,x+pitch-1,y+4,color);
    }
    private void projected(CarAudioFace f,Canvas c,int mode){
        for(int i=0;i<32;i++){
            int n=Math.round(16*level[i]),p=Math.round(16*peak[i]);
            int tint=mode==DISC?AQUA:rainbow(i/31f);
            for(int j=0;j<n;j++)tile(f,c,mode,i,j,tint);
            if(p>n)tile(f,c,mode,i,p-1,mix(WHITE,tint,.65f));
        }
    }
    private void disc(CarAudioFace f,Canvas c){
        projected(f,c,DISC);
        c.save();c.translate(162,92);c.scale(1,.8f);
        f.dot(c,0,0,51,0xff112238);
        for(int i=0;i<8;i++)f.ring(c,0,0,10+i*5,i<3?2:3,i<3?SKY:0xff1b3a59);
        if(maximum(level,0,32)>0)for(int i=0;i<2;i++){
            float a=(f.now%2400)*.15f+180*i;
            f.line(c,px(0,39,a),py(0,39,a),px(0,39,a+18),py(0,39,a+18),4,WHITE);
        }
        c.restore();
    }
    private void fan(CarAudioFace f,Canvas c,int side,float n){
        int x=side==0?109:679,tint=side==0?0xff4abaff:0xffff9434;
        int count=n==0?10:Math.round(n*10);
        for(int i=0;i<count;i++)for(int j=0;j<6;j++){
            float r=9+i*5.5f,a=(side==0?1:-1)*(j*11+2),b=a+(side==0?9:-9);
            f.line(c,px(x,r,a),py(111,r,a),px(x,r,b),py(111,r,b),3,n>0?tint:alpha(tint,47));
        }
        f.mono(c,side==0?"LOW":"HIGH",side==0?124:662,131,12,tint,C);
    }
    private void depth(CarAudioFace f,Canvas c){
        projected(f,c,DEPTH);
        for(int k=0;k<2;k++){
            float n=maximum(level,k*16,k*16+16);
            if(n>0)fan(f,c,k,n);
        }
    }
    private void spoke(CarAudioFace f,Canvas c,int i,float n,int color){
        float a=i*11.25f;
        f.line(c,px(394,84,a),py(92,18,a),px(394,84+145*n,a),py(92,18+27*n,a),2.5f,color);
    }
    private void radial(CarAudioFace f,Canvas c){
        for(int i=0;i<32;i++){
            if(level[i]>0)spoke(f,c,i,level[i],rainbow(i/31f));
            if(peak[i]>level[i]){
                float a=i*11.25f;
                f.dot(c,px(394,84+145*peak[i],a),py(92,18+27*peak[i],a),2,WHITE);
            }
        }
        f.text(c,"32 BAND",394,96,12,AQUA,C,LED);
    }
}
