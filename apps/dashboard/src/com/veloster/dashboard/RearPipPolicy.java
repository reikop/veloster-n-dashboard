package com.veloster.dashboard;

/** All dimensions are proportions of the head unit's 800 x 480 dashboard. */
final class RearPipPolicy {
    static final int START_MS=3000, STALE_MS=850;
    private static final int[] VIDEO_WIDTHS={280,360,480};
    private final int screenWidth,screenHeight;
    private final float scale;
    final int left,top,bar,border;
    int right,bottom,width,height,x,y;
    private int size;
    // Position within the available travel. A full size cycle must not drift away from a dragged position.
    private float anchorX=1,anchorY=1;
    private boolean tracking,dragging;
    private float downX,downY;
    private int fromX,fromY;

    RearPipPolicy(int w,int h){
        screenWidth=w;screenHeight=h;
        scale=Math.min(w/800f,h/480f);
        border=Math.max(1,Math.round(2*scale));
        bar=Math.round(40*scale);
        left=Math.round(10*scale);
        top=Math.round(52*h/480f)+left;
        layout();
    }
    private void layout(){
        int video=Math.round(VIDEO_WIDTHS[size]*scale);
        width=video+border*2;
        height=bar+Math.round(video*.6f)+border;
        right=Math.max(left,screenWidth-width-left);
        bottom=Math.max(top,screenHeight-height-left);
        x=left+Math.round(anchorX*(right-left));
        y=top+Math.round(anchorY*(bottom-top));
    }
    String sizeLabel(){return (size+1)+" / "+VIDEO_WIDTHS.length;}
    void nextSize(){
        cancel();
        size=(size+1)%VIDEO_WIDTHS.length;
        layout();
    }
    void down(float rawX,float rawY){
        tracking=true;dragging=false;
        downX=rawX;downY=rawY;fromX=x;fromY=y;
    }
    void cancel(){tracking=false;}
    boolean move(float rawX,float rawY,int slop){
        if(!tracking)return false;
        int dx=Math.round(rawX-downX),dy=Math.round(rawY-downY);
        if(Math.abs(dx)>slop||Math.abs(dy)>slop)dragging=true;
        if(!dragging)return false;
        x=Math.max(left,Math.min(right,fromX+dx));
        y=Math.max(top,Math.min(bottom,fromY+dy));
        if(right>left)anchorX=(float)(x-left)/(right-left);
        if(bottom>top)anchorY=(float)(y-top)/(bottom-top);
        return true;
    }
    boolean finishTap(){
        boolean tap=tracking&&!dragging;
        cancel();
        return tap;
    }
    static boolean allowed(boolean brake,int gear,int speed,boolean reverse,boolean front,boolean otherRear){
        return brake&&gear==0&&speed==0&&!reverse&&!front&&!otherRear;
    }
    static boolean fresh(long now,long started,long frame){
        long age=now-(frame==0?started:frame);
        return age>=0&&age<(frame==0?START_MS:STALE_MS);
    }
}
