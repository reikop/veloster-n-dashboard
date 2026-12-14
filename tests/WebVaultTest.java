package com.veloster.dashboard;

import java.io.*;
import java.nio.file.*;
import java.util.Arrays;

public final class WebVaultTest {
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("vn-vault").toFile(),dir=new File(root,"web-settings");
        try{
            WebVault vault=new WebVault(root);
            String text="pit_vehicle_ui\tbackup_asked\tb\ttrue\nui_language\tlang\ts\t한국어\n";
            long now=1797228111000L;
            assert vault.ids().length==0;
            for(String invalid:new String[]{"",text+"extra", "pit_vehicle_records\tkey\ti\t1\n","../x\tk\tb\ttrue\n"}){
                try{vault.save(invalid,now);throw new AssertionError();}catch(IOException expected){}
            }
            vault.save(text,now);
            vault.save(text,now);
            assert Arrays.equals(vault.ids(),new String[]{""+(now+1),""+now});
            assert vault.read(""+now).equals(text);
            try{vault.read("../"+now);throw new AssertionError();}catch(IOException expected){}
            Files.write(new File(dir,""+now).toPath(),"VN1 0\n".concat(text).getBytes("UTF-8"));
            try{vault.read(""+now);throw new AssertionError();}catch(IOException expected){}
            for(int i=2;i<66;i++)vault.save(text,now);
            assert vault.ids().length==64;
            assert vault.read(vault.ids()[0]).equals(text);
            assert !new File(dir,""+now).exists();
        }finally{
            if(dir.exists())for(File f:dir.listFiles())f.delete();
            dir.delete();root.delete();
        }
    }
}
