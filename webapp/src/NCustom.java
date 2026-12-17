package com.veloster.dashboard;

/**
 * N CUSTOM values as the factory N mode app sends them: its ControllerMap raw values, the
 * PDCANValueMap controller ids, one controller per call. Items follow the web app's order:
 * engine, exhaust, suspension, steering, e-LSD, ESC, rev matching, DCT, creep.
 */
final class NCustom {
    static final int ITEMS=9;
    static final int[] TYPE={0,7,1,2,5,6,4,9,10};
    // Choice index on the phone -> raw value. Creep start has no sender in the factory app.
    private static final int[][] RAW={{0,1,3},{0,1,3},{0,1,3},{0,1,3},{0,1},{0,1,2},{0,1,3,2},{0,1,3},{}};
    static final int ESC=5;
    private NCustom(){}

    static int raw(int item,int choice){
        return item>=0&&item<ITEMS&&choice>=0&&choice<RAW[item].length?RAW[item][choice]:-1;
    }
    /** The car reports a value we can map, so the item exists on this car (6MT rev matching, DCT, e-LSD). */
    static boolean present(int item,byte[] feedback){
        int t=TYPE[item];
        if(feedback==null||feedback.length<=t)return false;
        for(int v:RAW[item])if(v==(feedback[t]&0xff))return true;
        return false;
    }
    /** Fault rules of NModeUtils: steering and e-LSD fault on 1 or 2, the others on 1. */
    static boolean fault(int item,byte[] faults){
        int t=TYPE[item];
        if(faults==null||faults.length<=t)return false;
        int f=faults[t]&0xff;
        return f==1||(f==2&&(t==2||t==5));
    }
    /** Null when the value may be sent; otherwise the reason to refuse. ESC OFF needs the driver's confirmation. */
    static String refuse(int item,int choice,boolean confirmed,byte[] feedback,byte[] faults){
        int raw=raw(item,choice);
        if(raw<0)return "ITEM";
        if(!present(item,feedback))return "ABSENT";
        if(fault(item,faults))return "FAULT";
        if(item==ESC&&raw==2&&!confirmed)return "CONFIRM";
        return null;
    }
    static boolean applied(int item,int choice,byte[] feedback){
        int t=TYPE[item];
        return feedback!=null&&feedback.length>t&&(feedback[t]&0xff)==raw(item,choice);
    }
}
