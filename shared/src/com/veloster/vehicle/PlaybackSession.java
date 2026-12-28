package com.veloster.vehicle;

/** JSN music session IDs. Widgets and the AV service use different names. */
public final class PlaybackSession {
    public static final int USB=11,BLUETOOTH=13,IPOD=15;
    private PlaybackSession(){}
    static int source(String name){
        return "USB".equals(name)?USB:"Bluetooth".equals(name)?BLUETOOTH:"iPod".equals(name)?IPOD:0;
    }
    public static int stream(String name){
        return "USB MUSIC".equals(name)?USB:"BTSTREAM".equals(name)?BLUETOOTH:"IPOD".equals(name)?IPOD:0;
    }
    public static String label(int session){
        return session==USB?"USB":session==BLUETOOTH?"BT":session==IPOD?"iPod":"MIX";
    }
}
