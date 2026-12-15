package com.veloster.dashboard;

import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.Toast;
import com.veloster.vehicle.SettingsBackup;
import com.veloster.vehicle.VehicleDash;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Only receives validated commands from the in-process PAN listener. No exported component. */
final class WebSettings {
    private final Context context;
    private static final Object LOCK=new Object();
    private static AlertDialog dialog;
    private static long lastBackup;
    private WebVault vault;
    private final Handler ui=new Handler(Looper.getMainLooper());
    WebSettings(Context c){
        context=c.getApplicationContext();vault=new WebVault(context.getFilesDir());
    }
    String call(String cmd){
        try{return execute(cmd);}catch(Exception failed){return "FAILED";}
    }
    private String execute(String cmd)throws Exception{
        if(cmd==null)return "FAILED";
        if(cmd.matches("custom [012]{5}[01][012][0123][012][01]")||cmd.equals("draft")){
            File file=new File(context.getFilesDir(),"custom-draft");
            synchronized(LOCK){
                if(cmd.equals("draft")){
                    if(!file.exists())return "DRAFT ";
                    String s=SettingsBackup.read(file);
                    return "DRAFT "+(s.matches("[012]{5}[01][012][0123][012][01]")?s:"");
                }
                File temp=new File(context.getFilesDir(),"custom-pending");
                FileOutputStream out=new FileOutputStream(temp);
                try{out.write(cmd.substring(7).getBytes("US-ASCII"));out.getFD().sync();}finally{out.close();}
                return temp.renameTo(file)?"DRAFT":"FAILED";
            }
        }
        if(cmd.equals("list"))return "LIST "+android.text.TextUtils.join(",",vault.ids());
        if(cmd.equals("backup")){
            synchronized(LOCK){
                if(VehicleDash.webTelemetry().rearCamera())return "CAMERA";
                long now=SystemClock.elapsedRealtime();
                if(lastBackup!=0&&now-lastBackup<5000)return "SLOW";
                vault.save(current(),System.currentTimeMillis());lastBackup=now;
                return "SAVED";
            }
        }
        if(!cmd.matches("restore [0-9]{13}"))return "FAILED";
        final String id=cmd.substring(8);
        synchronized(LOCK){vault.read(id);}
        final long started=SystemClock.elapsedRealtime();
        FutureTask<String> task=new FutureTask<String>(new Callable<String>(){
            public String call(){return SystemClock.elapsedRealtime()-started<1500?confirm(id):"WAIT";}
        });
        ui.post(task);
        try{return task.get(2,TimeUnit.SECONDS);}finally{task.cancel(false);}
    }
    private String current()throws IOException{
        if(!context.getSharedPreferences(SettingsBackup.PREFS,0).getBoolean(SettingsBackup.ASKED,false))throw new IOException("Not initialized");
        Map<String,Map<String,?>> all=new TreeMap<String,Map<String,?>>();
        for(String file:WebVault.FILES)all.put(file,context.getSharedPreferences(file,0).getAll());
        return SettingsBackup.text(all);
    }
    private boolean apply(String text)throws IOException{
        Map<String,Map<String,Object>> values=WebVault.parse(text);
        boolean ok=true;
        for(String file:WebVault.FILES){
            SharedPreferences.Editor e=context.getSharedPreferences(file,0).edit().clear();
            if(values.containsKey(file))for(Map.Entry<String,Object> v:values.get(file).entrySet()){
                Object o=v.getValue();String k=v.getKey();
                if(o instanceof Integer)e.putInt(k,(Integer)o);
                else if(o instanceof Boolean)e.putBoolean(k,(Boolean)o);
                else if(o instanceof Float)e.putFloat(k,(Float)o);
                else if(o instanceof Long)e.putLong(k,(Long)o);
                else e.putString(k,(String)o);
            }
            if(!e.commit())ok=false;
        }
        return ok;
    }
    private String confirm(final String id){
        final Activity a=VehicleDash.webOwner();
        if(a==null)return "WAIT";
        if(dialog!=null)return "BUSY";
        String date=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US).format(new Date(Long.parseLong(id)));
        final AlertDialog prompt=new AlertDialog.Builder(a).setTitle("계기판 설정 복구")
            .setMessage(date+" 설정으로 복구할까요? 현재 설정을 먼저 백업하고 계기판을 다시 시작합니다. 주행 기록은 유지됩니다.")
            .setNegativeButton(android.R.string.cancel,null).setPositiveButton("복구",new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int w){
                    try{
                        synchronized(LOCK){
                            if(a!=VehicleDash.webOwner())return;
                            String before=current(),after=vault.read(id);
                            vault.save(before,System.currentTimeMillis());
                            if(a!=VehicleDash.webOwner())return;
                            boolean ok=false;
                            try{ok=apply(after);}finally{if(!ok)apply(before);}
                            if(!ok)throw new IOException();
                        }
                        VehicleDash.restartWeb(a);
                    }catch(Exception failed){Toast.makeText(a,"복구를 완료하지 못했습니다.",Toast.LENGTH_LONG).show();}
                }
            }).create();
        prompt.setOnDismissListener(new DialogInterface.OnDismissListener(){
            public void onDismiss(DialogInterface d){if(dialog==prompt)dialog=null;}
        });
        prompt.show();dialog=prompt;
        final long expires=SystemClock.elapsedRealtime()+30000;
        ui.postDelayed(new Runnable(){public void run(){
            if(dialog!=prompt)return;
            if(a!=VehicleDash.webOwner()||SystemClock.elapsedRealtime()>=expires)prompt.dismiss();
            else ui.postDelayed(this,300);
        }},300);
        return "CONFIRM";
    }
}
