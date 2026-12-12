package com.veloster.vehicle;

/** 800 x 480 head-unit coordinates. Scale oversized combinations uniformly, including the music strip. */
public final class FloatBounds {
    public static final int WIDTH=800,HEIGHT=480,TOOLS_W=320,TOOLS_H=100;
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
    private boolean beside(int top){return top<TOOLS_H+4&&top+h+TOOLS_H+4>HEIGHT;}
    public int toolsX(int left,int top){
        int pos=left+(w-TOOLS_W)/2;
        if(beside(top))pos=left+w/2<WIDTH/2?left+w+4:left-TOOLS_W-4;
        return clamp(pos,WIDTH-TOOLS_W);
    }
    public int toolsY(int top){
        if(beside(top))return clamp(top+(h-TOOLS_H)/2,HEIGHT-TOOLS_H);
        return top+h+TOOLS_H+4<=HEIGHT?top+h+4:top-TOOLS_H-4;
    }
}
