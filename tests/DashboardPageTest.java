import com.veloster.vehicle.DashboardPage;
public class DashboardPageTest {
 static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
 public static void main(String[] args){
  DashboardPage.configure(null,0,DashboardPage.COUNT);   // every screen a favourite: every one has a tab
  for(int i=0;i<DashboardPage.COUNT;i++){
   float scroll=DashboardPage.reveal(i,0),center=DashboardPage.left(i,scroll)+DashboardPage.width(i)/2;
   check(DashboardPage.tap(center,20,center,21,scroll)==i,"tap selects every page once revealed: "+i);
   check(DashboardPage.tap(center,55,center,21,scroll)==-1,"drag from content is not page switch");
   check(DashboardPage.left(i,scroll)>=DashboardPage.STRIP_LEFT-0.01f&&DashboardPage.left(i,scroll)+DashboardPage.width(i)<=DashboardPage.STRIP_RIGHT+0.01f,"revealed tab fits the strip: "+i);
  }
  check(DashboardPage.maxScroll()>0,"seven tabs overflow the strip, so it scrolls");
  check(DashboardPage.clampScroll(-50)==0&&DashboardPage.clampScroll(9999)==DashboardPage.maxScroll(),"scroll is clamped");
  check(DashboardPage.hit(40,20,0)==-1,"the clock is not a tab");
  check(DashboardPage.hit(616,20,0)==-1&&DashboardPage.language(616,20),"language is not a tab");
  check(DashboardPage.hit(664,20,0)==-1&&DashboardPage.list(664,20),"the list is not a tab");
  check(DashboardPage.hit(712,20,0)==-1&&DashboardPage.gear(712,20),"the gear is not a tab");
  check(DashboardPage.hit(760,20,0)==-1&&DashboardPage.home(760,20),"home is not a tab");
  check(DashboardPage.LANG_LEFT>=DashboardPage.STRIP_RIGHT&&DashboardPage.LIST_LEFT>=DashboardPage.LANG_LEFT+DashboardPage.BTN_W&&DashboardPage.GEAR_LEFT>=DashboardPage.LIST_LEFT+DashboardPage.BTN_W
   &&DashboardPage.HOME_LEFT>=DashboardPage.GEAR_LEFT+DashboardPage.BTN_W&&DashboardPage.HOME_LEFT+DashboardPage.BTN_W<=782,"the four buttons do not overlap the strip or each other");
  check(DashboardPage.tap(150,20,260,20,0)==-1,"drag between tabs rejected");
  check(DashboardPage.normalize(-1)==DashboardPage.OVERVIEW&&DashboardPage.normalize(99)==DashboardPage.OVERVIEW,"invalid stored page returns overview");
  // screen list: hide, order, last shown stays
  int h=DashboardPage.toggle(0,DashboardPage.TAXI);
  DashboardPage.configure(null,h);
  check(!DashboardPage.isShown(DashboardPage.TAXI)&&DashboardPage.hit(DashboardPage.left(DashboardPage.TAXI,0)+5,20,0)!=DashboardPage.TAXI,"hidden page has no tab");
  check(DashboardPage.resolve(DashboardPage.TAXI)==DashboardPage.RECORDS,"a hidden page opens the next shown one");
  int all=0;for(int i=1;i<DashboardPage.COUNT;i++)all|=1<<i;
  check(DashboardPage.toggle(all,DashboardPage.OVERVIEW)==all,"the last shown page cannot be hidden");
  check(DashboardPage.validHidden((1<<DashboardPage.COUNT)-1)==0,"a mask hiding everything reads as all shown");
  int[] o=DashboardPage.move(DashboardPage.naturalOrder(),0,1);
  check(o[0]==DashboardPage.F1&&o[1]==DashboardPage.OVERVIEW,"move swaps neighbours");
  check(DashboardPage.move(DashboardPage.naturalOrder(),0,-1)[0]==DashboardPage.OVERVIEW,"move at the end does nothing");
  int[] old=DashboardPage.validOrder(new int[]{5,4,3,2,1,0});
  check(old.length==DashboardPage.COUNT&&old[0]==5&&old[6]==DashboardPage.RECORDS,"an order saved before RECORDS keeps its arrangement, new page last");
  check(DashboardPage.validOrder(new int[]{0,0,1})[1]==1,"a corrupt order falls back to natural");
  check(java.util.Arrays.equals(DashboardPage.parse(DashboardPage.csv(o)),o),"order round-trips through its preference text");
  DashboardPage.configure(o,0);check(DashboardPage.shown()[0]==DashboardPage.F1,"tabs follow the order");
  // favourites: the first shown screens above the line are the strip; the screen on show rides at its end
  DashboardPage.configure(null,0,7);DashboardPage.setCurrent(DashboardPage.OVERVIEW);
  check(DashboardPage.tabs().length==7&&DashboardPage.tabs()[6]==DashboardPage.RECORDS,"seven favourites by default");
  DashboardPage.setCurrent(DashboardPage.CIRCUIT);
  check(DashboardPage.tabs().length==8&&DashboardPage.tabs()[7]==DashboardPage.CIRCUIT,"a screen picked from the list rides at the end");
  check(DashboardPage.reveal(DashboardPage.CIRCUIT,0)>0||DashboardPage.left(DashboardPage.CIRCUIT,0)+DashboardPage.width(DashboardPage.CIRCUIT)<=DashboardPage.STRIP_RIGHT,"and can be revealed");
  DashboardPage.setCurrent(DashboardPage.F1);
  check(DashboardPage.tabs().length==7,"a favourite on show adds nothing");
  check(DashboardPage.starred(DashboardPage.F1)&&!DashboardPage.starred(DashboardPage.CIRCUIT),"starred = above the line");
  int hidTaxi=DashboardPage.toggle(0,DashboardPage.TAXI);
  check(DashboardPage.defaultFav(null,hidTaxi)==8,"a hidden screen does not use up the default seven");
  check(DashboardPage.bar(null,hidTaxi,8).length==7,"and the bar skips it");
  int[] rows=DashboardPage.rows(null,7);
  check(rows.length==DashboardPage.COUNT+1&&rows[7]==DashboardPage.LINE&&DashboardPage.favOf(rows)==7,"the line sits under the seventh screen");
  int[] down=DashboardPage.moveRow(rows,7,1);
  check(DashboardPage.favOf(down)==8&&DashboardPage.orderOf(down)[7]==DashboardPage.RACE,"the line moved down takes one more favourite");
  int[] up=DashboardPage.moveRow(rows,8,-1);
  check(DashboardPage.favOf(up)==8&&DashboardPage.orderOf(up)[7]==DashboardPage.RACE&&DashboardPage.rows(DashboardPage.orderOf(up),8)[7]==DashboardPage.RACE,"a screen moved up across the line joins the favourites");
  int[] r1=DashboardPage.rows(null,1);
  check(DashboardPage.moveRow(r1,1,-1)==r1,"the line never goes above the first screen");
  check(DashboardPage.rows(null,DashboardPage.COUNT)[DashboardPage.COUNT]==DashboardPage.LINE,"every screen a favourite: the line is last");
  // the list: grouped, every shown screen once, on the screen
  DashboardPage.configure(null,0,7);
  DashboardPage.Layout lay=DashboardPage.layout();
  check(lay.page.length==DashboardPage.COUNT&&lay.label.length==DashboardPage.GROUPS,"every screen and group in the list");
  check(lay.page[0]==DashboardPage.OVERVIEW&&DashboardPage.group(lay.page[4])==DashboardPage.G_RACE,"주행 데이터 first, then 레이스");
  for(int i=0;i<lay.page.length;i++){
   check(lay.left[i]+DashboardPage.TILE_W<=800&&lay.top[i]+DashboardPage.TILE_H<=452&&lay.top[i]>=52,"tile on the screen above the hint: "+lay.page[i]);
   check(DashboardPage.tileAt(lay.left[i]+5,lay.top[i]+5)==lay.page[i],"tile hit: "+lay.page[i]);
   for(int j=0;j<i;j++)check(lay.left[i]!=lay.left[j]||lay.top[i]!=lay.top[j],"no two tiles in one place");}
  check(DashboardPage.tileAt(5,5)==-1,"the header is no tile");
  DashboardPage.configure(null,DashboardPage.toggle(DashboardPage.toggle(0,DashboardPage.TAXI),DashboardPage.RECORDS),7);
  check(DashboardPage.layout().label.length==DashboardPage.GROUPS-1&&DashboardPage.layout().page.length==DashboardPage.COUNT-2,"a group with none shown is left out");
  DashboardPage.configure(null,0,DashboardPage.FAV_DEFAULT);DashboardPage.setCurrent(DashboardPage.OVERVIEW);
  System.out.println("PASS: header tabs (favourites + the screen on show), header buttons, screen list order/hide/favourites line, list grid, reveal, clamp and drag rejection");
 }
}
