package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Moving parts of the panels drawn by apps/dashboard/art/deck-panels.cjs.
 * Coordinates include the 52 px dashboard header. No transport state belongs to a skin. */
abstract class SpectroFace extends ClusterKit {
    static final int A7=1,K65=2,K85=3,D4=4,SONY=5,YAMAHA=6;
    final float[] db=new float[2];
    final Paint coverPaint=new Paint(Paint.FILTER_BITMAP_FLAG);
    boolean coverLoading;
    private static final int PREV=0,PLAY=1,NEXT=2,STOP=3,PAUSE=4,REC=5;
    private static final int GREEN=0xff89ff42,AMBER=0xffffc776,ICE=0xffd0fcff;

    private static final class Key {
        final int id,x,y,w,h;
        Key(int id,int x,int y,int w,int h){this.id=id;this.x=x;this.y=y;this.w=w;this.h=h;}
    }
    private static Key[] row(int x,int y,int pitch,int height,int... order){
        Key[] keys=new Key[order.length];
        for(int i=0;i<order.length;i++)keys[i]=new Key(order[i],x+i*pitch,y,pitch,height);
        return keys;
    }
    static final class Face {
        final int id,x,y,w,h,shellWidth;
        final String model;
        final Key[] keys;
        final int[] hz;
        Face(int id,String model,int x,int y,int w,int h,int shellWidth,Key[] keys,int... hz){
            this.id=id;this.model=model;this.x=x;this.y=y;this.w=w;this.h=h;
            this.shellWidth=shellWidth;this.keys=keys;this.hz=hz;
        }
        int keyAt(float x,float y){
            for(Key k:keys)if(k.id!=REC&&Math.abs(x-k.x)<k.w*.5f&&Math.abs(y-k.y)<k.h*.5f)return k.id;
            return -1;
        }
    }
    // Window and cassette are separate. The door hides part of a full-size, undistorted
    // tape. The touch areas extend vertically to include the engraved key legends.
    private static final Face[] FACES={null,
        new Face(A7,"KD-A7",497,149,194,125,238,row(498,327,32,46,PREV,NEXT,PLAY,STOP,REC,PAUSE),
                40,150,400,1000,2400,6000,12500),
        new Face(K65,"KD-65",530,139,188,92,251,row(518,321,42,64,STOP,PREV,REC,PLAY,NEXT,PAUSE),
                100,300,1000,3000,10000),
        new Face(K85,"KD-85",484,131,201,117,248,row(485,330,40,60,PREV,NEXT,PLAY,STOP,REC,PAUSE),
                100,300,1000,3000,10000),
        new Face(D4,"KD-D4",459,140,191,127,233,new Key[]{
                new Key(PREV,707,140,36,40),new Key(NEXT,744,140,36,40),
                new Key(PLAY,734,184,94,40),new Key(STOP,734,226,94,40),
                new Key(REC,734,268,94,40),new Key(PAUSE,707,310,36,42)},
                63,250,1000,4000,12500),
        new Face(SONY,"TC-RX80ES",109,134,185,108,214,new Key[]{
                new Key(PREV,596,121,53,35),new Key(NEXT,650,121,53,35),
                new Key(PLAY,623,165,107,52),new Key(STOP,602,216,65,46),
                new Key(PAUSE,656,216,41,46),new Key(REC,654,262,39,37)},
                100,300,1000,3000,10000),
        // The A bay retains its combined REC/PAUSE key. Only PAUSE is routed.
        new Face(YAMAHA,"KX-W602",177,141,227,98,287,new Key[]{
                new Key(PREV,504,227,55,44),new Key(PLAY,568,227,69,44),
                new Key(NEXT,631,227,56,44),new Key(PAUSE,504,272,55,44),
                new Key(STOP,568,272,69,44)})
    };
    static final int FACE_COUNT=FACES.length;
    Face face;
    AmpSpectrum.Bank bank;
    private Shader glass,shade;
    private Columns columns;
    final void selectFace(int id){
        ticks=null;columns=null;meterLines=null;
        face=FACES[id];bank=face==null||face.hz.length==0?null:new AmpSpectrum.Bank(face.hz);
        if(face==null){shade=glass=null;return;}
        int x=face.x,y=face.y;
        glass=new LinearGradient(x,y,x+face.w*.47f,y+face.h,
            new int[]{0x15191b27,0x27effaff,0x02000000,0x11000000,0x26e2d9c7},
            new float[]{0,.30f,.305f,.94f,1},Shader.TileMode.CLAMP);
        shade=new LinearGradient(x,y,x,y+face.h,
            new int[]{0xde070606,0x31060606,0x0c050505,0x19090604,0xa40c0906},
            new float[]{0,.16f,.55f,.88f,1},Shader.TileMode.CLAMP);
        switch(id){
            case A7:
                ticks=travelScale(80,45.7f,432.3f,5,-1.3f,3.5f);
                columns=new Columns(222,15,4,12,0xff4df5ff,0xff4df5ff,258,276,294,312,330,348,366,389);break;
            case K65:columns=new Columns(227,20,5,4,0xffff419d,0xffff419d,283,309,335,361,387);break;
            case K85:columns=new Columns(222,18,5,4,0xffff1839,0xffff1839,289,318,347,376,405);break;
            case D4:
                ticks=travelScale(46,153,432.5f,8,6,0);
                columns=new Columns(204,16,4,15,0xff5cecff,0xffff6044,101,122,143,164,185,212,230,248);break;
            case SONY:
                ticks=travelScale(54,147,435.2f,7.1f,5.4f,0);
                columns=new Columns(246,23,4.7f,13,ICE,0xffff9e4e,401,419,437,455,473,507,528);break;
            case YAMAHA:
                ticks=travelScale(57,496,436,4.66f,3.5f,0);
                meterLines=new float[][]{travelScale(52,531.5f,155,4.5f,0,7),travelScale(52,531.5f,181,4.5f,0,7)};
                break;
        }
    }
    // The pocket crops both margins of the standard shell. Use stock markings in the
    // visible area, and reserve the full track and artist for the instrument panel.
    final void stockLabel(Canvas c,boolean sideB,TapePalette palette){
        boolean pale=face.id==A7||face.id==K65;
        int paper=pale?0xffe7ddc9:face.id==D4?0xff192847:0xff252426;
        int ink=pale?0xff2b281e:0xfff8efda;
        int accent=face.id==D4?0xff539ef4:face.id==K85?0xffd4b682:0xffff712e;
        if(palette==null){
            round(c,56,89,491,272,18,paper);
            fill(c,56,158,491,236,pale?0xffa49f90:0xff161616);
            fill(c,56,152,491,158,accent);
            for(int x=166;x<=380;x+=214){
                dot(c,x,199,35,0xff121313);
                dot(c,x,199,31,face.id==D4?0xffedc256:0xffd9d4bc);
                ring(c,x,199,30,1.5f,0xff655953);
            }
        }else{ink=palette.ink;accent=palette.accent;}
        bold(c,sideB?"B":"A",106,143,31,ink,Paint.Align.LEFT);
        bold(c,"TYPE II   •   HIGH BIAS",151,139,14,ink,Paint.Align.LEFT);
        bold(c,"C 60",433,143,24,ink,Paint.Align.RIGHT);
        fill(c,110,247,122,260,accent);fill(c,126,247,138,260,accent);
        bold(c,"STEREO CASSETTE",149,259,14,ink,Paint.Align.LEFT);
        bold(c,"70 µs",433,259,14,ink,Paint.Align.RIGHT);
    }
    final void cover(Canvas c){
        int x=face.x,y=face.y,r=x+face.w,b=y+face.h;
        fill(c,x,y,r,b,face.id==YAMAHA?0x8b0c0a09:face.id==K85?0x6418100a:face.id==SONY?0x55120f15:face.id==K65?0x5219130e:0x40151313);
        p.setShader(shade);fill(c,x,y,r,b,-1);p.setShader(glass);fill(c,x,y,r,b,-1);p.setShader(null);
        outline(c,x,y,r,b,0,2,0x7a0a0908);
    }
    // The A7 pivots sit well below the horizontal VU strips. The two early decks
    // read in opposite directions, with the pivots behind the outside walls.
    private void needle(Canvas c,int x,int sign,float level){
        boolean horizontal=sign==0;
        float cx=horizontal?x:x-95*sign,cy=horizontal?266:181;
        float angle=horizontal?53*(level-.5f):sign*(115-50*level);
        float tip=horizontal?112:109;
        float tx=px(cx,tip,angle),ty=py(cy,tip,angle);
        c.save();
        if(horizontal)c.clipRect(x-47,152,x+47,239);
        else c.clipRect(x-30,118,x+30,244);
        line(c,cx+1,cy+1,tx+1,ty+1,2.5f,0x65090605);
        line(c,cx,cy,tx,ty,1.4f,face.id==K85?0xff231612:0xffffefca);
        c.restore();
    }
    private final class Columns {
        final int base,n,width,cold,hot;
        final float pitch;
        final int[] centers;
        final float[][] segments;
        Columns(int base,int rows,float pitch,int width,int cold,int hot,int... centers){
            this.base=base;this.n=rows;this.pitch=pitch;this.width=width;
            this.cold=cold;this.hot=hot;this.centers=centers;
            segments=new float[centers.length][rows*4];
            for(int i=0;i<centers.length;i++){
                float[] pts=segments[i];
                float half=face.id==SONY&&i>=5?8:width*.5f;
                for(int j=0;j<rows;j++){
                    pts[j*4]=centers[i]-half;pts[j*4+2]=centers[i]+half;
                    pts[j*4+1]=pts[j*4+3]=base-j*pitch;
                }
            }
        }
        void show(Canvas c,float rms,float peak){
            float total=0;
            for(float v:bank.levels)total=Math.max(total,v);
            for(int j=0;j<centers.length;j++){
                float level;
                if(j<bank.levels.length)level=bank.levels[j];
                else if(face.id==A7||face.id==D4&&j==6)level=total;
                else level=j==5?rms:peak;
                if(level<=0)continue;
                float x=centers[j],top=base-n*pitch*level;
                int rgb=cold&0xffffff;
                if(face.id==K65||face.id==K85){
                    fill(c,x-4,top,x+4,base,0x29000000|rgb);
                    fill(c,x-2,top,x+2,base,cold);
                    fill(c,x-1,top,x+1,base,0x6bffffff);
                    continue;
                }
                int count=Math.round(level*n);
                if(count==0)continue;
                int split=face.id==D4?13:face.id==SONY&&j>=5?16:n;
                fill(c,x-width*.5f-1,top,x+width*.5f+1,base+2,0x1c000000|rgb);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(pitch-1.45f);
                p.setColor(cold);c.drawLines(segments[j],0,Math.min(count,split)*4,p);
                if(count>split){p.setColor(hot);c.drawLines(segments[j],split*4,(count-split)*4,p);}
                p.setStyle(Paint.Style.FILL);
            }
        }
    }
    private void lit(Canvas c,float x,float y,int color){
        dot(c,x,y,8,0x23000000|(color&0xffffff));dot(c,x,y,4,0x59000000|(color&0xffffff));dot(c,x,y,2.4f,color);
    }
    private void playArrow(Canvas c,float x,float y,boolean reverse,int color,float size){
        int d=reverse?-1:1;
        path.reset();path.moveTo(x-size*.8f*d,y-size);path.lineTo(x+size*d,y);path.lineTo(x-size*.8f*d,y+size);path.close();poly(c,color);
    }
    private void keys(Canvas c,int latched,int touch,boolean reverse){
        for(Key k:face.keys){
            if(k.id!=latched&&k.id!=touch)continue;
            int x=k.x,y=k.y;
            if(face.id==K65){
                // A latched piano key tips down out of the bank.
                fill(c,x-20,313,x+20,343,0xa0000000);
                fill(c,x-18,329,x+18,349,0xff89857e);
                fill(c,x-18,341,x+18,348,0xffcfccc4);
                fill(c,x-18,341,x+18,342,0xffefede5);
            }else if(face.id==K85){
                lit(c,x-9,307,GREEN);
                if(k.id==touch)dot(c,x,338,15,0x4a060404);
            }else if(face.id==A7){
                fill(c,x-13,325,x+13,338,0x59000000);
                if(k.id==PLAY)playArrow(c,x,332,false,GREEN,4);
                else fill(c,x-3,330,x+3,334,GREEN);
            }else if(face.id==D4){
                if(k.id==PLAY){fill(c,766,176,778,180,GREEN);lit(c,772,178,GREEN);}
                else fill(c,x-13,y-6,x+13,y+6,0x59000000);
            }else if(face.id==YAMAHA){
                if(k.id==touch)fill(c,x-k.w*.45f,y-20,x+k.w*.45f,y+19,0x63040302);
                fill(c,x-10,y+10,x+10,y+12,AMBER);
            }else{
                if(k.id==PLAY)playArrow(c,reverse?596:650,165,reverse,GREEN,6.7f);
                else fill(c,x-k.w*.44f,y-10,x+k.w*.44f,y+10,0x55aaaaaa);
            }
        }
    }
    private void clock(Canvas c,long pos,String elapsed){
        if(face.id==YAMAHA){
            int n=pos<0?-1:(int)(pos/1000%1000);
            segGlow=1;
            for(int i=0;i<3;i++){
                seg7(c,pos<0?"-":DIGITS[n%10],644-i*15,125,20,0xffff6148,0xff361817,true);
                n/=10;
            }
            segGlow=0;
        }else if(face.id==SONY||face.id==D4){
            float height=Math.min(16,52/(elapsed.length()*.67f-.65f));
            segGlow=1;seg7(c,elapsed,face.id==SONY?334:291,(face.id==SONY?148:181)-height/2,
                    height,face.id==SONY?ICE:0xff5fedff,0xff1e2830,true);segGlow=0;
        }else{
            int cx=face.id==A7?742:face.id==K65?440:751,cy=face.id==A7?205:face.id==K65?160:176;
            int seconds=pos<0?-1:(int)((pos/1000)%1000);
            for(int i=1;i>=-1;i--){
                if(pos>=0)mono(c,DIGITS[(seconds+1)%10],cx+i*13,cy-6,8,0xff5f5c5a,Paint.Align.CENTER);
                mono(c,pos<0?"-":DIGITS[seconds%10],cx+i*13,cy+4.5f,13,0xffeeeade,Paint.Align.CENTER);
                seconds/=10;
            }
        }
    }
    private static final String[] DIGITS={"0","1","2","3","4","5","6","7","8","9"};

    // The fixed glass, scales and counter wheels are part of the selected plate.
    // Precompute tick positions on a skin change so a frame needs a single stroke batch.
    // Yamaha has two horizontal level meters. Both use the same dB scale,
    // with four LED segments between adjacent printed marks.
    private static final int[] LEVEL_DB={-36,-30,-24,-18,-15,-12,-10,-8,-6,-4,-3,-2,-1,0};
    private float[][] meterLines;
    private void levelLine(Canvas c,int row,float value){
        if(Float.isNaN(value)||value<=LEVEL_DB[0])return;
        int lit=52;
        for(int i=1;i<LEVEL_DB.length;i++){
            if(value<=LEVEL_DB[i]){
                float fraction=(value-LEVEL_DB[i-1])/(LEVEL_DB[i]-LEVEL_DB[i-1]);
                lit=4*(i-1)+Math.round(4*fraction);
                break;
            }
        }
        if(lit==0)return;
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);
        p.setColor(0xffffad52);c.drawLines(meterLines[row],0,4*Math.min(32,lit),p);
        if(lit>32){p.setColor(0xffff5037);c.drawLines(meterLines[row],128,4*(lit-32),p);}
        p.setStyle(Paint.Style.FILL);
    }
    private float[] ticks;
    private static float[] travelScale(int n,float x,float y,float step,float width,float slant){
        float[] pts=new float[n*4];
        for(int i=0;i<n;i++){
            pts[4*i]=x+step*i;pts[4*i+1]=y;
            pts[4*i+2]=pts[4*i]+width;pts[4*i+3]=y+slant;
        }
        return pts;
    }
    private void travel(Canvas c,float progress,int color,float weight){
        if(progress<=0)return;
        int n=Math.round(progress*(ticks.length/4));
        if(n==0)return;
        p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(weight);
        c.drawLines(ticks,0,n*4,p);p.setStyle(Paint.Style.FILL);
    }
    private void programText(Canvas c,String title,String artist,int x,int end,int y,int fg,int sub){
        // The caption describes the current media snapshot. Never use the outgoing
        // cassette print or a pending decoder image as its cover. Keep all four edges.
        Bitmap cover=artwork;
        if(!coverLoading&&cover!=null&&!cover.isRecycled()&&music!=null&&!music.title.isEmpty()&&!music.artworkDefault){
            int size=face.id==YAMAHA?56:face.id==SONY?44:41;
            int l=x-6,t=y-(face.id==YAMAHA?24:19);
            float ratio=size/(float)Math.max(cover.getWidth(),cover.getHeight());
            float w=cover.getWidth()*ratio,h=cover.getHeight()*ratio;
            float left=l+(size-w)*.5f,top=t+(size-h)*.5f;
            fill(c,l-1,t-1,l+size+1,t+size+1,0xff11100e);
            r.set(left,top,left+w,top+h);
            c.drawBitmap(cover,null,r,coverPaint);
            outline(c,l-1,t-1,l+size+1,t+size+1,0,1,face.id==K65||face.id==K85?0xff816b52:0xff514c41);
            x=l+size+11;
        }
        boolean two=!artist.isEmpty();
        marquee(c,title,x,two?y:y+9,end-x,21,fg,Typeface.DEFAULT_BOLD,40);
        if(two)marquee(c,artist,x,y+19,end-x,15,sub,Typeface.DEFAULT,40);
    }
    private void displayTime(Canvas c,String time,int x,int y,int maxWidth,int color){
        float height=Math.min(26,maxWidth/(time.length()*.67f-.65f));
        float span=(time.length()*.67f-.84f)*height+1.6f*Math.max(2,height*.115f);
        segGlow=1;
        seg7(c,time,x-span*.5f,y-height*.5f,height,color,0xff1b272a,true);
        segGlow=0;
    }
    private static final int[] WHEELS={-48,-20,20,48};
    private void wheelTime(Canvas c,String time,int x,int color){
        if(time.length()!=5){
            // More than 99 minutes: use the whole opening instead of wrapping to zero.
            fill(c,x-66,407,x+66,443,0xff141414);
            float size=Math.min(23,23*124/Math.max(1,width(time,23,Typeface.MONOSPACE)));
            mono(c,time,x,425+size*.34f,size,color,Paint.Align.CENTER);
            return;
        }
        for(int i=0;i<4;i++){
            int d=time.charAt(i<2?i:i+1)-'0';
            mono(c,d>=0&&d<10?DIGITS[d]:"-",x+WHEELS[i],434,24,color,Paint.Align.CENTER);
        }
    }
    private void program(Canvas c,DeckMotion motion,String elapsed,int latched,boolean has){
        String title=has?(music.title.isEmpty()?music.source:music.title):t("재생 중인 곡 없음");
        String artist=has?music.artist:"";
        String state=motion.playing?"PLAY":latched==PAUSE?"PAUSE":"STOP";
        String side=motion.sideB?"SIDE B":"SIDE A";
        int lamp=motion.playing?GREEN:latched==PAUSE?AMBER:0xffec6250;
        float progress=has&&music.hasProgress()?music.progress():-1;
        switch(face.id){
            case A7:
                programText(c,title,artist,44,445,406,0xff87ffff,0xffc2e5d9);
                travel(c,progress,0xffcbe56f,3.4f);
                fill(c,493,404,506,408,lamp);
                bold(c,state,544,411,14,0xff201e19,Paint.Align.CENTER);
                bold(c,side,533,436,14,0xff24231c,Paint.Align.CENTER);
                displayTime(c,elapsed,684,418,134,0xff59f5ff);
                break;
            case K65:
                bold(c,motion.sideB?"B":"A",59,434,27,0xffa5ffda,Paint.Align.CENTER);
                programText(c,title,artist,98,448,417,0xff1d302d,0xff384e44);
                lit(c,507,404,lamp);
                bold(c,state,556,410,15,0xff24221c,Paint.Align.CENTER);
                if(progress>0){
                    fill(c,491,421,491+113*progress,428,0xffeb277d);
                    fill(c,491,423,491+113*progress,425,0xffff95bc);
                }
                wheelTime(c,elapsed,704,0xfff5f0d9);
                break;
            case K85:
                wheelTime(c,elapsed,106,0xffffd396);
                programText(c,title,artist,217,595,411,0xff3c2110,0xff613823);
                if(progress>=0){
                    float needle=216+380*progress;
                    line(c,needle,435,needle,446,2.2f,0xffbf2816);
                }
                lit(c,657,415,motion.sideB?AMBER:0xffff5944);
                lit(c,738,415,lamp);
                bold(c,side,657,442,14,0xff252019,Paint.Align.CENTER);
                bold(c,state,738,442,14,0xff252019,Paint.Align.CENTER);
                break;
            case D4:
                if(motion.playing)playArrow(c,54,411,motion.sideB,lamp,7);
                else if(latched==PAUSE){fill(c,48,405,52,417,lamp);fill(c,56,405,60,417,lamp);}
                else fill(c,49,406,59,416,lamp);
                bold(c,state,94,417,15,0xff79ebff,Paint.Align.CENTER);
                programText(c,title,artist,154,517,405,0xff81ecff,0xffd3f7ff);
                travel(c,progress,0xff4adcff,3);
                displayTime(c,elapsed,602,411,120,0xff67ebff);
                playArrow(c,motion.sideB?709:756,412,motion.sideB,0xffaeff56,4.4f);
                bold(c,side,732,440,14,0xff1d2229,Paint.Align.CENTER);
                break;
            case SONY:
                playArrow(c,motion.sideB?52:100,410,motion.sideB,AMBER,7);
                bold(c,side,76,434,14,AMBER,Paint.Align.CENTER);
                programText(c,title,artist,148,531,408,ICE,0xffadcbd4);
                travel(c,progress,0xffffa256,2.35f);
                displayTime(c,elapsed,611,417,108,ICE);
                bold(c,state,738,391,12,lamp,Paint.Align.CENTER);
                break;
            case YAMAHA:
                programText(c,title,artist,39,454,409,0xffffc57d,0xffffe1bf);
                playArrow(c,502,137,motion.sideB,AMBER,5.3f);
                playArrow(c,751,137,motion.sideB,AMBER,5.3f);
                if(motion.playing){
                    float dir=motion.sideB?-1:1;
                    path.reset();path.moveTo(290+dir*4,279);path.lineTo(290+dir*40,283.5f);
                    path.lineTo(290+dir*4,288);path.close();poly(c,AMBER);
                }
                bold(c,side,551,400,14,AMBER,Paint.Align.CENTER);
                bold(c,state,551,422,16,0xffff7559,Paint.Align.CENTER);
                displayTime(c,elapsed,692,414,119,0xffff624d);
                travel(c,progress,0xffffac4e,4);
                break;
        }
    }

    final void indicators(Canvas c,DeckMotion motion,boolean signal,long pos,String elapsed,int latched,int touch,boolean has){
        cover(c);
        float rms=motion.playing?motion.rms.value():0,peak=motion.playing?motion.peak.value():0;
        if(face.id==A7){needle(c,82,0,rms);needle(c,182,0,peak);}
        if(face.id==K65||face.id==K85){needle(c,125,1,rms);needle(c,222,-1,peak);}
        if(face.id==SONY)playArrow(c,358,205,motion.sideB,motion.playing?AMBER:0xff4b3d27,6);
        if(signal&&motion.playing){
            if(face.id==YAMAHA){levelLine(c,0,db[0]);levelLine(c,1,db[1]);}
            else columns.show(c,rms,peak);
        }
        keys(c,latched,touch,motion.sideB);
        clock(c,pos,elapsed);
        program(c,motion,elapsed,latched,has);
    }
}
