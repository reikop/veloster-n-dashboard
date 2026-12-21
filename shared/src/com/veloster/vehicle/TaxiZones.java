package com.veloster.vehicle;

import java.util.Arrays;

/**
 * GPS taxi business areas. The generator bounds each ring (including islands and holes)
 * in the same units as the point-in-polygon test. Keep the original 200 m simplification,
 * zone precedence and even-odd rule; the grid only selects candidates, never the answer.
 */
public final class TaxiZones {
    private TaxiZones(){}
    // Circuits also uses polyline(). Do not initialize the taxi index on that path.
    private static Local local;

    public static String name(int z){return TaxiZoneData.name(z);}
    public static String tariff(int z){return TaxiZoneData.TARIFFS[z];}

    /** The area at this position in degrees, or -1 (sea, abroad). */
    public static synchronized int at(double lat,double lon){
        int y=(int)Math.round(lat*1e5),x=(int)Math.round(lon*1e5);
        if(y<TaxiZoneData.SOUTH||y>TaxiZoneData.NORTH||x<TaxiZoneData.WEST||x>TaxiZoneData.EAST)return -1;
        if(local==null)local=new Local();
        // Stationary fixes may repeat. Still call TaxiMeter.place every second for surcharge timing.
        if(local.lastY!=y||local.lastX!=x){
            local.lastZone=local.find(y,x);
            local.lastY=y;local.lastX=x;
        }
        return local.lastZone;
    }
    /** Diagnostics can reuse an active lookup without loading the map just to log it. */
    public static synchronized boolean ready(){return local!=null;}
    public static synchronized void release(){local=null;}

    private static final class Local {
        // Only rebuild the short candidate list on crossing a 0.01-degree cell.
        private static final int CELL=1000, STRIDE=TaxiZoneData.STRIDE;
        private final int[] bounds=TaxiZoneData.BOXES;
        private final int[][] rings=new int[bounds.length/STRIDE][];
        private final int[] candidates=new int[rings.length];
        private int lastY,lastX,lastZone;
        private int south=-1,west=-1,count;

        private void select(int y,int x){
            south=y-y%CELL;west=x-x%CELL;count=0;
            for(int i=0;i<rings.length;i++){
                int b=i*STRIDE;
                if(bounds[b+1]>=south+CELL||bounds[b+2]>=west+CELL||bounds[b+3]<south||bounds[b+4]<west){
                    rings[i]=null; // Drop distant rings, keep shared ones when crossing into the next cell.
                }else candidates[count++]=i;
            }
        }
        int find(int y,int x){
            if(y<south||y>=south+CELL||x<west||x>=west+CELL)select(y,x);
            int zone=-1;
            boolean inside=false;
            for(int k=0;k<count;k++){
                int i=candidates[k],b=i*STRIDE;
                if(inside&&bounds[b]!=zone)return zone;
                zone=bounds[b];
                if(y<bounds[b+1]||x<bounds[b+2]||y>bounds[b+3]||x>bounds[b+4])continue;
                int[] ring=rings[i];
                if(ring==null)ring=rings[i]=polyline(TaxiZoneData.ring(i),new int[2*bounds[b+5]]);
                if(contains(ring,y,x))inside=!inside;
            }
            return inside?zone:-1;
        }
    }

    private static boolean contains(int[] r,int y,int x){
        boolean in=false;
        for(int i=0,j=r.length-2;i<r.length;j=i,i+=2){
            int yi=r[i],xi=r[i+1],yj=r[j],xj=r[j+1];
            if((yi>y)!=(yj>y)&&x<(double)(xj-xi)*(y-yi)/(yj-yi)+xi)in=!in;
        }
        return in;
    }
    /** Google's polyline coding: zig-zag deltas, 5 bits a character from '?', latitude then longitude. */
    static int[] polyline(String s){return polyline(s,new int[s.length()]);}
    private static int[] polyline(String s,int[] out){
        int n=0,i=0,lat=0,lon=0;
        while(i<s.length())for(int k=0;k<2;k++){
            int v=0,shift=0,b;
            do{b=s.charAt(i++)-63;v|=(b&0x1f)<<shift;shift+=5;}while(b>=0x20);
            int d=(v&1)!=0?~(v>>1):v>>1;
            if(k==0)out[n++]=lat+=d;else out[n++]=lon+=d;
        }
        return n==out.length?out:Arrays.copyOf(out,n);
    }
}
