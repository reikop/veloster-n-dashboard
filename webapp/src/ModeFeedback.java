package com.veloster.dashboard;

import com.veloster.vehicle.DriveModes;

/** JSN feedback only. '-' covers absent, unsupported and ambiguous variants. Never encode commands. */
final class ModeFeedback {
    static final String UNKNOWN="MODE --------- -";
    static String read(int valid,int current,byte[] f){
        if(valid==0||f==null||f.length<=8)return UNKNOWN;
        String label=DriveModes.label(DriveModes.fromOem(current));
        // Engine, exhaust, suspension, steering, e-LSD, ESC, rev match, DCT, creep.
        return "MODE "+level(f[0])+level(f[7])+level(f[1])+level(f[2])
            +decode(f[5],"01")+decode(f[6],"012")+decode(f[4],"0132")
            +(f.length>9?level(f[9]):'-')+(f.length>10?decode(f[10],"-01"):'-')
            +" "+("—".equals(label)?"-":label);
    }
    private static char level(byte value){return decode(value,"01-2");}
    private static char decode(byte value,String levels){
        return value>=0&&value<levels.length()?levels.charAt(value):'-';
    }
}
