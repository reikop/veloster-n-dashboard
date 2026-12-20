package com.veloster.vehicle;

/**
 * NMEA 0183 from an external receiver (외부 GPS, e.g. Dual XGPS160 over Bluetooth SPP, up to 10 Hz): RMC gives the fix,
 * GGA the HDOP and satellites. The receiver's UTC time of each fix is mapped onto the caller's clock with the smallest
 * delay seen lately, so Bluetooth jitter does not move the crossing times the lap timer interpolates. No Android:
 * host-tested.
 */
public final class NmeaGps {
    public double lat,lon;
    public float kmh=Float.NaN,hdop=Float.NaN;
    public int sats;
    /** UTC milliseconds of the day of the last fix, -1 before one. */
    public long utcMs=-1;
    private long offset=Long.MAX_VALUE,offsetAt;
    private static final long DAY=86400000L,KEEP_MS=5000;

    /** One line; true when it completed a new fix (a valid RMC). Bad checksums and other sentences are ignored. */
    public boolean line(String s){
        if(s==null)return false;
        s=s.trim();
        int star=s.lastIndexOf('*');
        if(!s.startsWith("$")||star<0||star+3>s.length())return false;
        int sum=0;for(int i=1;i<star;i++)sum^=s.charAt(i);
        try{if(Integer.parseInt(s.substring(star+1,star+3),16)!=sum)return false;}catch(NumberFormatException e){return false;}
        String[] f=s.substring(1,star).split(",",-1);
        if(f[0].length()<5)return false;
        String type=f[0].substring(2);
        try{
            if(type.equals("GGA")&&f.length>8){
                sats=f[7].isEmpty()?0:Integer.parseInt(f[7]);
                hdop=f[8].isEmpty()?Float.NaN:Float.parseFloat(f[8]);
                return false;
            }
            if(type.equals("RMC")&&f.length>7){
                if(!"A".equals(f[2])||f[1].length()<6||f[3].isEmpty()||f[5].isEmpty())return false;
                double la=degrees(f[3],2),lo=degrees(f[5],3);
                if("S".equals(f[4]))la=-la;
                if("W".equals(f[6]))lo=-lo;
                if(Math.abs(la)>90||Math.abs(lo)>180)return false;
                lat=la;lon=lo;
                kmh=f[7].isEmpty()?Float.NaN:Float.parseFloat(f[7])*1.852f;
                utcMs=time(f[1]);
                return true;
            }
        }catch(RuntimeException bad){return false;}
        return false;
    }
    private static double degrees(String v,int degDigits){
        return Integer.parseInt(v.substring(0,degDigits))+Double.parseDouble(v.substring(degDigits))/60;
    }
    private static long time(String v){
        long h=Long.parseLong(v.substring(0,2)),m=Long.parseLong(v.substring(2,4));
        double sec=Double.parseDouble(v.substring(4));
        return h*3600000+m*60000+Math.round(sec*1000);
    }
    /** Rough accuracy in metres from HDOP (NaN without one). */
    public float accuracy(){return Float.isNaN(hdop)?Float.NaN:Math.max(1,hdop*4);}
    /**
     * The last fix's time on the caller's clock (ms), given when its sentence arrived. The offset is the smallest
     * arrival - fix time over the last few seconds (the least delayed sentence), so a late sentence keeps its fix time.
     */
    public long clock(long arrivalMs){
        long o=arrivalMs-utcMs;
        if(offset!=Long.MAX_VALUE)offset+=Math.round((double)(o-offset)/DAY)*DAY;   // UTC midnight: fix times start again at 0
        if(offset==Long.MAX_VALUE||o<=offset||arrivalMs-offsetAt>KEEP_MS){offset=o;offsetAt=arrivalMs;}
        return utcMs+offset;
    }
}
