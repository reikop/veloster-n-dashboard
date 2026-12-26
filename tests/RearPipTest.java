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
            cycle(size[0],size[1]);
        }
        gestures();
    }

    private static void cycle(int w,int h){
        RearPipPolicy box=new RearPipPolicy(w,h);
        int[] expected={280,360,480};
        float scale=Math.min(w/800f,h/480f);
        for(int i=0;i<7;i++){
            int step=i%3;
            assert box.sizeLabel().equals((step+1)+" / 3");
            int video=Math.round(expected[step]*scale);
            assert box.width-2*box.border==video;
            assert box.height-box.bar-box.border==Math.round(video*.6f);
            assert box.x==box.right&&box.y==box.bottom:"default corner";
            assert box.x+box.width<w&&box.y+box.height<h;
            box.nextSize();
        }
        box.down(100,100);
        assert box.move(-10000,-10000,8);
        assert !box.finishTap();
        for(int i=0;i<3;i++){
            assert box.x==box.left&&box.y==box.top:"dragged corner";
            assert box.x>0&&box.y>52*h/480;
            box.nextSize();
        }
        box.down(0,0);
        assert box.move(57,46,8);
        assert !box.finishTap();
        int x=box.x,y=box.y;
        for(int i=0;i<30;i++){
            box.nextSize();
            assert box.left<=box.x&&box.x<=box.right;
            assert box.top<=box.y&&box.y<=box.bottom;
        }
        assert box.x==x&&box.y==y:"size cycling must not shift a dragged window";
    }

    private static void gestures(){
        RearPipPolicy box=new RearPipPolicy(800,480);
        for(int i=0;i<3;i++){
            box.down(50,50);
            assert !box.move(54,45,8);
            assert box.finishTap():"tap closes at any size";
            assert !box.finishTap():"one tap must close only once";
            box.down(50,50);
            assert box.move(85,50,8);
            assert box.move(50,50,8);
            assert !box.finishTap():"a drag returning to its origin is still a drag";
            box.down(50,50);
            box.cancel();
            assert !box.move(90,50,8)&&!box.finishTap():"cancelled or multi-touch";
            box.down(50,50);
            box.nextSize();
            assert !box.finishTap():"resizing cancels a pending tap";
        }
    }
}
