package com.veloster.vehicle;

/** Short, time-based motion for the selected tab and gauge graphics. Never interpolates a displayed number or warning. */
final class DashMotion {
    private static final long TAB_MS=210, GAUGE_MS=95;
    private final float[] from=new float[Telemetry.LABELS.length], to=new float[Telemetry.LABELS.length];
    private final long[] since=new long[Telemetry.LABELS.length],seen=new long[Telemetry.LABELS.length];
    private int page=-1;
    private long tabStart,until;
    private float oldX,oldWidth,x,width;

    // Start on the first drawable frame, including pages that need to load a GL scene first.
    static final long ENTRY_MS=1080, DRAG_ENTRY_MS=1440, TAXI_ENTRY_MS=1800;
    private int entering=-1;
    private long entryStart=-1;
    private float phase=1;

    void enter(int target){entering=target;entryStart=-1;phase=0;}
    void cancelEntry(){entering=-1;entryStart=-1;phase=1;}
    boolean entering(int target){return entering>=0&&entering==target;}
    float phase(){return phase;}
    boolean advance(int target,long now){
        if(!entering(target))return false;
        if(entryStart<0)entryStart=now;
        long age=now-entryStart;
        long duration=target==DashboardPage.DRAG?DRAG_ENTRY_MS:target==DashboardPage.TAXI?TAXI_ENTRY_MS:ENTRY_MS;
        if(age>=duration||age<0){cancelEntry();return false;}
        phase=age/(float)duration;
        return true;
    }
    /** Fraction of travel left in a staggered reveal. Clamped so the rest pose is exact. */
    static float remaining(float t,float delay,float length){
        float u=1-Math.min(1,Math.max(0,(t-delay)/length));
        return u*u*u;
    }
    /** A light traverses the bezel and returns, without moving a sensor needle. */
    static float sweep(float t){
        float f=Math.max(0,Math.min(1,t));
        f=f<.54f?f/.54f:(1-f)/.46f;
        return f*f*(3-2*f);
    }

    DashMotion(){java.util.Arrays.fill(to,Float.NaN);}
    private static float ease(long age,long duration){
        float k=1-Math.max(0,Math.min(1,age/(float)duration));
        return 1-k*k*k;
    }
    boolean active(long now){return now<until;}
    void select(int next,float left,float w,long now){
        if(next!=page){
            oldX=page<0?left:x;oldWidth=page<0?w:width;
            if(page>=0){tabStart=now;until=now+TAB_MS;}
            page=next;
            java.util.Arrays.fill(to,Float.NaN);
        }
        float t=ease(now-tabStart,TAB_MS);
        x=oldX+(left-oldX)*t;width=oldWidth+(w-oldWidth)*t;
    }
    float left(){return x;}
    float width(){return width;}
    /** Start a new leg at the current position, even if another reading arrives before the previous leg ends. */
    float gauge(int signal,float target,long now){
        float last=to[signal];
        boolean gap=now-seen[signal]>1000;
        seen[signal]=now;
        if(Float.isNaN(target)||Float.isNaN(last)||gap){
            from[signal]=to[signal]=target;since[signal]=now;
            return target;
        }
        float v=from[signal]+(last-from[signal])*ease(now-since[signal],GAUGE_MS);
        if(target!=last){
            from[signal]=v;to[signal]=target;since[signal]=now;
            if(Math.abs(target-v)>.003f)until=Math.max(until,now+GAUGE_MS);
        }
        return v;
    }
}
