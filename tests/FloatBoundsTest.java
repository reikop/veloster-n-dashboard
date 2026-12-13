package com.veloster.vehicle;

public final class FloatBoundsTest {
    public static void main(String[] args){
        for(int[] dims:new int[][]{{92,480},{130,446},{235,78},{276,92},{414,138},{552,184},{248,128},{496,64},{106,34},{992,128},{248,590},{176,472},{432,532},{258,56}}){
            FloatBounds b=new FloatBounds(dims[0],dims[1]);
            assert b.scale<=1&&b.w<=800&&b.h<=480;
            assert Math.abs(b.w-dims[0]*b.scale)<=.51&&Math.abs(b.h-dims[1]*b.scale)<=.51;
            for(int i=-50;i<900;i+=10)for(int j=-50;j<550;j+=10){
                int x=b.x(i),y=b.y(j);
                assert x>=0&&y>=0&&x+b.w<=800&&y+b.h<=480;
                int l=b.toolsX(x,y),t=b.toolsY(y),width=b.toolsWidth(x,y);
                assert width>=302&&width<=FloatBounds.TOOLS_W;
                assert l>=0&&t>=0&&l+width<=800&&t+FloatBounds.TOOLS_H<=480;
                if(b.w<=160||b.h<=360)
                    assert l+width<=x||x+b.w<=l||t+FloatBounds.TOOLS_H<=y||y+b.h<=t;
            }
        }
        System.out.println("PASS: window scaling, edge clamping and placement of the resize menu");
    }
}
