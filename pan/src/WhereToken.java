package com.veloster.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import java.security.SecureRandom;

/** Random per-navi key under which the site keeps this navi's address on the phone link.
 * The web app gets it once over the data channel; tethering ranges may change later. */
final class WhereToken {
    private WhereToken(){}
    static synchronized String get(Context c){
        SharedPreferences p=c.getSharedPreferences("nweb_where",Context.MODE_PRIVATE);
        String t=p.getString("token","");
        if(t.matches("[0-9a-f]{32}"))return t;
        byte[] b=new byte[16];new SecureRandom().nextBytes(b);
        StringBuilder s=new StringBuilder();
        for(byte x:b)s.append(String.format("%02x",x&255));
        t=s.toString();
        p.edit().putString("token",t).commit();
        return t;
    }
}
