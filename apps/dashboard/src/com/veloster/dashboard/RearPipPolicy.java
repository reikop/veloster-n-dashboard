package com.veloster.dashboard;

/** All dimensions are proportions of the head unit's 800 x 480 dashboard. */
final class RearPipPolicy {
    static final int START_MS=3000, STALE_MS=850;
    final int left,top,right,bottom,width,height,bar,border;
    RearPipPolicy(int w,int h,boolean large){
        float scale=Math.min(w/800f,h/480f);
        int margin=Math.round(10*scale);
        border=Math.max(1,Math.round(2*scale));
        bar=Math.round(40*scale);
        int video=Math.round((large?360:280)*scale);
        width=video+border*2;
        height=bar+Math.round(video*.6f)+border;
        left=margin;
        top=Math.round(52*h/480f)+margin;
        right=Math.max(left,w-width-margin);
        bottom=Math.max(top,h-height-margin);
    }
    int x(int value){return Math.max(left,Math.min(right,value));}
    int y(int value){return Math.max(top,Math.min(bottom,value));}
    static boolean allowed(boolean brake,int gear,int speed,boolean reverse,boolean front,boolean otherRear){
        return brake&&gear==0&&speed==0&&!reverse&&!front&&!otherRear;
    }
    static boolean fresh(long now,long started,long frame){
        long age=now-(frame==0?started:frame);
        return age>=0&&age<(frame==0?START_MS:STALE_MS);
    }
}
