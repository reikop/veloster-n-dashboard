package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.RectF;

import static com.veloster.vehicle.DashboardPage.*;
import static com.veloster.vehicle.DashMotion.remaining;
import static com.veloster.vehicle.DashMotion.sweep;

/**
 * One short lighting sequence on the incoming instruments. Work in the same 800 x 480 coordinates
 * as their faces. Only the rim, glass and trim animate here. Needles, warnings and values stay live.
 */
final class PageCeremony {
    private static final int WHITE=0xfff4fbff, ICE=0xff86dcff, MINT=0xff57f8cf, GOLD=0xffffbf57;
    private static final int[] PHOSPHOR={0xff50ff98,0xff43f6c1,0xff57ffb4,0xffff791a,0xffff62a9,
            0xffffa340,0xffffaf37,0xffdef94d,0xff49f7d0};
    private final Shader[] backlights=new Shader[PHOSPHOR.length];
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    // One small batch of trailing dashes. No per-frame bitmap, path or blur-mask allocations.
    private final float[] ticks=new float[24*4];
    private int accent;
    private float fade;

    /** Settle the incoming face without moving the tab bar or the floating navigation. */
    void begin(Canvas c,int page,float t){
        c.save();
        c.clipRect(0,52,800,480);
        if(page==CASSETTE||page==GAUGES||page==OVERVIEW||page==DRAG||page==F1)return;
        float travel=remaining(t,0,.46f);
        if(page==GRAPHS||page==RECORDS||page==TAXI){
            c.translate(-26*travel,0);
        }else if(page!=RETRO){
            float z=1-(page==WARP?.15f:.075f)*travel;
            c.translate(400*(1-z),266*(1-z));
            c.scale(z,z);
        }
    }

    void finish(Canvas c,int page,float t,boolean media,GaugeLayout gauges,int retro,int apex,FormulaSkin wheel){
        accent=Theme.current().accent;
        fade=clamp((1-t)*5);
        // Low ambient light rises as the face seats. Do not blank out the live instruments.
        if(t<.3f&&page!=DRAG)box(c,0,52,800,480,0xff03080c,.37f*(1-t/.3f));
        switch(page){
            case OVERVIEW:
                for(int j=0;j<40;j++){
                    float v=j/40f,x=327+v*242,y=157-23*Math.min(1,v*1.8f);
                    float strength=clamp(1-Math.abs(sweep(t)-v)*6);
                    if(strength>0)line(c,x+6,y-13,x+8,y-20,4,accent,strength);
                }
                rails(c,16,784,217,t,accent);
                for(int i=0;i<3;i++)rail(c,12,788,227+84*i,delay(t,.12f+i*.09f),i==1?GOLD:i==2?MINT:accent);
                break;
            case F1:
                wheel.align(c);
                accent=wheel.accent();
                formula(c,t,media,wheel);
                break;
            case GAUGES:
                if(gauges!=null)gauges(c,t,gauges);
                break;
            case GRAPHS:
                for(int i=0;i<3;i++){
                    float top=GraphLayout.top(i),f=delay(t,i*.09f);
                    int ink=i==0?accent:i==1?MINT:GOLD;
                    scan(c,276,top+15,765,top+96,f,ink);
                    rail(c,15,195,top+122,f,ink);
                }
                break;
            case PERFORMANCE:
                rim(c,142,193,102,127,286,t,accent);
                rim(c,449,193,102,127,286,t,MINT);
                scan(c,596,66,782,462,delay(t,.18f),accent);
                rails(c,18,576,340,delay(t,.15f),accent);
                break;
            case TAXI:
                glint(c,53,124,611,332,t);
                break;
            case RECORDS:
                for(int i=0;i<5;i++)rim(c,91.2f+i*154.4f,367,69,135,270,delay(t,i*.048f),i==1?GOLD:i==3?MINT:accent);
                rail(c,15,785,254,t,accent);
                break;
            case RACE:
                rim(c,400,212,96,116,308,t,accent);
                rails(c,12,788,70,t,accent);
                rail(c,15,290,188,delay(t,.16f),accent);
                rail(c,785,510,188,delay(t,.16f),accent);
                break;
            case LAMBDA:
                for(int i=0;i<2;i++){
                    float x=i==0?172:628;
                    for(int side=-1;side<=1;side+=2)
                        trace(c,x+126*side,446,x+40*side,108,t,i==0?ICE:MINT);
                }
                break;
            case TACHO:
                rim(c,400,258,184,135,270,t,accent);
                rim(c,400,258,97,135,270,delay(t,.08f),ICE);
                break;
            case NIGHT:
                fade*=.53f;
                rim(c,400,237,171,134,272,t,0xff87bbdf);
                break;
            case HUD:
                rim(c,400,270,173,135,270,t,ICE);
                trace(c,150,432,150,102,t,MINT);
                trace(c,650,432,650,102,t,MINT);
                break;
            case GCIRCLE:
                rim(c,236,268,191,90,360,t,accent);
                echo(c,236,268,173,t,accent);
                for(int i=0;i<3;i++)rail(c,480,779,198+49*i,delay(t,.1f+i*.09f),MINT);
                break;
            case WARP:
                for(int i=0;i<3;i++)echo(c,400,222,144,delay(t,i*.15f),i==1?0xffac9fff:ICE);
                rim(c,400,222,130,147,246,t,ICE);
                break;
            case DRAG:
                // A pair of cool streaks runs along the guardrails, never across a signal lens.
                for(int side=-1;side<=1;side+=2){
                    trace(c,134+side*71,333,134+side*134,351,t,ICE);
                    trace(c,134+side*75,349,134+side*134,389,delay(t,.07f),ICE);
                }
                trace(c,268,480,268,52,t,accent);
                rail(c,286,782,193,delay(t,.12f),ICE);
                rail(c,286,782,343,delay(t,.23f),accent);
                break;
            case CASSETTE:
                if(t>.49f)glint(c,38,70,509,344,delay(t,.49f));
                rim(c,662,168,90,207,126,delay(t,.12f),GOLD);
                rim(c,662,294,90,207,126,delay(t,.18f),GOLD);
                rail(c,562,762,357,delay(t,.34f),MINT);
                break;
            case SHOW:
                rim(c,400,252,158,140,260,t,accent);
                rim(c,686,247,87,0,360,delay(t,.16f),accent);
                scan(c,28,102,205,378,delay(t,.12f),accent);
                break;
            case CIRCUIT:
                echo(c,242,265,167,t,accent);
                scan(c,18,106,466,456,t,accent);
                rail(c,487,780,146,delay(t,.12f),accent);
                break;
            case RETRO:
                RetroFascia.align(c,retro);
                retro(c,retro,t);
                break;
            case APEX:
                rim(c,207,260,197,135,270,t,accent);
                if(apex==0)rim(c,526,238,98,135,270,delay(t,.12f),ICE);
                else scan(c,420,124,782,414,delay(t,.1f),apex==1?ICE:MINT);
                rail(c,419,784,116,t,accent);
                break;
        }
        c.restore();
    }

    private void formula(Canvas c,float t,boolean media,FormulaSkin wheel){
        if(!wheel.standard()){
            FormulaLayout.Box gear=wheel.layout.gear(media);
            trace(c,107,128,693,128,t,accent);
            glint(c,gear.x,gear.y,gear.x+gear.w,gear.y+gear.h,delay(t,.16f));
            FormulaLayout.Box[] fields=wheel.layout.fields(media);
            for(int i=0;i<fields.length;i++){
                FormulaLayout.Box b=fields[i];
                rail(c,b.x,b.x+b.w,b.y+b.h-1,delay(t,.2f+.09f*i),accent);
            }
            if(media)glint(c,516,135,666,285,delay(t,.35f));
            return;
        }
        int cx=media?292:400,half=media?67:87;
        for(int side=-1;side<=1;side+=2){
            trace(c,side<0?106:694,118,cx,118,t,ICE);
            trace(c,cx+side*(half+3),128,cx+side*(half+3),332,delay(t,.15f),accent);
        }
        glint(c,cx-half,132,cx+half,330,delay(t,.24f));
        if(media)glint(c,516,135,666,285,delay(t,.35f));
        else rails(c,107,693,340,delay(t,.31f),ICE);
    }

    private void gauges(Canvas c,float t,GaugeLayout g){
        float size=g.dense()?124f/190:1;
        for(int i=0;i<g.count();i++){
            float x=g.left(i)+g.width()/2,y=g.top(i)+18*remaining(t,.02f*i,.47f);
            float f=delay(t,.02f*i);
            if(g.style(i)==0)rim(c,x,y+113*size,82*size,140,260,f,accent);
            else rails(c,g.left(i)+14,g.left(i)+g.width()-14,y+42*size,f,accent);
        }
    }

    private void retro(Canvas c,int style,float t){
        int ink=PHOSPHOR[style];
        if(style==1||style==7){
            float x=style==1?252:205,y=style==1?278:282,r=style==1?144:173;
            rim(c,x,y,r,140,260,t,ink);
            rim(c,800-x,y,r,140,260,t,ink);
            return;
        }
        // A single soft pulse inside the existing glass. Keep the trim, legends and warnings clear.
        if(backlights[style]==null){
            int rgb=ink&0xffffff;
            backlights[style]=new RadialGradient(0,0,100,
                new int[]{0x38000000|rgb,0x15000000|rgb,rgb},new float[]{0,.55f,1},Shader.TileMode.CLAMP);
        }
        p.setStyle(Paint.Style.FILL);
        p.setShader(backlights[style]);
        p.setColor(color(WHITE,sweep(t)));
        switch(style){
            case 0: // Twin pods
                glow(c,205,264,178,151);glow(c,595,264,178,151);break;
            case 2:glow(c,400,120,99,50);break;
            case 3:glow(c,400,201,197,141);break;
            // The two landscape displays already have a sun on their horizon.
            case 4:glow(c,400,305,135,111);break;
            case 5:glow(c,301,122,103,60);break;
            case 6:glow(c,400,240,136,149);break;
            case RETRO_VFD:
                glow(c,178,253,144,69);glow(c,550,253,216,69);break;
        }
        p.setShader(null);
    }

    private void glow(Canvas c,float x,float y,float rx,float ry){
        c.save();c.translate(x,y);c.scale(rx/100,ry/100);
        c.drawCircle(0,0,100,p);
        c.restore();
    }

    /** Full-screen surfaces have their own clock. Keep the cockpit controls and scene unobstructed. */
    void full(Canvas c,int page,float t){
        fade=clamp((1-t)*5);
        if(page==NEON){
            // Two pixel trails stream from the vanishing point, outside the car and HUD.
            for(int side=-1;side<=1;side+=2)for(int i=0;i<12;i++){
                float f=t*1.34f-i*.029f;
                if(f<=0||f>=1)continue;
                float q=f*f;
                int x=Math.round((400+side*(42+370*q))/4)*4,y=Math.round((258+127*q)/4)*4;
                int w=4+(int)(q*5)*4;
                box(c,x-w,y,x+w,y+4+(int)(q*2)*4,side<0?0xff52f9ff:0xffff529b,(12-i)/12f);
            }
        }else if(page==CAR3D){
            for(int side=-1;side<=1;side+=2){
                float x=400+side*(177+183*(1-remaining(t,0,.72f)));
                // Reflections on the floor split outwards with the framing marks.
                float light=400+side*360*(1-remaining(t,.03f,.88f));
                float shine=clamp(t*7)*clamp((.88f-t)*2);
                for(int i=0;i<4;i++){
                    float span=100-i*22;
                    line(c,light-span,383,light+span,383,13-i*3,ICE,.08f*shine);
                }
                line(c,light-35,383,light+35,383,1.5f,WHITE,.85f*shine);
                trace(c,x,233,x,86,t,ICE);
                trace(c,x,233,x,398,t,ICE);
                for(int edge=0;edge<2;edge++){
                    int y=edge==0?86:398;
                    line(c,x,y,x-side*46,y,2,ICE,.85f);
                    line(c,x,y,x,y+(edge==0?22:-22),2,WHITE,.88f);
                    line(c,x-side*52,y,x-side*63,y,2,0xffff4258,.9f);
                }
            }
            rails(c,18,782,65,t,ICE);
        }
    }

    private static float clamp(float f){return Math.max(0,Math.min(1,f));}
    private static float delay(float t,float start){return clamp((t-start)/(1-start));}
    private int color(int ink,float strength){return (ink&0xffffff)|(Math.round(255*clamp(strength*fade))<<24);}
    private void box(Canvas c,float l,float y,float r,float b,int ink,float strength){
        p.setStyle(Paint.Style.FILL);p.setColor(color(ink,strength));c.drawRect(l,y,r,b,p);
    }
    private void line(Canvas c,float x,float y,float ex,float ey,float w,int ink,float strength){
        p.setStyle(Paint.Style.STROKE);p.setColor(color(ink,strength));p.setStrokeWidth(w);
        c.drawLine(x,y,ex,ey,p);
    }
    private void arc(Canvas c,float x,float y,float r,float a,float length,float w,int ink,float strength){
        if(Math.abs(length)<.5f)return;
        p.setStyle(Paint.Style.STROKE);p.setColor(color(ink,strength));p.setStrokeWidth(w);
        rect.set(x-r,y-r,x+r,y+r);
        c.drawArc(rect,KeyPath.arc(a),KeyPath.arc(length),false,p);
    }

    /** Tapered light on the outer bezel, then a cooler, shorter return stroke. */
    private void rim(Canvas c,float x,float y,float r,float start,float angle,float t,int ink){
        if(t<=0||t>=1)return;
        float end=sweep(t)*angle,head=start+end;
        int dir=t<.54f?1:-1;
        float trail=Math.min(dir>0?end:angle-end,dir>0?88:55);
        float w=r<75?2.5f:4;
        arc(c,x,y,r,start,end,1.5f,ink,.6f);
        // Rotate the canvas so Android 4.2 can reuse the fixed-length trail arcs as the head moves.
        c.save();c.translate(x,y);c.rotate(head);
        if(r>=90&&trail>5){
            double step=Math.toRadians(-dir*trail/24f);
            float dx=1,dy=0,cs=(float)Math.cos(step),sn=(float)Math.sin(step);
            int n=0;
            for(int j=0;j<24;j++){
                float inner=r-(10-j*.29f);
                ticks[n++]=dx*(r-2);
                ticks[n++]=dy*(r-2);
                ticks[n++]=dx*inner;
                ticks[n++]=dy*inner;
                float nextX=dx*cs-dy*sn;
                dy=dx*sn+dy*cs;
                dx=nextX;
            }
            p.setStyle(Paint.Style.STROKE);p.setColor(color(ink,.74f));p.setStrokeWidth(2);
            c.drawLines(ticks,0,n,p);
        }
        arc(c,0,0,r,-dir*trail,dir*trail,w+9,ink,.12f);
        arc(c,0,0,r,-dir*trail,dir*trail,w,ink,.42f);
        arc(c,0,0,r,-dir*trail*.60f,dir*trail*.60f,w,ink,.96f);
        arc(c,0,0,r,-dir*trail*.22f,dir*trail*.22f,w,WHITE,.94f);
        line(c,r-w*2,0,r+w*1.5f,0,3,WHITE,1);
        c.restore();
    }

    private void echo(Canvas c,float x,float y,float radius,float t,int ink){
        if(t<=0||t>=1)return;
        float r=radius*(1-(1-t)*(1-t));
        arc(c,x,y,r,0,360,10,ink,.12f*(1-t));
        arc(c,x,y,r,0,360,2,ink,.86f*(1-t));
    }
    private void rails(Canvas c,float l,float r,float y,float t,int ink){
        rail(c,(l+r)/2,l,y,t,ink);rail(c,(l+r)/2,r,y,t,ink);
    }
    private void rail(Canvas c,float l,float r,float y,float t,int ink){trace(c,l,y,r,y,t,ink);}
    private void trace(Canvas c,float x,float y,float ex,float ey,float t,int ink){
        if(t<=0||t>=1)return;
        float head=clamp(t*1.36f),tail=clamp(t*1.36f-.36f);
        float dx=ex-x,dy=ey-y;
        line(c,x,y,x+dx*head,y+dy*head,1,ink,.40f);
        line(c,x+dx*tail,y+dy*tail,x+dx*head,y+dy*head,10,ink,.14f);
        line(c,x+dx*tail,y+dy*tail,x+dx*head,y+dy*head,3,ink,.91f);
        float core=.72f*head+.28f*tail;
        line(c,x+dx*core,y+dy*core,x+dx*head,y+dy*head,2,WHITE,1);
    }
    private void scan(Canvas c,float l,float top,float r,float bottom,float t,int ink){
        if(t<=0||t>=1)return;
        float x=l+(r-l)*t;
        box(c,Math.max(l,x-36),top,x,bottom,ink,.06f);
        box(c,Math.max(l,x-12),top,x,bottom,ink,.13f);
        line(c,x,top,x,bottom,2,ink,.81f);
        line(c,x-4,top,x+4,top,3,WHITE,1);
        line(c,x-4,bottom,x+4,bottom,3,WHITE,1);
    }
    private void glint(Canvas c,float l,float top,float r,float bottom,float t){
        if(t<=0||t>=1)return;
        float x=l-160+(r-l+320)*t;
        c.save();c.clipRect(l,top,r,bottom);
        line(c,x+98,top,x-98,bottom,62,WHITE,.14f);
        line(c,x+149,top,x-47,bottom,13,WHITE,.27f);
        c.restore();
    }
}
