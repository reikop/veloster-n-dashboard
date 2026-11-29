package com.veloster.dashboard;

/** The navigation OSD requests the dashboard takes over (NaviOsd) and the ones it leaves to the navigation. */
public class NaviOsdRequestTest {
 static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
 public static void main(String[] args){
  NaviOsdRequest img=NaviOsdRequest.of("image",null,0,3000,true);
  check(img!=null&&img.image&&img.durationMs==3000,"an image OSD with its PNG is shown for its time");
  check(NaviOsdRequest.of("image",null,0,3000,false)==null,"an image OSD without a PNG goes back to the navigation");
  NaviOsdRequest t=NaviOsdRequest.of("text","경로를 재탐색합니다",0,5000,false);
  check(t!=null&&!t.image&&t.style==NaviOsdRequest.STYLE_PLAIN&&t.durationMs==5000,"plain text OSD");
  check(NaviOsdRequest.of("text","x",2,3000,false).style==NaviOsdRequest.STYLE_WARNING,"priority 2 is the yellow warning");
  check(NaviOsdRequest.of("text","x",1,3000,false).style==NaviOsdRequest.STYLE_SOS,"priority 1 is the red SOS style");
  check(NaviOsdRequest.of("text","x",0,0,false).durationMs==0,"timeout 0 ms stays until the navigation hides it");
  check(NaviOsdRequest.of("text","x",0,-5,false).durationMs==0,"a negative time reads as until hidden");
  check(NaviOsdRequest.of("text","  ",0,3000,false)==null&&NaviOsdRequest.of("text",null,0,3000,false)==null,"empty text goes back to the navigation");
  check(NaviOsdRequest.of("video","x",0,3000,true)==null&&NaviOsdRequest.of(null,"x",0,3000,true)==null,"unknown kinds go back to the navigation");
  String[] l=NaviOsdRequest.of("text","전방 과속 단속\r\n\n 제한속도 80 ",0,3000,false).lines();
  check(l.length==2&&l[0].equals("전방 과속 단속")&&l[1].equals("제한속도 80"),"lines split on newlines, trimmed, empty lines dropped");
  check(img.lines().length==0,"an image has no lines");
 }
}
