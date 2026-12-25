package com.veloster.vehicle;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import java.io.IOException;
import java.io.InputStream;

/** The faceplate, light guides and unlit display are baked once per selection.
 * Coordinates are in the 800 x 428 artwork, below the dashboard tabs. */
abstract class CarAudioFace extends ClusterKit {
    static final int SILVER=0,PIONEER=1,ALPINE=2,KENWOOD=3,MCINTOSH=4,BREMEN=5;
    static final Paint.Align C=Paint.Align.CENTER,L=Paint.Align.LEFT,R=Paint.Align.RIGHT;
    static final int WHITE=0xfff6fbff,BLACK=0xff050608,LCD=0xff031d36;
    static final Typeface LED=Typeface.create(Typeface.MONOSPACE,Typeface.BOLD);
    static final int[] COLORS={0,0xff72eaff,0xffffaf4b,0xffff6689,0xff6effa9};
    private static final String[] NUMBERS={"1","2","3","4","5","6"};
    private static final String[] MARKS={"-50","-40","-30","-20","-10","0"};
    private static final String[] TRANSPORT={"|<<",">/II",">>|"};

    static final class Key {
        final int x,y,w,h;
        Key(int cx,int cy,int halfWidth,int halfHeight){x=cx;y=cy;w=halfWidth;h=halfHeight;}
        boolean hit(float tx,float ty){return Math.abs(tx-x)<=w&&Math.abs(ty-y)<=h;}
    }
    static final class Deck {
        final String name;
        final int phosphor,lamp;
        final Key window,display,illum;
        final Key[] transport,presets=new Key[6];
        Deck(String name,Key window,int phosphor,int lamp,
             Key display,Key illum,Key prev,Key play,Key next,int keyY,int keyWidth,int... keyX){
            this.name=name;this.window=window;this.phosphor=phosphor;this.lamp=lamp;
            this.display=display;this.illum=illum;
            transport=new Key[]{prev,play,next};
            for(int i=0;i<6;i++)presets[i]=new Key(keyX[i],keyY,keyWidth,19);
        }
        boolean analyzer(float tx,float ty){
            return window.hit(tx,ty)||(this==DECKS[MCINTOSH]&&window.hit(800-tx,ty));
        }
    }
    static final Deck[] DECKS={
        new Deck("night",new Key(378,101,343,59),0xff90f9ff,0xff54ffa8,
            new Key(657,389,31,22),new Key(764,131,32,17),
            new Key(467,389,31,22),new Key(531,389,31,22),new Key(594,389,31,22),
            389,25,83,134,185,236,286,337),
        new Deck("pioneer",new Key(400,104,356,48),0xffe5f6ff,0xffffac42,
            new Key(771,363,26,23),null,
            new Key(654,322,22,37),new Key(699,322,22,37),new Key(744,322,22,37),
            184,44,146,251,352,452,553,653),
        new Deck("alpine",new Key(400,96,338,48),0xffd6f4ff,0xff4387ff,
            new Key(746,304,37,21),new Key(348,385,26,19),
            new Key(254,348,22,21),new Key(65,265,32,21),new Key(303,348,22,21),
            385,27,403,457,516,573,628,685),
        new Deck("kenwood",new Key(400,146,280,54),LCD,0xff71f7ff,
            new Key(158,345,40,21),new Key(752,323,33,29),
            new Key(537,346,41,20),new Key(727,399,36,21),new Key(635,346,41,20),
            394,38,195,275,355,445,526,605),
        new Deck("mcintosh",new Key(228,80,132,47),LCD,0xff62ffae,
            new Key(630,384,29,29),null,
            new Key(682,368,18,34),new Key(719,368,18,34),new Key(756,368,18,34),
            380,30,248,309,370,431,492,552),
        new Deck("bremen",new Key(400,80,304,51),0xffffb048,0xffff9225,
            new Key(528,386,26,28),new Key(650,159,48,22),
            new Key(365,294,29,19),new Key(418,335,26,21),new Key(424,294,29,19),
            160,29,254,312,372,430,489,548)
    };
    int skin,mode,light,ink,lamp,gain;
    boolean hold=true;
    Deck deck=DECKS[0];
    final ReceiverKnob knob=new ReceiverKnob();
    Bitmap panel;
    private Bitmap matrix;
    private AssetManager assets;

    void load(AssetManager next){
        if(assets!=next){assets=next;clearFace();}
    }
    void clearFace(){
        knob.clear();panel=recycle(panel);matrix=recycle(matrix);
    }
    static int alpha(int color,int a){return (color&0xffffff)|(a<<24);}
    boolean backlit(){return skin==KENWOOD||skin==MCINTOSH;}
    private Bitmap readPanel(){
        if(assets==null)return null;
        try{
            InputStream in=assets.open("car-audio/"+deck.name+".bmp");
            try{
                // Illumination and printed legends are applied to the decoded panel in place.
                Bitmap b=decodeOpaque(in,true,false);
                if(b!=null&&(b.getWidth()!=800||b.getHeight()!=428))return recycle(b);
                return b;
            }finally{in.close();}
        }catch(IOException e){return null;}
    }
    // Only the coloured portion of a lit key or LCD changes. Preserve specular
    // highlights, grey engraving, black bezels and the warm gold chassis.
    private void illuminate(){
        if(light==0)return;
        int[] row=new int[800];
        for(int y=0;y<428;y++){
            int l=0,r=800;
            switch(skin){
                case MCINTOSH:if(y<33||y>=127)continue;l=95;r=705;break;
                case KENWOOD:if(y<92||y>199)continue;l=120;r=680;break;
                case ALPINE:if(y<242)continue;break;
                case PIONEER:if(y<173||y>195)continue;break;
                case BREMEN:if(y<145)continue;break;
            }
            panel.getPixels(row,0,r-l,l,y,r-l,1);
            for(int x=0;x<r-l;x++){
                int a=row[x],red=a>>16&255,g=a>>8&255,b=a&255;
                int lo=Math.min(red,Math.min(g,b)),hi=Math.max(red,Math.max(g,b)),sat=hi-lo;
                if(sat<24||skin==SILVER&&g<red||backlit()&&b<red)continue;
                int color=lamp;
                if(skin==ALPINE&&b>red&&light==4)color=deck.lamp;
                row[x]=0xff000000|((lo+sat*(color>>16&255)/255)<<16)
                        |((lo+sat*(color>>8&255)/255)<<8)|(lo+sat*(color&255)/255);
            }
            panel.setPixels(row,0,r-l,l,y,r-l,1);
        }
    }
    private void fallbackKey(Canvas c,Key key,String name){
        outline(c,key.x-key.w+1,key.y-14,key.x+key.w-1,key.y+14,3,1,0xff68808c);
        bold(c,name,key.x,key.y+5,12,WHITE,C);
    }
    private void fallback(){
        panel=opaqueBitmap(800,428);
        Canvas c=new Canvas(panel);
        fill(c,0,0,800,428,BLACK);
        if(backlit())fill(c,90,32,710,200,0xff57cdff);
        for(int i=0;i<6;i++)fallbackKey(c,deck.presets[i],NUMBERS[i]);
        for(int i=0;i<3;i++)fallbackKey(c,deck.transport[i],TRANSPORT[i]);
        fallbackKey(c,deck.display,"DISP");if(deck.illum!=null)fallbackKey(c,deck.illum,"ILL");
    }
    void buildPanel(){
        panel=readPanel();
        if(panel==null)fallback();else illuminate();
        Canvas c=new Canvas(panel);
        if(skin==SILVER){
            fill(c,69,338,123,355,BLACK);
            if(!hold)round(c,739,50,788,71,3,0xb0000000);
        }else if(skin==ALPINE){
            // Legible legends even at the head unit's native pixel density.
            String[] labels={"1 AF","NEWS 2","3 PTY","RPT 4","5 MIX","6"};
            for(int i=0;i<6;i++){
                int x=deck.presets[i].x;
                round(c,x-23,378,x+22,392,2,0xff050508);
                bold(c,labels[i],x,389,10,light==0?0xffff2043:lamp,C);
            }
        }else if(skin==MCINTOSH){
            for(int i=0;i<6;i++)dot(c,deck.presets[i].x,358,4,i==skin?0xffff2321:0xff1b1614);
        }else if(skin==KENWOOD){
            ring(c,752,324,11,1.5f,lamp);
        }
        knob.build(panel,skin,lamp);
        if(skin==MCINTOSH){scale(c,0);scale(c,1);}
        // A transparent pixel mask makes the metadata look like a dot-matrix display.
        int w=skin==SILVER?450:skin==KENWOOD?544:skin==BREMEN?218:350;
        matrix=bitmap(w,86);
        Canvas mask=new Canvas(matrix);
        for(int i=0;i<w;i+=3)fill(mask,i,0,i+1,86,skin==KENWOOD?0x12000000:0x32000000);
        for(int i=0;i<86;i+=3)fill(mask,0,i,w,i+1,skin==KENWOOD?0x13000000:0x3a000000);
    }
    void pixels(Canvas c,int x,int y,int w,int h){
        // Tile the mask over the wider upper displays without another full-size bitmap.
        for(int dy=0;dy<h;dy+=matrix.getHeight())for(int dx=0;dx<w;dx+=matrix.getWidth()){
            int sw=Math.min(matrix.getWidth(),w-dx),sh=Math.min(matrix.getHeight(),h-dy);
            blit(c,matrix,0,0,sw,sh,x+dx,y+dy,x+dx+sw,y+dy+sh);
        }
    }
    // MPM4000: the pivot sits behind the bottom of each blue window.
    private static final int RADIUS=304, DIAL_TOP=61;
    private int center(int k){return k==0?deck.window.x:800-deck.window.x;}
    private static float angle(float n){return -21+42*n;}
    private void scale(Canvas c,int k){
        int x=center(k),top=DIAL_TOP;
        float rad=RADIUS,y=top+rad;
        for(int i=0;i<=50;i++){
            float a=angle(i/50f);
            float tx=px(x,rad,a),ty=py(y,rad,a);
            if(i>0)line(c,px(x,rad,a-.84f),py(y,rad,a-.84f),tx,ty,1.3f,LCD);
            line(c,tx,ty,px(x,rad-(i%10==0?10:i%5==0?7:4),a),
                py(y,rad-(i%10==0?10:i%5==0?7:4),a),i%5==0?1.8f:1,LCD);
            if(i%10==0)text(c,MARKS[i/10],px(x,rad+7,a),py(y,rad+7,a)+2,12,LCD,C,LED);
        }
        text(c,k==0?"RMS":"PEAK",x,top+26,14,LCD,C,LED);
        mono(c,"DECIBELS",x,top+38,10,LCD,C);
    }
    void needle(Canvas c,int k,float n,boolean signal){
        float rad=RADIUS,x=center(k),y=DIAL_TOP+rad,ang=angle(n);
        float tx=px(x,rad+4,ang),ty=py(y,rad+4,ang);
        c.save();c.clipRect(x-132,34,x+132,126);
        line(c,x+3,y,tx+3,ty,3,0x53000910);
        line(c,x,y,tx,ty,2,0xff030c12);
        line(c,px(x,rad-8,ang),py(y,rad-8,ang),tx,ty,2,0xffb30317);
        c.restore();
        if(!signal)fill(c,x-132,34,x+132,126,0x8a001423);
    }
}
