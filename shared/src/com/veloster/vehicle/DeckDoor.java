package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;

/**
 * A hinged front-loading cassette holder. The transport stays in the chassis.
 * Only the two small textured planes move, with their own depth and tilt.
 * All coordinates are in the same 800 x 480 space as the closed faceplate.
 */
final class DeckDoor {
    static final int OUT_MS=960,IN_MS=1040;
    private static final float OPEN_ANGLE=(float)Math.toRadians(45);
    // Fixed bezel seams in skin order. The default deck has a well without a hinge.
    // Use the same target even while the door or tape is moving.
    private static final Rect[] BAYS={
        new Rect(8,55,411,324),     // default
        new Rect(479,129,709,301),  // KD-A7
        new Rect(484,108,762,276),  // KD-65
        new Rect(458,106,710,267),  // KD-85
        new Rect(438,124,671,318),  // KD-D4
        new Rect(89,109,313,279),   // TC-RX80ES
        new Rect(110,115,471,352)   // KX-W602
    };
    static boolean hit(int skin,float x,float y){
        Rect bay=BAYS[skin];
        return x>=bay.left&&x<bay.right&&y>=bay.top&&y<bay.bottom;
    }
    private final CassetteCluster deck;
    private final SpectroFace.Face face;
    private final int left,top,width,height,hinge;
    private final float center,horizon;
    private final Bitmap door,tape;
    private final Canvas print;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.ANTI_ALIAS_FLAG);
    private final Path edge=new Path();
    private final Plane holder=new Plane(),shell=new Plane();
    private boolean dirty=true;

    DeckDoor(CassetteCluster deck,Bitmap panel){
        this.deck=deck;
        face=deck.face;
        Rect bay=BAYS[face.id];
        left=bay.left;top=bay.top;width=bay.right-left;height=bay.bottom-top;
        hinge=bay.bottom;center=left+width*.5f;horizon=top+height*.28f;
        door=ClusterKit.bitmap(width,height);
        Canvas layer=new Canvas(door);
        layer.translate(-left,-top);
        // Leave only the tinted window translucent. Never copy the dummy hubs behind it.
        strip(layer,panel,left,top,width,face.y-top);
        strip(layer,panel,left,face.y,face.x-left,face.h);
        int right=face.x+face.w,bottom=face.y+face.h;
        strip(layer,panel,right,face.y,left+width-right,face.h);
        strip(layer,panel,left,bottom,width,hinge-bottom);
        deck.cover(layer);

        int w=face.shellWidth*5/4,h=Math.round(w*282f/480);
        tape=ClusterKit.bitmap(w,h);
        print=new Canvas(tape);
        print.scale(w/480f,h/282f);
        print.translate(-34,-67);
    }

    private void strip(Canvas c,Bitmap panel,int x,int y,int w,int h){
        deck.blit(c,panel,x,y-52,w,h,x,y,x+w,y+h);
    }

    void release(){door.recycle();tape.recycle();}
    void invalidateTape(){dirty=true;}

    private static float ease(float t){
        t=Math.max(0,Math.min(1,t));
        return t*t*(3-2*t);
    }

    // Perspective about a horizontal axis. The bottom two corners of the door
    // never move. Rows closer to the viewer get wider and farther apart.
    private static final int COLS=6,ROWS=10,STRIDE=2*(COLS+1);
    private final class Plane {
        final float[] points=new float[STRIDE*(ROWS+1)];
        float sinOverDistance,cos;
        void tilt(float angle){
            sinOverDistance=(float)Math.sin(angle)/(height*6.4f);
            cos=(float)Math.cos(angle);
        }
        float depth(float y){return 1/(1-(hinge-y)*sinOverDistance);}
        float project(float y){return horizon+(hinge-(hinge-y)*cos-horizon)*depth(y);}
        void set(float cx,float w,float y0,float y1,float size,float bottom){
            float base=project(y1);
            for(int i=0;i<=ROWS;i++){
                float y=y0+(y1-y0)*i/ROWS;
                float row=bottom+(project(y)-base)*size,span=w*depth(y)*size;
                for(int j=0,k=i*STRIDE;j<=COLS;j++,k+=2){
                    points[k]=cx+span*(j/(float)COLS-.5f);points[k+1]=row;
                }
            }
        }
        void draw(Canvas c,Bitmap image){
            paint.setColor(0xffffffff);
            c.drawBitmapMesh(image,COLS,ROWS,points,0,null,0,paint);
        }
    }

    private void quad(Canvas c,int color,float a,float b,float x,float y,float u,float v,float l,float t){
        edge.reset();edge.moveTo(a,b);edge.lineTo(x,y);edge.lineTo(u,v);edge.lineTo(l,t);edge.close();
        paint.setColor(color);c.drawPath(edge,paint);
    }

    private void recess(Canvas c,Bitmap pocket,float rim,float opening){
        int right=left+width;
        if(pocket==null)deck.fill(c,left,top,right,hinge,0xff110f0d);
        else deck.blit(c,pocket,0,0,pocket.getWidth(),pocket.getHeight(),left,top,right,hinge);
        // Recessed side walls, two fluted take-up shafts and a shadow cast by the lip.
        float b=height*.06f;
        quad(c,0xb2121112,left,top,left+b,top+b,left+b,hinge-b,left,hinge);
        quad(c,0xb2121112,right,top,right-b,top+b,right-b,hinge-b,right,hinge);
        float y=top+height*.455f,r=height*.069f;
        for(int sign=-1;sign<=1;sign+=2){
            float x=center+sign*width*.217f;
            deck.dot(c,x,y,r,0xff080708);
            deck.ring(c,x,y,r,1.6f,0xff63574b);
            deck.dot(c,x,y,r*.67f,0xff49433f);
            deck.dot(c,x,y,r*.49f,0xff191719);
            deck.dot(c,x,y,r*.2f,0xffb1a99b);
            deck.line(c,x-r*.45f,y-r*.34f,x-r*.14f,y-r*.52f,1.3f,0xffe0d3bb);
        }
        deck.fill(c,left,top,right,hinge,((int)(90-65*opening)<<24));
        deck.fill(c,left,Math.max(top,rim-height*.09f),right,hinge,0x50000000);
    }

    // Contact shadow stays tight near the hinge and spreads as the leading
    // edge approaches the viewer. The chassis itself never changes scale.
    private void shadow(Canvas c,Plane plane,float depth){
        float[] q=plane.points;
        int bottom=STRIDE*ROWS,end=2*COLS;
        for(int i=1;i<=3;i++){
            float d=i*depth;
            quad(c,((int)(29*depth)<<24),q[0]-d,q[1]+d,q[end]+d,q[1]+d,
                 q[bottom+end]+d,q[bottom+1]+2*d,q[bottom]-d,q[bottom+1]+2*d);
        }
    }

    private void cartridge(Canvas c,float opening,float travel,float rim,int trim){
        if(dirty){
            tape.eraseColor(0);
            deck.drawTape(print);
            dirty=false;
        }
        // First lift along the guides, then draw the freed shell toward the viewer.
        // At the crossover its lower edge has already cleared the top of the holder.
        float up=ease(travel/.72f),out=ease((travel-.65f)/.35f);
        float size=1+.17f*up+.29f*out;
        float cx=face.x+face.w*.5f+face.shellWidth/480f;
        // Move toward the centre once clear of the guides.
        cx+=(400-cx)*(.04f*up+.13f*out);
        float cy=face.y+face.h*.5f;
        float start=cy-132*face.shellWidth/480f,end=cy+150*face.shellWidth/480f;
        float angle=OPEN_ANGLE*.91f*opening*(1-.19f*up-.7f*out);
        shell.tilt(angle);
        float seat=shell.project(end)-height*.06f*opening;
        float bottom=seat+(rim-height*.071f-seat)*up-(rim-32)*out;
        shell.set(cx,face.shellWidth,start,end,size,bottom);
        float[] q=shell.points;
        float x=q[0],y=q[1],right=q[COLS*2];
        float thickness=face.shellWidth*.071f*size*(float)Math.sin(angle);
        shadow(c,shell,opening*(1.2f+up));
        float inset=thickness*.28f;
        // The upper edge and the two moulded recesses give the case its thickness.
        int material=TapePalette.mix(trim,0xff736c66,22);
        quad(c,material,x+inset,y-thickness,right-inset,y-thickness,right,y+1,x,y+1);
        deck.fill(c,x+inset,y-thickness,right-inset,y-thickness+opening,0xff99928d);
        deck.fill(c,x+inset,y-thickness*.58f,right-inset,y-thickness*.48f,0x9b050405);
        deck.fill(c,x+inset,y-thickness*.48f,right-inset,y-thickness*.40f,0x4dfffaff);
        deck.fill(c,x+inset,y-thickness*.22f,right-inset,y,0x23f4f3f3);
        for(int sign=-1;sign<=1;sign+=2){
            float mid=cx+sign*(right-x)*.382f,w=(right-x)*.038f;
            deck.fill(c,mid-w,y-thickness*.83f,mid+w,y-thickness*.17f,0xff080709);
            deck.fill(c,mid-w,y-thickness*.25f,mid+w,y-thickness*.17f,0xff726e72);
            deck.fill(c,mid-w*.73f,y-thickness*.68f,mid+w*.73f,y-thickness*.30f,material);
            mid-=sign*(right-x)*.084f;
            deck.fill(c,mid-w*.57f,y-thickness*.81f,mid+w*.57f,y-thickness*.19f,0xff0c0a0b);
        }
        shell.draw(c,tape);
    }

    void draw(Canvas c,Bitmap pocket,float lift,TapePalette palette){
        float opening=ease(lift/.38f),travel=(lift-.40f)/.60f;
        holder.tilt(OPEN_ANGLE*opening);
        holder.set(center,width,top,hinge,1,hinge);
        float[] q=holder.points;
        float x=q[0],rim=q[1],right=q[COLS*2];
        recess(c,pocket,rim,opening);
        if(travel<1){
            // Behind the cabinet until the door has opened. The raised cassette
            // can then pass in front of the top rail, but never over the tabs.
            c.save();
            if(travel<=0)c.clipRect(left,top,left+width,hinge);
            cartridge(c,opening,travel,rim,palette==null?0xff291e15:palette.trim);
            c.restore();
        }
        shadow(c,holder,opening*1.6f);
        float lip=height*.057f*(float)Math.sin(OPEN_ANGLE*opening);
        for(int sign=-1;sign<=1;sign+=2){
            float side=center+sign*(width*.5f-10),outer=sign<0?x:right;
            quad(c,0xff272527,side,rim-2.2f*lip,outer,rim,outer,rim+lip,side,rim);
            deck.line(c,side,rim-2.2f*lip,outer,rim,opening,0xff817f7c);
        }
        quad(c,0xff29282a,x+lip,rim-lip,right-lip,rim-lip,right,rim+1,x,rim+1);
        deck.fill(c,x+lip,rim-lip,right-lip,rim-lip+opening,0xff898786);
        deck.fill(c,x+lip,rim-3*lip/4,right-lip,rim-lip/4,0xff131214);
        deck.fill(c,x+lip,rim-lip/4,right-lip,rim-lip/5,0xff585659);
        holder.draw(c,door);
        // Moving specular band on the glass, clipped to the projected aperture.
        float y=holder.project(face.y),b=holder.project(face.y+face.h);
        float span=face.w*holder.depth(face.y+face.h);
        float mid=face.x+face.w*.5f,shine=mid+span*(opening-.5f);
        c.save();c.clipRect(mid-span*.5f,y,mid+span*.5f,b);
        quad(c,((int)(50*opening)<<24)|0x00f3f9ff,shine,y,shine+span*.24f,y,shine,b,shine-span*.24f,b);
        c.restore();
        deck.line(c,x,rim,right,rim,1.2f,((int)(170*opening)<<24)|0x00fff8e1);
    }
}
