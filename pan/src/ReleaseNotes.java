package com.veloster.dashboard;

import com.veloster.carplayhub.usb.UsbBundle;
import com.veloster.carplayhub.usb.UsbUpdateKey;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.Charset;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import static com.veloster.dashboard.ReleaseFile.*;

/** A release's notes (scripts/release_notes.py): before the download from the release asset vn-release-notes.bin,
 *  signed with the USB/OTA update key, and inside each dashboard APK (assets/updates/notes.txt).
 *  Shown as plain text only. Asset: "VNN1", u32 LE text length, 256-byte RSA SHA-256 signature over
 *  "VNN1\n" + release + "\n" + text, then the UTF-8 text. */
final class ReleaseNotes {
    static final String ASSET="updates/notes.txt";
    static final int HEAD=264,MAX=64*1024;

    /** From a downloaded APK that UsbBundle.checkApk verified; null when that release carries none. */
    static String fromApk(File apk){
        try{
            ZipFile zip=new ZipFile(apk);
            try{
                ZipEntry e=zip.getEntry("assets/"+ASSET);
                return e==null?null:read(zip.getInputStream(e));
            }finally{zip.close();}
        }catch(IOException|RuntimeException e){return null;}
    }
    static String read(InputStream in)throws IOException{
        try{
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] b=new byte[8192];int n;
            while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>MAX)return null;}
            return text(out.toByteArray(),0,out.size());
        }finally{in.close();}
    }
    /** The text length the first HEAD bytes of the asset announce. */
    static int length(byte[] head)throws Failure{
        need(head.length>=HEAD&&head[0]=='V'&&head[1]=='N'&&head[2]=='N'&&head[3]=='1',"FORMAT");
        long n=(head[4]&255)|((head[5]&255)<<8)|((head[6]&255)<<16)|((long)(head[7]&255)<<24);
        need(n>0&&n<=MAX,"FORMAT");
        return (int)n;
    }
    static String verify(String release,byte[] file)throws Exception{
        return verify(release,file,UsbBundle.key(UsbUpdateKey.DER));
    }
    static String verify(String release,byte[] file,PublicKey key)throws Exception{
        int n=length(file);
        need(file.length==HEAD+n,"FORMAT");
        Signature v=Signature.getInstance("SHA256withRSA");v.initVerify(key);
        v.update(("VNN1\n"+release+"\n").getBytes("US-ASCII"));v.update(file,HEAD,n);
        need(v.verify(Arrays.copyOfRange(file,8,HEAD)),"SIGNATURE");
        String s=text(file,HEAD,n);
        need(s!=null,"FORMAT");
        return s;
    }
    private static String text(byte[] b,int at,int n){
        try{
            String s=Charset.forName("UTF-8").newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b,at,n)).toString().trim();
            return s.isEmpty()?null:s;
        }catch(IOException e){return null;}
    }
}
