package com.veloster.vehicle;

/** 800 x 480 head-unit coordinates. Scale oversized combinations uniformly, including the music strip. */
public final class FloatBounds {
    public static final int WIDTH=800,HEIGHT=480,TOOLS_W=392,TOOLS_H=128;
    private static final int GAP=6;
    public final int w,h;
    public final float scale;

    public FloatBounds(int width,int height){
        scale=Math.min(1,Math.min(WIDTH/(float)width,HEIGHT/(float)height));
        w=Math.min(WIDTH,Math.round(width*scale));
        h=Math.min(HEIGHT,Math.round(height*scale));
    }
    private static int clamp(int value,int max){return Math.max(0,Math.min(value,max));}
    public int x(int left){return clamp(left,WIDTH-w);}
    public int y(int top){return clamp(top,HEIGHT-h);}
    /** Place the controls below or above the window. A full-height meter leaves space at one side. */
    private boolean beside(int top){return top<TOOLS_H+GAP&&top+h+TOOLS_H+GAP>HEIGHT;}
    public int toolsWidth(int left,int top){
        if(!beside(top))return TOOLS_W;
        return Math.min(TOOLS_W,Math.max(302,Math.max(left,WIDTH-left-w)-GAP));
    }
    public int toolsX(int left,int top){
        int width=toolsWidth(left,top),pos=left+(w-width)/2;
        if(beside(top))pos=left+w/2<WIDTH/2?left+w+GAP:left-width-GAP;
        return clamp(pos,WIDTH-width);
    }
    public int toolsY(int top){
        if(beside(top))return clamp(top+(h-TOOLS_H)/2,HEIGHT-TOOLS_H);
        return top+h+TOOLS_H+GAP<=HEIGHT?top+h+GAP:top-TOOLS_H-GAP;
    }
}
