package com.veloster.vehicle;

import java.io.*;
import java.security.MessageDigest;
import java.util.Properties;

/** Bounded, integrity-checked PCM data loader. External recordings keep their own license and provenance. */
public final class EngineSamplePack {
    private EngineSamplePack(){}
    public static File folder(File files){return new File(files,"engine-packs/nemesis-v1");}
    public static boolean installed(File folder){return new File(folder,"bank.properties").isFile();}
    public static RecordedEngine open(File folder,int profile)throws IOException{
        if(profile<0||profile>=RecordedEngine.IDS.length)throw new IOException("Unknown recording profile");
        File manifest=new File(folder,"bank.properties");if(manifest.length()>16384)throw new IOException("Recording manifest too large");
        Properties p=new Properties();InputStream input=new FileInputStream(manifest);
        try{p.load(input);}finally{input.close();}
        if(!"1".equals(p.getProperty("version"))||!"11025".equals(p.getProperty("rate")))throw new IOException("Unsupported recording pack");
        String id=RecordedEngine.IDS[profile];
        RecordedEngine.Layer[] on=layers(folder,p,p.getProperty(id+".on")),off=layers(folder,p,p.getProperty(id+".off"));
        String limit=p.getProperty(id+".limit");RecordedEngine.Layer limiter=limit==null?null:layers(folder,p,limit)[0];
        return new RecordedEngine(on,off,limiter);
    }
    private static RecordedEngine.Layer[] layers(File folder,Properties p,String list)throws IOException{
        if(list==null)throw new IOException("Missing recording layers");String[] entries=list.split(",");
        if(entries.length<1||entries.length>12)throw new IOException("Invalid recording layers");
        RecordedEngine.Layer[] result=new RecordedEngine.Layer[entries.length];double previous=0;
        for(int i=0;i<entries.length;i++){
            String[] fields=entries[i].split(":");if(fields.length!=3||!fields[0].matches("[a-z0-9_]+\\.pcm"))throw new IOException("Invalid recording path");
            double rpm,band;
            try{rpm=Double.parseDouble(fields[1]);band=Double.parseDouble(fields[2]);}catch(NumberFormatException bad){throw new IOException("Invalid recording RPM",bad);}
            if(!(rpm>=100&&rpm<=20000&&band>previous&&band<=20000))throw new IOException("Invalid recording RPM order");previous=band;
            File f=new File(folder,fields[0]);long size=f.length();if(size<256||size>2*1024*1024||(size&1)!=0)throw new IOException("Invalid recording length");
            byte[] bytes=new byte[(int)size];DataInputStream in=new DataInputStream(new FileInputStream(f));try{in.readFully(bytes);if(in.read()!=-1)throw new IOException("Recording changed");}finally{in.close();}
            try{
                byte[] hash=MessageDigest.getInstance("SHA-256").digest(bytes);StringBuilder hex=new StringBuilder();
                for(byte v:hash){hex.append(Character.forDigit((v>>4)&15,16));hex.append(Character.forDigit(v&15,16));}
                if(!hex.toString().equals(p.getProperty(fields[0]+".sha256")))throw new IOException("Recording checksum mismatch");
            }catch(java.security.NoSuchAlgorithmException impossible){throw new IOException(impossible);}
            short[] pcm=new short[bytes.length/2];for(int n=0;n<pcm.length;n++)pcm[n]=(short)((bytes[2*n]&255)|(bytes[2*n+1]<<8));
            result[i]=new RecordedEngine.Layer(pcm,rpm,band);
        }
        return result;
    }
}
