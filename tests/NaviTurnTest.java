package com.veloster.vehicle;

/** The navigation's next turn from both cluster paths (NaviTurn). */
public class NaviTurnTest {
 static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
 public static void main(String[] args){
  // 0x4E: right turn 0x43, side streets 0x0001, direction 12 (90 deg), 300 m, unit m, bar 3, no decimal
  NaviTurn r=NaviTurn.fromIl(new byte[]{0x43,0x01,0x00,0x0c,0x2c,0x01,0x00,0x3f});
  check(r.active()&&r.kind==NaviTurn.TURN&&r.angle==90&&r.distanceInt==300&&r.unit==NaviTurn.M&&r.sideStreets==1&&r.bar==3,"0x4E right turn");
  check(r.distanceText().equals("300 m"),"metres without a decimal: "+r.distanceText());
  // int path: left turn, 1.2 km
  NaviTurn l=NaviTurn.fromInts(new int[]{0x46,0,0,1,NaviTurn.KM,0,15,2});
  check(l.kind==NaviTurn.TURN&&l.angle==-90&&l.distanceText().equals("1.2 km"),"int path left turn in km: "+l.distanceText());
  check(NaviTurn.fromInts(new int[]{0x46,0,0,1,NaviTurn.KM,0,15,15}).distanceText().equals("1 km"),"km with an invalid decimal");
  check(NaviTurn.fromIl(new byte[]{0x48,0,0,0,10,0,0,0x0f}).kind==NaviTurn.UTURN,"U-turn");
  check(NaviTurn.fromInts(new int[]{0x64,0,0,50,0,0,15,15}).kind==NaviTurn.ROUNDABOUT&&NaviTurn.fromInts(new int[]{0x64,0,0,50,0,0,15,15}).angle==135,"roundabout exit");
  NaviTurn exit=NaviTurn.fromInts(new int[]{0xa4,0,0,700,0,0,15,15});
  check(exit.kind==NaviTurn.RAMP_OUT&&exit.side()==1,"IC exit right");
  check(NaviTurn.fromInts(new int[]{0xa2,0,0,700,0,0,15,15}).kind==NaviTurn.RAMP_IN&&NaviTurn.fromInts(new int[]{0xa2,0,0,700,0,0,15,15}).side()==-1,"IC entry left");
  check(NaviTurn.fromInts(new int[]{0x72,0,0,20,0,0,15,15}).kind==NaviTurn.ARRIVE,"arrival");
  check(NaviTurn.fromInts(new int[]{0xb2,0,0,900,0,0,15,15}).kind==NaviTurn.TOLL&&NaviTurn.fromInts(new int[]{0xb7,0,0,900,0,0,15,15}).kind==NaviTurn.REST,"toll, rest area");
  check(NaviTurn.fromInts(new int[]{0x55,0,0,300,0,0,15,15}).kind==NaviTurn.UNDERPASS&&NaviTurn.fromInts(new int[]{0x55,0,0,300,0,0,15,15}).sideRoad(),"underpass side road");
  // a code outside the table (e.g. a merge): the arrow follows the direction value, 300 deg -> -60
  NaviTurn u=NaviTurn.fromInts(new int[]{0x99,0,40,300,0,0,15,15});
  check(u.kind==NaviTurn.UNKNOWN&&u.angle==-60&&u.active(),"unknown code drawn from its direction: "+u.angle);
  check(!NaviTurn.fromInts(new int[]{0,0,0,300,0,0,15,15}).active(),"type 0: no guidance");
  check(!NaviTurn.fromInts(new int[]{0x43,0,0,0xffff,0,0,15,15}).active(),"invalid distance: no card");
  check(NaviTurn.fromIl(new byte[3])==null&&NaviTurn.fromInts(new int[2])==null,"short messages ignored");
  // values from the car's drive log (2026-11-29, sendClusterData type 0)
  NaviTurn left=NaviTurn.fromInts(new int[]{13,4128,39,220,0,0,6,0});
  check(left.active()&&left.kind==NaviTurn.TURN&&left.angle==-67.5f&&left.distanceText().equals("220 m")&&left.bar==6,"car: direction-drawn left turn 220 m");
  check(!NaviTurn.fromInts(new int[]{2,0,42,0,0,0,15,0}).active()&&!NaviTurn.fromInts(new int[]{8,0,30,0,0,0,15,0}).active(),"car: heading after the turn shows no card (the 0 m that stayed)");
  check(!NaviTurn.fromInts(new int[]{9,65535,0,65535,15,15,15,15}).active(),"car: guidance off");
  NaviTurn station=NaviTurn.fromInts(new int[]{70,0,255,600,0,0,15,0});
  check(station.active()&&station.angle==-90&&station.distanceText().equals("600 m"),"car: icon code 0x46 with no direction");
  check(NaviTurn.fromInts(new int[]{0x99,0,255,300,0,0,15,15}).angle==0,"an unknown code without a direction points ahead");
 }
}
