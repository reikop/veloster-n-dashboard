package com.veloster.dashboard;

import android.content.*;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.*;

/**
 * 내비 검색: the stock navigation searches its own map data (the entry its voice recognition uses,
 * NaviVRRecevier VIT_REQ_POI_SEARCH) and leaves the list in its result table, which is read back as root.
 * Only the keyword goes to the navigation; nothing is selected or routed here, and the screen stays as it is
 * (checked on the car, 2026-12-18). The answer is "OK" and up to 50 lines of
 * name TAB address TAB metres TAB latitude TAB longitude TAB fuel price, or one status word.
 */
final class NaviSearch implements NaviRows.Finder {
    private static final String PACKAGE="com.mnsoft.navi";
    private static final ComponentName VR=new ComponentName(PACKAGE,PACKAGE+".message.NaviVRRecevier");
    private static final Uri TABLE=Uri.parse("content://com.mnsoft.navi/Search_Table");
    static final String[] COLUMNS={"Info_Name","Info_Address","Info_Distance","Info_Latitude","Info_Longitude","Info_Oilprice"};
    /** The first search after start takes about 2.6 s on the car, later ones well under a second. */
    private static final long WAIT_MS=5500,SETTLE_MS=350;
    private final Context context;
    private long last;
    NaviSearch(Context c){context=c.getApplicationContext();}

    private boolean present(){
        try{
            android.content.pm.ActivityInfo r=context.getPackageManager().getReceiverInfo(VR,0);
            return r.enabled&&r.applicationInfo.enabled;
        }catch(android.content.pm.PackageManager.NameNotFoundException|RuntimeException missing){return false;}
    }

    /** One search at a time and at most one a second; the table is shared with the navigation's own voice search. */
    public synchronized String find(String q){
        if(!NaviRows.keyword(q))return "INVALID";
        long now=SystemClock.elapsedRealtime();
        if(last!=0&&now-last<1000)return "SLOW";
        last=now;
        if(!present())return "UNAVAILABLE";
        final long[] changed={0};
        ContentObserver watch=new ContentObserver(new Handler(Looper.getMainLooper())){
            public void onChange(boolean self){synchronized(changed){changed[0]=SystemClock.elapsedRealtime();}}
        };
        try{
            context.getContentResolver().registerContentObserver(TABLE,true,watch);
        }catch(RuntimeException refused){return "UNAVAILABLE";}
        try{
            context.sendBroadcast(new Intent("android.intent.action.VIT_REQ_POI_SEARCH").setComponent(VR)
                .putExtra("Value1",q).putExtra("Value2",0));   // admin code 0: around the car, nearest first
            long end=SystemClock.elapsedRealtime()+WAIT_MS;
            // the navigation empties the table, then writes it row by row: wait until it has been quiet a moment
            while(true){
                long at;synchronized(changed){at=changed[0];}
                long t=SystemClock.elapsedRealtime();
                if(at!=0&&t-at>=SETTLE_MS)break;
                if(t>end)return at==0?"TIMEOUT":"BUSY";
                SystemClock.sleep(80);
            }
        }finally{
            try{context.getContentResolver().unregisterContentObserver(watch);}catch(RuntimeException ignored){}
        }
        String out;
        try{
            // The table is not open to apps; the `content` tool runs as root (amossu, FontManager.root). Fixed command,
            // the keyword never reaches the shell.
            out=com.veloster.vehicle.FontManager.root("-c","export LD_LIBRARY_PATH=/vendor/lib:/system/lib; "+
                "content query --uri "+TABLE+" --projection "+join(COLUMNS,":"));
        }catch(Exception failed){return "FAILED";}
        android.util.Log.i("NWebLab","nav=SEARCH_FOUND");
        return "OK"+NaviRows.rows(out,COLUMNS);
    }
    private static String join(String[] a,String by){
        StringBuilder b=new StringBuilder();for(String s:a){if(b.length()>0)b.append(by);b.append(s);}return b.toString();
    }

}
