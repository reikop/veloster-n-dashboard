package com.veloster.vehicle;

/** The navigation OSD look on each page (OsdSkin). */
public class OsdSkinTest {
 static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
 public static void main(String[] args){
  Theme n=Theme.current();
  check(OsdSkin.of(DashboardPage.NEON,0,n).kind==OsdSkin.PIXEL,"Neon Drive draws the OSD in pixels");
  check(OsdSkin.of(DashboardPage.NEON,0,n).edge==OsdSkin.NEON_CYAN,"in Neon Drive's cyan / pink");
  OsdSkin vfd=OsdSkin.of(DashboardPage.RETRO,DashboardPage.RETRO_VFD,n);
  check(vfd.key()==OsdSkin.of(DashboardPage.LEGACY_VFD,0,n).key(),"legacy VFD palette retained in Retro");
  check(vfd.kind==OsdSkin.PHOSPHOR&&vfd.ink==0xff4ff3d3,"VFD glows in its teal");
  check(vfd.textColor(OsdSkin.STYLE_WARNING)==0xffffb23e&&vfd.textColor(OsdSkin.STYLE_PLAIN)==vfd.ink,"VFD warnings in its amber");
  check(OsdSkin.of(DashboardPage.HUD,0,n).kind==OsdSkin.HUD&&OsdSkin.of(DashboardPage.NIGHT,0,n).kind==OsdSkin.NIGHT,"HUD and 나이트 looks");
  check(OsdSkin.of(DashboardPage.WARP,0,n).kind==OsdSkin.PANEL&&OsdSkin.of(DashboardPage.CASSETTE,0,n).kind==OsdSkin.PHOSPHOR,"워프 panel, 카세트 VFD");
  for(int s=0;s<OsdSkin.RETRO.length;s++){
   OsdSkin r=OsdSkin.of(DashboardPage.RETRO,s,n);
   check(r.kind==(s==3?OsdSkin.DOTS:OsdSkin.PHOSPHOR)&&r.ink==OsdSkin.RETRO[s][0],"레트로 style "+s+" in its own colour, the LED matrix as dots");
  }
  check(OsdSkin.of(DashboardPage.RETRO,99,n).ink==OsdSkin.RETRO[0][0],"an unknown 레트로 style reads as the first");
  check(OsdSkin.of(DashboardPage.OVERVIEW,0,n).kind==OsdSkin.PLAIN&&OsdSkin.of(-1,0,n).kind==OsdSkin.PLAIN,"other pages and no page: plain");
  Theme.select("red");
  OsdSkin red=OsdSkin.of(DashboardPage.OVERVIEW,0,Theme.current());
  check((red.edge&0xffffff)==(Theme.current().accent&0xffffff),"the plain edge follows the theme accent");
  check(red.key()!=OsdSkin.of(DashboardPage.OVERVIEW,0,n).key(),"a theme change redraws the banner");
  check(OsdSkin.of(DashboardPage.RETRO,1,n).key()!=OsdSkin.of(DashboardPage.RETRO,2,n).key(),"a 레트로 style change redraws it");
  Theme.select("n");
  // the pixel font inside the app: unchanged, full Hangul, its licence next to it
  java.io.File font=new java.io.File(System.getProperty("vn.root","."),"apps/dashboard/assets/"+OsdSkin.PIXEL_FONT);
  check(font.isFile()&&new java.io.File(font.getParentFile(),"OFL-Galmuri.txt").isFile(),"pixel font and licence");
  check(sha(font).equals(OsdSkin.PIXEL_FONT_SHA256),"pixel font unchanged");
  try{FontFile ff=FontFile.read(font);check(ff.fullHangul()&&ff.family.startsWith("Galmuri11"),"pixel font has every Hangul syllable: "+ff);}
  catch(java.io.IOException e){throw new AssertionError(e);}
 }
 static String sha(java.io.File f){try{java.security.MessageDigest d=java.security.MessageDigest.getInstance("SHA-256");StringBuilder b=new StringBuilder();
  for(byte x:d.digest(java.nio.file.Files.readAllBytes(f.toPath())))b.append(String.format("%02x",x&0xff));return b.toString();}catch(Exception e){throw new AssertionError(e);}}
}
