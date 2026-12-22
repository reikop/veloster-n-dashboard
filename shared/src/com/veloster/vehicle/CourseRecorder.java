package com.veloster.vehicle;

/**
 * 내 코스 만들기: the driver starts recording where the start line should be and drives the course once. Coming back
 * within CLOSE_M of the start after at least MIN_LOOP_M makes a loop course; 여기서 끝 makes a point-to-point course
 * (start line here, finish line where it ended). The result is one Circuits.setCustom line. No Android: host-tested.
 */
public final class CourseRecorder {
    public static final CourseRecorder LIVE=new CourseRecorder();
    static final double STEP_M=5,CLOSE_M=25,MIN_LOOP_M=400,MIN_SPRINT_M=100;
    static final int MAX_POINTS=6000;   // 30 km at 5 m

    private boolean on;
    private double lat0,lon0,kx,lastX,lastY,travelled,far;
    private int[] pts;   // 1e-5 degrees, latitude then longitude
    private int n;

    public synchronized boolean recording(){return on;}
    /** Metres recorded so far. */
    public synchronized int metres(){return (int)Math.round(travelled);}
    public synchronized void start(double lat,double lon){
        on=true;lat0=lat;lon0=lon;kx=111320*Math.cos(Math.toRadians(lat));travelled=0;far=0;n=0;lastX=0;lastY=0;
        pts=new int[512];add(lat,lon);
    }
    public synchronized void cancel(){on=false;n=0;pts=null;}
    /** A GPS fix while recording; the finished loop course's line (see Circuits.setCustom) once it closes, else null. */
    public synchronized String fix(double lat,double lon,String id,String name){
        if(!on)return null;
        double x=(lon-lon0)*kx,y=(lat-lat0)*110540,step=Math.hypot(x-lastX,y-lastY);
        if(step<STEP_M)return null;
        if(step>500){cancel();return null;}   // a jump: no course from that
        travelled+=step;lastX=x;lastY=y;
        double home=Math.hypot(x,y);far=Math.max(far,home);
        if(travelled>=MIN_LOOP_M&&far>=4*CLOSE_M&&home<=CLOSE_M){on=false;return line(id,name,"loop");}
        if(n/2>=MAX_POINTS){cancel();return null;}
        add(lat,lon);
        return null;
    }
    /** 여기서 끝: the point-to-point course recorded so far, or null when it is too short. */
    public synchronized String finish(String id,String name){
        if(!on||travelled<MIN_SPRINT_M||n<8)return null;
        on=false;return line(id,name,"sprint");
    }
    private void add(double lat,double lon){
        if(n+2>pts.length)pts=java.util.Arrays.copyOf(pts,pts.length*2);
        pts[n++]=(int)Math.round(lat*1e5);pts[n++]=(int)Math.round(lon*1e5);
    }
    private String line(String id,String name,String kind){
        String clean=name.replace('\t',' ').replace('\n',' ');
        String path=encode(java.util.Arrays.copyOf(pts,n));pts=null;
        return id+"\t"+clean+"\t"+Math.round(travelled)+"\t"+path+"\t"+kind;
    }
    /** Google polyline encoding of latitude / longitude pairs in 1e-5 degrees (TaxiZones.polyline reads it back). */
    static String encode(int[] p){
        StringBuilder b=new StringBuilder();int lat=0,lon=0;
        for(int i=0;i+1<p.length;i+=2){value(b,p[i]-lat);value(b,p[i+1]-lon);lat=p[i];lon=p[i+1];}
        return b.toString();
    }
    private static void value(StringBuilder b,int v){
        int s=v<0?~(v<<1):v<<1;
        while(s>=0x20){b.append((char)((0x20|(s&0x1f))+63));s>>>=5;}
        b.append((char)(s+63));
    }
}
