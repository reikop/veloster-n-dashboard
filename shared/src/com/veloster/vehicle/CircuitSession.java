package com.veloster.vehicle;

/** One timer and record writer per process. Fixes and selection belong to the
 * UI thread. PAN readers take a single consistent snapshot under this lock. */
public final class CircuitSession {
    public static final CircuitSession LIVE=new CircuitSession();
    private static final long STALE_MS=GpsFix.STALE_MS;
    private boolean onTrack;
    CircuitLap lap=new CircuitLap();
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
    // Sector lines as fractions of the local centreline in 1/100000 units, from this track's start / finish line.
    // webapp.py reads the same values for the offline maps.
    // KIC full course: the two inner lines of a KIC sector map (after T3, and into the last section), fitted onto
    // the OSM line by its corners (about +-2 %).
    static final int[] KIC_GATES={33130,77110};
    // Inje: the timing lines AC_TIME_1 / AC_TIME_2 of the Assetto Corsa track "SideBySide Inje Circuit" v0.21
    // (SideBySide, sidebyside.co.kr; only these two positions, no track data), placed on the OSM line by fitting the
    // track's AI line onto it (8.9 m rms). Its start line is 230 m past ours (the official control line), so S1 and
    // S3 differ from the game's by that much.
    static final int[] INJE_GATES={52840,81410};
    // Taebaek: its circuit map shows corners but no timing lines, so the lap is split at its corner groups: the start
    // through 1T-2T to the 3T entry, the 3T-5T twisty part, then the 6T complex to the line.
    static final int[] TAEBAEK_GATES={43000,64000};
    // KIC permanent (National Circuit): its map (corners 1-10, no timing lines) split the same way, each line on a
    // straight: T1-T3, then T4-T7 from the straight before T4, then T8-T10 from the straight before T8.
    static final int[] KIC_PERMANENT_GATES={27000,60000};
    static final int[] VIRTUAL_GATES={33333,66667};
    /** The sector layout of the current circuit for the rankings: where its lines came from and where they sit. */
    String layout;
    static int[] gates(String id){return "kic".equals(id)?KIC_GATES:"inje".equals(id)?INJE_GATES:"taebaek".equals(id)?TAEBAEK_GATES:"kic_permanent".equals(id)?KIC_PERMANENT_GATES:VIRTUAL_GATES;}
    /** "map:" a circuit's sector map, "ac1:" Assetto Corsa's lines, "est:" thirds of the lap; the rankings compare
     *  sectors of one layout only. */
    public static String layout(String id){int[] g=gates(id);return ("kic".equals(id)||"taebaek".equals(id)||"kic_permanent".equals(id)?"map:":"inje".equals(id)?"ac1:":"est:")+g[0]+","+g[1];}
    private final long[][] recent=new long[5][];
    private final long[] sectorBest={-1,-1,-1};
    private long[] bestRow;
    private int count;

    private void recordLap(){
        long[] row={lap.laps,lap.last,lap.finishedSectors[0],lap.finishedSectors[1],lap.finishedSectors[2],
            trap(lap.finishedTraps[0]),trap(lap.finishedTraps[1]),trap(lap.finishedTraps[2])};
        System.arraycopy(recent,0,recent,1,recent.length-1);
        recent[0]=row;
        count=Math.min(count+1,recent.length);
        if(bestRow==null||row[1]<bestRow[1])bestRow=row;
        for(int i=0;i<3;i++){
            long ms=row[i+2];
            if(ms>0&&(sectorBest[i]<0||ms<sectorBest[i]))sectorBest[i]=ms;
        }
    }
    private static long trap(float kmh){return Float.isNaN(kmh)?-1:Math.round(kmh);}
    /** The optimal lap: the sum of the best time of each sector this session, -1 until every sector has one. */
    synchronized long optimal(){
        long sum=0;
        for(long ms:sectorBest){if(ms<=0)return -1;sum+=ms;}
        return sum;
    }
    // Row order: lap number, total ms, S1 ms, S2 ms, S3 ms, then the trap speeds (km/h) at the S1 and S2 lines and the
    // finish line. Missing values stay unknown (-1).
    private String history(){
        StringBuilder b=new StringBuilder(272);
        b.append(",\"crossings\":[").append(lap.firstSplit()).append(',').append(lap.secondSplit());
        b.append("],\"sectorBest\":").append(java.util.Arrays.toString(sectorBest));
        b.append(",\"optimal\":").append(optimal());
        b.append(",\"bestRow\":").append(java.util.Arrays.toString(bestRow)).append(",\"recent\":[");
        for(int i=0;i<count;i++){
            if(i>0)b.append(',');
            b.append(java.util.Arrays.toString(recent[i]));
        }
        return b.append(']').toString();
    }
    /** The circuit the driver fixed (-1: 자동), metres from the car to each track at the last fix. */
    int chosen=-1;
    double[] dist=new double[Circuits.count()];
    /** 내 코스 added or removed: the list grows or shrinks; a course that is gone is let go. */
    synchronized void coursesChanged(){
        double[] d=new double[Circuits.count()];
        java.util.Arrays.fill(d,Double.MAX_VALUE);
        System.arraycopy(dist,0,d,0,Math.min(dist.length,d.length));
        dist=d;
        if(chosen>=d.length)chosen=-1;
        if(circuit>=d.length){circuit=-1;atCircuit();}
        else if(circuit>=Circuits.builtIn())atCircuit();   // its points may have changed
    }

    synchronized void sync(){
        int q=GpsFix.seq;
        if(q!=seen&&GpsFix.any()){
            seen=q;feed(GpsFix.lat,GpsFix.lon,GpsFix.at);
        }
    }
    synchronized void lateral(float g,long at){
        if(onTrack&&lap.state()==CircuitLap.TIMING)corners.sample(g,at);
    }
    // ---- trace: speed, throttle, brake and lateral g at most 10 times a second while timing (fix clock, ms) ----
    static final int TRACE_MS=100,TRACE_MAX=24000;
    private long[] chT;
    private float[] chV,chThr,chBrk,chLat;
    private int chN;
    // The caller checks before sampling the other three channels. Recheck under
    // the session lock when writing in case a crossing or reset intervened.
    synchronized boolean wantsChannels(long at){
        return onTrack&&lap.state()==CircuitLap.TIMING&&at>=lap.startAt&&chN<TRACE_MAX
            &&(chN==0||at-chT[chN-1]>=TRACE_MS);
    }
    synchronized void channels(long at,float kmh,float throttle,float brake,float lateral){
        if(!wantsChannels(at))return;
        if(chT==null){
            int n=2048;
            chT=new long[n];chV=new float[n];chThr=new float[n];chBrk=new float[n];chLat=new float[n];
        }else if(chN==chT.length){
            int n=Math.min(chN*2,TRACE_MAX);
            chT=java.util.Arrays.copyOf(chT,n);chV=java.util.Arrays.copyOf(chV,n);
            chThr=java.util.Arrays.copyOf(chThr,n);chBrk=java.util.Arrays.copyOf(chBrk,n);chLat=java.util.Arrays.copyOf(chLat,n);
        }
        chT[chN]=at;chV[chN]=kmh;chThr[chN]=throttle;chBrk[chN]=brake;chLat[chN]=lateral;chN++;
    }
    /** The finished lap as text: a header, distance (m) against time (ms) at each fix, then the channel samples. */
    private String trace(long wall,long start){
        StringBuilder b=new StringBuilder(64+chN*28);
        b.append("VNLAP1 ").append(Circuits.id(circuit)).append(' ').append(lap.laps).append(' ').append(lap.last).append(' ')
            .append(layout).append(' ').append(wall).append(lap.reverse()?" r":" f").append("\nF ");
        for(int i=0;i<lap.finishedT.length;i++)b.append(i>0?";":"").append(lap.finishedT[i]).append(',').append(Math.round(lap.finishedS[i]*10)/10.0);
        b.append("\nC ");
        int kept=0;
        for(int i=0;i<chN;i++){
            long t=chT[i]-start;
            if(t<0||t>lap.last)continue;
            b.append(kept++>0?";":"").append(t).append(',').append(num(chV[i])).append(',').append(num(chThr[i]))
                .append(',').append(num(chBrk[i])).append(',').append(num(chLat[i]*100)/100.0);
        }
        return b.append('\n').toString();
    }
    private static double num(float v){return Float.isNaN(v)?Double.NaN:Math.round(v*10)/10.0;}
    /** Drops the samples of the lap just traced, keeping those already past the new start. */
    private void keepFrom(long start){
        int k=0;
        for(int i=0;i<chN;i++)if(chT[i]>=start){chT[k]=chT[i];chV[k]=chV[i];chThr[k]=chThr[i];chBrk[k]=chBrk[i];chLat[k]=chLat[i];k++;}
        chN=k;
    }
    private void interrupt(){
        lap.interrupt();vmax=Float.NaN;chN=0;
        if(corners!=null)corners.interrupt();
    }
    /** Last viewer left. Drop transient GPS traces, never saved courses or records. */
    synchronized void deactivate(){
        if(CourseRecorder.LIVE.recording())cancelCourse();
        circuit=chosen=-1;seen=GpsFix.seq;onTrack=false;fixT=fixNano=0;
        lap=new CircuitLap();
        clearCircuit();
        java.util.Arrays.fill(dist,Double.MAX_VALUE);
        chT=null;chV=chThr=chBrk=chLat=null;
        Circuits.releasePaths();
    }
    synchronized void expire(){
        if(onTrack){interrupt();onTrack=false;}
    }
    synchronized void speed(float v){
        lap.speedNow=v;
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
    // ---- 내 코스 ----------------------------------------------------------------------------------------------------
    /** Where the recorded courses are kept (the dashboard's preferences, so the settings backup has them too). */
    public interface Courses {void save(String text);}
    public static volatile Courses saver;
    /** Starts recording a course with its start line at the last fix; false without a fresh fix. */
    synchronized boolean startCourse(){
        if(!GpsFix.fresh())return false;
        CourseRecorder.LIVE.start(GpsFix.lat,GpsFix.lon);return true;
    }
    /** 여기서 끝: keeps the course so far as point-to-point; false when it is too short. */
    synchronized boolean finishCourse(){
        String id=Circuits.nextId(),made=CourseRecorder.LIVE.finish(id,"내 구간 "+id.substring(2));
        if(made==null)return false;
        addCourse(made,id);return true;
    }
    synchronized void cancelCourse(){CourseRecorder.LIVE.cancel();}
    synchronized void deleteCourse(int index){
        if(index<Circuits.builtIn()||index>=Circuits.count())return;
        String id=Circuits.id(index);StringBuilder b=new StringBuilder();
        for(String line:Circuits.customText().split("\n"))if(!line.isEmpty()&&!line.startsWith(id+"\t"))b.append(line).append('\n');
        Circuits.setCustom(b.toString());
        Courses s=saver;if(s!=null)s.save(Circuits.customText());
        if(chosen==index)chosen=-1;else if(chosen>index)chosen--;
        if(circuit==index){circuit=-1;}else if(circuit>index)circuit--;
        coursesChanged();atCircuit();
    }
    private void addCourse(String line,String id){
        Circuits.setCustom(Circuits.customText()+line+"\n");
        Courses s=saver;if(s!=null)s.save(Circuits.customText());
        coursesChanged();
        for(int i=Circuits.builtIn();i<Circuits.count();i++)if(Circuits.id(i).equals(id)){choose(i);break;}
    }
    synchronized void feed(double lat,double lon,long t){
        if(CourseRecorder.LIVE.recording()){
            String id=Circuits.nextId(),made=CourseRecorder.LIVE.fix(lat,lon,id,"내 코스 "+id.substring(2));
            if(made!=null)addCourse(made,id);
        }
        if(dist.length!=Circuits.count())coursesChanged();
        for(int i=0;i<dist.length;i++)dist[i]=Circuits.distanceFast(i,lat,lon);
        int c=chosen;
        if(c<0){c=Circuits.pick(lat,lon,circuit,dist);if(c<0)c=nearest();}
        if(c!=circuit){circuit=c;clearCircuit();}
        // A far-away automatic selection only needs a name and distance. Prepare geometry in
        // time for the map's moving dot, or when the driver opens the map or chooses a track.
        if(trackPath==null&&circuit>=0&&(chosen>=0||dist[circuit]<=MAP_DOT_METRES))prepareTrack();
        boolean near=circuit>=0&&dist[circuit]<=Circuits.OFF_M;
        if(!near||!onTrack||t<=fixT||t-fixT>=STALE_MS){
            interrupt();
        }
        onTrack=near;
        if(trackPath!=null)lap.fix(lat,lon,t);
        fixT=t;fixNano=System.nanoTime()/1000000;
        if(near){
            along=trackPath.along(lap.x(),lap.y());
            if(lap.state()==CircuitLap.TIMING){
                if(corners==null)corners=new CornerPeaks(Circuits.id(circuit),trackPath);
                corners.fix(along,t,lap.reverse(),lap.laps!=lapsSeen);
            }
        }
        if(lap.laps!=lapsSeen){
            if(lap.laps>lapsSeen&&lap.last>0&&circuit>=0){
                recordLap();
                Records.add(Records.lapKey(Circuits.name(circuit)),lap.last/1000f);
                if(circuit<Circuits.builtIn())LapBoard.LIVE.lap(Circuits.id(circuit),layout,lap.last,lap.finishedSectors.clone());
                long wall=System.currentTimeMillis(),start=lap.startAt-lap.last;
                LapLog.add(wall,Circuits.id(circuit),lap.laps,lap.last,lap.finishedSectors,vmax,lap.finishedTraps,layout,trace(wall,start));
                keepFrom(lap.startAt);
            }
            lapsSeen=lap.laps;lastVmax=vmax;vmax=Float.NaN;}
    }
    /** A new circuit (or none): the laps start over, on that circuit's line. */
    private void atCircuit(){clearCircuit();prepareTrack();}
    private void clearCircuit(){
        count=0;bestRow=null;chN=0;
        java.util.Arrays.fill(recent,null);
        java.util.Arrays.fill(sectorBest,-1);
        lap.reset();track=null;trackPath=null;corners=null;vmax=lastVmax=Float.NaN;lapsSeen=0;
        layout=null;
    }
    static final int MAP_DOT_METRES=1000;
    synchronized void prepareTrack(){
        if(circuit<0||trackPath!=null)return;
        double[] s=Circuits.start(circuit);
        track=Circuits.outline(circuit,s[0],s[1]);trackPath=new TrackPath(track,Circuits.sprint(circuit));
        lap.track(s[0],s[1],trackPath,Circuits.directionKnown(circuit));
        int[] gates=gates(Circuits.id(circuit));
        lap.gates(gates[0],gates[1]);
        layout=layout(Circuits.id(circuit));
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
        return "{\"state\":\""+(timing?"timing":"line")+"\",\"index\":"+circuit+course()+
            ",\"position\":"+pos+",\"reverse\":"+lap.reverse()+",\"age\":"+age+
            ",\"lap\":"+(lap.laps+1)+",\"ms\":"+(timing?now-lap.startAt:0)+
            ",\"best\":"+lap.best+",\"last\":"+lap.last+
            ",\"delta\":"+(lap.gap==Long.MIN_VALUE?"null":Long.toString(lap.gap))+
            ",\"speedGap\":"+kmh(lap.speedGap)+",\"top\":"+kmh(vmax)+",\"lastTop\":"+kmh(lastVmax)+(timing?corners.json():"")+history()+"}";
    }
    /** 내 코스: its name, length and outline (metres from the line, at most 300 points) for N Drive's map. */
    private String course(){
        if(circuit<Circuits.builtIn()||track==null)return "";
        StringBuilder b=new StringBuilder(",\"course\":{\"id\":\"").append(Circuits.id(circuit)).append("\",\"name\":\"")
            .append(Circuits.name(circuit).replace("\\","").replace("\"","")).append("\",\"meters\":").append(Math.round(trackPath.length))
            .append(",\"sprint\":").append(trackPath.open).append(",\"xy\":[");
        int n=track.length/2,stride=Math.max(1,(n+299)/300);
        for(int i=0,k=0;i<n;i+=stride,k++)b.append(k>0?",":"").append(Math.round(track[i*2])).append(',').append(Math.round(track[i*2+1]));
        return b.append("]}").toString();
    }
    private static String kmh(float v){return Float.isNaN(v)?"null":Integer.toString(Math.round(v));}
}
