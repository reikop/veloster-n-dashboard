package com.veloster.vehicle;

import java.io.*;
import java.util.HashSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * The published engine recording pack (vn-engine-nemesis-v1.zip) to the folder EngineSamplePack reads. The caller pins
 * the archive's SHA-256 first; this still accepts only the pack's own file names and bounded sizes, then opens every
 * profile (each recording's SHA-256 is in bank.properties) before the folder replaces an older one.
 */
public final class EnginePackZip {
    private EnginePackZip(){}
    static final int MAX_FILES=64,MAX_FILE=2*1024*1024,MAX_TOTAL=8*1024*1024;
    static boolean name(String n){
        return n.equals("bank.properties")||n.equals("SOURCE.json")||n.equals("LICENSE-AGPL-3.0.txt")||n.matches("[a-z0-9_]{1,48}\\.pcm");
    }
    /** Unpacks into a fresh sibling folder, checks it, then moves it to {@code into}. Returns the number of files. */
    public static int install(byte[] zip,File into)throws IOException{
        File parent=into.getParentFile();
        if(parent==null||!parent.isDirectory()&&!parent.mkdirs())throw new IOException("No pack folder");
        File temp=new File(parent,into.getName()+".new");
        delete(temp);
        if(!temp.mkdir())throw new IOException("Cannot create the pack folder");
        try{
            int count=0;long total=0;HashSet<String> seen=new HashSet<String>();
            String base=temp.getCanonicalPath()+File.separator;
            ZipInputStream in=new ZipInputStream(new ByteArrayInputStream(zip));
            try{
                byte[] buffer=new byte[16384];
                for(ZipEntry e;(e=in.getNextEntry())!=null;){
                    String n=e.getName();
                    if(e.isDirectory()||!name(n)||!seen.add(n)||++count>MAX_FILES)throw new IOException("Unexpected pack entry");
                    File target=new File(temp,n);
                    if(!target.getCanonicalPath().startsWith(base))throw new IOException("Pack entry outside the folder");
                    OutputStream out=new FileOutputStream(target);
                    long size=0;
                    try{for(int r;(r=in.read(buffer))>0;){size+=r;total+=r;if(size>MAX_FILE||total>MAX_TOTAL)throw new IOException("Pack entry too large");out.write(buffer,0,r);}}
                    finally{out.close();}
                }
            }finally{in.close();}
            if(!seen.contains("bank.properties")||!seen.contains("LICENSE-AGPL-3.0.txt")||!seen.contains("SOURCE.json"))throw new IOException("Incomplete pack");
            for(int p=0;p<RecordedEngine.IDS.length;p++)EngineSamplePack.open(temp,p);   // every recording, by its SHA-256
            File old=new File(parent,into.getName()+".old");
            delete(old);
            if(into.exists()&&!into.renameTo(old))throw new IOException("Cannot replace the pack");
            if(!temp.renameTo(into)){old.renameTo(into);throw new IOException("Cannot install the pack");}
            delete(old);
            return count;
        }finally{delete(temp);}
    }
    static void delete(File f){
        File[] list=f.listFiles();
        if(list!=null)for(File x:list)delete(x);
        if(f.exists())f.delete();
    }
}
