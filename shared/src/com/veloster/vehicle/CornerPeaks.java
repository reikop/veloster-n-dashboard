package com.veloster.vehicle;

import java.util.Arrays;

/** Local corner windows in metres along CircuitData, not official race turn numbers.
 * Group nearby same-direction bends, separating successive apexes at the flatter
 * part of a compound bend. webapp.py uses these bounds for the matching map. */
final class CornerPeaks {
    static int[] windows(String id){
        if("inje".equals(id))return new int[]{475,565,590,670,700,770,905,1045,1135,1262,1262,1380,1475,1580,1775,1848,1850,1980,2075,2158,2158,2288,2288,2376,2376,2455,2520,2650,2670,2760,2860,2960,2990,3140,3160,3275,3520,3600,3620,3785};
        if("kic".equals(id))return new int[]{400,485,510,590,1700,1795,2410,2550,2580,2675,2680,2780,3090,3205,3250,3420,3540,3660,3740,3830,3980,4258,4258,4390,4470,4585,4720,4810,4860,4960,4990,5070,5080,5326,5326,5380};
        if("kic_permanent".equals(id))return new int[]{310,445,480,570,575,675,985,1100,1150,1320,1435,1555,1640,1725,1880,2050,2050,2200,2470,2640,2640,2715};
        if("taebaek".equals(id))return new int[]{440,590,800,900,995,1154,1154,1320,1340,1490,1520,1760,1760,1905,1905,1995};
        if("amg".equals(id))return new int[]{235,410,410,620,625,740,765,844,844,925,1010,1110,1845,1972,1972,2095,2115,2280,2300,2505,2525,2640,2745,2860,3145,3280,3355,3420,3540,3690,4020,4088,4088,4195};
        if("pocheon".equals(id))return new int[]{240,315,330,494,494,570,735,830,845,940,940,1020,1055,1160,1410,1565,1725,1838,1838,1945,1955,2065,2065,2180,2185,2295,2460,2592,2592,2700};
        if(Circuits.custom(id))return new int[0];   // 내 코스: no corner windows
        throw new IllegalArgumentException(id);
    }
    private final int[] edges;
    private final TrackPath track;
    // In hundredths of g, negative means no reading. Rotate buffers at a valid finish.
    private int[] current,last,older;
    private boolean reverse,tracking;
    private double start;
    private long time;
    // Keep raw, valid arrivals between GPS fixes, without allocating on each packet.
    private final long[] times=new long[512];
    private final float[] values=new float[times.length];
    private int count;

    CornerPeaks(String id,TrackPath path){
        edges=windows(id);track=path;
        current=new int[edges.length/2];last=current.clone();older=current.clone();
        Arrays.fill(last,-1);Arrays.fill(older,-1);interrupt();
    }
    void interrupt(){
        tracking=false;count=0;Arrays.fill(current,-1);
    }
    void sample(float g,long at){
        if(!tracking||at<time||at-time>=GpsFix.STALE_MS||Float.isNaN(g)||Float.isInfinite(g))return;
        if(count==times.length)return;
        times[count]=at;values[count++]=Math.abs(g);
    }
    void fix(double s,long at,boolean backwards,boolean finish){
        if(backwards!=reverse){
            interrupt();Arrays.fill(last,-1);Arrays.fill(older,-1);reverse=backwards;
        }
        if(tracking){
            double step=track.delta(start,s),forward=reverse?-step:step;
            long dt=at-time;
            // Reject jumps, backtracking and gaps instead of assigning a peak to another bend.
            if(dt>0&&dt<=2500&&forward>0&&forward<=dt*.1+15){
                for(int i=0;i<count;i++){
                    if(times[i]>at)continue;
                    double m=start+step*(times[i]-time)/dt;
                    if(m<0)m+=track.length;
                    if(m>=track.length)m-=track.length;
                    for(int j=0;j<edges.length&&edges[j]<=m;j+=2){
                        if(m<edges[j+1]){
                            current[j/2]=Math.max(current[j/2],Math.round(values[i]*100));break;
                        }
                    }
                }
            }
        }
        if(finish){
            int[] free=older;older=last;last=current;current=free;Arrays.fill(current,-1);
        }
        start=s;time=at;count=0;tracking=true;
    }
    String json(){
        return ",\"cornerG\":["+Arrays.toString(current)+","+Arrays.toString(last)+","+Arrays.toString(older)+"]";
    }
}
