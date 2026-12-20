package com.veloster.vehicle;

/**
 * GPS lap timing on a known circuit (track). The line sits at the track's first point, across its first stretch. Where
 * the track's points run in the driving direction only a crossing that way starts lap 1, so driving in from the pits or
 * a service road, or GPS wander at the line, cannot set it backwards; elsewhere the first crossing at walking pace or
 * more (MOVING_MPS), either way round, starts lap 1 and fixes the direction. The out lap before that is not timed. After that a lap ends whenever the segment
 * between two fixes crosses the line (HALF_M either side) going the same way, at least MIN_LAP_MS after the last one;
 * the crossing time is interpolated along the segment, so a 1 Hz receiver still gives about a tenth of a second.
 * Each fix also records how far round the lap the car is and when, so the live gap to the best lap (gap) compares
 * the same distance on both. Positions are metres east / north of the line. No Android: host-tested.
 */
public final class CircuitLap {
    static final double HALF_M=30;
    static final long MIN_LAP_MS=20000,MIN_RUN_MS=5000;
    static final double MOVING_MPS=5;
    static final int MAX_POINTS=3000;   // ponytail: about 50 min at 1 Hz in one lap; longer laps drop the map line, not the timing
    /** No track, timing, or waiting for the first crossing. */
    public static final int NONE=0,TIMING=2,WAIT=3;
    private int state=NONE;
    /** Local frame: origin and metres per degree of longitude there. */
    private double lat0=Double.NaN,lon0,kx;
    /** The line: a point and the unit direction the car crosses it. */
    private double ax,ay,hx,hy;
    private TrackPath path;
    /** 내 코스 구간: timed from the start line to a finish line at the far end, then waiting for the start again. */
    private boolean sprint;
    private double fx,fy,fhx,fhy;
    /** +1 when the car drives the track in the order of its points, -1 the other way. */
    private int sense=1;
    private boolean known;
    /** The last fix in metres and its time, and the one before (for the car's speed between fixes). */
    private double px=Double.NaN,py,qx=Double.NaN,qy;
    private long pt,qt;
    public int laps;
    /** Last and best lap (ms), -1 before one; the current lap's start (fix clock, ms). */
    public long last=-1,best=-1,startAt;
    /** The best lap before the last one finished, for the delta (-1: none). */
    public long bestBefore=-1;
    /** At the last fix: ms behind (+) or ahead (-) of the best lap at the same distance; Long.MIN_VALUE before one. */
    public long gap=Long.MIN_VALUE;
    private float[] cur=new float[256];
    private int curN;
    /** This lap's and the best lap's distance (m from the line) and time (ms from its start) at each fix. */
    private double[] curS=new double[128],bestS;
    private long[] curT=new long[128],bestT;
    /** The car's speed (km/h, NaN unknown) at each of those samples, and the latest one to store with the next fix. */
    private float[] curV=new float[128],bestV;
    public float speedNow=Float.NaN;
    /** At the last fix: km/h faster (+) or slower (-) than the best lap at the same distance; NaN without one. */
    public float speedGap=Float.NaN;
    private int curSN;

    // Elapsed milliseconds at the two intermediate lines, in driving order.
    // Only consecutive forward GPS samples may bracket a line.
    private final double[] boundaries={1.0/3,2.0/3};
    private final long[] crossings={-1,-1};
    final long[] finishedSectors={-1,-1,-1};
    /** Speed (km/h) at the two sector lines and the finish line, this lap and the last finished one (NaN unknown). */
    private final float[] traps={Float.NaN,Float.NaN};
    final float[] finishedTraps={Float.NaN,Float.NaN,Float.NaN};
    /** The last finished lap's distance (m) and time (ms) at each fix, for its trace. */
    double[] finishedS=new double[0];
    long[] finishedT=new long[0];
    void gates(int first,int second){
        boundaries[0]=first/100000.0;boundaries[1]=second/100000.0;
    }
    long firstSplit(){return crossings[0];}
    long secondSplit(){return crossings[1];}
    private void clearSplits(){crossings[0]=crossings[1]=-1;traps[0]=traps[1]=Float.NaN;}
    private void split(double s,long t){
        if(curSN==0||crossings[1]>=0)return;
        double prev=curS[curSN-1],step=s-prev;
        long start=curT[curSN-1],dt=t-start;
        if(dt<=0||dt>=5000||step<=0||step>dt*.1+15)return;
        int next=crossings[0]<0?0:1;
        double line=boundaries[next]*path.length;
        if(prev<line&&line<=s){crossings[next]=start+Math.round((line-prev)/step*dt);traps[next]=speedNow;}
    }
    private void finishSplits(long ms){
        long a=crossings[0],b=crossings[1];
        finishedSectors[0]=a>0&&a<ms?a:-1;
        finishedSectors[1]=b>a&&a>0&&b<ms?b-a:-1;
        finishedSectors[2]=b>0&&b<ms?ms-b:-1;
        finishedTraps[0]=a>0?traps[0]:Float.NaN;finishedTraps[1]=b>0?traps[1]:Float.NaN;finishedTraps[2]=speedNow;
        clearSplits();
    }

    public int state(){return state;}
    public void reset(){clearSplits();sense=1;state=NONE;lat0=Double.NaN;px=Double.NaN;qx=Double.NaN;path=null;laps=0;last=-1;best=-1;bestBefore=-1;gap=Long.MIN_VALUE;speedGap=Float.NaN;curN=0;curSN=0;bestS=null;bestV=null;}
    boolean reverse(){return sense<0;}
    /** Never interpolate a crossing through a GPS outage or a trip off the course. */
    void interrupt(){
        clearSplits();
        if(state==TIMING)state=WAIT;
        px=qx=Double.NaN;gap=Long.MIN_VALUE;speedGap=Float.NaN;curN=curSN=0;
    }
    /** Time laps on track p, its points in metres east / north of (lat, lon); directionKnown: they run the driving way. */
    public void track(double lat,double lon,TrackPath p,boolean directionKnown){
        reset();lat0=lat;lon0=lon;kx=111320*Math.cos(Math.toRadians(lat));path=p;known=directionKnown||p.open;sprint=p.open;
        double[] a=p.at(0),b=p.at(1);double n=Math.hypot(b[0]-a[0],b[1]-a[1]);
        ax=a[0];ay=a[1];hx=(b[0]-a[0])/n;hy=(b[1]-a[1])/n;state=WAIT;
        if(sprint){double[] e=p.at(p.length),d=p.at(p.length-Math.min(10,p.length/2));double m=Math.hypot(e[0]-d[0],e[1]-d[1]);
            fx=e[0];fy=e[1];fhx=m==0?hx:(e[0]-d[0])/m;fhy=m==0?hy:(e[1]-d[1])/m;}
    }
    /** A GPS fix: degrees and the fix time in ms (any steady clock). Without a track it only keeps the position. */
    public void fix(double lat,double lon,long tMs){
        if(Double.isNaN(lat0)){lat0=lat;lon0=lon;kx=111320*Math.cos(Math.toRadians(lat));}
        double x=(lon-lon0)*kx,y=(lat-lat0)*110540;
        if(sprint&&!Double.isNaN(px)&&state==TIMING){
            // the finish line at the far end: the run is over, and the next one starts at the start line again
            double sp=(px-fx)*fhx+(py-fy)*fhy,sc=(x-fx)*fhx+(y-fy)*fhy;
            if(sp<0&&sc>=0){
                double f=-sp/(sc-sp),ix=px+f*(x-px),iy=py+f*(y-py);
                long t=pt+Math.round(f*(tMs-pt));
                if(Math.abs((ix-fx)*-fhy+(iy-fy)*fhx)<=HALF_M&&t-startAt>=MIN_RUN_MS){
                    long run=t-startAt;finishSplits(run);last=run;bestBefore=best;best=best<0?run:Math.min(best,run);laps++;
                    sample(path.length,run);finishedS=java.util.Arrays.copyOf(curS,curSN);finishedT=java.util.Arrays.copyOf(curT,curSN);
                    if(run==best){bestS=java.util.Arrays.copyOf(curS,curSN);bestT=java.util.Arrays.copyOf(curT,curSN);bestV=java.util.Arrays.copyOf(curV,curSN);}
                    state=WAIT;gap=Long.MIN_VALUE;speedGap=Float.NaN;curN=0;curSN=0;
                    qx=px;qy=py;qt=pt;px=x;py=y;pt=tMs;
                    return;
                }
            }
        }
        if(!Double.isNaN(px)&&state!=NONE&&!(sprint&&state==TIMING)){
            double sp=(px-ax)*hx+(py-ay)*hy,sc=(x-ax)*hx+(y-ay)*hy;
            boolean across=state==WAIT&&!known?(sp<0)!=(sc<0)&&Math.hypot(x-px,y-py)*1000>=MOVING_MPS*(tMs-pt):sp<0&&sc>=0;
            if(across){
                double f=-sp/(sc-sp),ix=px+f*(x-px),iy=py+f*(y-py);
                long t=pt+Math.round(f*(tMs-pt));
                if(Math.abs((ix-ax)*-hy+(iy-ay)*hx)<=HALF_M){
                    if(state==WAIT){
                        if(sc<sp){hx=-hx;hy=-hy;}   // moving against the guessed direction (sp may be exactly 0)
                        sense=hx*(path.at(1)[0]-ax)+hy*(path.at(1)[1]-ay)>0?1:-1;
                        clearSplits();state=TIMING;startAt=t;
                        curN=0;add(ix,iy);curSN=0;sample(0,0);
                    }else if(t-startAt>=MIN_LAP_MS){
                        long lap=t-startAt;finishSplits(lap);last=lap;bestBefore=best;best=best<0?lap:Math.min(best,lap);laps++;startAt=t;
                        sample(path.length,lap);finishedS=java.util.Arrays.copyOf(curS,curSN);finishedT=java.util.Arrays.copyOf(curT,curSN);
                        if(lap==best){bestS=java.util.Arrays.copyOf(curS,curSN);bestT=java.util.Arrays.copyOf(curT,curSN);bestV=java.util.Arrays.copyOf(curV,curSN);}
                        curN=0;add(ix,iy);curSN=0;sample(0,0);
                    }
                }
            }
        }
        if(state==TIMING){
            add(x,y);
            double s=path.along(x,y);if(sense<0)s=(path.length-s)%path.length;
            long e=tMs-startAt;
            if(s>path.length*0.75&&e<15000)s=0;   // just past the line, but placed a little behind it
            split(s,e);sample(s,e);
            gap=bestS==null?Long.MIN_VALUE:e-bestAt(s);
            float v=bestS==null?Float.NaN:bestSpeedAt(s);
            speedGap=Float.isNaN(v)||Float.isNaN(speedNow)?Float.NaN:speedNow-v;
        }
        qx=px;qy=py;qt=pt;px=x;py=y;pt=tMs;
    }
    private void add(double x,double y){
        if(curN+2>MAX_POINTS*2)return;
        if(curN+2>cur.length)cur=java.util.Arrays.copyOf(cur,cur.length*2);
        cur[curN++]=(float)x;cur[curN++]=(float)y;
    }
    /** Distance and time on the lap in progress; a fix placed behind the last one is left out. */
    private void sample(double s,long t){
        if(curSN>0&&s<curS[curSN-1])return;
        if(curSN==curS.length){curS=java.util.Arrays.copyOf(curS,curSN*2);curT=java.util.Arrays.copyOf(curT,curSN*2);curV=java.util.Arrays.copyOf(curV,curSN*2);}
        curS[curSN]=s;curT[curSN]=t;curV[curSN]=speedNow;curSN++;
    }
    /** The best lap's time at distance s, between its samples. */
    private long bestAt(double s){
        int i=0;while(i<bestS.length-2&&bestS[i+1]<s)i++;
        double seg=bestS[i+1]-bestS[i],f=seg<=0?0:Math.max(0,Math.min(1,(s-bestS[i])/seg));
        return bestT[i]+Math.round(f*(bestT[i+1]-bestT[i]));
    }
    /** The best lap's speed at distance s, between its samples (NaN where it was not known). */
    private float bestSpeedAt(double s){
        if(bestV==null||bestS.length<2)return Float.NaN;
        int i=0;while(i<bestS.length-2&&bestS[i+1]<s)i++;
        double seg=bestS[i+1]-bestS[i],f=seg<=0?0:Math.max(0,Math.min(1,(s-bestS[i])/seg));
        float a=bestV[i],b=bestV[i+1];
        return Float.isNaN(a)?b:Float.isNaN(b)?a:(float)(a+f*(b-a));
    }
    /** The current lap's path so far (x, y pairs; count = curPoints()). */
    public float[] curPath(){return cur;}
    public int curPoints(){return curN/2;}
    /** Where the car is, in metres (NaN before a fix); the fix before (NaN before two) and the time between them. */
    public double x(){return px;}
    public double y(){return py;}
    public double prevX(){return qx;}
    public double prevY(){return qy;}
    public long gapMs(){return pt-qt;}
    /** The line: its point and crossing direction (unit). */
    public double lineX(){return ax;}
    public double lineY(){return ay;}
    public double dirX(){return hx;}
    public double dirY(){return hy;}
}
