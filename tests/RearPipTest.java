package com.veloster.dashboard;

public class RearPipTest {
    public static void main(String[] args){
        for(int bits=0;bits<64;bits++){
            boolean allowed=RearPipPolicy.allowed((bits&1)==0,(bits&2)==0?0:1,
                    (bits&4)==0?0:1,(bits&8)!=0,(bits&16)!=0,(bits&32)!=0);
            assert allowed==(bits==0):"Unsafe combination "+bits;
        }
        assert !RearPipPolicy.allowed(true,-1,0,false,false,false);
        assert !RearPipPolicy.allowed(true,0,-1,false,false,false);
        assert RearPipPolicy.fresh(3099,100,0);
        assert !RearPipPolicy.fresh(3100,100,0);
        assert RearPipPolicy.fresh(9049,100,8200);
        assert !RearPipPolicy.fresh(9050,100,8200);
        assert !RearPipPolicy.fresh(8000,100,8200);
        for(int[] size:new int[][]{{800,480},{1024,600},{1280,720},{480,320}}){
            for(boolean large:new boolean[]{false,true}){
                int w=size[0],h=size[1];
                RearPipPolicy box=new RearPipPolicy(w,h,large);
                assert box.x(-1000)>0 && box.y(-1000)>52*h/480;
                assert box.x(10000)+box.width<w && box.y(10000)+box.height<h;
                assert box.x(box.right)==box.right && box.y(box.bottom)==box.bottom;
                assert box.x(w/3)==w/3 && box.y(h/3)==h/3;
                if(w==800){
                    assert box.width-2*box.border==(large?360:280);
                    assert box.height-box.bar-box.border==(large?216:168);
                }
            }
        }
    }
}
