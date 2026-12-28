package com.veloster.vehicle;

/** Ten octave-spaced targets in dB. Android reports centre frequencies in mHz. */
public final class EqCurve {
    public static final int OFF=0, APPLYING=1, ACTIVE=2, UNAVAILABLE=3, BUSY=4;
    public static final String AUTHORITY="com.veloster.carplayhub.eq";
    public static final String[] NAMES={"FLAT","ROCK","POP","JAZZ","BASS"};
    public static final int[] HZ={31,63,125,250,500,1000,2000,4000,8000,16000};
    public static final int[][] PRESETS={
        {0,0,0,0,0,0,0,0,0,0},
        {3,4,2,0,-1,-1,1,3,4,3},
        {-1,0,1,2,3,3,2,1,0,-1},
        {2,3,1,0,1,1,2,2,3,2},
        {4,5,4,2,0,0,0,0,0,0}
    };
    public static boolean valid(int[] curve){
        if(curve==null||curve.length!=HZ.length)return false;
        for(int gain:curve)if(gain< -10||gain>10)return false;
        return true;
    }

    /** Reduce a ten-band editor to a coarser device without dropping the
     * sliders between its centres. Each octave contributes to its nearest
     * output band on a log scale. Interpolate where a device has extra bands. */
    public static short[] levels(int[] curve,int[] centres,short min,short max){
        if(!valid(curve)||centres.length==0||min>=0||max<=0)throw new IllegalArgumentException();
        short[] result=new short[centres.length];
        int start=0;
        for(int i=0;i<result.length;i++){
            int centre=centres[i];
            if(centre<=0||i>0&&centre<=centres[i-1])throw new IllegalArgumentException();
            int count=0,sum=0;
            if(centres.length<HZ.length){
                double edge=i+1==centres.length?Double.POSITIVE_INFINITY:
                        Math.sqrt((double)centre*centres[i+1])/1000;
                while(start<HZ.length&&HZ[start]<=edge){
                    sum+=curve[start++];count++;
                }
            }
            result[i]=count==0?gain(curve,centre,min,max):level(sum/(double)count,min,max);
        }
        return result;
    }
    private static short level(double db,short min,short max){
        // Some Android implementations accept only whole dB. Treat +/-0.5 equally.
        long rounded=db<0?-Math.round(-db):Math.round(db);
        return (short)Math.max(min,Math.min(max,rounded*100));
    }
    public static short gain(int[] curve,int mhz,short min,short max){
        double hz=mhz/1000.0,db=curve[0];
        for(int i=1;i<HZ.length&&hz>HZ[i-1];i++){
            double t=Math.min(1,Math.log(hz/HZ[i-1])/Math.log((double)HZ[i]/HZ[i-1]));
            db=curve[i-1]+t*(curve[i]-curve[i-1]);
        }
        return level(db,min,max);
    }
}
