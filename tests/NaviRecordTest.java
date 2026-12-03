package com.veloster.dashboard;

import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;

/** Only our own old records are found and deleted, asked once per update. */
public class NaviRecordTest {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static File put(File d,String n)throws Exception{File f=new File(d,n);f.getParentFile().mkdirs();FileWriter w=new FileWriter(f);w.write("x");w.close();return f;}
 public static void main(String[] a)throws Exception{
  File d=Files.createTempDirectory("vn").toFile();
  File log=put(d,"navi-cluster.log"),log1=put(d,"navi-cluster.log.1"),png=put(d,"osd-hidden/1130-114125-969.png"),settings=put(d,"settings.txt"),tar=put(d,"navi-data-20261203-090000.tar");
  File other=put(d,"osd-hidden/mine.png");
  check(NaviRecord.logs(d).size()==3&&NaviRecord.bytes(NaviRecord.logs(d))==3,"found");
  check(NaviRecord.delete(d)&&!log.exists()&&!log1.exists()&&!png.exists(),"deleted");
  check(settings.exists()&&tar.exists()&&other.exists(),"settings, backups and other files stay");
  check(NaviRecord.logs(new File(d,"none")).isEmpty()&&NaviRecord.delete(new File(d,"none")),"no folder");
  check(NaviRecord.ask(true,-1,5)&&NaviRecord.ask(true,4,5)&&!NaviRecord.ask(true,5,5)&&!NaviRecord.ask(false,4,5),"asked once per update, only with logs");
  System.out.println("PASS: old records deleted only when asked");
 }
}
