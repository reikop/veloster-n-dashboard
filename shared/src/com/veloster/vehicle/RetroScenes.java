package com.veloster.vehicle;

import java.util.Arrays;

/** Original, low-resolution visualizers. The player supplies elapsed time and optional live inputs.
 * One pixel buffer is reused for all eight scenes. No decoding, video files or frame queue. */
final class RetroScenes {
    static final int W=360,H=120;
    final int[] pixels=new int[W*H];
    private final int[] palette=new int[256],sine=new int[512],column=new int[W];
    private float time,travel,bass,revs;
    private long last=-1;
    private int scene=-1;

    RetroScenes(){
        for(int i=0;i<512;i++)sine[i]=(int)(Math.sin(i*Math.PI/256)*52);
        int[] colors={0x13082f,0x344bdd,0x05dac7,0xc1ff6d,0xff8639,0xff177e,0x72029d,0x16034c,0x13082f};
        for(int i=0;i<256;i++)palette[i]=blend(colors[i/32],colors[i/32+1],(i%32)/32f);
    }

    boolean render(int id,long now,float speed,float rpm,float low){
        if(id==scene&&now>=last&&now-last<50)return false;
        if(id!=scene){scene=id;last=now;time=0;travel=0;bass=low;}
        float dt=Math.min(100,Math.max(0,now-last))*.001f;
        last=now;
        bass+=Math.min(1,dt*(low>bass?16:6))*(low-bass);
        revs=Float.isNaN(rpm)?0:clamp(rpm/7000);
        // An ambient drift keeps the film moving when parked. This is scenery, not a speed readout.
        float motion=Float.isNaN(speed)?0:clamp(speed/180);
        time+=dt*(1+.25f*revs+.17f*bass);
        travel+=dt*(7+motion*42);
        switch(id){
            case 0:maze();break;
            case 1:plasma();break;
            case 2:pipes();break;
            case 3:tunnel();break;
            case 7:bounce();break;
            default:drive(id-4);
        }
        return true;
    }

    private static float clamp(float f){return f<0?0:f>1?1:f;}
    private static float sin(float f){return (float)Math.sin(f);}
    private static int hash(int i){
        i=(i^0x62c75493)*0x45d9f3b;
        return (i^(i>>>16))*0x45d9f3b;
    }
    private static int blend(int a,int b,float f){
        int t=(int)(256*clamp(f)),s=256-t;
        return 0xff000000|((((a&0xff00ff)*s+(b&0xff00ff)*t)>>>8)&0xff00ff)
                |((((a&0xff00)*s+(b&0xff00)*t)>>>8)&0xff00);
    }
    private void put(int x,int y,int color){
        if(x>=0&&x<W&&y>=0&&y<H)pixels[y*W+x]=0xff000000|color;
    }
    private void span(int x,int r,int y,int color){
        if(y<0||y>=H||r<0||x>=W||r<x)return;
        Arrays.fill(pixels,y*W+Math.max(0,x),y*W+Math.min(W,r+1),0xff000000|color);
    }
    private void box(int x,int y,int w,int h,int color){
        for(int j=Math.max(0,y);j<Math.min(y+h,H);j++)span(x,x+w-1,j,color);
    }
    private void line(int x,int y,int a,int b,int color){
        int dx=Math.abs(a-x),sx=x<a?1:-1,dy=-Math.abs(b-y),sy=y<b?1:-1,err=dx+dy;
        for(;;){
            put(x,y,color);
            if(x==a&&y==b)return;
            int e=err+err;
            if(e>=dy){err+=dy;x+=sx;}
            if(e<=dx){err+=dx;y+=sy;}
        }
    }
    private void disk(int x,int y,int radius,int color){
        for(int j=-radius;j<=radius;j++){
            int dx=(int)Math.sqrt(radius*radius-j*j);
            span(x-dx,x+dx,y+j,color);
        }
    }
    private void sky(int top,int bottom,int horizon){
        for(int y=0;y<=horizon;y++)span(0,W-1,y,blend(top,bottom,y/(float)horizon));
    }
    private void glow(int x,int y,int radius,int color,float strength){
        for(int j=Math.max(-radius,-y);j<=Math.min(radius,H-1-y);j++){
            int k=(y+j)*W+x;
            for(int i=Math.max(-radius,-x);i<=Math.min(radius,W-1-x);i++){
                float v=1-(i*i+j*j)/(float)(radius*radius);
                if(v>0)pixels[k+i]=blend(pixels[k+i],color,strength*v*v);
            }
        }
    }
    // A closed walk through an original grid with side passages. Each leg ends with
    // an eased quarter turn, keeping the camera inside the open cells at corners.
    private static final int[] ROUTE={1,3, 7,3, 7,7, 11,7, 11,1, 17,1, 17,9,
            13,9, 13,13, 5,13, 5,9, 1,9, 1,3};
    private static final int[][] BRANCHES={
        {3,3,3,1,8,1}, {5,3,5,5,3,5,3,7,5,7}, {7,5,9,5,9,3},
        {9,7,9,11,11,11,11,9}, {11,3,15,3,15,5,13,5,13,7,15,7},
        {7,13,7,9}, {17,9,17,13,15,13,15,11}, {1,9,1,13,3,13,3,11}
    };
    private static final int MW=19;
    private boolean[] corridor;
    private int[] brick;
    private int circuit;
    private void carve(int[] path){
        for(int j=0;j<path.length-2;j+=2){
            int x=path[j],y=path[j+1],dx=path[j+2]-x,dy=path[j+3]-y;
            int count=Math.abs(dx)+Math.abs(dy);
            for(int i=0;i<=count;i++)corridor[(y+dy*i/count)*MW+x+dx*i/count]=true;
            if(path==ROUTE)circuit+=count+1;
        }
    }
    private void initMaze(){
        corridor=new boolean[MW*15];
        carve(ROUTE);
        for(int[] branch:BRANCHES)carve(branch);
        brick=new int[64*64];
        for(int v=0;v<64;v++)for(int u=0;u<64;u++){
            int shifted=u+((v/8)%2)*8,col=shifted%16,row=v%8;
            int noise=hash(u+v*64);
            int tint=hash((shifted/16)%4+v/8*17);
            int clay=blend(0x902e15,0xe66a38,.19f+(tint>>>28)*.031f+(noise>>>28)*.017f);
            if(row==0||col==0)clay=blend(0x7c7164,0xaf9276,(noise>>>28)/16f);
            else if(row==1||col==1)clay=blend(clay,0xffb679,.24f);
            else if(row==7||col==15)clay=blend(clay,0x461703,.32f);
            brick[v*64+u]=clay;
        }
    }
    private void maze(){
        if(corridor==null)initMaze();
        float phase=(2.2f+time*1.48f)%circuit;
        int j=0,dx,dy,n;
        while(true){
            dx=ROUTE[j+2]-ROUTE[j];dy=ROUTE[j+3]-ROUTE[j+1];
            n=Math.abs(dx)+Math.abs(dy);
            if(phase<n+1)break;
            phase-=n+1;j+=2;
        }
        float px=ROUTE[j]+.5f+dx*clamp(phase/n),py=ROUTE[j+1]+.5f+dy*clamp(phase/n);
        int next=(j+2)%(ROUTE.length-2);
        int cross=dx*(ROUTE[next+3]-ROUTE[next+1])-dy*(ROUTE[next+2]-ROUTE[next]);
        float turn=clamp(phase-n);
        float yaw=(float)Math.atan2(dy,dx)+Math.signum(cross)*1.5707963f*turn*turn*(3-2*turn);
        float fx=(float)Math.cos(yaw),fy=sin(yaw);
        final float focal=147;
        final int mid=H/2;
        // Perspective-correct floor and ceiling scan lines.
        for(int y=0;y<mid;y++){
            float distance=focal*.5f/(mid-y);
            float step=distance/focal;
            float u=px+distance*fx+fy*step*(W/2),v=py+distance*fy-fx*step*(W/2);
            float light=1/(1+.24f*distance);
            for(int x=0;x<W;x++,u-=fy*step,v+=fx*step){
                int ix=(int)(u*64),iy=(int)(v*64);
                int a=ix&31,b=iy&31;
                int grain=hash(ix+iy*97)>>>28;
                int stone=a==0||b==0?0x474747:((ix^iy)&32)==0?0xaaa698:0x938f86;
                if(a==1||b==1)stone=0xb5b1a7;
                int ceiling=(ix&63)==0||(iy&63)==0?0x38393e:0x70737a;
                pixels[(H-1-y)*W+x]=blend(0x141420,stone,light*(.88f+grain*.014f));
                pixels[y*W+x]=blend(0x141420,ceiling,light*(.92f+grain*.01f));
            }
        }
        // One DDA ray per column, projected with perpendicular distance.
        for(int x=0;x<W;x++){
            float lateral=(x-W*.5f)/focal;
            float rx=fx-fy*lateral,ry=fy+fx*lateral;
            int mx=(int)px,my=(int)py,sx=rx<0?-1:1,sy=ry<0?-1:1;
            float ax=1/Math.max(.00001f,Math.abs(rx)),ay=1/Math.max(.00001f,Math.abs(ry));
            float tx=(rx<0?px-mx:mx+1-px)*ax,ty=(ry<0?py-my:my+1-py)*ay;
            float d;
            boolean side;
            do{
                side=ty<tx;
                if(side){d=ty;ty+=ay;my+=sy;}
                else{d=tx;tx+=ax;mx+=sx;}
            }while(corridor[my*MW+mx]);
            int u=((int)((side?px+rx*d:py+ry*d)*64))&63;
            float tall=focal/d,top=mid-tall*.5f;
            int start=Math.max(0,(int)Math.ceil(top)),end=Math.min(H,H-start);
            float light=(side?.83f:1.04f)/(1+.18f*d);
            for(int y=start;y<end;y++){
                int row=(int)((y-top)*64/tall);
                int color=row>=62?0x48352b:brick[(row&63)*64+u];
                pixels[y*W+x]=blend(0x110e15,color,light);
            }
        }
    }
    private void plasma(){
        int t=(int)(time*47),u=(int)(sin(time)*70),v=(int)(bass*53);
        for(int x=0;x<W;x++)column[x]=sine[(x*3+t)&511]+sine[(x*5-t)&511];
        for(int y=0,k=0;y<H;y++){
            int a=sine[(y*5-t*2)&511]+t+v,b=sine[(y*3+t)&511]+u;
            for(int x=0;x<W;x++){
                int wave=column[x]+a+sine[(x*2+y*3+b)&511]+sine[(x*4-y*4+t)&511];
                pixels[k++]=palette[wave&255];
            }
        }
    }

    // Three growing runs of enamel pipe projected along the axes of an isometric grid.
    private static final int[] PIPE={0x10bfde,0xff5633,0xffc819,0x54eb70,0x9e60ff};
    private static final int[][] ROUTES={
        {-12,77,48,46,48,16,99,42,99,82,149,56,149,18,207,48,207,87,257,62,257,16,329,52,329,85,370,64},
        {24,-7,24,34,86,65,86,99,137,73,137,38,196,8,196,39,245,64,245,98,306,67,306,24,362,-4},
        {-8,19,60,53,60,87,112,61,112,23,166,50,166,93,222,65,222,23,273,49,273,89,338,56,338,6,376,25}
    };
    private void pipes(){
        sky(0x020208,0x0b1019,H-1);
        for(int i=0;i<3;i++){
            int[] route=ROUTES[i];
            float age=(time*.17f+.96f-.27f*i)%1.2f;
            int color=PIPE[((int)((time*.17f+.96f-.27f*i)/1.2f)+i)%PIPE.length];
            float reach=Math.min(1,age)*(route.length/2-1);
            for(int j=0;j<reach;j++){
                int x=route[j*2],y=route[j*2+1]+8,dx=route[j*2+2]-x,dy=route[j*2+3]+8-y;
                float end=Math.min(1,reach-j);
                int ex=x+Math.round(end*dx),ey=y+Math.round(end*dy);
                for(int h=-5;h<=5;h++){
                    int base=blend(0x05060a,color,1-Math.abs(h+1)*.16f);
                    if(h==-2)base=blend(base,0xffffff,.67f);
                    int ox=dx==0?h:0,oy=dx==0?0:h;
                    line(x+ox,y+oy,ex+ox,ey+oy,base);
                }
                joint(x,y,color);
                if(j+1>=reach)joint(ex,ey,color);
            }
        }
    }
    private void joint(int x,int y,int color){
        disk(x,y,7,blend(0,color,.4f));disk(x-1,y-1,6,color);
        disk(x-2,y-3,2,blend(color,0xffffff,.7f));put(x-3,y-4,0xffffff);
    }
    private void tunnel(){
        Arrays.fill(pixels,0xff050316);
        int cx=180+(int)(35*sin(time*.77f)),cy=H/2+(int)(13*sin(time*1.15f));
        glow(cx,cy,51,0x5121b5,.71f);
        float phase=(time*2.1f)%1;
        for(int k=0;k<16;k++){
            float z=(k+phase)/16;
            float radius=(5+224*z*z*z)*(1+.08f*bass);
            float angle=time*.49f+z*1.8f;
            int color=blend(0x170f47,(k+(int)(time*2.1f))%2==0?0x44f7ff:0xff37cf,.24f+z*.82f);
            int x0=0,y0=0;
            for(int j=0;j<=10;j++){
                float theta=angle+j*.6283185f;
                int x=cx+(int)(radius*1.6f*sin(theta)),y=cy+(int)(radius*sin(theta+1.5708f));
                if(j>0){
                    if(k>=9)line(x0,y0+1,x,y+1,blend(color,BLACK,.53f));
                    line(x0,y0,x,y,color);
                }
                x0=x;y0=y;
            }
        }
    }
    private static final int BLACK=0xff000000;
    // Hand-drawn DVD VIDEO mark. Mirror the phase about the boundary of the
    // complete logo, including the disc and lettering. Each rebound changes tint.
    static final int DVD_W=85,DVD_H=44;
    float dvdX,dvdY;
    private static final int[] DVD_COLORS={0xfafafa,0x42caff,0xff485c,0xfcce23,0x67ec78,0xbb74ff,0xff862a};
    private static final int[][] VIDEO={
        {17,17,17,17,17,10,4},{31,4,4,4,4,4,31},{30,17,17,17,17,17,30},
        {31,16,16,30,16,16,31},{14,17,17,17,17,17,14}
    };
    private void bounce(){
        Arrays.fill(pixels,BLACK);
        float a=time*.27f+.25f,b=time*.62f+.48f;
        // Keep the source at full resolution. The deck scales it once at display size.
        dvdX=Math.abs(a%2-1);dvdY=Math.abs(b%2-1);
        int color=DVD_COLORS[((int)a+(int)b)%DVD_COLORS.length];
        for(int j=0;j<20;j++){
            int l=6-j/4;
            int arc=(int)Math.sqrt(100-(j-10)*(j-10));
            for(int d=0;d<=54;d+=54){
                int right=l+d+15+arc;
                span(l+d,right,j,color);
                if(j>=4&&j<=15)span(l+d+7,right-7,j,BLACK);
            }
            int left=l+22+j*15/20,right=l+56-j*18/20;
            span(left,Math.min(left+8,right),j,color);
            span(Math.max(left,right-7),right,j,color);
        }
        for(int j=-6;j<=6;j++){
            int w=Math.abs(j)<=1?42:(int)(42*Math.sqrt(1-j*j/36.0));
            span(42-w,42+w,27+j,color);
            if(Math.abs(j)<=1)span(32+2*Math.abs(j),52-2*Math.abs(j),27+j,BLACK);
        }
        for(int k=0;k<VIDEO.length;k++)for(int row=0;row<7;row++)
            for(int col=0;col<5;col++)if((VIDEO[k][row]&(16>>col))!=0){
                int l=7+k*15+col*2;
                span(l,l+1,37+row,color);
            }
    }

    // Perspective road. The same projected centre and depth drive the lane paint,
    // verge, guard rails and roadside objects, so they move together through bends.
    private static final int HORIZON=49;
    private final int[] centre=new int[H];
    private void drive(int kind){
        boolean night=kind==0,coast=kind==1;
        float bend=travel*.026f;
        int pan=(int)(sin(bend)*13);
        if(night){
            sky(0x030920,0x344489,HORIZON);
            for(int i=0;i<80;i++){
                int n=hash(i);put((n&511),n>>>27,0x93bfd8);
            }
            glow(245,11,16,0x76eaff,.38f);disk(245,11,7,0xd7f5ff);disk(242,9,6,0x11224a);
            skyline(0,360,0,0x131836);
        }else if(coast){
            sky(0x452389,0xff7098,HORIZON);
            int sx=95+pan;
            glow(sx,32,43,0xff8e49,.8f);
            for(int j=-24;j<13;j++){
                if(j>=-6&&(j+6)%4==0)continue;
                int w=(int)Math.sqrt(576-j*j);
                span(sx-w,sx+w,33+j,blend(0xfff6a4,0xff7866,(j+24)/38f));
            }
            for(int i=0;i<20;i++){
                int n=hash(i);span((n&255)+6,(n&255)+22+(n>>>28),12+(n>>>27),0xf979a9);
            }
            skyline(191,360,pan,0x38195b);
        }else{
            sky(0x4899e0,0xffeed3,HORIZON);
            for(int k=0;k<7;k++){
                int x=45*k+pan,y=8+(hash(k)>>>28);
                span(x-19,x+25,y,0xfff6e6);span(x-12,x+12,y-1,0xfff6e6);span(x-5,x+9,y-2,0xfff6e6);
            }
            for(int x=0;x<W;x++){
                int u=x+pan;
                int peak=13+(int)(6*sin(u*.05f)+5*sin(u*.12f))+((hash(u)>>>29)/3);
                int ridge=29+(int)(7*sin(u*.073f+1)+3*sin(u*.15f));
                box(x,peak,1,HORIZON+1-peak,0x688d9f);
                box(x,peak,1,Math.max(0,15-peak),0xe3eee9);
                box(x,ridge,1,HORIZON+1-ridge,0x1e6262);
            }
        }
        float turn=sin(bend+.55f);
        for(int y=HORIZON;y<H;y++){
            int dy=y-HORIZON;
            float near=dy/(float)(H-HORIZON-1);
            float z=260f/(dy+1);
            int mark=(int)(travel+z);
            int cx=180;
            if(!night)cx+=(int)((1-near)*(coast?24*turn:54*turn+49*sin(bend+near*6.5f)));
            centre[y]=cx;
            int half=(int)(dy*2.18f)+3;
            if(coast){
                span(0,W-1,y,blend(0x993391,0x201451,near));
                int jitter=(hash(y+(int)(time*8))>>>27)-16;
                span(78+pan+jitter,109+pan+jitter,y,dy%3==0?0xff977f:0xbd519c);
                span(130+jitter,151+jitter,y,0x643bc3);
            }else span(0,W-1,y,night?0x10142a:((mark/5)%2==0?0x488a45:0x619e49));
            int edge=Math.max(1,dy/11);
            int rail=night?0x8796ba:coast?0x271f56:((mark/4)%2==0?0xfff3dc:0xd94a35);
            span(cx-half-edge,cx+half+edge,y,rail);
            int asphalt=night?blend(0x333953,0x0a1021,near):coast?blend(0x632960,0x1c123b,near):blend(0x969da1,0x495264,near);
            span(cx-half,cx+half,y,asphalt);
            int ink=night?0xdbeaff:coast?0xff88bb:0xffedd4;
            for(int sign=-1;sign<=1;sign+=2){
                int x=cx+sign*(half-edge);
                span(x-edge/3,x+edge/3,y,ink);
                if(night&&mark%12<5){
                    x=cx+sign*half/3;span(x-edge/3,x+edge/3,y,0xa7bdd4);
                }
            }
            if(!night){
                span(cx-edge/4,cx+edge/4,y,coast?0xffbb5c:0xffd048);
                if(mark%9<5)span(cx+edge,cx+edge+edge/3,y,0xffcd73);
            }
            if(night&&dy>24){
                int tire=dy/4;
                span(cx-tire-1,cx-tire,y,0x18223b);span(cx+tire,cx+tire+1,y,0x18223b);
            }
        }
        for(int i=14;i>=0;i--){
            int gap=night?17:coast?21:10;
            float distance=(i+1)*gap-(travel+(coast?11:night?10:3))%gap;
            int d=(int)(260/(distance+1));
            if(d<2||d>65)continue;
            int y=HORIZON+d,cx=centre[Math.min(y,H-1)];
            for(int sign=-1;sign<=1;sign+=2){
                int x=cx+sign*(int)(d*2.73f);
                if(night)lamp(x,y,d,sign);
                else if(coast)palm(x,y,d,sign);
                else{
                    tree(x,y,d);
                    if((i+(int)((travel+3)/gap))%2==0){
                        int h=d/2,l=cx+sign*(int)(d*2.43f);
                        box(l,y-h,Math.max(1,d/15),h,0xddddce);
                        box(l-d/5,y-h-d/4,d*2/5+1,d/3+1,0xffc32c);
                        int dir=turn>0?1:-1;
                        line(l-dir*d/10,y-h-d/5,l+dir*d/10,y-h-d/12,BLACK);
                        line(l+dir*d/10,y-h-d/12,l-dir*d/10,y-h+d/24,BLACK);
                    }
                }
            }
        }
        if(night){
            for(int j=0;j<3;j++){
                int d=6+j*5+(int)(2*sin(time*.52f+j));
                int x=180+(j==2?-1:j)*d*3/2,y=HORIZON+d;
                box(x-d/2,y-d/3,d,d/3,0x050914);
                box(x-d/3,y-d/2,d*2/3,d/5,0x162446);
                for(int side=-1;side<=1;side+=2){
                    int a=x+side*d/3;
                    glow(a,y-2,5,0xff1648,.55f+.35f*bass);
                    span(a-1,a+1,y-2,0xff6357);
                }
            }
        }
    }
    private void skyline(int from,int end,int pan,int color){
        for(int x=from;x<end;){
            int n=hash(x+21),a=x+pan,w=4+(n>>>28),y=HORIZON-6-(n>>>23&15);
            if(x%5==0&&(a<220||a>260)){y-=10;line(a+2,y-6,a+2,y,color);put(a+2,y-6,0xff3649);}
            box(a,y,w,HORIZON-y,color);
            for(int j=y+2;j<HORIZON;j+=3)for(int i=1;i<w-1;i+=3){
                int v=hash(n+i+j*11);
                if((v&3)==0)put(a+i,j,v<0?0xffbd6d:0x77bce5);
            }
            x+=w+1;
        }
    }
    private void lamp(int x,int y,int h,int sign){
        int top=y-h*2,bulb=x-sign*h/2;
        box(x,top,1+h/25,h*2,0x485276);
        line(x,top+h/5,bulb,top,0x91a0af);
        glow(bulb,top,3+h/3,0xff9536,.5f+.35f*revs);
        span(bulb-h/8,bulb+h/8,top,0xfff0c0);
        box(x,y-3,2,3,0xff6436);
    }
    private void tree(int x,int y,int d){
        int h=d*2;
        box(x-1,y-h,2+h/20,h,0x4c3427);
        for(int j=0;j<h*4/5;j++){
            int w=j/3-j%(d/3+1)/5;
            span(x-w,x+w,y-h+j,0x103b36);
            span(x-w,x-w/2,y-h+j,0x1f6443);
        }
    }
    private void palm(int x,int y,int h,int side){
        int tx=x-side*h/3,ty=y-h*3/2;
        for(int i=0;i<=h/10;i++)line(x+i,y,tx+i,ty,0x200e37);
        for(int k=-3;k<=3;k++){
            for(int j=0;j<h;j++){
                float f=j/(float)h;
                int v=ty+(int)(j*(1.4f*f-1.87f+.29f*Math.abs(k)));
                int a=tx+j*k/3;
                box(a,v,Math.max(1,h/12),Math.max(1,h/5-j/6),0x200e37);
            }
        }
    }
}
