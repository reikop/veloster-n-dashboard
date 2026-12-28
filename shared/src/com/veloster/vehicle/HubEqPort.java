package com.veloster.vehicle;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.net.Uri;
import android.os.Bundle;
import java.util.Arrays;

final class HubEqPort implements AmpEq.Port {
    private static final Uri URI=Uri.parse("content://"+EqCurve.AUTHORITY);
    private final Context context;
    HubEqPort(Context context){this.context=context.getApplicationContext();}

    public AmpEq.State exchange(int[] edit,String output){
        PackageManager pm=context.getPackageManager();
        ProviderInfo info=pm.resolveContentProvider(EqCurve.AUTHORITY,0);
        if(info==null||!"com.veloster.carplayhub".equals(info.packageName)||
                pm.checkSignatures(context.getPackageName(),info.packageName)!=PackageManager.SIGNATURE_MATCH)return null;
        Bundle args=new Bundle();
        if(edit!=null)args.putIntArray("curve",edit);
        Bundle reply=context.getContentResolver().call(URI,edit==null?"read":"write",output,args);
        if(reply==null)return null;
        int[] curve=reply.getIntArray("curve"),saved=reply.getIntArray("saved");
        if(!EqCurve.valid(curve))return null;
        return new AmpEq.State(curve,EqCurve.valid(saved)?saved:null,reply.getInt("code"),
                reply.getInt("bands"),Arrays.equals(curve,reply.getIntArray("applied")),reply.getInt("session",-1));
    }
}
