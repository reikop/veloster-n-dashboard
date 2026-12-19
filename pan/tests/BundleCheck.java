package com.veloster.dashboard;

import com.veloster.carplayhub.usb.UsbBundle;
import java.io.File;
import java.io.RandomAccessFile;
import java.security.MessageDigest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Exercise the real updater's signed prefix and byte offsets against the publishable ZIP. */
public final class BundleCheck {
    public static void main(String[] args)throws Exception{
        try(RandomAccessFile file=new RandomAccessFile(args[0],"r");ZipFile zip=new ZipFile(args[0])){
            byte[] prefix=new byte[ReleaseFile.PREFIX];
            file.readFully(prefix);
            ReleaseFile release=ReleaseFile.parse(prefix);
            ReleaseFile.need(release.bundle.release.equals(args[1]),"VERSION");
            byte[] buffer=new byte[65536];
            int source=2;
            for(UsbBundle.App app:release.bundle.apps){
                ZipEntry entry=zip.getEntry(UsbBundle.FOLDER+"/"+app.file);
                ReleaseFile.need(entry!=null&&entry.getMethod()==ZipEntry.STORED&&entry.getSize()==app.bytes,"ZIP");
                ReleaseFile.need(app.sha256.equals(UsbBundle.sha256(new File(args[source++]))),"APK");
                file.seek(release.offset(app));
                MessageDigest hash=MessageDigest.getInstance("SHA-256");
                for(int left=app.bytes;left>0;){
                    int n=Math.min(left,buffer.length);
                    file.readFully(buffer,0,n);hash.update(buffer,0,n);left-=n;
                }
                ReleaseFile.need(app.sha256.equals(UsbBundle.hex(hash.digest())),"RANGE");
            }
            System.out.println("Verified signed USB/OTA release "+args[1]+" and both APK ranges");
            if(args.length>4){
                // the notes asset: the update key, this release, and the same text the new dashboard APK carries
                String text=ReleaseNotes.verify(args[1],java.nio.file.Files.readAllBytes(new File(args[4]).toPath()));
                ReleaseFile.need(text.equals(ReleaseNotes.fromApk(new File(args[2]))),"NOTES");
                System.out.println("Verified signed release notes "+args[1]);
            }
        }
    }
}
