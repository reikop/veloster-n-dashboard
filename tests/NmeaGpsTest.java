package com.veloster.vehicle;

/** 외부 GPS: NMEA RMC / GGA from the receiver, checksums, and its fix times on the device clock. */
public final class NmeaGpsTest {
    static String sum(String body){int s=0;for(char c:body.toCharArray())s^=c;return "$"+body+"*"+String.format("%02X",s);}
    public static void main(String[] a){
        NmeaGps g=new NmeaGps();
        assert !g.line(sum("GPGGA,123519.10,3800.0270,N,12817.4817,E,1,09,0.9,545.4,M,46.9,M,,"));
        assert g.sats==9&&Math.abs(g.hdop-0.9f)<1e-6&&Math.abs(g.accuracy()-3.6f)<1e-4;
        assert g.line(sum("GPRMC,123519.10,A,3800.0270,N,12817.4817,E,100.0,084.4,191226,,,A"));
        assert Math.abs(g.lat-(38+0.027/60))<1e-9&&Math.abs(g.lon-(128+17.4817/60))<1e-9:g.lat+" "+g.lon;
        assert Math.abs(g.kmh-185.2f)<0.01:g.kmh;
        assert g.utcMs==((12*60+35)*60+19)*1000L+100;
        // bad checksum, void fix, other talkers and junk
        assert !g.line(sum("GPRMC,123519.20,A,3800.0270,N,12817.4817,E,100.0,084.4,191226,,,A").replace("*","*0"));
        assert !g.line("$GPRMC,123519.20,A,3800.0270,N,12817.4817,E,100.0,084.4,191226,,,A*00");
        assert !g.line(sum("GPRMC,123519.20,V,,,,,,,191226,,,N"));
        assert g.line(sum("GNRMC,123519.20,A,3759.9000,S,12817.0000,W,0.0,0,191226,,,A"))&&g.lat<0&&g.lon<0;
        assert !g.line("garbage")&&!g.line(null)&&!g.line("$GPRMC*");
        // the clock: the least delayed sentence sets the offset; later, slower ones keep their fix time
        NmeaGps c=new NmeaGps();
        long base=1_000_000;
        c.line(sum("GPRMC,000000.00,A,3800.0000,N,12800.0000,E,0,0,191226,,,A"));
        long t0=c.clock(base+80);                 // 80 ms in flight
        c.line(sum("GPRMC,000000.10,A,3800.0000,N,12800.0000,E,0,0,191226,,,A"));
        long t1=c.clock(base+100+30);             // 30 ms: the new, smaller delay wins
        c.line(sum("GPRMC,000000.20,A,3800.0000,N,12800.0000,E,0,0,191226,,,A"));
        long t2=c.clock(base+200+250);            // a late one: 250 ms in flight
        assert t1-t0==50:"the first estimate was 50 ms late: "+(t1-t0);
        assert t2-t1==100:"10 Hz stays 100 ms apart however late it arrives: "+(t2-t1);
        // UTC midnight: fix times start again at 0, the device clock goes on
        c.line(sum("GPRMC,235959.90,A,3800.0000,N,12800.0000,E,0,0,191226,,,A"));
        long late=c.clock(base+86_399_900+30);
        c.line(sum("GPRMC,000000.00,A,3800.0000,N,12800.0000,E,0,0,201226,,,A"));
        long next=c.clock(base+86_400_000+30);
        assert next-late==100:"across midnight: "+(next-late);
        System.out.println("PASS external GPS NMEA: RMC / GGA, checksums, hemispheres, 10 Hz clock with jitter and midnight");
    }
}
