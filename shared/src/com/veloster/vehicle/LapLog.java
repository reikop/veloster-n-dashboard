package com.veloster.vehicle;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Every completed circuit lap as one CSV line (time, circuit, lap, lap ms, sector ms, top speed, sector layout), handed
 * to a sink that keeps them (the dashboard: vndashboard/laps.csv on the head unit's storage, which survives 삭제).
 * N Drive reads the newest lines back for its 기록 view and CSV export. No Android: host-tested.
 */
public final class LapLog {
    private LapLog(){}
    /** A lap's CSV line, and its trace (CircuitSession.trace) to keep as its own file under the given name. */
    public interface Sink {void add(String line,String name,String trace);}
    public static final String HEADER="time,circuit,lap,lap_ms,s1_ms,s2_ms,s3_ms,top_kmh,trap1_kmh,trap2_kmh,trapf_kmh,trace,layout";
    private static volatile Sink sink;
    public static void attach(Sink s){sink=s;}
    /** One lap; a missing sector or speed is left empty. */
    /** The trace file of a lap: its wall-clock time, circuit and number (letters, digits, - and _ only). */
    public static String name(long wallMs,String circuit,int lap){return wallMs+"-"+circuit+"-L"+lap;}
    public static String line(long wallMs,String circuit,int lap,long ms,long[] sectors,float topKmh,float[] traps,String layout){
        StringBuilder b=new StringBuilder(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US).format(new Date(wallMs)));
        b.append(',').append(circuit).append(',').append(lap).append(',').append(ms);
        for(int i=0;i<3;i++){b.append(',');if(sectors!=null&&i<sectors.length&&sectors[i]>0)b.append(sectors[i]);}
        b.append(',');if(!Float.isNaN(topKmh))b.append(Math.round(topKmh));
        for(int i=0;i<3;i++){b.append(',');if(traps!=null&&i<traps.length&&!Float.isNaN(traps[i]))b.append(Math.round(traps[i]));}
        b.append(',').append(name(wallMs,circuit,lap));
        return b.append(",\"").append(layout==null?"":layout).append('"').toString();   // last: the layout has commas
    }
    static void add(long wallMs,String circuit,int lap,long ms,long[] sectors,float topKmh,float[] traps,String layout,String trace){
        Sink s=sink;
        if(s!=null&&circuit!=null&&ms>0)s.add(line(wallMs,circuit,lap,ms,sectors,topKmh,traps,layout),name(wallMs,circuit,lap),trace);
    }
}
