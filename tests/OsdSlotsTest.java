package com.veloster.dashboard;

/** The OEM's separate image and text OSDs: replace, coexist, expire, hide. */
public class OsdSlotsTest {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static NaviOsdRequest img(){return NaviOsdRequest.of("image",null,0,3000,true);}
 static NaviOsdRequest txt(int ms){return NaviOsdRequest.of("text","속도 주의",0,ms,false);}
 public static void main(String[] a){
  OsdSlots s=new OsdSlots();
  check(s.current(0)==OsdSlots.NONE,"empty");
  s.put(img(),0);check(s.current(2999)==OsdSlots.IMAGE&&s.current(3000)==OsdSlots.NONE,"an image for 3 s");
  s.put(img(),0);s.put(img(),2500);check(s.current(5000)==OsdSlots.IMAGE&&s.current(5500)==OsdSlots.NONE,"a new image restarts its 3 s");
  s.put(img(),0);s.put(txt(10000),1000);check(s.current(1500)==OsdSlots.TEXT,"the newer one shows");
  check(s.current(3500)==OsdSlots.TEXT&&s.get(OsdSlots.IMAGE)==null,"the image ends on its own time under the text");
  s.put(img(),4000);check(s.current(4000)==OsdSlots.IMAGE&&s.current(7000)==OsdSlots.TEXT,"a text is not removed by an image; it shows again after");
  check(s.current(11000)==OsdSlots.NONE,"the text ends at 10 s");
  s.put(txt(0),0);check(s.current(999999)==OsdSlots.TEXT&&s.next()==Long.MAX_VALUE,"until hidden");
  s.put(img(),5);s.close(OsdSlots.TEXT);check(s.current(10)==OsdSlots.IMAGE,"closing one keeps the other");
  s.put(txt(3000),20);s.clear();check(s.current(21)==OsdSlots.NONE,"a hide closes both");
  System.out.println("PASS: OEM OSD slots (image / text apart, times, hide)");
 }
}
