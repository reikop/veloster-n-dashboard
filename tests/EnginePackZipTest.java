package com.veloster.vehicle;

import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** The published recording pack: known names only, bounded sizes, every recording checked before it replaces the old one. */
public final class EnginePackZipTest {
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    static byte[] pcm(){byte[] b=new byte[4410];for(int i=0;i<2205;i++){short v=(short)(12000*Math.sin(2*Math.PI*100*i/RecordedEngine.RATE));b[2*i]=(byte)v;b[2*i+1]=(byte)(v>>8);}return b;}
    static String sha(byte[] b)throws Exception{StringBuilder s=new StringBuilder();for(byte h:MessageDigest.getInstance("SHA-256").digest(b))s.append(String.format("%02x",h&255));return s.toString();}
    static byte[] zip(Map<String,byte[]> files)throws IOException{
        ByteArrayOutputStream o=new ByteArrayOutputStream();ZipOutputStream z=new ZipOutputStream(o);
        for(Map.Entry<String,byte[]> e:files.entrySet()){z.putNextEntry(new ZipEntry(e.getKey()));z.write(e.getValue());z.closeEntry();}
        z.close();return o.toByteArray();
    }
    static Map<String,byte[]> pack(byte[] sound)throws Exception{
        StringBuilder bank=new StringBuilder("version=1\nrate=11025\nfixture.pcm.sha256="+sha(pcm())+"\n");
        for(String id:RecordedEngine.IDS)bank.append(id).append(".on=fixture.pcm:1000:1000\n").append(id).append(".off=fixture.pcm:1000:1000\n");
        Map<String,byte[]> m=new LinkedHashMap<String,byte[]>();
        m.put("bank.properties",bank.toString().getBytes("UTF-8"));m.put("fixture.pcm",sound);
        m.put("SOURCE.json","{}".getBytes("UTF-8"));m.put("LICENSE-AGPL-3.0.txt","AGPL".getBytes("UTF-8"));
        return m;
    }
    static void refused(byte[] z,File into,String why){
        try{EnginePackZip.install(z,into);throw new AssertionError(why);}catch(IOException expected){}
        check(!new File(into.getParentFile(),into.getName()+".new").exists(),"no half-written folder after: "+why);
    }
    public static void main(String[] args)throws Exception{
        File root=new File(System.getProperty("java.io.tmpdir"),"vn-pack-"+System.nanoTime()),into=new File(root,"engine-packs/nemesis-v1");
        try{
            check(EnginePackZip.install(zip(pack(pcm())),into)==4&&EngineSamplePack.installed(into),"published pack installs");
            EngineSamplePack.open(into,RecordedEngine.IDS.length-1);
            check(EnginePackZip.install(zip(pack(pcm())),into)==4,"a second install replaces the folder");
            Map<String,byte[]> m=pack(pcm());m.put("../escape.pcm",pcm());refused(zip(m),into,"path outside the folder");
            m=pack(pcm());m.put("run.sh",new byte[1]);refused(zip(m),into,"unknown file");
            m=pack(pcm());m.remove("LICENSE-AGPL-3.0.txt");refused(zip(m),into,"pack without its license");
            refused(zip(pack(new byte[4410])),into,"recording that fails its SHA-256");
            m=pack(pcm());m.put("big.pcm",new byte[EnginePackZip.MAX_FILE+2]);refused(zip(m),into,"oversized recording");
            refused(new byte[]{1,2,3},into,"not a ZIP");
            check(EngineSamplePack.installed(into),"a refused download keeps the installed pack");
            EngineSamplePack.open(into,0);
        }finally{EnginePackZip.delete(root);}
        System.out.println("PASS engine recording pack: names, sizes, license, checksums and replacement");
    }
}
