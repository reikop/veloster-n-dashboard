package com.veloster.dashboard;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.*;

/** Wake-up only. A broadcast cannot supply the target or enable automatic connections. */
public final class Wake extends BroadcastReceiver {
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("drive",Context.MODE_PRIVATE);}
    static String phone(Context c){return prefs(c).getString("phone","");}
    // Older versions saved a phone only when scheduling automatic connections.
    static boolean automatic(Context c){return !phone(c).isEmpty()&&prefs(c).getBoolean("automatic",true);}
    static String name(Context c){
        String saved=phone(c);
        if(BluetoothAdapter.checkBluetoothAddress(saved))try{
            BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();
            String name=a==null?null:a.getRemoteDevice(saved).getName();
            if(name!=null)return name;
        }catch(RuntimeException unavailable){/* Bluetooth may be off. */}
        return "";
    }
    static boolean setAutomatic(Context c,boolean on){
        if(phone(c).isEmpty()||!prefs(c).edit().putBoolean("automatic",on).commit())return false;
        if(on)ensure(c);
        else if(!AutoPan.online)c.stopService(new Intent(c,AutoPan.class));
        return true;
    }
    static void ensure(Context c){if(automatic(c))start(c,false);}
    static void connectNow(Context c){start(c,true);}
    private static void start(Context c,boolean once){
        if(!BluetoothAdapter.checkBluetoothAddress(phone(c)))return;
        try{c.startService(new Intent(c,AutoPan.class).putExtra("once",once));}
        catch(RuntimeException unavailable){android.util.Log.w("N-PAN","Phone connection unavailable");}
    }
    static boolean enable(Context c,BluetoothDevice d){
        if(d==null||d.getBondState()!=BluetoothDevice.BOND_BONDED)return false;
        if(!prefs(c).edit().putString("phone",d.getAddress()).putBoolean("automatic",true).commit())return false;
        ensure(c);return true;
    }
    static boolean disable(Context c){
        if(!prefs(c).edit().remove("phone").remove("automatic").commit())return false;
        c.stopService(new Intent(c,AutoPan.class));return true;
    }
    public void onReceive(Context c,Intent i){
        if(i==null)return;
        String action=i.getAction();
        if(BluetoothDevice.ACTION_ACL_CONNECTED.equals(action))
            AutoPan.wake((BluetoothDevice)i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE));
        if("android.intent.action.QUICKBOOT_POWERON".equals(action))WebSession.ensure(c);
        else if(BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)
            ||(BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)&&i.getIntExtra(BluetoothAdapter.EXTRA_STATE,-1)==BluetoothAdapter.STATE_ON))
            ensure(c);
    }
}
