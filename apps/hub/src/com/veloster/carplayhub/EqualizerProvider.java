package com.veloster.carplayhub;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import com.veloster.vehicle.EqCurve;

/** Single EQ owner across both APKs. Only the installed, matching dashboard may call it. */
public final class EqualizerProvider extends ContentProvider {
    private static final String DASHBOARD="com.veloster.dashboard";
    public boolean onCreate(){return true;}

    static int[] read(SharedPreferences prefs,String key){
        int[] result=new int[EqCurve.HZ.length];
        for(int i=0;i<result.length;i++)result[i]=prefs.getInt(key+i,0);
        return EqCurve.valid(result)?result:new int[EqCurve.HZ.length];
    }
    static void store(SharedPreferences prefs,String key,int[] curve){
        SharedPreferences.Editor e=prefs.edit();
        for(int i=0;i<curve.length;i++)e.putInt(key+i,curve[i]);
        e.apply();
    }

    @Override public synchronized Bundle call(String method,String arg,Bundle extras){
        Context context=getContext();
        int uid=Binder.getCallingUid();
        long identity=Binder.clearCallingIdentity();
        try{
            PackageManager pm=context.getPackageManager();
            if(uid!=pm.getApplicationInfo(DASHBOARD,0).uid||
                    pm.checkSignatures(DASHBOARD,context.getPackageName())!=PackageManager.SIGNATURE_MATCH)
                throw new SecurityException("Dashboard only");
            SharedPreferences prefs=context.getSharedPreferences("eq",Context.MODE_PRIVATE);
            if("write".equals(method)){
                int[] curve=extras==null?null:extras.getIntArray("curve");
                if(!EqCurve.valid(curve))throw new IllegalArgumentException("Invalid EQ curve");
                store(prefs,"draft",curve);
                if("on".equals(arg))EqualizerService.request(context,curve);
                else if("off".equals(arg))EqualizerService.request(context,null);
            }else if(!"read".equals(method))throw new IllegalArgumentException("Unknown action");
            EqualizerService.Status fx=EqualizerService.status;
            Bundle out=new Bundle();
            out.putIntArray("curve",read(prefs,"draft"));
            out.putInt("code",fx.code);
            out.putInt("bands",fx.bands);
            out.putInt("session",fx.session);
            out.putIntArray("applied",fx.curve);
            if(prefs.contains("saved0"))out.putIntArray("saved",read(prefs,"saved"));
            return out;
        }catch(PackageManager.NameNotFoundException missing){
            throw new SecurityException("No dashboard");
        }finally{Binder.restoreCallingIdentity(identity);}
    }

    public String getType(Uri uri){return null;}
    public Cursor query(Uri uri,String[] projection,String where,String[] args,String order){return null;}
    public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
    public int delete(Uri uri,String where,String[] args){throw new UnsupportedOperationException();}
    public int update(Uri uri,ContentValues values,String where,String[] args){throw new UnsupportedOperationException();}
}
