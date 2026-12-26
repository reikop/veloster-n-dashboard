import com.veloster.vehicle.DashboardPage;
public class DashboardPageTest {
 static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
 public static void main(String[] args){
  DashboardPage.configure(null,0,DashboardPage.COUNT);   // every screen a favourite: every one has a tab
  check(DashboardPage.COUNT==26&&DashboardPage.tabs().length==26,"26 active screens");
  int number=0;
  for(int i:DashboardPage.naturalOrder()){
   check(i!=12&&DashboardPage.number(i)==++number,"stable IDs and consecutive display numbers");
   float scroll=DashboardPage.reveal(i,0),center=DashboardPage.left(i,scroll)+DashboardPage.width(i)/2;
   check(DashboardPage.tap(center,20,center,21,scroll)==i,"tap selects every page once revealed: "+i);
   check(DashboardPage.tap(center,55,center,21,scroll)==-1,"drag from content is not page switch");
   check(DashboardPage.left(i,scroll)>=DashboardPage.STRIP_LEFT-0.01f&&DashboardPage.left(i,scroll)+DashboardPage.width(i)<=DashboardPage.STRIP_RIGHT+0.01f,"revealed tab fits the strip: "+i);
  }
  check(DashboardPage.maxScroll()>0,"seven tabs overflow the strip, so it scrolls");
  check(DashboardPage.clampScroll(-50)==0&&DashboardPage.clampScroll(9999)==DashboardPage.maxScroll(),"scroll is clamped");
  check(DashboardPage.hit(40,20,0)==-1,"the clock is not a tab");
  check(!DashboardPage.inStrip(568,20)&&DashboardPage.hit(568,20,0)==-1&&DashboardPage.rear(568,20),"rear view owns the leftmost button");
  check(!DashboardPage.rear(545,20)&&DashboardPage.rear(546,8)&&DashboardPage.rear(590,46)&&!DashboardPage.rear(591,20)&&!DashboardPage.rear(568,47),"rear touch bounds");
  check(DashboardPage.hit(616,20,0)==-1&&DashboardPage.list(616,20),"the list is not a tab");
  check(DashboardPage.hit(664,20,0)==-1&&DashboardPage.phone(664,20)&&!DashboardPage.phone(664,52),"phone is not a tab or body");
  check(DashboardPage.hit(712,20,0)==-1&&DashboardPage.gear(712,20),"the gear is not a tab");
  check(DashboardPage.hit(760,20,0)==-1&&DashboardPage.home(760,20),"home is not a tab");
  check(DashboardPage.REAR_LEFT==DashboardPage.STRIP_RIGHT+8&&DashboardPage.LIST_LEFT>=DashboardPage.REAR_LEFT+DashboardPage.BTN_W&&DashboardPage.PHONE_LEFT>=DashboardPage.LIST_LEFT+DashboardPage.BTN_W&&DashboardPage.GEAR_LEFT>=DashboardPage.PHONE_LEFT+DashboardPage.BTN_W
   &&DashboardPage.HOME_LEFT>=DashboardPage.GEAR_LEFT+DashboardPage.BTN_W&&DashboardPage.HOME_LEFT+DashboardPage.BTN_W<=782,"the five buttons do not overlap the strip or each other");
  check(DashboardPage.tap(150,20,260,20,0)==-1,"drag between tabs rejected");
  check(DashboardPage.normalize(-1)==DashboardPage.OVERVIEW&&DashboardPage.normalize(99)==DashboardPage.OVERVIEW,"invalid stored page returns overview");
  // screen list: hide, order, last shown stays
  int h=DashboardPage.toggle(0,DashboardPage.TAXI);
  DashboardPage.configure(null,h);
  check(!DashboardPage.isShown(DashboardPage.TAXI)&&DashboardPage.hit(DashboardPage.left(DashboardPage.TAXI,0)+5,20,0)!=DashboardPage.TAXI,"hidden page has no tab");
  check(DashboardPage.resolve(DashboardPage.TAXI)==DashboardPage.RECORDS,"a hidden page opens the next shown one");
  int all=0;for(int i:DashboardPage.naturalOrder())if(i!=0)all|=1<<i;
  check(DashboardPage.toggle(all,DashboardPage.OVERVIEW)==all,"the last shown page cannot be hidden");
  check(DashboardPage.validHidden(all|1)==0,"a mask hiding everything reads as all shown");
  int[] o=DashboardPage.move(DashboardPage.naturalOrder(),0,1);
  check(o[0]==DashboardPage.F1&&o[1]==DashboardPage.OVERVIEW,"move swaps neighbours");
  check(DashboardPage.move(DashboardPage.naturalOrder(),0,-1)[0]==DashboardPage.OVERVIEW,"move at the end does nothing");
  int[] previous=new int[22];for(int i=0;i<22;i++)previous[i]=i;
  int[] upgraded=DashboardPage.validOrder(previous);
  check(upgraded.length==26&&upgraded[25]==DashboardPage.CAR_AUDIO&&upgraded[24]==DashboardPage.NAMP&&upgraded[12]==13&&upgraded[20]==21&&upgraded[21]==22&&upgraded[22]==23&&upgraded[23]==DashboardPage.ECO,"skip old VFD and append newer pages without shifting existing IDs");
  check(DashboardPage.normalize(12)==DashboardPage.RETRO&&DashboardPage.resolve(12)==DashboardPage.RETRO,"restore standalone VFD as Retro");
  int retro=DashboardPage.RETRO;
  DashboardPage.configureSaved(previous,0,13);
  check(DashboardPage.order()[12]==retro&&DashboardPage.fav()==13&&DashboardPage.starred(retro),"VFD favourite slot passes to Retro");
  DashboardPage.setCurrent(12);
  check(DashboardPage.tabs().length==13&&DashboardPage.tabs()[12]==retro,"do not duplicate Retro in the strip");
  DashboardPage.configureSaved(previous,1<<12,14);
  check(DashboardPage.fav()==13&&DashboardPage.isShown(retro)&&DashboardPage.starred(13)&&!DashboardPage.starred(14),"old hidden entry does not shift favourites");
  DashboardPage.configureSaved(previous,1<<retro,7);
  check(DashboardPage.isShown(retro)&&DashboardPage.order()[12]==retro,"VFD visible, Retro previously hidden");
  DashboardPage.configureSaved(previous,(1<<retro)|(1<<12),7);
  check(!DashboardPage.isShown(retro),"both entries hidden");
  DashboardPage.configureSaved(DashboardPage.order(),DashboardPage.hidden(),DashboardPage.fav());
  check(!DashboardPage.isShown(retro)&&DashboardPage.fav()==7,"a saved new order remains unchanged");
  DashboardPage.configureSaved(previous,0,22);
  check(DashboardPage.fav()==21&&!DashboardPage.starred(DashboardPage.APEX),"both old favourites merge, new page not implicitly starred");
  DashboardPage.configureSaved(null,0,-1);
  check(DashboardPage.fav()==7&&DashboardPage.NAMES[retro].equals("레트로")&&DashboardPage.DESC[retro].contains("VFD"),"default list advertises the ninth style");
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
  check(lay.page[0]==DashboardPage.OVERVIEW&&lay.page[4]==DashboardPage.APEX&&lay.page[5]==DashboardPage.ECO&&DashboardPage.group(lay.page[6])==DashboardPage.G_RACE,"주행 데이터 first, then 레이스");
  for(int i=0;i<lay.page.length;i++){
   check(lay.left[i]+lay.width(i)<=800&&lay.top[i]+DashboardPage.TILE_H<=452&&lay.top[i]>=52,"tile on the screen above the hint: "+lay.page[i]);
   check(DashboardPage.tileAt(lay.left[i]+5,lay.top[i]+5)==lay.page[i],"tile hit: "+lay.page[i]);
   for(int j=0;j<i;j++)check(lay.left[i]!=lay.left[j]||lay.top[i]!=lay.top[j],"no two tiles in one place");}
  check(DashboardPage.tileAt(5,5)==-1,"the header is no tile");
  int[] audio=DashboardPage.groupPages(DashboardPage.G_AUDIO),race=DashboardPage.groupPages(DashboardPage.G_RACE);
  check(java.util.Arrays.equals(audio,new int[]{DashboardPage.CASSETTE,DashboardPage.NAMP,DashboardPage.CAR_AUDIO}),"the three audio screens share a group");
  // Race and Audio may share the same row or occupy separate rows when screens are hidden.
  for(int r=0;r<=race.length;r++)for(int a=0;a<=audio.length;a++){
   int hidden=0;
   for(int i=0;i<r;i++)hidden|=1<<race[i];
   for(int i=0;i<a;i++)hidden|=1<<audio[i];
   DashboardPage.configure(null,hidden,7);
   DashboardPage.Layout grid=DashboardPage.layout();
   check(grid.page.length==DashboardPage.COUNT-r-a,"picker omits hidden pages");
   for(int i=0;i<grid.page.length;i++){
    check(grid.top[i]+DashboardPage.TILE_H<=452&&grid.left[i]+grid.width(i)<=800,"picker stays within bounds");
    check(DashboardPage.tileAt(grid.left[i]+grid.width(i)-1,grid.top[i]+DashboardPage.TILE_H-1)==grid.page[i],"last pixel hits the expected tile");
   }
   for(int i=0;i<grid.label.length;i++)
    check(DashboardPage.tileAt(grid.labelX[i],grid.labelY[i])==-1,"group headings have their own space");
  }
  DashboardPage.configure(null,DashboardPage.toggle(DashboardPage.toggle(0,DashboardPage.TAXI),DashboardPage.RECORDS),7);
  check(DashboardPage.layout().label.length==DashboardPage.GROUPS-1&&DashboardPage.layout().page.length==DashboardPage.COUNT-2,"a group with none shown is left out");
  check(DashboardPage.COUNT+1<=27,"설정 → 화면 fits every screen and the line in three columns of nine (SettingsPanel.ROWS)");
  // A screen added by an update joins the end of the favourites once.
  check(DashboardPage.configureSaved(null,0,-1,DashboardPage.KNOWN_BEFORE_ECO),"ECO is new to a default setup");
  check(DashboardPage.fav()==10&&DashboardPage.order()[9]==DashboardPage.CAR_AUDIO&&DashboardPage.order()[8]==DashboardPage.NAMP&&DashboardPage.order()[7]==DashboardPage.ECO&&DashboardPage.starred(DashboardPage.ECO),"ECO follows the seven default favourites");
  check(DashboardPage.tabs()[7]==DashboardPage.ECO,"ECO has a tab");
  int[] mine={3,0,2,1,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23};
  check(DashboardPage.configureSaved(mine,1<<DashboardPage.TAXI,3,DashboardPage.KNOWN_BEFORE_ECO),"ECO is new to a saved order");
  int[] got=DashboardPage.order();
  check(DashboardPage.fav()==6&&got[0]==3&&got[1]==0&&got[2]==2&&got[3]==DashboardPage.ECO&&got[4]==DashboardPage.NAMP&&got[5]==DashboardPage.CAR_AUDIO&&got[6]==1&&DashboardPage.hidden()==1<<DashboardPage.TAXI,"new pages join the end of the saved favourites in order");
  check(!DashboardPage.configureSaved(DashboardPage.order(),0,1,DashboardPage.KNOWN)&&!DashboardPage.starred(DashboardPage.ECO),"once known, a screen moved under the line stays there");
  check(!DashboardPage.configureSaved(null,1<<DashboardPage.ECO,-1,DashboardPage.KNOWN&~(1<<DashboardPage.ECO))&&!DashboardPage.starred(DashboardPage.ECO),"a hidden new screen is not added");
  check(DashboardPage.configureSaved(null,0,7,(1<<DashboardPage.NAMP)-1)&&DashboardPage.tabs()[7]==DashboardPage.NAMP,"Retro Audio joins an existing setup");
  int car=DashboardPage.CAR_AUDIO,previousMask=(1<<car)-1;
  int[] saved=java.util.Arrays.copyOf(DashboardPage.move(DashboardPage.naturalOrder(),0,1),25);
  check(DashboardPage.configureSaved(saved,hidTaxi,4,previousMask),"Car Audio is new to a 25-screen installation");
  check(DashboardPage.fav()==5&&DashboardPage.order()[4]==car&&DashboardPage.tabs()[4]==car&&DashboardPage.hidden()==hidTaxi,"Car Audio joins the existing favourites once");
  check(!DashboardPage.configureSaved(saved,hidTaxi,4,DashboardPage.KNOWN)&&!DashboardPage.starred(car),"respect moving Car Audio below the line");
  check(DashboardPage.rows()[26]==car,"the final settings cell is available for Car Audio");
  check(!DashboardPage.configureSaved(saved,1<<car,4,previousMask)&&!DashboardPage.isShown(car),"respect hidden Car Audio");
  DashboardPage.configure(null,0,DashboardPage.FAV_DEFAULT);DashboardPage.setCurrent(DashboardPage.OVERVIEW);
  System.out.println("PASS: header tabs (favourites + the screen on show), header buttons, screen list order/hide/favourites line, list grid, reveal, clamp and drag rejection");
 }
}
