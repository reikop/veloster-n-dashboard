package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.Shader;

/** Static artwork and shared control geometry. Only the current face is rasterized. */
abstract class RetroAudioFace extends ClusterKit {
    static final int WINAMP=0,JET=1,REAL=2,MEDIA=3,GOM=4;
    static final int SKIN_COUNT=5;
    int skin;
    static final int SILVER=0xffc1c1c1,CREAM=0xffd6d2c9,BLACK=0xff000000,PAPER=0xffffffff,
            ORANGE=0xffff9417,COAL=0xff27282a;
    static final Paint.Align LEFT=Paint.Align.LEFT,CENTER=Paint.Align.CENTER,RIGHT=Paint.Align.RIGHT;
    protected static final int HI=0xff75758e,LO=0xff161626,
            LIGHT=0xfff1f0e3,GOLD=0xffe4b95a,GREEN=0xff00f414,INK=0xff1a1c2a;
    protected static final int EDGE=0xff08080f,RIM=0xff64647c,STEEL=0xffb6c2cb,
            WHITE=0xffe5ecf5,SHADE=0xff687789,BLUE=0xff0000ce;
    protected void gradient(Canvas c,int l,int y,int r,int b,int a,int z){
        p.setShader(new android.graphics.LinearGradient(0,y,0,b,a,z,android.graphics.Shader.TileMode.CLAMP));
        fill(c,l,y,r,b,0xffffffff);
        p.setShader(null);
    }
    protected void rim(Canvas c,int l,int y,int r,int b,int light,int dark){
        fill(c,l,y,r,y+1,light);fill(c,l,y,l+1,b,light);
        fill(c,l+1,b-1,r,b,dark);fill(c,r-1,y+1,r,b,dark);
    }
    protected void well(Canvas c,int l,int y,int r,int b){
        rim(c,l-1,y-1,r+1,b+1,EDGE,RIM);
        rim(c,l,y,r,b,LO,0xff4d4d61);
        fill(c,l+1,y+1,r-1,b-1,0xff000000);
    }
    protected void metal(Canvas c,int l,int y,int r,int b,boolean down){
        fill(c,l-1,y-1,r+1,b+1,EDGE);
        fill(c,l,y,r,b,down?SHADE:STEEL);
        rim(c,l,y,r,b,down?LO:WHITE,down?WHITE:0xff5c6578);
        rim(c,l+1,y+1,r-1,b-1,down?INK:0xffeef5fb,down?RIM:0xff798698);
        fill(c,l+3,b-4,r-3,b-2,down?LO:0xff9cabb9);
    }
    protected void button(Canvas c,int x,int y,int w,int h,String name,boolean led){
        metal(c,x,y,x+w,y+h,false);
        if(led)fill(c,x+5,y+h/2-3,x+13,y+h/2+3,0xff0b221b);
        bold(c,name,x+w/2+(led?6:0),y+h/2+4,12,0xff253346,Paint.Align.CENTER);
    }
    protected void indicator(Canvas c,int x,int y,boolean on){
        fill(c,x,y,x+6,y+4,on?GREEN:0xff115f22);
    }
    protected static int sliderX(int k){return 37+46*k;}
    protected void triangle(Canvas c,int x,int y,int dir,int ink){
        for(int j=0;j<8;j++){
            int a=dir>0?x+2*j:x-2*j-2;
            fill(c,a,y-8+j,a+2,y+8-j,ink);
        }
    }

    protected void stripe(Canvas c,int l,int y,int r,boolean active){
        fill(c,l-2,y-2,r+2,y+9,EDGE);
        fill(c,l,y,r,y+7,active?0xffb39651:0xff6b5b3c);
        fill(c,l,y,r,y+2,active?0xffffffd3:0xffc2ab75);
        fill(c,l,y+2,r,y+4,active?0xffffdc81:0xff958058);
        fill(c,l+1,y+5,r-1,y+6,active?0xffe2bf69:0xff837046);
    }
    private void bevel(Canvas c,int x,int y,int r,int b,int face,boolean down){
        fill(c,x,y,r,b,face);
        rim(c,x,y,r,b,down?BLACK:PAPER,down?PAPER:BLACK);
        rim(c,x+1,y+1,r-1,b-1,down?0xff747474:0xffe4e4e4,down?0xffdddddd:0xff717171);
    }
    static final int JET_HEADER_END=92;
    private void caption(Canvas c,int x,int r,String name){
        if(skin==JET){
            for(int k=0;k<8;k++){
                int a=x+68+k*76;
                dot(c,a,60,3,0xff00bc00);dot(c,a-1,59,1,0xff99ff99);
                if(k==7){
                    c.save();c.rotate(-44,a+13,74);
                    bevel(c,a-5,66,a+31,81,SILVER,false);
                    for(int n=0;n<5;n++)for(int j=0;j<3;j++)
                        fill(c,a+n*5,69+j*3,a+n*5+2,71+j*3,j==0?BLACK:0xff606060);
                    c.restore();
                    continue;
                }
                fill(c,a+2,65,a+34,84,BLACK);
                bevel(c,a,66,a+33,83,SILVER,false);
                if(k==0||k==6){
                    fill(c,a+3,71,a+29,79,BLACK);
                    for(int j=0;j<8;j++)fill(c,a+4+3*j,74,a+6+3*j,78,k==6?0xff3066ee:PAPER);
                    fill(c,a+4,70,a+19,72,PAPER);
                }else if(k==1){
                    for(int j=0;j<4;j++)bevel(c,a+4+j*6,70,a+9+j*6,79,0xffaaaaaa,true);
                    fill(c,a+3,73,a+30,74,PAPER);
                }else if(k==2){
                    for(int j=0;j<3;j++)fill(c,a+3,69+j*3,a+30,71+j*3,0xff444444);
                    bevel(c,a+5,75,a+21,88,0xff161616,false);
                    fill(c,a+8,78,a+18,85,0xff088484);
                    fill(c,a+10,80,a+15,82,0xff26ee22);
                }else if(k==3){
                    fill(c,a+4,70,a+29,79,BLACK);
                    for(int j=0;j<2;j++){dot(c,a+10+j*13,74,4,SILVER);dot(c,a+10+j*13,74,2,BLACK);}
                }else{
                    bevel(c,a+3,69,a+29,79,BLACK,true);
                    for(int j=0;j<6;j++)fill(c,a+5+j*4,72,a+7+j*4,77,k==4?0xff999900:0xff3366dd);
                    bevel(c,a+7,75,a+25,84,SILVER,false);
                }
            }
            ring(c,34,65,3,1,BLACK);line(c,37,65,44,65,1,BLACK);
            fill(c,41,65,43,68,BLACK);fill(c,32,77,40,79,BLACK);
            int end=r-14;
            text(c,name,end+1,80,24,0xff999966,RIGHT,Typeface.DEFAULT);
            text(c,name,end,79,24,PAPER,RIGHT,Typeface.DEFAULT);
        }else{
            if(skin==GOM)gradient(c,x,55,r,87,0xff49494c,0xff18191b);
            else{
                p.setShader(new android.graphics.LinearGradient(x,0,r,0,0xff00077b,skin==REAL?0xff0a84c9:0xff98b7dd,Shader.TileMode.CLAMP));
                fill(c,x,56,r,86,PAPER);p.setShader(null);
            }
            int a=x+17;
            if(skin==MEDIA){
                bevel(c,a-10,65,a+10,80,CREAM,false);
                bold(c,"321",a,78,10,BLACK,CENTER);
                c.save();c.rotate(-12,a-10,66);fill(c,a-10,61,a+11,66,BLACK);
                for(int k=0;k<4;k++)line(c,a-9+k*5,65,a-7+k*5,62,2,PAPER);
                c.restore();
            }else if(skin==REAL){
                dot(c,a,71,10,0xff0825ff);ring(c,a,71,7,2,0xff5693ff);
                triangleSmall(c,a,71,PAPER);
            }else{c.save();c.translate(a,70);c.scale(.26f,.26f);paw(c);c.restore();}
            bold(c,name,x+34,77,17,skin==GOM?ORANGE:PAPER,LEFT);
            if(skin!=GOM){
                for(int i=0;i<3;i++)bevel(c,r-77+25*i,60,r-53+25*i,82,SILVER,false);
                fill(c,r-72,75,r-62,78,BLACK);rim(c,r-47,65,r-34,77,BLACK,BLACK);
                fill(c,r-47,65,r-34,68,BLACK);
                line(c,r-20,66,r-10,76,2,BLACK);line(c,r-10,66,r-20,76,2,BLACK);
            }
        }
    }
    private void triangleSmall(Canvas c,int x,int y,int ink){
        triangleSmall(c,x,y,ink,1);
    }
    private void triangleSmall(Canvas c,int x,int y,int ink,int dir){
        for(int j=0;j<5;j++){
            int left=x+dir*(2*j-4);
            fill(c,left,y-5+j,left+2,y+5-j,ink);
        }
    }
    private void realLogo(Canvas c){
        c.save();c.scale(1,.52f);
        p.setShader(new android.graphics.RadialGradient(0,0,88,
                new int[]{0xff153cff,0xff000abc,0xff00003e,BLACK},new float[]{0,.59f,.86f,1},Shader.TileMode.CLAMP));
        dot(c,0,0,88,PAPER);p.setShader(null);
        dot(c,0,0,56,0xff030321);dot(c,0,0,52,BLACK);
        dot(c,-50,-26,6,0xff7694ff);dot(c,-51,-27,3,PAPER);c.restore();
        path.reset();path.moveTo(-1,22);path.lineTo(-10,41);path.lineTo(21,21);path.close();poly(c,BLACK);
        c.save();c.rotate(-7,0,0);bold(c,"real",0,10,32,PAPER,CENTER);c.restore();
    }
    private void paw(Canvas c){
        dot(c,0,10,28,ORANGE);dot(c,-27,-18,10,ORANGE);dot(c,-6,-32,10,ORANGE);
        dot(c,17,-29,10,ORANGE);dot(c,34,-11,9,ORANGE);dot(c,0,10,15,COAL);
    }
    int panelInk(){return skin==WINAMP||skin==GOM?WHITE:INK;}
    int accent(){return skin==JET?0xffffd369:skin==GOM?ORANGE:skin==MEDIA?0xff9bdaff:GREEN;}
    // Coordinates are shared by the touch router and the instrument artwork.
    int adjustY(){return skin==JET?125:transportY();}
    int transportY(){return skin==REAL?134:skin==JET?331:skin==GOM?432:409;}
    int transportX(){return skin==JET?524:skin==GOM?292:26;}
    int volumeX(){return skin==JET?545:skin==GOM?562:320;}
    int fallX(){return skin==JET?611:skin==GOM?692:474;}
    int switchesY(){return skin==JET?367:skin==GOM?432:transportY();}
    int switchesX(){return skin==JET?518:skin==GOM?40:631;}
    void control(Canvas c,int x,int y,int w,int h,boolean down){
        if(skin==REAL){
            bevel(c,x,y,x+w,y+h,down?0xff16355a:0xff366594,down);
        }else if(skin==GOM){
            fill(c,x,y,x+w,y+h,down?ORANGE:0xff383a3d);
            rim(c,x,y,x+w,y+h,0xff646568,BLACK);
        }else if(skin==WINAMP)metal(c,x,y,x+w,y+h,down);
        else bevel(c,x,y,x+w,y+h,down?0xffa0a0a0:skin==JET?0xffcccc99:CREAM,down);
    }
    int keyInk(boolean down){return skin==REAL||skin==WINAMP&&down||skin==GOM&&!down?PAPER:INK;}
    private void keyLabel(Canvas c,int x,int w,String name){
        control(c,x,299,w,26,false);
        bold(c,name,x+w/2+("RESET".equals(name)?0:5),317,12,keyInk(false),CENTER);
    }
    private static final int[] DESKTOP_TRANSPORT={1,2,3,0,4};
    int transportAction(int slot){return skin==REAL||skin==MEDIA?DESKTOP_TRANSPORT[slot]:slot;}
    void alternateTransport(Canvas c,int slot,boolean down){
        int i=transportAction(slot);
        int x=transportX()+20+40*slot,y=transportY(),ink=skin==GOM?ORANGE:skin==REAL?PAPER:BLACK;
        if(skin==REAL||skin==GOM){
            dot(c,x,y,17,0xff73737c);dot(c,x-1,y-1,16,0xffeeeef9);
            dot(c,x,y,15,0xff60606a);dot(c,x,y+2,13,down?0xff124996:0xff141424);
            if(!down){
                p.setShader(new android.graphics.LinearGradient(0,y-14,0,y+10,
                        new int[]{0xffececf5,0xff525268,0xff171724,BLACK},
                        new float[]{0,.32f,.72f,1},Shader.TileMode.CLAMP));
                dot(c,x,y,13,PAPER);p.setShader(null);
            }
            if(skin==REAL&&i==1)ink=0xff9bfd84;
        }else if(down&&skin!=JET)bevel(c,x-18,y-15,x+18,y+15,CREAM,true);
        else if(skin==MEDIA&&i!=1)ink=0xff575759;
        if(down){x++;y++;}
        if(skin==JET){
            if(down)fill(c,x-5,y+9,x+5,y+11,0xffcc0000);
            if(i==0||i==4){
                int d=i==0?-1:1;
                triangleSmall(c,x-d*3,y,BLACK,d);
                fill(c,x+d*4,y-5,x+d*4+2,y+5,BLACK);
            }else if(i==1)triangleSmall(c,x,y,BLACK);
            else if(i==2){fill(c,x-4,y-5,x-1,y+5,BLACK);fill(c,x+1,y-5,x+4,y+5,BLACK);}
            else fill(c,x-4,y-4,x+4,y+4,BLACK);
            return;
        }
        if(i==0||i==4){
            int dir=i==0?-1:1;
            triangle(c,x-dir*9,y,dir,ink);
            int a=x+dir*8;fill(c,a-1,y-8,a+2,y+8,ink);
        }else if(i==1)triangle(c,x-6,y,1,ink);
        else if(i==2){fill(c,x-6,y-7,x-2,y+7,ink);fill(c,x+2,y-7,x+6,y+7,ink);}
        else fill(c,x-6,y-6,x+6,y+6,ink);
    }
    private void adjusters(Canvas c){
        int y=adjustY();
        for(int i=0;i<2;i++){
            int x=i==0?volumeX():fallX();
            if(skin==JET){
                bevel(c,x-11,102,x+11,149,0xffeaeaea,true);
                fill(c,x-2,103,x+2,148,BLACK);
                for(int k=0;k<4;k++)fill(c,x-10,109+k*11,x+10,110+k*11,0xff4d4d4d);
                fill(c,x-3,152,x+2,155,0xff993333);
                if(i==1)text(c,"Decay",x,170,13,BLACK,CENTER,Typeface.DEFAULT);
            }else{
                if(i==1){
                    if(skin==GOM)bold(c,"DECAY",x+32,y+26,12,panelInk(),CENTER);
                    else bold(c,"Decay",x-16,y+5,14,panelInk(),RIGHT);
                }
                fill(c,x-5,y-5,x+69,y+5,skin==REAL?0xff8580a2:INK);
                rim(c,x-5,y-5,x+69,y+5,0xff555555,PAPER);
                for(int j=0;j<9;j++)fill(c,x+8*j,y-1,x+8*j+1,y+2,WHITE);
            }
            int a=switchesX()+i*66,b=switchesY();
            if(skin==JET){
                fill(c,a+3,b-2,a+10,b+3,0xff993300);
                text(c,i==0?"EQ":"PL",a+31,b+5,15,BLACK,CENTER,Typeface.DEFAULT);
            }else{
                control(c,a,b-14,60,29,false);
                bold(c,i==0?"EQ":"PL",a+30,b+6,15,keyInk(false),CENTER);
            }
        }
        if(skin!=JET)for(int i=0;i<5;i++)alternateTransport(c,i,false);
    }
    private void menuBar(Canvas c,int x,String[] words){
        for(String word:words){
            text(c,word,x,106,16,BLACK,LEFT,Typeface.DEFAULT);
            fill(c,x,108,x+9,109,BLACK);
            x+=Math.round(width(word,16,Typeface.DEFAULT))+27;
        }
    }
    // The reference's twelve horizontal samples, ordered from dark to light.
    // Each character indexes a colour. Repetitions preserve its share in that sample.
    private static final int[] GOLD_INK={
        0xffcccc99,0xffffcc99,0xffefd6c6,0xffccff99,0xffffff99,
        0xffffffcc,0xffccffcc,0xffcccc66,0xffffcc66,0xffada990,
        0xffcc9966,0xffcc9999,0xffccff66,0xff999966,0xff99cc66,
        0xff999933,0xff99cc33,0xffcc9933,0xffcccc33};
    private static final String[] GOLD_RAMP={
        "0000000000011111111222222222222223333444444444444444444444445555",
        "0000000000000000000011111111111111222222233364444444444444444455",
        "7000000000000000000000000000111111111111111222333444444444444445",
        "7777777000000000000000000000000000000081111111111111111233444444",
        "9777777777777770000000000000000000000000000008811111111111111344",
        "AAA999BB7777777777777777700000000000000000000000000811111111111C",
        "AAAAAAAA99999BB7777777777777777777700000000000000000000008111111",
        "DAAAAAAAAAAAAAA999999BBB7777777777777777777770000000000000000081",
        "DDDAAAAAAAAAAAAAAAAAAA9999999999BBE77777777777777777777770000000",
        "DDDDDDDDDDDAAAAAAAAAAAAAAAAAAAAA9999999999E777777777777777777700",
        "FDDDDDDDDDDDDDDDDDDAAAAAAAAAAAAAAAAAAAAAAAA9999GEE77777777777777",
        "FFFDDDDDDDDDDDDDDDDDDDDDDDDDDHHAAAAAAAAAAAAAAAAAAAAAAGI777777777"};

    private void jetGold(Canvas c,int[] rails){
        // Print at final pixel density. Resizing a dithered texture doubles some rows and drops others.
        final int w=256;
        int h=0;
        for(int i=1;i<rails.length;i++)h=Math.max(h,rails[i]-rails[i-1]);
        android.graphics.Bitmap tile=opaqueBitmap(w,h);
        int[] row=new int[w],grain=new int[w+1];
        int seed=829;
        for(int i=1;i<rails.length;i++){
            int height=rails[i]-rails[i-1];
            for(int y=0;y<height;y++){
                int band=256*GOLD_RAMP.length*y/height;
                grain[w]=grain[0];
                int left=grain[w-1];
                for(int x=0;x<w;x++){
                    seed=1664525*seed+1013904223;
                    // The fine flecks run diagonally, with contrast between neighbouring rows.
                    int n=(grain[x+1]*16+(seed>>24)*7)/32;
                    int rank=32+n-(left+grain[x])/5;
                    grain[x]=left=n;
                    int k=(band+((seed>>>12)&255)-128)>>8;
                    String ramp=GOLD_RAMP[Math.min(GOLD_RAMP.length-1,Math.max(0,k))];
                    row[x]=GOLD_INK[Character.digit(ramp.charAt(Math.min(63,Math.max(0,rank))),20)];
                }
                tile.setPixels(row,0,w,0,y,w,1);
            }
            for(int x=0;x<800;x+=w)blit(c,tile,0,0,w,height,x,rails[i-1],x+w,rails[i]);
        }
        recycle(tile);
    }
    private void jetRack(Canvas c){
        int[] rails={52,JET_HEADER_END,178,306,391,480};
        jetGold(c,rails);
        for(int i=1;i<rails.length;i++){
            int y=rails[i-1],b=rails[i];
            rim(c,0,y,800,b,BLACK,BLACK);
            rim(c,1,y+1,799,b-1,0xffc0c0c0,0xff404040);
            fill(c,12,y+10,21,y+16,0xffa42b00);fill(c,13,y+11,20,y+15,0xffff3500);
            if(i>1){rim(c,12,y+25,21,y+32,BLACK,PAPER);fill(c,15,y+27,18,y+29,INK);}
        }
        caption(c,8,800,"Jet-Audio");
        well(c,48,98,501,172);
        for(int x=54;x<444;x+=4)for(int y=103;y<141;y+=3)fill(c,x,y,x+1,y+1,0xff3f3f3f);
        String[] bands={"31","63","125","250","500","1K","2K","4K","8K","16K"};
        for(int i=0;i<10;i++)mono(c,bands[i],73+39*i,152,10,0xffacacac,CENTER);
        String[] modes={"ROOM","HALL","STAGE","STEREO","USER"};
        for(int i=0;i<modes.length;i++){
            int y=101+14*i;
            round(c,452,y,496,y+12,4,0xffcccc66);
            fill(c,456,y,491,y+1,0xffffff94);
            bold(c,modes[i],474,y+10,9,BLACK,CENTER);
        }
        text(c,"software",24,151,9,BLACK,CENTER,Typeface.DEFAULT);
        bold(c,"D S P",24,166,14,BLACK,CENTER);
        well(c,665,102,774,121);
        text(c,"Timer",719,137,12,BLACK,CENTER,Typeface.DEFAULT);
        well(c,665,142,774,159);
        text(c,"FX",719,173,12,BLACK,CENTER,Typeface.DEFAULT);
        for(int i=0;i<2;i++){
            int y=109+i*40;
            for(int j=0;j<4;j++){
                fill(c,782-j,y-5+j,783+j,y-4+j,BLACK);
                fill(c,782-j,y+7-j,783+j,y+8-j,BLACK);
            }
        }
        for(int i=0;i<10;i++){
            int x=61+47*i;
            fill(c,x-13,201,x+14,275,0xffeaeaea);
            rim(c,x-13,201,x+14,275,0xff4d4d4d,0xff4d4d4d);
            fill(c,x-12,202,x-10,274,0xff969696);
            fill(c,x-3,202,x+3,274,0xff1c1c1c);
            for(int y=209;y<275;y+=12){
                fill(c,x-10,y,x+13,y+1,0xff4d4d4d);
                fill(c,x-10,y+1,x+13,y+2,PAPER);
            }
            bevel(c,x-21,278,x+21,299,0xffb2b2b2,true);
            fill(c,x-18,280,x+18,282,PAPER);
            fill(c,x-18,295,x+18,297,0xff8a8a8a);
            fill(c,x-25,287,x-22,290,0xffdc1907);
        }
        well(c,512,195,779,228);
        well(c,48,314,501,382);well(c,48,399,501,472);
        for(int j=0;j<2;j++){
            int y=325+j*85;
            dot(c,24,y+40,17,BLACK);dot(c,24,y+40,16,0xffc8c8c8);
            for(int k=0;k<8;k++)line(c,24,365+85*j,px(24,14,k*45+15),py(365+85*j,14,k*45+15),3,
                    k%3==0?0xff55b6cb:k%3==1?PAPER:0xffb486c7);
            dot(c,24,y+40,5,0xff666666);dot(c,24,y+40,3,0xfff4ca64);
            bold(c,j==0?"♫":"♪",17,y+33,17,BLACK,CENTER);
            if(j!=0)continue;
            for(int k=0;k<15;k++){
                int x=356+(k%5)*16,b=y+15*(k/5);
                rim(c,x,b,x+15,b+14,0xff939393,0xff393939);
                mono(c,String.valueOf(k+1),x+7,b+11,10,0xff8a8a8a,CENTER);
            }
            for(int k=0;k<2;k++){
                int b=y+k*23;
                rim(c,439,b,495,b+20,STEEL,HI);
                bold(c,k==0?"REPEAT":"NORMAL",467,b+14,10,STEEL,CENTER);
            }
        }
        fill(c,305,318,344,330,0xff940500);bold(c,"EFFECT",324,328,9,PAPER,CENTER);
        bold(c,"MP3",780,371,24,BLACK,RIGHT);
        bold(c,"stereo",706,359,11,BLACK,CENTER);
        bold(c,"audio",706,371,12,BLACK,CENTER);
        fill(c,681,374,780,376,BLACK);
        mono(c,"E N A B L E D",730,386,11,BLACK,CENTER);
        bold(c,"PLAY LIST",516,420,18,BLACK,LEFT);
        mono(c,"D I G I T A L",780,418,13,INK,RIGHT);
    }
    void jetKeys(Canvas c,String first,String second,String third,String label){
        keyJet(c,513,240,67,first);keyJet(c,587,240,76,second);keyJet(c,688,240,89,third);
        bold(c,label,646,292,14,BLACK,CENTER);
    }
    private void keyJet(Canvas c,int x,int y,int w,String label){
        fill(c,x+4,y+11,x+13,y+17,0xff993300);
        text(c,label,x+w/2+6,y+19,14,BLACK,CENTER,Typeface.DEFAULT);
    }
    private void realWindow(Canvas c){
        bevel(c,0,52,800,480,SILVER,false);
        caption(c,5,795,"RealPlayer 8");
        menuBar(c,18,new String[]{"File","View","Play","Channels","Radio","Favorites","Help"});
        for(int y:new int[]{112,155,189,404,445}){
            fill(c,7,y,793,y+1,PAPER);fill(c,7,y+1,793,y+2,0xff838383);
        }
        for(int x:new int[]{12,235,588}){
            fill(c,x,118,x+2,151,PAPER);fill(c,x+2,118,x+4,151,0xff818181);
        }
        bold(c,"Location",24,178,15,BLACK,LEFT);
        bevel(c,110,160,788,186,PAPER,true);bevel(c,760,162,786,184,SILVER,false);
        for(int i=0;i<6;i++)fill(c,767+i,171+i,778-i,172+i,BLACK);
        bevel(c,10,194,348,401,SILVER,false);
        c.save();c.translate(36,297);c.rotate(-90);
        bold(c,"My Channels",1,1,17,0xff747474,CENTER);bold(c,"My Channels",0,0,17,PAPER,CENTER);c.restore();
        bevel(c,48,198,345,398,BLACK,true);
        bevel(c,356,194,790,401,BLACK,true);
        c.save();c.translate(573,265);c.scale(1.5f,1.5f);realLogo(c);c.restore();
        bold(c,"RealPlayer",573,355,38,PAPER,CENTER);
        String[] links={"Radio Tuner","Guide","Search","Message"};
        for(int k=0;k<4;k++){
            int x=k==0?26:163+98*(k-1);
            dot(c,x,426,10,0xff0000b4);dot(c,x-2,424,7,0xff1385ff);
            triangleSmall(c,x,425,PAPER);bold(c,links[k],x+16,432,14,INK,LEFT);
        }
        bevel(c,10,449,790,475,BLACK,true);
    }
    private void mediaWindow(Canvas c){
        fill(c,0,52,800,480,0xff008282);
        bevel(c,17,55,783,476,CREAM,false);
        caption(c,22,778,"Windows Media Player");
        menuBar(c,30,new String[]{"File","View","Play","Navigate","Favorites","Help"});
        fill(c,25,114,775,365,BLACK);
        bevel(c,31,376,768,384,0xffc5c1b9,true);
        for(int x:new int[]{241,572}){
            fill(c,x,398,x+2,422,0xff878787);fill(c,x+2,398,x+4,422,PAPER);
        }
        bevel(c,25,433,775,469,BLACK,true);
    }
    private void gomWindow(Canvas c){
        fill(c,0,52,800,480,COAL);caption(c,3,797,"GOM Player");
        fill(c,5,88,795,352,BLACK);
        gradient(c,4,387,796,478,0xff454649,0xff18191c);
        rim(c,3,386,797,479,0xff676769,BLACK);
        round(c,273,401,507,463,30,BLACK);
        round(c,276,404,504,460,28,0xff353638);
        fill(c,24,394,776,400,BLACK);
    }
    void printAlternative(Canvas c){
        if(skin==JET)jetRack(c);
        else if(skin==REAL)realWindow(c);
        else if(skin==MEDIA)mediaWindow(c);
        else gomWindow(c);
        adjusters(c);
    }
    int dockTop(){return skin==JET?94:skin==REAL?194:skin==MEDIA?114:88;}
    int dockEnd(){return skin==JET?304:skin==REAL?401:skin==MEDIA?365:352;}
    int mixerY(){return (dockTop()+dockEnd())/2-385;}
    void drawPanel(Canvas c,boolean equalizer){
        int l=skin==MEDIA?25:skin==REAL?10:5;
        int top=dockTop(),bottom=dockEnd();
        int base=skin==GOM?COAL:skin==MEDIA?CREAM:SILVER;
        fill(c,l,top,800-l,bottom,base);
        if(!equalizer){
            bevel(c,l,top,800-l,bottom,skin==MEDIA?PAPER:BLACK,true);
            return;
        }
        c.save();c.translate(15,mixerY());
        keyLabel(c,14,59,"ON");keyLabel(c,77,62,"FLAT");keyLabel(c,390,78,"PRESETS");
        well(c,149,297,379,327);
        for(int k=0;k<10;k++){
            int x=sliderX(k);
            bevel(c,x-5,334,x+5,436,0xff47474b,true);
            fill(c,x-2,336,x+2,434,skin==GOM?ORANGE:BLACK);
            well(c,x-21,439,x+21,458);
        }
        c.restore();
    }
}
