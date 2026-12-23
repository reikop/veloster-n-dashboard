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

    public static short gain(int[] curve,int mhz,short min,short max){
        double hz=mhz/1000.0,db=curve[0];
        for(int i=1;i<HZ.length&&hz>HZ[i-1];i++){
            double t=Math.min(1,Math.log(hz/HZ[i-1])/Math.log((double)HZ[i]/HZ[i-1]));
            db=curve[i-1]+t*(curve[i]-curve[i-1]);
        }
        return (short)Math.max(min,Math.min(max,Math.round(db)*100));
    }
}
