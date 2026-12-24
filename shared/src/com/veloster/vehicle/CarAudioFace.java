package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

/** The engraved panels, lenses and keycaps of the six receivers. Render only on a face change. */
abstract class CarAudioFace extends ClusterKit {
    static final int SILVER=0,PIONEER=1,ALPINE=2,KENWOOD=3,MCINTOSH=4,BREMEN=5;
    static final int BARS=0,MIRROR=1,DIAL=2;
    static final Paint.Align C=Paint.Align.CENTER,L=Paint.Align.LEFT,R=Paint.Align.RIGHT;
    static final int WHITE=0xfff6fbff,BLACK=0xff050608,SILK=0xffcad1d8;
    static final Typeface ITALIC=Typeface.create(Typeface.DEFAULT,Typeface.BOLD_ITALIC);
    static final Typeface LED=Typeface.create(Typeface.MONOSPACE,Typeface.BOLD);
    static final String[] MODES={"SPEC","WIDE","METER"};
    static final String[] SOURCE_LABEL={"USB","BT","iPod","AUTO","CarPlay"};
    static final String[] PRESETS={"NIGHT","PIONEER","ALPINE","KENWOOD","McINTOSH","BREMEN"};
    // Analyser window (32 columns), two physical controls and the factory illumination for each skin.
    static final class Deck {
        final int x,y,step,dy,rows,w,h,dispX,dispY,lightX,lightY,phosphor,lamp;
        Deck(int x,int y,int step,int dy,int rows,int dx,int dy1,int lx,int ly,int phosphor,int lamp){
            this.x=x;this.y=y;this.step=step;this.dy=dy;this.rows=rows;
            w=32*step;h=rows*dy;dispX=dx;dispY=dy1;lightX=lx;lightY=ly;
            this.phosphor=phosphor;this.lamp=lamp;
        }
    }
    static final Deck[] DECKS={
        new Deck(96,103,18,6,18, 87,340,749,216, 0xff92fcff,0xff56ffab),
        new Deck(160,116,15,7,18, 87,258,713,258, 0xffeefaff,0xffffae55),
        new Deck(234,136,16,6,18, 116,232,116,352, 0xffc2faff,0xff50ffd2),
        new Deck(96,130,19,6,18, 696,333,51,181, 0xff6ce3ff,0xff65baff),
        new Deck(48,116,22,8,18, 85,341,715,341, 0xff5cd6ff,0xff71fd83),
        new Deck(184,149,18,6,16, 94,308,94,193, 0xffffa73f,0xffff993a)
    };
    static final int[] COLORS={0,0xff72eaff,0xffffaf4b,0xffff6689,0xff6effa9};
    int skin,mode,light,ink,lamp;
    boolean hold=true;
    Deck deck=DECKS[0];
    Bitmap panel;
    static int alpha(int color,int a){return (color&0xffffff)|(a<<24);}
    static int tint(int a,int b,float t){
        int red=(int)(((a>>16)&255)*(1-t)+((b>>16)&255)*t);
        int green=(int)(((a>>8)&255)*(1-t)+((b>>8)&255)*t);
        return 0xff000000|(red<<16)|(green<<8)|(int)((a&255)*(1-t)+(b&255)*t);
    }
    private void shade(Canvas c,int x,int y,int w,int h,int rad,int... colors){
        p.setShader(new LinearGradient(0,y,0,y+h,colors,null,Shader.TileMode.CLAMP));
        round(c,x,y,x+w,y+h,rad,WHITE);
        p.setShader(null);
    }
    private void bevel(Canvas c,int x,int y,int w,int h,int rad){
        shade(c,x,y,w,h,rad,0xff101215,0xff060607,0xff9ea2a3);
        shade(c,x+2,y+2,w-4,h-4,rad-1,0xff888d98,0xff1f2327,0xff010305);
    }
    private void polygon(Canvas c,int color,int... pts){
        path.reset();path.moveTo(pts[0],pts[1]);
        for(int i=2;i<pts.length;i+=2)path.lineTo(pts[i],pts[i+1]);
        path.close();p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawPath(path,p);
    }
    private void inset(Canvas c,int x,int y,int right,int bottom,int cut,int color){
        polygon(c,color,x+cut,y,right-cut,y,right,y+cut,right,bottom-cut,right-cut,bottom,
                x+cut,bottom,x,bottom-cut,x,y+cut);
    }
    // Deterministic hairline grain on the metal. No noise or gradients are computed in the live draw loop.
    private void metal(Canvas c,int top,int bottom,boolean bright){
        int h=bottom-top;
        shade(c,3,top,794,h,11,0xfffbfcff,0xff727780,0xff47494b,0xff05070b);
        shade(c,5,top+3,790,h-6,9,0xff767a7d,0xfff9fafd,0xff414447);
        int[] finish=bright?new int[]{0xfffdfcf6,0xffb9bfc8,0xfff2f0ed,0xffc9cacf,0xfffefcf7,0xffb1b4b9}:
                new int[]{0xff474c50,0xff202428,0xff36393c,0xff282b31,0xff121417};
        p.setShader(new LinearGradient(26,top,763,bottom,finish,null,Shader.TileMode.CLAMP));
        round(c,7,top+5,793,bottom-5,7,WHITE);p.setShader(null);
        int seed=661;
        for(int y=top+6;y<bottom-6;y++){
            seed=seed*1664525+1013904223;
            int x=10+((seed>>>8)%395);
            fill(c,x,y,x+110+((seed>>>1)%274),y+1,alpha((seed&1)==1?WHITE:BLACK,5+(seed>>>27)/3));
        }
        line(c,15,top+4,785,top+4,1,WHITE);
    }
    private void glass(Canvas c,int x,int y,int right,int bottom,int cut){
        inset(c,x-2,y-1,right+2,bottom+3,cut+1,0xffe4e4df);
        inset(c,x-2,y-3,right+2,bottom+1,cut+1,0xff444850);
        inset(c,x,y,right,bottom,cut,0xff010306);
        p.setShader(new LinearGradient(0,y,0,bottom,new int[]{0xff212634,0xff0e1421,0xff090c16,0xff151c2a},null,Shader.TileMode.CLAMP));
        inset(c,x+3,y+3,right-3,bottom-3,cut-1,WHITE);p.setShader(null);
        line(c,x+cut,y+3,right-cut,y+3,1,0xff657082);
    }
    private void slot(Canvas c,int x,int y,int w){
        shade(c,x,y,w,12,5,0xff000002,0xff171820,0xff929499);
        round(c,x+3,y+2,x+w-3,y+9,3,0xff020204);
        fill(c,x+9,y+2,x+w-9,y+3,0xff555967);
    }
    private void bolt(Canvas c,int x,int y){
        dot(c,x,y+1,6,0x99ffffff);dot(c,x,y,6,0xff28292e);
        dot(c,x,y-1,4,0xff71727a);line(c,x-3,y+1,x+3,y-2,2,0xff1a1b1e);
    }
    private void badge(Canvas c,int x,int y,int size){
        for(int k=0;k<3;k++){
            int l=x+k*size/3;
            polygon(c,k==1?0xffee6466:ink,l,y,l+size/3-1,y,l+size/3+6,y-size,l+7,y-size);
        }
        text(c,"NIGHT DRIVE",x+size+11,y,size+2,WHITE,L,ITALIC);
    }
    private void glow(Canvas c,int x,int y,int radius,int color){
        p.setShader(new RadialGradient(x,y,radius,new int[]{alpha(color,95),alpha(color,0)},null,Shader.TileMode.CLAMP));
        dot(c,x,y,radius,WHITE);p.setShader(null);
    }

    // Turned aluminium: angular highlights, a brushed centre, a raised chamfer and a knurled outer grip.
    private void knob(Canvas c,int x,int y,int rad,boolean pale,boolean ticks){
        dot(c,x,y+2,rad+6,0xff787e81);dot(c,x,y,rad+6,BLACK);ring(c,x,y,rad+4,1,0xff383e45);
        if(ticks)for(int k=-28;k<=28;k++){
            float a=k*5;
            line(c,px(x,rad+8,a),py(y,rad+8,a),px(x,rad+(k%4==0?14:11),a),py(y,rad+(k%4==0?14:11),a),
                    k%4==0?2:1,k%4==0?WHITE:0xff959da9);
        }
        ring(c,x,y,rad+2,5,alpha(lamp,75));ring(c,x,y,rad+2,2,lamp);
        int n=rad*2+1;
        Bitmap cap=bitmap(n,n);
        int[] row=new int[n];
        for(int j=-rad;j<=rad;j++){
            for(int i=-rad;i<=rad;i++){
                float d=(float)Math.sqrt(i*i+j*j),u=d/rad;
                int color=0;
                if(d<=rad){
                    double a=Math.atan2(j,i);
                    float lobe=(float)(.5+.5*Math.cos(2*a+1.55));
                    float fourth=lobe*lobe*lobe*lobe;
                    float spec=(float)(.54*lobe+.24*fourth*fourth+.1*Math.sin(6*a)+.1);
                    float grain=(float)Math.sin(4*d)*.024f;
                    if(skin==BREMEN){
                        color=tint(0xff06080a,0xff47494c,u>.78?.34f+(float)Math.sin(a*52)*.28f:.57f-j*.21f/rad);
                    }else if(d>rad-4){
                        color=tint(0xff111319,0xff929698,.33f+(float)Math.sin(a*86)*.25f+spec*.23f);
                    }else if(d>rad-6){
                        color=tint(0xff32353b,WHITE,clamp(1.05f-spec,0,1));
                    }else{
                        color=tint(pale?0xff5a6067:0xff0c101e,pale?0xfff5f6fb:0xff707e93,
                                clamp(spec*(pale?.86f:.76f)+.035f+grain,0,1));
                    }
                }
                row[i+rad]=color;
            }
            cap.setPixels(row,0,n,0,j+rad,n,1);
        }
        blit(c,cap,0,0,n,n,x-rad,y-rad,x+rad+1,y+rad+1);cap.recycle();
        ring(c,x,y,rad-7,1,0x70ffffff);
        if(skin!=MCINTOSH){
            float deg=-25;
            line(c,px(x,rad*.55f,deg),py(y,rad*.55f,deg),px(x,rad-8,deg),py(y,rad-8,deg),3,pale?BLACK:WHITE);
        }
    }
    private void keycap(Canvas c,int x,int y,int w,int h,int color,boolean lit){
        int rad=skin==BREMEN?2:skin==KENWOOD?8:5;
        shade(c,x,y,w,h,rad,0xff010203,0xff12161a,0xff9a9b9d);
        int edge=tint(color,BLACK,.7f);
        shade(c,x+2,y+2,w-4,h-5,rad,lit?color:0xff6b6e76,lit?edge:0xff282c36,lit?edge:0xff191c22,lit?tint(color,BLACK,.3f):0xff474d54);
        if(skin!=BREMEN)fill(c,x+5,y+4,x+w-5,y+5,lit?0xccffffff:0x53ffffff);
        if(lit){
            glow(c,x+w/2,y+h-12,h/2,color);
            line(c,x+8,y+h-7,x+w-8,y+h-7,2,color);
        }
    }
    private void switchKey(Canvas c,int cx,int cy,int w,String label,boolean lit){
        keycap(c,cx-w/2,cy-19,w,38,lamp,lit);
        bold(c,label,cx,cy+4,13,lit?WHITE:lamp,C);
    }
    static final int KEY_Y=414,PRESET_X=10,PRESET_W=68,TRANSPORT_X=465,TRANSPORT_W=106;
    private void keys(Canvas c){
        int y=KEY_Y+4;
        boolean metal=skin==SILVER||skin==KENWOOD;
        for(int i=0;i<6;i++){
            int x=PRESET_X+i*PRESET_W+2;
            boolean active=skin==i;
            keycap(c,x,y,65,49,lamp,active||skin==SILVER);
            if(active){
                outline(c,x+2,y+2,x+63,y+46,4,2,WHITE);
                dot(c,x+12,y+15,4,0xff39160c);
                dot(c,x+12,y+15,3,0xffff593d);
                dot(c,x+11,y+14,1,0xfffff6c1);
            }
            int col=active||skin==SILVER?WHITE:lamp;
            text(c,Integer.toString(i+1),x+32,y+22,19,col,C,LED);
            bold(c,PRESETS[i],x+32,y+36,10,col,C);
        }
        for(int i=0;i<5;i++){
            int x=428+7*i;
            line(c,x,y+14,x,y+32,2,metal?0xff76777a:BLACK);
            line(c,x+1,y+14,x+1,y+32,1,metal?WHITE:0xff44494f);
        }
        for(int k=0;k<3;k++){
            int x=TRANSPORT_X+TRANSPORT_W*k+2,mid=x+51;
            keycap(c,x,y,103,49,lamp,skin==ALPINE||skin==KENWOOD&&k==1);
            if(k!=1){
                int dir=k-1;
                fill(c,mid+13*dir-2,y+14,mid+13*dir+2,y+32,lamp);
                arrow(c,mid-4*dir,y+23,dir,lamp);
                arrow(c,mid+5*dir,y+23,dir,lamp);
            }
        }
    }
    void arrow(Canvas c,int x,int y,int dir,int color){
        path.reset();path.moveTo(x-5*dir,y-9);path.lineTo(x+6*dir,y);path.lineTo(x-5*dir,y+9);
        path.close();poly(c,color);
    }

    private void silver(Canvas c){
        metal(c,55,258,true);metal(c,261,478,true);
        glass(c,18,68,702,245,18);
        badge(c,41,91,15);
        bold(c,"990",211,91,16,ink,L);
        line(c,258,84,455,84,1,0xff727785);
        bold(c,"DIGITAL SPECTRUM ANALYZER",679,89,13,WHITE,R);
        for(int i=0;i<3;i++){
            boolean on=mode==i;
            mono(c,MODES[i],53,123+24*i,13,on?ink:0xff627184,C);
            if(on)fill(c,27,114+24*i,30,124+24*i,lamp);
        }
        outline(c,29,188,79,208,2,1,0xff4b5b6e);
        bold(c,"32 BAND",54,202,10,ink,C);
        for(int k=0;k<9;k++){
            int a=95+k*66;
            fill(c,a,235,a+46,236,0xff62646c);
        }
        bolt(c,748,80);
        switchKey(c,748,119,71,"DISP",false);
        switchKey(c,748,167,71,"PEAK",hold);
        switchKey(c,748,215,71,"ILLUM",false);
        glass(c,19,275,628,405,17);
        knob(c,87,340,43,false,true);
        bold(c,"DISP",87,399,11,WHITE,C);
        badge(c,162,296,11);slot(c,306,284,215);
        mono(c,"RX-990",610,297,14,WHITE,R);
        for(int i=0;i<2;i++){
            int x=161+i*232;
            bold(c,i==0?"RMS":"PEAK",x,324,12,SILK,L);
            for(int k=0;k<20;k++){
                int sx=x+40+k*8;
                fill(c,sx,314,sx+6,323,k>=17?0xff472630:0xff103731);
                line(c,sx,326,sx,329,1,0xff7b8390);
            }
        }
        glass(c,645,275,780,405,10);
        bold(c,"SOURCE",712,297,13,WHITE,C);
        for(int i=0;i<SOURCE_LABEL.length;i++){
            int x=652+i%2*61,y=305+i/2*31,w=i==4?120:59;
            shade(c,x+2,y+2,w-4,25,3,0xff303941,0xff18202a,0xff0b121a);
            outline(c,x+2,y+2,x+w-2,y+27,3,1,0xff536070);
            bold(c,SOURCE_LABEL[i],x+w*.5f,y+19,13,0xff98a6b1,C);
        }
    }
    private void pioneer(Canvas c){
        metal(c,55,478,false);
        inset(c,15,71,785,404,21,0xff6d737d);
        inset(c,16,72,784,402,20,0xff020306);
        shade(c,28,77,743,21,5,0xff32363d,0xff17191f,0xff0c0c0d);
        slot(c,205,80,390);
        text(c,"Pioneer",43,94,20,WHITE,L,ITALIC);
        bold(c,"carrozzeria",755,93,15,WHITE,R);
        glass(c,146,103,654,388,12);
        fill(c,159,273,641,274,0xff465264);
        for(int i=0;i<2;i++){
            int cx=i==0?87:713;
            for(int j=-10;j<=10;j++){
                int x=cx+4*j;
                fill(c,x,123,x+1,155,0xff24272c);
            }
            text(c,i==0?"OEL":"DSP",cx,184,14,lamp,C,ITALIC);
            knob(c,cx,258,49,true,true);
            bold(c,i==0?"DISPLAY":"ILLUMINATION",cx,336,12,WHITE,C);
            line(c,cx-27,355,cx+27,355,3,lamp);
            line(c,cx-27,361,cx+27,361,1,alpha(lamp,120));
        }
        line(c,17,410,783,410,1,0xffa6a9a9);
    }
    private void alpine(Canvas c){
        metal(c,55,478,false);
        polygon(c,0xffb3b6be,11,65,777,65,747,105,230,105,179,284,17,285);
        polygon(c,0xff343940,12,67,764,67,742,97,230,97,186,270,12,270);
        polygon(c,0xff050709,256,102,782,71,782,407,148,407);
        glass(c,215,109,765,388,15);
        slot(c,305,76,370);
        for(int k=0;k<5;k++){
            int x=39+k*8;
            polygon(c,0xff719cf5,x,90,x+5,90,x+17,72,x+12,72);
        }
        text(c,"ALPINE",95,91,25,WHITE,L,ITALIC);
        for(int j=0;j<5;j++){
            int x=24+j*38;
            polygon(c,0xff090d18,x-6,151,x+6,114,x+40,114,x+28,151);
            polygon(c,0xff084cc1,x-3,148,x+8,116,x+36,116,x+26,148);
            polygon(c,j==light?lamp:0xff65abff,x+2,141,x+9,121,x+30,121,x+24,141);
            line(c,x+9,121,x+29,121,2,0xffc7eaff);
        }
        knob(c,116,232,60,true,true);
        bold(c,"DISPLAY",116,319,13,WHITE,C);
        switchKey(c,116,352,105,"ILLUM",true);
        text(c,"BioLite",116,398,16,WHITE,C,ITALIC);
        bold(c,"DIGITAL MEDIA RECEIVER",235,127,11,SILK,L);
        line(c,232,273,750,273,1,0xff256aa0);
        line(c,13,411,788,411,2,0xff1260d3);
    }
    private void kenwood(Canvas c){
        metal(c,55,478,true);
        bevel(c,17,67,766,339,19);
        shade(c,21,71,758,330,16,0xffabb5c3,0xff586779,0xffa0adb8,0xfff3f7fc,0xff7a858f);
        inset(c,74,74,726,285,30,0xff101621);
        glass(c,81,79,719,280,26);
        text(c,"KENWOOD",400,110,24,WHITE,C,Typeface.DEFAULT_BOLD);
        polygon(c,0xffff383b,350,86,355,78,360,86);
        for(int i=0;i<4;i++){
            int x=123+i*27;
            fill(c,x,101,x+20,103,0xffa8bac9);fill(c,780-x,101,800-x,103,0xffa8bac9);
        }
        bold(c,"SPECTRUM",228,106,11,lamp,L);
        bold(c,"DPX",568,106,13,lamp,R);
        for(int side=0;side<2;side++){
            int x=side==0?51:749;
            for(int j=0;j<7;j++){
                int y=106+j*25;
                if(j==3)continue;
                int w=13-2*Math.abs(j-3);
                round(c,x-w,y,x+w,y+12,4,0xff425e84);
                round(c,x-w+1,y+2,x+w-1,y+9,3,lamp);
            }
            switchKey(c,x,181,56,side==0?"ILLUM":"PEAK",side==0||hold);
        }
        glass(c,39,292,609,391,21);
        knob(c,696,333,51,false,false);
        bold(c,"DISP",696,339,14,WHITE,C);
        for(int i=0;i<6;i++)line(c,646+i*19,397,655+i*19,397,2,0xff384556);
    }
    private void mcintosh(Canvas c){
        fill(c,4,55,796,478,0xff030507);
        for(int x:new int[]{6,780}){
            p.setShader(new LinearGradient(x,0,x+14,0,new int[]{0xff444748,0xffe3e7e6,0xff868e92,0xff34383b},null,Shader.TileMode.CLAMP));
            fill(c,x,55,x+14,478,WHITE);p.setShader(null);
        }
        line(c,22,57,778,57,2,0xff656768);
        line(c,22,474,778,474,2,0xff747677);
        text(c,"McIntosh",400,95,32,lamp,C,ITALIC);
        bold(c,"M A C  •  S T E R E O",49,91,13,SILK,L);
        bold(c,"AUDIO LEVEL MONITOR",752,91,13,SILK,R);
        for(int i=0;i<2;i++){
            int cx=i==0?85:715;
            knob(c,cx,341,43,true,false);
            bold(c,i==0?"DISPLAY":"ILLUMINATION",cx,405,12,lamp,C);
        }
        line(c,152,301,648,301,1,0xff427761);line(c,152,391,648,391,1,0xff427761);
    }
    private void bremen(Canvas c){
        shade(c,4,55,792,423,8,0xff464649,0xff17191a,0xff242525);
        round(c,11,63,789,470,6,0xff0b0d0f);
        shade(c,15,68,770,60,4,0xff494b4d,0xff292b2c,0xff343537);
        dot(c,42,97,11,0xff2b83db);bold(c,"BLAUPUNKT",61,105,22,WHITE,L);
        slot(c,245,88,324);bold(c,"BREMEN",749,103,20,SILK,R);
        for(int i=0;i<10;i++){
            int y=140+i*26;
            line(c,22,y,159,y,8,0xff303134);
            line(c,23,y-4,158,y-4,1,0xff636568);
        }
        switchKey(c,94,193,89,"ILLUM",false);
        knob(c,94,308,52,false,false);
        bold(c,"DISP",94,312,15,WHITE,C);
        bevel(c,167,136,609,269,5);
        shade(c,172,141,599,258,2,0xff1f180e,0xff0e0e0b,0xff221506);
        line(c,183,278,756,278,1,alpha(ink,125));
        line(c,183,351,756,351,1,alpha(ink,90));
    }
    final void buildPanel(){
        panel=opaqueBitmap(800,428);
        Canvas c=new Canvas(panel);c.translate(0,-52);
        fill(c,0,52,800,480,BLACK);
        switch(skin){
            case PIONEER:pioneer(c);break;
            case ALPINE:alpine(c);break;
            case KENWOOD:kenwood(c);break;
            case MCINTOSH:mcintosh(c);break;
            case BREMEN:bremen(c);break;
            default:silver(c);
        }
        keys(c);
        if(mode==DIAL)meterFaces(c);else grid(c);
    }
    // A single lit column can be cropped to any level. No per-cell drawing during playback.
    Bitmap column;
    private void grid(Canvas c){
        int dx=deck.step,dy=deck.dy;
        column=bitmap(dx,deck.h);
        Canvas bar=new Canvas(column);
        for(int j=0;j<deck.rows;j++){
            int t=j*dy;
            for(int i=0;i<32;i++){
                int x=deck.x+i*dx,y=deck.y+t;
                fill(c,x+1,y,x+dx-1,y+dy-2,alpha(ink,skin==BREMEN?21:26));
            }
            float level=mode==MIRROR?Math.abs(j*2f+1-deck.rows)/deck.rows:1-j/(float)deck.rows;
            int color=tint(ink,WHITE,.34f*level);
            if(light==0){
                if(skin==KENWOOD)color=level>.84?0xffff517f:level>.65?0xffffd450:level>.35?0xff50ffcf:0xff46beff;
                if(skin==ALPINE)color=tint(0xff2f7aff,0xff92ffdf,level);
                if(skin==PIONEER&&level>.88)color=lamp;
            }
            fill(bar,0,t,dx,t+dy,alpha(color,46));
            fill(bar,1,t,dx-1,t+dy-2,color);
            fill(bar,2,t,dx-2,t+1,alpha(WHITE,98));
        }
    }
    private void meterFaces(Canvas c){
        int w=deck.w/2,top=deck.y;
        for(int k=0;k<2;k++){
            int x=deck.x+k*w,cx=x+w/2;
            int blue=light==0&&skin==MCINTOSH?0xff36b9fa:ink;
            shade(c,x+4,top,w-8,deck.h+18,4,tint(blue,BLACK,.35f),blue,tint(blue,BLACK,.08f),tint(blue,BLACK,.52f));
            outline(c,x+3,top-1,x+w-3,top+deck.h+19,5,2,0xff33506c);
            fill(c,x+8,top+2,x+w-8,top+4,0x70ffffff);
            float rad=w*.57f,cy=top+rad+31;
            int[] marks=(k==0?DeckMotion.Scale.RMS:DeckMotion.Scale.PEAK).marks;
            r.set(cx-rad,cy-rad,cx+rad,cy+rad);
            p.setStyle(Paint.Style.STROKE);p.setColor(0xff082438);p.setStrokeWidth(2);
            c.drawArc(r,-130,80,false,p);
            p.setColor(0xffa3202c);p.setStrokeWidth(4);c.drawArc(r,-63,13,false,p);
            for(int j=0;j<=36;j++){
                float a=angle(j/36f);
                int color=j>=30?0xff942339:0xff022332;
                float s=rad+(j%6==0?9:j%3==0?6:3);
                line(c,px(cx,rad,a),py(cy,rad,a),px(cx,s,a),py(cy,s,a),j%6==0?2:1,color);
                if(j%6==0)bold(c,String.valueOf(marks[j/6]),px(cx,rad+19,a),py(cy,rad+19,a)+5,13,color,C);
            }
            bold(c,"DECIBELS",cx,top+56,11,0xff0f3c5b,C);
            bold(c,k==0?"RMS LEVEL":"PEAK LEVEL",cx,top+deck.h-11,14,0xff062438,C);
            round(c,cx-65,top+deck.h+6,cx+65,top+deck.h+18,2,0xff06243a);
            line(c,cx-64,top+deck.h+6,cx+64,top+deck.h+6,1,0xff164963);
        }
    }
    static float angle(float value){return -40+80*value;}
}
