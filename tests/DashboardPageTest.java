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
  check(DashboardPage.maxScroll()>0,"all tabs overflow the strip, so it scrolls");
  check(DashboardPage.clampScroll(-50)==0&&DashboardPage.clampScroll(9999)==DashboardPage.maxScroll(),"scroll is clamped");
  for(int direction:new int[]{1,-1}){
   float scroll=direction==1?0:DashboardPage.maxScroll();
   float edge=direction==1?DashboardPage.STRIP_RIGHT-10:DashboardPage.STRIP_LEFT+10;
   int steps=0;
   while(DashboardPage.arrow(edge,25,scroll)==direction){
    float next=DashboardPage.shift(scroll,direction);
    check((next-scroll)*direction>0&&++steps<DashboardPage.COUNT,"arrows advance the strip");
    check(DashboardPage.hit(edge,25,scroll)==-1,"arrow does not select a page");
    scroll=next;
   }
   check(scroll==(direction==1?DashboardPage.maxScroll():0),"arrows reach both ends");
  }
  check(DashboardPage.hit(40,20,0)==-1,"the clock is not a tab");
  check(DashboardPage.actionAt(16,0,false)==DashboardPage.LIST&&DashboardPage.actionAt(100,51,true)==DashboardPage.LIST,"clock and grid toggle the list");
  for(int count=1;count<=2;count++)for(int a=0;a<4;a++)for(int b=0;b<4;b++)if(a!=b){
   DashboardPage.shortcuts(count,a,a,b);
   for(boolean open:new boolean[]{false,true}){
    int[] widths=new int[4];
    for(int x=0;x<800;x++){
     int key=DashboardPage.actionAt(x,25,open);
     if(key>=0&&key<4)widths[key]++;
     check(open||key<0||DashboardPage.hit(x,25,0)<0,"no tab behind a shortcut");
     check(DashboardPage.actionAt(x,52,open)<0,"body never touches the bar");
    }
    for(int i=0;i<4;i++)check(widths[i]==(DashboardPage.slot(i)>=0?56:open?112:0),"shortcut width and reachability");
   }
   for(int i=0;i<4;i++){
    DashboardPage.shortcuts(count,a,a,b);
    int p=DashboardPage.pickShortcut(-1,i);
    if(count==1){check(p==-1&&DashboardPage.slot(i)==0&&DashboardPage.count()==1,"one tap replaces a single button");continue;}
    check(p==i&&DashboardPage.pickShortcut(p,i)==-1&&DashboardPage.count()==2&&DashboardPage.first()==a&&DashboardPage.second()==b,"cancel keeps both slots");
    if(i==a||i==b)continue;
    for(int old:new int[]{a,b})for(boolean reverse:new boolean[]{false,true}){
     DashboardPage.shortcuts(2,a,a,b);
     int pending=DashboardPage.pickShortcut(-1,reverse?i:old);
     check(DashboardPage.pickShortcut(pending,reverse?old:i)==-1,"swap completes");
     check(DashboardPage.count()==2&&DashboardPage.first()==(old==a?i:a)&&DashboardPage.second()==(old==b?i:b),"swap touches a single slot");
    }
   }
  }
  DashboardPage.shortcuts(2,-1,3,3);
  check(DashboardPage.first()!=DashboardPage.second(),"repair duplicate shortcuts");
  DashboardPage.shortcuts(2,0,0,1);
  DashboardPage.setCount(1);DashboardPage.pickShortcut(-1,3);DashboardPage.setCount(2);
  check(DashboardPage.slot(3)>=0&&DashboardPage.count()==2,"explicitly expand one shortcut");
  DashboardPage.shortcuts(2,0,0,1);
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
  DashboardPage.configure(null,0,1);
  DashboardPage.starPage(0);
  check(DashboardPage.fav()==0&&DashboardPage.layout().stars==0,"remove the last star");
  DashboardPage.starPage(5);
  check(DashboardPage.fav()==1&&DashboardPage.order()[0]==DashboardPage.TAXI&&DashboardPage.order()[1]==0,"add one star, preserve order of other screens");
  DashboardPage.starPage(0);
  DashboardPage.configureSaved(DashboardPage.order(),0,0,DashboardPage.KNOWN);
  check(DashboardPage.fav()==0,"explicit empty favorites survive reload");
  for(int fav=0;fav<=DashboardPage.COUNT;fav++)for(int hiddenCount=0;hiddenCount<DashboardPage.COUNT;hiddenCount++){
   int hidden=0;
   int[] ids=DashboardPage.naturalOrder();
   for(int i=0;i<hiddenCount;i++)hidden|=1<<ids[i];
   DashboardPage.configure(null,hidden,fav);
   DashboardPage.Layout grid=DashboardPage.layout();
   check(grid.page.length==DashboardPage.COUNT-hiddenCount&&grid.stars==Math.max(0,fav-hiddenCount),"visible favorites first");
   for(int i=0;i<grid.page.length;i++){
    float l=grid.left[i],t=grid.top[i],r=l+grid.width[i],b=t+grid.height[i];
    check(grid.page[i]==ids[i+hiddenCount]&&l>=0&&r<=800&&t>=52&&b<=480,"visible page in bounds");
    check(grid.height[i]>=42&&grid.width[i]>=98,"readable tile");
    check(DashboardPage.tileAt(l+1,t+1)==grid.page[i]&&DashboardPage.tileAt(r-1,b-1)==grid.page[i],"corners select same page");
    for(int j=0;j<i;j++)check(grid.left[j]+grid.width[j]<=l||grid.top[j]+grid.height[j]<=t,"no overlaps");
    check(DashboardPage.tileAt(l,78)<0&&DashboardPage.tileAt(l,grid.otherTitle)<0,"headings have their own space");
   }
  }
  DashboardPage.configure(null,0,7);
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
  check(DashboardPage.order()[25]==car,"the final settings cell is available for Car Audio");
  check(!DashboardPage.configureSaved(saved,1<<car,4,previousMask)&&!DashboardPage.isShown(car),"respect hidden Car Audio");
  DashboardPage.configure(null,0,DashboardPage.FAV_DEFAULT);DashboardPage.setCurrent(DashboardPage.OVERVIEW);
  System.out.println("PASS: header tabs (favourites + the screen on show), header buttons, screen list order/hide/favourites line, list grid, reveal, clamp and drag rejection");
 }
}
