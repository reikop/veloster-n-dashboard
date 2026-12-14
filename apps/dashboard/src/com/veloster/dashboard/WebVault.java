package com.veloster.dashboard;

import com.veloster.vehicle.SettingsBackup;
import java.io.*;
import java.util.*;
import java.util.zip.CRC32;

/** Device-private snapshots. IDs are issued here. There is no network upload or path parameter. */
final class WebVault {
    static final String[] FILES={"pit_vehicle_ui","nmode_vehicle_gauges","nmode_vehicle_graphs","neon_drive","ui_language"};
    private final File dir;
    WebVault(File root){dir=new File(root,"web-settings");}
    String[] ids(){
        String[] ids=dir.list(new FilenameFilter(){
            public boolean accept(File base,String name){return name.matches("[0-9]{13}");}
        });
        if(ids==null)return new String[0];
        Arrays.sort(ids,Collections.reverseOrder());
        return ids;
    }
    private static String checked(String text)throws IOException{
        CRC32 crc=new CRC32();
        crc.update(text.getBytes("UTF-8"));
        return "VN1 "+Long.toHexString(crc.getValue())+"\n"+text;
    }
    static Map<String,Map<String,Object>> parse(String text)throws IOException{
        Map<String,Map<String,Object>> values=SettingsBackup.values(text);
        if(values.isEmpty()||!Arrays.asList(FILES).containsAll(values.keySet())||
            !text.equals(SettingsBackup.text(values)))throw new IOException("Invalid snapshot");
        return values;
    }
    String read(String id)throws IOException{
        if(!id.matches("[0-9]{13}"))throw new IOException("Invalid ID");
        File file=new File(dir,id);
        if(file.length()>1048576)throw new IOException("Invalid length");
        String data=SettingsBackup.read(file),text=data.substring(data.indexOf('\n')+1);
        if(!data.equals(checked(text)))throw new IOException("Invalid checksum");
        parse(text);
        return text;
    }
    void save(String text,long time)throws IOException{
        parse(text);
        if(!dir.mkdirs()&&!dir.isDirectory())throw new IOException("Storage unavailable");
        String[] old=ids();
        if(old.length>0)time=Math.max(time,Long.parseLong(old[0])+1);
        String id=String.valueOf(time);
        byte[] data=checked(text).getBytes("UTF-8");
        if(!id.matches("[0-9]{13}")||data.length>1048576)throw new IOException("Out of bounds");
        File temp=new File(dir,"pending");
        FileOutputStream stream=new FileOutputStream(temp);
        try{stream.write(data);stream.getFD().sync();}finally{stream.close();}
        if(!temp.renameTo(new File(dir,id)))throw new IOException("Cannot finish snapshot");
        for(int i=63;i<old.length;i++)new File(dir,old[i]).delete();
    }
}
