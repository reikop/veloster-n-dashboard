package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import java.util.Locale;

/**
 * Drag start tree for track use. Nothing runs until the 측정 준비 key arms it (so ordinary stops never light the
 * tree); armed and stopped for 1.5 s stages the tree, three ambers count down, green waits up to 10 s for the launch.
 * Times run from the launch (speed > 0.5 km/h): reaction from green (a launch before green lights red), 0-60,
 * 0-100 km/h, 201 m (1/8 mile, integrated speed) and the speed there. Best of the session alongside. One run per arm:
 * the run's end, the green timeout, the 취소 key or leaving the tab disarms.
 */
final class DragCluster extends ClusterKit {
    private static final int TX=0xffeef0f2,MU=0xff8a8f96,AM=0xffffb000,GR=0xff39ff5a,RD=0xffff2a2a,ACC=0xffa4d9ef;
    private long stoppedAt=-1,treeAt=-1,launchAt=-1,lastAt;
    private boolean foul,armed;
    /** Why the last arm ended, shown until the next one: 0 none, 1 run complete, 2 green timed out. */
    private int outcome;
    private static final long GREEN_WAIT=10000;
    private static final int KL=16,KT=376,KR=284,KB=472;   // the key, under the tree
    private float dist;
    private final float[] cur=new float[5],best={Float.NaN,Float.NaN,Float.NaN,Float.NaN,Float.NaN};   // reaction, 0-60, 0-100, 201 m, trap
    private final float[] curveT=new float[200],curveV=new float[200];
    private int curveN;
    { themed=true; java.util.Arrays.fill(cur,Float.NaN); }

    @Override protected void draw(Canvas c){
        float v=v(7);long gap=lastAt==0?0:now-lastAt;lastAt=now;
        if(gap>2000){launchAt=-1;treeAt=-1;stoppedAt=-1;armed=false;}   // a hidden tab is no run
        boolean stopped=!Float.isNaN(v)&&v<0.5f;
        if(stopped){if(stoppedAt<0)stoppedAt=now;if(launchAt>=0)finish();if(armed&&treeAt<0&&now-stoppedAt>1500){treeAt=now;foul=false;}}
        else stoppedAt=-1;
        long green=treeAt<0?-1:treeAt+2000;
        if(launchAt<0&&green>=0&&now-green>GREEN_WAIT){treeAt=-1;armed=false;outcome=2;}
        if(!stopped&&!Float.isNaN(v)&&treeAt>=0&&launchAt<0){
            launchAt=now;foul=now<green;dist=0;curveN=0;java.util.Arrays.fill(cur,Float.NaN);cur[0]=(now-green)/1000f;
        }
        float e=launchAt<0?Float.NaN:(now-launchAt)/1000f;
        if(launchAt>=0&&!Float.isNaN(v)){
            dist+=v/3.6f*gap/1000f;
            if(Float.isNaN(cur[1])&&v>=60)cur[1]=e;
            if(Float.isNaN(cur[2])&&v>=100)cur[2]=e;
            if(Float.isNaN(cur[3])&&dist>=201){cur[3]=e;cur[4]=v;}
            if(e<=12&&curveN<200){curveT[curveN]=e;curveV[curveN]=v;curveN++;}
            if(e>20)finish();
        }
        fill(c,0,52,800,480,0xff0a0a0b);
        // Staging lanes and hooded twin columns.
        for(int side=-1;side<=1;side+=2){
            for(int i=0;i<7;i++){
                float y=62+6*i*i,y2=62+6*(i+.8f)*(i+.8f);
                line(c,150+side*(69+y*.21f),y,150+side*(69+y2*.21f),y2,5+i*2,i%2==0?0xff743915:0xff364047);
            }
        }
        DialArt.plate(c,57,64,243,364,24,0xff232930,0xff595856);
        for(int x=110;x<=190;x+=80)round(c,x-27,72,x+27,360,26,0xff090c10);
        for(int y=136;y<=340;y+=17)fill(c,142,y,158,y+5,0xff121920);
        boolean staged=treeAt>=0&&launchAt<0;
        float since=treeAt<0?-1:(now-treeAt)/1000f;
        for(int x:new int[]{110,190}){
            lamp(c,x,84,8,0xfffff7c2,armed&&stopped||staged);lamp(c,x,108,8,0xfffff7c2,staged);
            for(int k=0;k<3;k++)lamp(c,x,150+k*46,18,AM,staged&&since>=0.5f+k*0.5f&&since<0.5f+k*0.5f+0.4f);
            lamp(c,x,292,19,GR,(staged&&since>=2)||(launchAt>=0&&!foul&&now-launchAt<1200));
            lamp(c,x,340,14,RD,launchAt>=0&&foul);
        }
        text(c,"PRE",150,88,11,0xff55575c,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);text(c,"STAGE",150,112,11,0xff55575c,Paint.Align.CENTER,Typeface.DEFAULT_BOLD);
        // one key under the tree: arm, cancel (armed, not launched), or a dead key while a run is timed
        key(c,KL,KT,KR,KB,launchAt>=0?t("측정 중 · 버튼"):armed?t("취소"):t("측정 준비"),30,launchAt>=0?KEY_GREY:armed?KEY_SLATE:KEY_AMBER,launchAt>=0?GR:armed?AM:0);
        // right side
        float x0=300;
        DialArt.plate(c,287,62,790,194,20,0xff16202b,0xff34475b);
        for(int i=0;i<16;i++)for(int j=0;j<3;j++){
            float x=645+i*8,y=70+j*8;
            if((i+j)%2==0)fill(c,x,y,x+8,y+8,0xff6c7378);
        }
        fill(c,307,192,759,195,0xff69491a);
        if(launchAt>=0)fill(c,307,192,307+452*clamp(dist/201,0,1),195,AM);
        String state=launchAt>=0?(foul?t("부정 출발"):"GO"):staged?(since<2?t("곧 출발"):Fmt.f(t("출발하세요 · %d초"),(int)Math.ceil((green+GREEN_WAIT-now)/1000f))):armed?(stopped?t("정지 유지 · 곧 트리 시작"):t("정차하면 트리가 켜집니다"))
            :outcome==1?t("측정 완료"):outcome==2?t("시간 초과 · 취소됨"):t("측정 준비를 누르세요");
        bold(c,state,x0,86,18,launchAt>=0?(foul?RD:GR):staged?AM:armed?TX:MU,Paint.Align.LEFT);
        String big=launchAt>=0?Fmt.f("%.3f",e):!Float.isNaN(best[2])?Fmt.f("%.3f",best[2]):"—";
        bold(c,big,x0,160,72,TX,Paint.Align.LEFT);
        bold(c,launchAt>=0?t("경과 초"):t("최고 0→100 km/h 초"),x0+4,182,13,MU,Paint.Align.LEFT);
        bold(c,fmt("%.0f",v)+" km/h · "+gear(),775,160,28,ACC,Paint.Align.RIGHT);
        float co=v(Telemetry.CLUTCH_ODD),ce=v(Telemetry.CLUTCH_EVEN);   // 7DCT: clutch heat between runs (the run itself shows its distance here)
        if(launchAt>=0)bold(c,Fmt.f("%.0f m",dist),790,182,15,MU,Paint.Align.RIGHT);
        else if(!(Float.isNaN(co)&&Float.isNaN(ce))){int lv=Math.max(Telemetry.clutchLevel(co),Telemetry.clutchLevel(ce));
            bold(c,String.format(Locale.US,t("클러치 홀 %s° · 짝 %s°"),fmt("%.0f",co),fmt("%.0f",ce)),790,182,15,lv==2?RD:lv==1?AM:MU,Paint.Align.RIGHT);}
        fill(c,x0,204,790,378,0xff10161c);
        fill(c,663,204,790,378,0xff261e12);
        fill(c,x0,290,790,318,0xff253344);
        bold(c,t("이번"),650,224,13,MU,Paint.Align.RIGHT);bold(c,t("최고"),770,224,13,AM,Paint.Align.RIGHT);
        String[] l={t("반응 시간"),"0→60 km/h","0→100 km/h",t("201 m (1/8마일)"),t("통과 속도")};
        for(int i=0;i<5;i++){float y=254+i*28;if(i>0)fill(c,x0+14,y-20,x0+476,y-19,0xff1c1e21);
            bold(c,l[i],x0+16,y,15,TX,Paint.Align.LEFT);bold(c,val(cur[i],i),650,y,19,TX,Paint.Align.RIGHT);bold(c,val(best[i],i),770,y,19,AM,Paint.Align.RIGHT);}
        float cy0=396,ch=78,cw=490;
        fill(c,x0,cy0,x0+cw,cy0+ch,0xff0f1012);
        for(int sp:new int[]{60,100}){float y=cy0+ch-sp/160f*ch;fill(c,x0,y,x0+cw,y+1,0xff24262a);text(c,String.valueOf(sp),x0+cw-4,y-3,12,MU,Paint.Align.RIGHT,Typeface.DEFAULT);}
        for(int i=1;i<curveN;i++)line(c,x0+curveT[i-1]/12*cw,cy0+ch-curveV[i-1]/160*ch,x0+curveT[i]/12*cw,cy0+ch-curveV[i]/160*ch,2,GR);
        text(c,t("트랙·서킷 전용 · 속도 곡선 0~12초"),x0,cy0-4,12,MU,Paint.Align.LEFT,Typeface.DEFAULT);
    }
    private void finish(){
        if(launchAt<0)return;
        if(!foul&&!Float.isNaN(cur[0])&&(Float.isNaN(best[0])||cur[0]<best[0]))best[0]=cur[0];
        for(int i=1;i<4;i++)if(!Float.isNaN(cur[i])&&(Float.isNaN(best[i])||cur[i]<best[i]))best[i]=cur[i];
        if(!Float.isNaN(cur[4])&&(Float.isNaN(best[4])||cur[4]>best[4]))best[4]=cur[4];
        launchAt=-1;treeAt=-1;armed=false;outcome=1;
    }
    @Override boolean tap(float x,float y){
        if(x<KL||x>KR||y<KT||y>KB||launchAt>=0)return false;   // no key while a run is timed
        if(armed){armed=false;treeAt=-1;outcome=0;}else{armed=true;outcome=0;}
        return true;
    }
    private static String val(float x,int i){return Float.isNaN(x)?"—":i==4?Fmt.f("%.0f km/h",x):Fmt.f(i==0?"%.3f s":"%.2f s",x);}
    private void lamp(Canvas c,float x,float y,float r,int color,boolean on){
        dot(c,x,y,r+4,0xff050505);
        if(on){dot(c,x,y,r*1.6f,(color&0xffffff)|0x40000000);dot(c,x,y,r,color);dot(c,x-r*0.3f,y-r*0.3f,r*0.35f,0xffffffff);}
        else{
            dot(c,x,y,r,0xff13191b);dot(c,x,y,r,(color&0xffffff)|0x25000000);
            DialArt.arc(c,x,y,r-3,209,65,2,0x50ffffff);
        }
    }
}
