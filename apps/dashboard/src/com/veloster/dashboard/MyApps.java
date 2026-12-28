package com.veloster.dashboard;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;
import com.veloster.i18n.UiText;

/** The same My Apps home screen from Settings and the floating window. */
public final class MyApps {
    static final String PACKAGE="com.veloster.carplayhub";
    private MyApps(){}

    public static void open(Context context){
        Intent intent=new Intent(Intent.ACTION_MAIN).setClassName(PACKAGE,PACKAGE+".HubActivity")
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        // Keep About directly underneath My Apps for Back. Only the service needs a new task.
        if(!(context instanceof Activity))intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try{context.startActivity(intent);}
        catch(RuntimeException e){
            android.util.Log.w("VehicleDash","Could not open My Apps",e);
            Toast.makeText(context,UiText.t("내 앱을 열 수 없습니다. 설치 상태를 확인하세요."),Toast.LENGTH_LONG).show();
        }
    }
}
