package com.veloster.dashboard;

import android.content.*;
import android.content.pm.*;
import android.os.SystemClock;

/** JSN stock navigation receiver. SENT means the broadcast was issued, not that guidance started. */
final class NaviDestination implements Destination.Sink {
    private static final String PACKAGE="com.mnsoft.navi";
    private static final ComponentName TARGET=new ComponentName(PACKAGE,PACKAGE+".message.NaviOpenAPIRecevier");
    private static final String EXTRA="com.hkmc.navi.EXTRA_";
    private final Context context;
    private final Readings readings;
    NaviDestination(Context c,Readings readings){context=c;this.readings=readings;}
    public String status(){
        try{
            ActivityInfo r=context.getPackageManager().getReceiverInfo(TARGET,0);
            if(!r.enabled||!r.exported||!r.applicationInfo.enabled)return "UNAVAILABLE";
            return readings.destinationState(SystemClock.elapsedRealtime());
        }catch(PackageManager.NameNotFoundException|RuntimeException missing){return "UNAVAILABLE";}
    }
    static Intent intent(Destination d){
        Intent i=new Intent("com.hkmc.intent.action."+(d.route?"ACTION_ROUTE_SEARCH":"ACTION_SEARCH"));
        i.setComponent(TARGET);
        if(!d.route)return i.putExtra(EXTRA+"SEARCH",d.name);
        // Korean receiver parses decimal degree strings and scales them internally.
        return i.putExtra(EXTRA+"LONGITUDE",d.lon).putExtra(EXTRA+"LATITUDE",d.lat)
            .putExtra(EXTRA+"DISPLAY_LONGITUDE",d.lon).putExtra(EXTRA+"DISPLAY_LATITUDE",d.lat)
            .putExtra(EXTRA+"KEYWORD",d.name).putExtra(EXTRA+"ADDR",d.address)
            .putExtra(EXTRA+"PHONENUM","").putExtra(EXTRA+"BG_SEARCH",0);
    }
    public String send(Destination d){
        try{
            context.sendBroadcast(intent(d));
            android.util.Log.i("NWebLab",d.route?"nav=ROUTE_SENT":"nav=SEARCH_SENT");
            return "SENT";
        }catch(RuntimeException failure){return "FAILED";}
    }
}
