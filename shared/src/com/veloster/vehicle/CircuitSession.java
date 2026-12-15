package com.veloster.vehicle;

/** One timer and record writer per process. Fixes and selection belong to the
 * UI thread. PAN readers take a single consistent snapshot under this lock. */
public final class CircuitSession {
    public static final CircuitSession LIVE=new CircuitSession();
    private static final long STALE_MS=GpsFix.STALE_MS;
    private boolean onTrack;
    final CircuitLap lap=new CircuitLap();
    private int seen=-1;
    /** The circuit the car is at (-1: none) and its track in the lap's metres. */
    int circuit=-1;
    float[] track;
    TrackPath trackPath;
    private CornerPeaks corners;
    private double along;
    /** The last fix's time on the fix clock and when it was taken, to run the lap clock between fixes. */
    long fixT,fixNano;
    /** Top speed this lap and the last one (km/h), and the laps seen, to roll them over. */
    float vmax=Float.NaN,lastVmax=Float.NaN;
    private int lapsSeen;
    // KIC full course only. Fractions of the local centreline in 1/100000 units,
    // estimated from the two intermediate markers on the FIA 2013 Korean GP map.
    // webapp.py reads the same values for the offline maps.
    static final int[] KIC_GATES={52600,79600};
    static final int[] VIRTUAL_GATES={33333,66667};
    private final long[][] recent=new long[5][];
    private final long[] sectorBest={-1,-1,-1};
    private long[] bestRow;
    private int count;

    private void recordLap(){
        long[] row={lap.laps,lap.last,lap.finishedSectors[0],lap.finishedSectors[1],lap.finishedSectors[2]};
        System.arraycopy(recent,0,recent,1,recent.length-1);
        recent[0]=row;
        count=Math.min(count+1,recent.length);
        if(bestRow==null||row[1]<bestRow[1])bestRow=row;
        for(int i=0;i<3;i++){
            long ms=row[i+2];
            if(ms>0&&(sectorBest[i]<0||ms<sectorBest[i]))sectorBest[i]=ms;
        }
    }
    // Row order: lap number, total ms, S1 ms, S2 ms, S3 ms. Missing splits stay unknown.
    private String history(){
        StringBuilder b=new StringBuilder(272);
        b.append(",\"crossings\":[").append(lap.firstSplit()).append(',').append(lap.secondSplit());
        b.append("],\"sectorBest\":").append(java.util.Arrays.toString(sectorBest));
        b.append(",\"bestRow\":").append(java.util.Arrays.toString(bestRow)).append(",\"recent\":[");
        for(int i=0;i<count;i++){
            if(i>0)b.append(',');
            b.append(java.util.Arrays.toString(recent[i]));
        }
        return b.append(']').toString();
    }
    /** The circuit the driver fixed (-1: 자동), metres from the car to each track at the last fix. */
    int chosen=-1;
    final double[] dist=new double[Circuits.count()];

    synchronized void sync(){
        int q=GpsFix.seq;
        if(q!=seen&&GpsFix.any()){
            seen=q;feed(GpsFix.lat,GpsFix.lon,GpsFix.at);
        }
    }
    synchronized void lateral(float g,long at){
        if(onTrack&&lap.state()==CircuitLap.TIMING)corners.sample(g,at);
    }
    private void interrupt(){
        lap.interrupt();vmax=Float.NaN;
        if(corners!=null)corners.interrupt();
    }
    synchronized void expire(){
        if(onTrack){interrupt();onTrack=false;}
    }
    synchronized void speed(float v){
        if(lap.state()==CircuitLap.TIMING&&!Float.isNaN(v))vmax=Float.isNaN(vmax)?v:Math.max(vmax,v);
    }
    synchronized void choose(int selection){
        chosen=selection;
        int c=chosen>=0?chosen:circuit;
        if(chosen<0&&GpsFix.any()){c=Circuits.pick(GpsFix.lat,GpsFix.lon,-1);if(c<0)c=nearest();}
        if(c!=circuit||chosen>=0){circuit=c;reset();}
    }
    synchronized void reset(){
        atCircuit();seen=GpsFix.seq-1;onTrack=false;
    }
    synchronized void feed(double lat,double lon,long t){
        for(int i=0;i<dist.length;i++)dist[i]=Circuits.distanceFast(i,lat,lon);
        int c=chosen;
        if(c<0){c=Circuits.pick(lat,lon,circuit);if(c<0)c=nearest();}
        if(c!=circuit){circuit=c;atCircuit();}
        boolean near=circuit>=0&&dist[circuit]<=Circuits.OFF_M;
        if(!near||!onTrack||t<=fixT||t-fixT>=STALE_MS){
            interrupt();
        }
        onTrack=near;
        lap.fix(lat,lon,t);fixT=t;fixNano=System.nanoTime()/1000000;
        if(near){
            along=trackPath.along(lap.x(),lap.y());
            if(lap.state()==CircuitLap.TIMING)corners.fix(along,t,lap.reverse(),lap.laps!=lapsSeen);
        }
        if(lap.laps!=lapsSeen){
            if(lap.laps>lapsSeen&&lap.last>0&&circuit>=0){
                recordLap();
                Records.add(Records.lapKey(Circuits.name(circuit)),lap.last/1000f);
            }
            lapsSeen=lap.laps;lastVmax=vmax;vmax=Float.NaN;}
    }
    /** A new circuit (or none): the laps start over, on that circuit's line. */
    private void atCircuit(){
        count=0;bestRow=null;
        java.util.Arrays.fill(recent,null);
        java.util.Arrays.fill(sectorBest,-1);
        lap.reset();track=null;trackPath=null;corners=null;vmax=lastVmax=Float.NaN;lapsSeen=0;
        if(circuit<0)return;
        double[] s=Circuits.start(circuit);
        track=Circuits.outline(circuit,s[0],s[1]);trackPath=new TrackPath(track);
        corners=new CornerPeaks(Circuits.id(circuit),trackPath);
        lap.track(s[0],s[1],trackPath,Circuits.directionKnown(circuit));
        int[] gates="kic".equals(Circuits.id(circuit))?KIC_GATES:VIRTUAL_GATES;
        lap.gates(gates[0],gates[1]);
    }
    private int nearest(){int b=0;for(int i=1;i<dist.length;i++)if(dist[i]<dist[b])b=i;return b;}

    // Only a fraction of the known centreline is exported, never a GPS fix,
    // lateral offset, nearby circuit name outside the track, or raw trail.
    public synchronized String json(long now){
        if(fixT==0)return "{\"state\":\"wait\"}";
        long age=now-fixT;
        if(age<0||age>=STALE_MS)return "{\"state\":\"lost\"}";
        if(!onTrack)return "{\"state\":\"away\"}";
        boolean timing=lap.state()==CircuitLap.TIMING;
        long pos=Math.round(100000*along/trackPath.length);
        return "{\"state\":\""+(timing?"timing":"line")+"\",\"index\":"+circuit+
            ",\"position\":"+pos+",\"reverse\":"+lap.reverse()+",\"age\":"+age+
            ",\"lap\":"+(lap.laps+1)+",\"ms\":"+(timing?now-lap.startAt:0)+
            ",\"best\":"+lap.best+",\"last\":"+lap.last+
            ",\"delta\":"+(lap.gap==Long.MIN_VALUE?"null":Long.toString(lap.gap))+
            ",\"top\":"+kmh(vmax)+",\"lastTop\":"+kmh(lastVmax)+(timing?corners.json():"")+history()+"}";
    }
    private static String kmh(float v){return Float.isNaN(v)?"null":Integer.toString(Math.round(v));}
}
