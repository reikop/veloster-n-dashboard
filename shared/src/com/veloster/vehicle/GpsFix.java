package com.veloster.vehicle;

/** The last GPS position Gps received, for the taxi meter and circuit timer. No Android, so the preview and host tests can set it. */
public final class GpsFix {
    private GpsFix(){}
    public static volatile double lat,lon;
    public static volatile float accuracy=Float.NaN;
    /** The receiver's own speed of the last fix in km/h, NaN when the fix had none (SpeedCal). */
    public static volatile float speedKmh=Float.NaN;
    /** System.nanoTime of the last fix in ms, 0 before the first. */
    public static volatile long at;
    /** Counts fixes, so a reader can take each one once (CircuitSession). */
    public static volatile int seq;
    public static void set(double latitude,double longitude,float acc){set(latitude,longitude,acc,Float.NaN);}
    public static void set(double latitude,double longitude,float acc,float kmh){set(latitude,longitude,acc,kmh,System.nanoTime()/1000000,false);}
    /** A fix taken at a given time (System.nanoTime ms): the external receiver's (ExternalGps), placed by its own clock. */
    public static void set(double latitude,double longitude,float acc,float kmh,long atMs,boolean external){
        lat=latitude;lon=longitude;accuracy=acc;speedKmh=kmh;at=Math.max(1,atMs);GpsFix.external=external;seq++;
    }
    /** The last fix came from the external receiver (외부 GPS). */
    public static volatile boolean external;
    /** 외부 GPS as the circuit screen sees it (ExternalGps fills these; no Bluetooth here). */
    public static volatile boolean externalOn;
    public static volatile String externalStatus="";
    public static volatile float externalHz;
    public static volatile long externalLast;
    public static volatile Runnable externalToggle;
    public static boolean externalActive(){return externalOn&&System.nanoTime()/1000000-externalLast<1500;}
    public static boolean any(){return at>0;}
    /** Fresh enough to place the car (the receiver sends about one a second). */
    static final long STALE_MS=5000;
    public static boolean fresh(){long t=at;return t>0&&System.nanoTime()/1000000-t<STALE_MS;}
}
