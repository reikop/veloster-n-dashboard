package com.veloster.dashboard;

import java.math.BigInteger;

/**
 * Shared, public DTLS identity of every navi. The phone page must know the
 * certificate fingerprint before it connects, and it cannot ask the car first,
 * so all cars use this one key. ECDHE keeps recorded traffic private; the key
 * does not authenticate a car.
 */
final class RtcIdentity {
    static final String PREFIX="nd",PASSWORD="n-drive-vehicle-link-v1-public";
    static final String FINGERPRINT="4A:12:E9:86:7B:9C:D8:06:5E:7F:B8:D6:6D:81:AB:C3:DD:41:42:EE:0F:91:FE:4D:67:41:DF:9E:A1:2B:6D:B8";
    private static final String KEY="104bde9825aa2e1311617715e45318a5bfa9af94e6266f7eebd5763f0435f2b7";
    private static final String CERT=
        "3082012f3081d60209008b6a5f833f98d1df300a06082a8648ce3d040302301f311d301b06035504030c144e20447269"+
        "76652076656869636c65206c696e6b3020170d3236313231363039353130375a180f3231323631313232303935313037"+
        "5a301f311d301b06035504030c144e2044726976652076656869636c65206c696e6b3059301306072a8648ce3d020106"+
        "082a8648ce3d03010703420004d936c7f88b859dddd1c6dd3db34bd23bccf7df303021c2edfcbb91414aace6570d6f5a"+
        "2d5f29e88883a4431833b1eac8e6078301f4156610aaf7dff38c6ea68f300a06082a8648ce3d04030203480030450220"+
        "6246028efa2a399f82b53bfe0d331005426e92e6d1f1431ba7d867513dee8107022100a96a1a2d5e66d5b03fcb5e5590"+
        "05cc131f6b7d140978ee209d6a0537bb9ff8e7";
    static final Dtls.Identity IDENTITY=new Dtls.Identity(new BigInteger(KEY,16),hex(CERT));
    private RtcIdentity(){}
    private static byte[] hex(String s){
        byte[] b=new byte[s.length()/2];
        for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(2*i,2*i+2),16);
        return b;
    }
}
