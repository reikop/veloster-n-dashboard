package com.veloster.vehicle;

/**
 * Stable preference IDs, the screen list (which screens are shown and in what order) and the header in the dashboard's
 * 800x480 space. Header (i30 PD build v1.22, sung9155/i30-pd-dashboard, MIT): the clock at the left end (HeaderClock),
 * a horizontally scrollable strip of the favourite screens, then one or two shortcuts. The clock opens the picker with the other shortcuts.
 * The favourites are the visible starred screens in 설정 → 화면 (fav entries of the order); the screen on show
 * rides at the end of the strip when it is not one of them. `scroll` is the strip offset in pixels (0 = first tab at the
 * left edge). No Android: host-tested.
 */
public final class DashboardPage {
    public static final int OVERVIEW=0,F1=1,GAUGES=2,GRAPHS=3,PERFORMANCE=4,TAXI=5,RECORDS=6,RACE=7,LAMBDA=8,TACHO=9,NEON=10,
        NIGHT=11,LEGACY_VFD=12,HUD=13,GCIRCLE=14,WARP=15,DRAG=16,CASSETTE=17,SHOW=18,CIRCUIT=19,CAR3D=20,RETRO=21,APEX=22,RACER=23,ECO=24,NAMP=25,CAR_AUDIO=26;
    // Screen IDs are persisted in preferences, drive-mode targets and bit masks.
    // Keep 12 reserved so an update never shifts HUD through Apex onto another page.
    public static final int ID_LIMIT=CAR_AUDIO+1,COUNT=ID_LIMIT-1,RETRO_VFD=8;
    public static float STRIP_LEFT=118,STRIP_RIGHT=688;
    public static final float GAP=2,TOP=8,BOTTOM=46,ARROW=34;
    public static void clockCell(float width){STRIP_LEFT=width;}
    // Stored shortcut IDs. The count is independent of the button being replaced.
    public static final int REAR=0,HOME=1,PHONE=2,SETTINGS=3,LIST=4;
    public static final String[] ACTION_NAMES={"후방 보기","홈","휴대폰","설정"};
    public static final float SLOT=56,EXTRA=112;
    private static int count=2,single=REAR,first=REAR,second=HOME;
    private static boolean valid(int key){return key>=REAR&&key<=SETTINGS;}
    public static void shortcuts(int n,int only,int a,int b){
        count=n==1?1:2;
        single=valid(only)?only:REAR;
        first=valid(a)?a:REAR;
        second=valid(b)&&b!=first?b:first==HOME?REAR:HOME;
        STRIP_RIGHT=800-count*SLOT;
    }
    public static int count(){return count;}
    public static int single(){return single;}
    public static int first(){return first;}
    public static int second(){return second;}
    public static int slot(int key){
        if(count==1)return key==single?0:-1;
        return key==first?0:key==second?1:-1;
    }
    public static void setCount(int n){
        if(n==count||(n!=1&&n!=2))return;
        if(n==1&&slot(single)<0)single=first;
        if(n==2&&single!=first&&single!=second)first=single;
        shortcuts(n,single,first,second);
    }
    /** Returns the next pending choice or -1. Neither half of a pair is ever removed. */
    public static int pickShortcut(int pending,int key){
        if(!valid(key)||pending==key)return -1;
        if(count==1){single=key;return -1;}
        int pos=slot(key),prev=slot(pending);
        if(!valid(pending)||(pos>=0)==(prev>=0))return key;
        if(pos==0||prev==0)first=pos<0?key:pending;
        else second=pos<0?key:pending;
        return -1;
    }
    public static float actionLeft(int key,boolean open){
        int pos=slot(key);
        if(pos>=0)return STRIP_RIGHT+pos*SLOT;
        if(!open)return -1;
        int remaining=1;
        for(int i=key+1;i<ACTION_NAMES.length;i++)if(slot(i)<0)remaining++;
        return STRIP_RIGHT-remaining*EXTRA;
    }
    public static int actionAt(float x,float y,boolean open){
        if(y<0||y>=52||x<0||x>=800)return -1;
        if(x<STRIP_LEFT)return LIST;
        for(int key=0;key<ACTION_NAMES.length;key++){
            float l=actionLeft(key,open);
            if(l>=0&&x>=l&&x<l+(slot(key)>=0?SLOT:EXTRA))return key;
        }
        return -1;
    }
    /** Favourites when none are saved: the first seven shown screens. */
    public static final int FAV_DEFAULT=7;
    /** No visible favourites. Show the picker without opening any dashboard underneath. */
    static final int PICKER=-1;
    /** Each page's tab width, by page id. */
    private static final int[] WIDTH={87,55,72,72,92,62,66,75,65,63,118,76,0,65,61,60,76,77,56,71,65,74,107,106,65,112,90};
    /** Korean names (UiText at the call) and the settings list's second line. */
    public static final String[] NAMES={"전체 조망","F1","게이지","그래프","퍼포먼스","택시","기록","레이스","람다","타코","네온 드라이브","나이트","","HUD","G 원","워프","드래그","카세트","쇼","서킷","내 차","레트로","N 에이펙스","DF게이지","ECO","레트로오디오","카오디오"};
    public static final String[] DESC={"모든 값 한눈에","F1 스타일 계기판","고른 값 게이지","시간 그래프","N 퍼포먼스 화면","택시 미터기","가속 측정·최고값","변속 표시·공기압·G볼","Λ RPM·속도계","원형 RPM·다운시프트","도트 드라이브 화면",
        "밤용 최소 화면","","전투기 HUD","마찰원·G 꼬리","우주선 워프","드래그 출발 신호·0-100","카세트 덱·VU 미터","출력 곡선·부스트·G 원","서킷 지도·랩 타임","3D 모델·램프·핸들 연동","VFD 등 9종 · 좌우 터치","코너·엔진·타이어","원형 계기 · 주야간 조명","연비·엔진 데이터 (추정)","스펙트럼·재생 목록","오디오 데크 6종"};
    private static final int ALL=((1<<ID_LIMIT)-1)&~(1<<LEGACY_VFD);
    /** Display order and hidden mask in use (VehicleDash sets them from preferences). */
    private static int[] order=naturalOrder();
    private static int hidden;
    private static int[] shown=slots(order,0);
    private static int fav=FAV_DEFAULT,current=OVERVIEW;
    private static int[] tabs=tabs(order,0,FAV_DEFAULT,OVERVIEW);
    private DashboardPage(){}
    public static int normalize(int page){return page==LEGACY_VFD?RETRO:page>=0&&page<ID_LIMIT?page:OVERVIEW;}
    /** Consecutive numbers for the screen list, independent of the saved IDs. */
    public static int number(int page){int p=normalize(page);return p<LEGACY_VFD?p+1:p;}
    private static int baseWidth=tabWidthSum();
    private static int tabWidthSum(){
        int sum=0;for(int t:tabs)sum+=WIDTH[t];
        return sum;
    }
    private static float surplus(){
        if(tabs.length==0)return 0;
        return Math.max(0,(STRIP_RIGHT-STRIP_LEFT-baseWidth-(tabs.length-1)*GAP)/tabs.length);
    }
    public static float width(int page){return WIDTH[normalize(page)]+surplus();}

    // ---- screen list ---------------------------------------------------------------------------------------------
    public static int[] naturalOrder(){return validOrder(null);}
    /** Repair the order and append new screens without reusing the retired VFD slot. */
    public static int[] validOrder(int[] o){
        boolean[] seen=new boolean[ID_LIMIT];int[] out=new int[COUNT];int n=0;
        if(o!=null)for(int p:o){
            if(p<0||p>=ID_LIMIT||seen[p])return naturalOrder();
            seen[p]=true;
            if(p!=LEGACY_VFD)out[n++]=p;
        }
        for(int p=0;p<ID_LIMIT;p++)if(p!=LEGACY_VFD&&!seen[p])out[n++]=p;
        return out;
    }
    public static int validHidden(int h){
        h&=~(1<<LEGACY_VFD);
        return (h&~ALL)!=0||h==ALL?0:h;
    }
    /** Merge the two former entries once when reading a pre-merge screen order.
     * A visible favourite keeps its slot. Hide Retro only if both entries were hidden. */
    public static void configureSaved(int[] o,int h,int f){
        int old=-1,retro=-1;
        if(o!=null)for(int i=0;i<o.length;i++){
            if(o[i]==LEGACY_VFD)old=i;
            if(o[i]==RETRO)retro=i;
        }
        if(old>=0){
            boolean visible=(h&(1<<LEGACY_VFD))==0;
            boolean useOld=visible&&(retro<0||(h&(1<<RETRO))!=0||old<f&&retro>=f);
            if(visible)h&=~(1<<RETRO);
            if(useOld){
                o=o.clone();
                o[old]=RETRO;
                if(retro>=0)o[retro]=LEGACY_VFD;
            }
            int removed=useOld?retro:old;
            if(removed>=0&&removed<f)f--;
        }
        configure(o,h,f<0?defaultFav(o,h):f);
    }
    /** Every screen ID, and the ones a build before ECO knew (a missing saved mask). */
    public static final int KNOWN=(1<<ID_LIMIT)-1,KNOWN_BEFORE_ECO=(1<<ECO)-1;
    /** As configureSaved, then a screen the saved mask lacks (added by an update) joins the end of the favourites once:
     *  appended under the line it would have no tab. True if one was added; save the order, the line and KNOWN. */
    public static boolean configureSaved(int[] o,int h,int f,int known){
        configureSaved(o,h,f);
        int[] ord=order.clone();int line=fav;boolean added=false;
        for(int p=0;p<ID_LIMIT;p++){
            if(p==LEGACY_VFD||(known&(1<<p))!=0||(hidden&(1<<p))!=0)continue;
            int i=0;while(ord[i]!=p)i++;
            if(i<line)continue;
            System.arraycopy(ord,line,ord,line+1,i-line);ord[line++]=p;added=true;
        }
        if(added)configure(ord,hidden,line);
        return added;
    }
    public static void configure(int[] newOrder,int newHidden){configure(newOrder,newHidden,fav);}
    public static void configure(int[] newOrder,int newHidden,int newFav){order=validOrder(newOrder);hidden=validHidden(newHidden);fav=validFav(newFav);shown=slots(order,hidden);picker=null;tabs=tabs(order,hidden,fav,current);baseWidth=tabWidthSum();}
    /** The screen on show (VehicleDash.setPage): it gets a tab at the end of the strip when it is not a favourite. */
    public static void setCurrent(int page){current=page==PICKER?PICKER:normalize(page);tabs=tabs(order,hidden,fav,current);baseWidth=tabWidthSum();}
    public static int fav(){return fav;}
    /** Only saved, visible favourites own background work. tabs[] may also include a temporary page. */
    static int pinnedMask(){
        int mask=0;
        for(int i=0;i<fav;i++)mask|=1<<order[i];
        return mask&~hidden;
    }
    static boolean pinned(int p){return p>=0&&p<ID_LIMIT&&(pinnedMask()&(1<<normalize(p)))!=0;}
    /** Never reopen a temporary screen automatically. The favourites can all be hidden. */
    static int startup(int saved){
        if(pinned(saved))return normalize(saved);
        for(int p:shown)if(starred(p))return p;
        return PICKER;
    }

    // ---- favourites (i30 PD build v1.22) -------------------------------------------------------------------------
    /** A saved count of favourites: zero to every screen. */
    public static int validFav(int f){return Math.max(0,Math.min(COUNT,f));}
    /** Where the line goes when none is saved (the update that brought it, a new install): under the 7th shown screen,
     *  so hidden screens do not use up the strip; with fewer shown, under the last of them. */
    public static int defaultFav(int[] o,int h){
        o=validOrder(o);h=validHidden(h);int on=0,last=0;
        for(int i=0;i<o.length;i++)if((h&(1<<o[i]))==0){last=i;if(++on==FAV_DEFAULT)break;}
        return validFav(last+1);
    }
    /** The header strip's favourites: the shown screens among the first f of the order. */
    public static int[] bar(int[] o,int h,int f){
        o=validOrder(o);f=validFav(f);int[] out=new int[f];int n=0;
        for(int i=0;i<f;i++)if((h&(1<<o[i]))==0)out[n++]=o[i];
        return java.util.Arrays.copyOf(out,n);
    }
    /** The strip's tabs: the bar, and after it the screen on show when it is not one of them (picked from the list), so the strip always shows where you are. */
    public static int[] tabs(int[] o,int h,int f,int cur){
        int[] b=bar(o,h,f);if(cur<0||cur>=ID_LIMIT)return b;
        cur=normalize(cur);if((h&(1<<cur))!=0)return b;
        for(int p:b)if(p==cur)return b;
        int[] t=java.util.Arrays.copyOf(b,b.length+1);t[b.length]=cur;return t;
    }
    public static int[] tabs(){return tabs.clone();}
    public static boolean starred(int page){page=normalize(page);for(int i=0;i<fav&&i<order.length;i++)if(order[i]==page)return true;return false;}
    // ---- the list of every screen (the header's list button, or a long press on the strip) -------------------------
    /** Favourites first. Only visible pages participate, so hiding a favourite cannot leave a hole. */
    public static final class Layout {
        public final int[] page;
        public final float[] left,top,width,height;
        public final int stars;
        public final float otherTitle;
        private Layout(){
            page=shown.clone();
            int size=page.length;
            left=new float[size];top=new float[size];width=new float[size];height=new float[size];
            stars=Integer.bitCount(pinnedMask());
            int rest=size-stars;
            int topRows=stars==0?0:stars<=7?1:stars<=12?2:(stars+5)/6;
            int bottomRows=rest==0?0:(rest+columns(rest)-1)/columns(rest);
            float firstHeight=stars==0?0:rest==0?Math.min(164*topRows,378):
                topRows==1?104:topRows==2?154:340f*topRows/(topRows+bottomRows);
            otherTitle=stars==0?78:90+firstHeight+25;
            if(stars>0)place(0,stars,topRows,88,firstHeight);
            if(rest>0)place(stars,rest,bottomRows,otherTitle+11,Math.min(92*bottomRows,457-otherTitle));
        }
        private static int columns(int n){return n<=15||n==19||n==20?5:6;}
        private void place(int at,int remaining,int rows,float y,float space){
            float h=(space-7*(rows-1))/rows;
            for(int r=0;r<rows;r++){
                int cols=(remaining+rows-r-1)/(rows-r);
                float w=(774-7f*(cols-1))/cols;
                for(int c=0;c<cols;c++,at++){
                    left[at]=13+c*(w+7);top[at]=y+r*(h+7);
                    width[at]=w;height[at]=h;
                }
                remaining-=cols;
            }
        }
    }
    private static Layout picker;
    public static Layout layout(){if(picker==null)picker=new Layout();return picker;}
    public static int tileAt(float x,float y){
        Layout o=layout();
        for(int i=0;i<o.page.length;i++)
            if(x>=o.left[i]&&x<o.left[i]+o.width[i]&&y>=o.top[i]&&y<o.top[i]+o.height[i])return o.page[i];
        return -1;
    }
    /** Move a single page across the stored boundary, preserving the relative order of the others. */
    public static void starPage(int index){
        int[] next=order();
        int id=next[index],to=index<fav?fav-1:fav;
        if(index<to)System.arraycopy(next,index+1,next,index,to-index);
        else if(index>to)System.arraycopy(next,to,next,to+1,index-to);
        next[to]=id;
        configure(next,hidden,fav+(index<fav?-1:1));
    }
    public static int[] order(){return order.clone();}
    public static int hidden(){return hidden;}
    public static boolean isShown(int page){return (hidden&(1<<normalize(page)))==0;}
    /** Shown pages in display order (the tabs). */
    public static int[] shown(){return shown.clone();}
    private static int[] slots(int[] o,int h){int n=0;for(int p:o)if((h&(1<<p))==0)n++;int[] r=new int[n];n=0;for(int p:o)if((h&(1<<p))==0)r[n++]=p;return r;}
    /** Flip a page's visibility; the last shown page stays shown. */
    public static int toggle(int h,int page){int next=h^(1<<normalize(page));return (next&ALL)==ALL?h:next;}
    /** The order with the page at position i swapped with its neighbour i+d (d = ±1); unchanged at the ends. */
    public static int[] move(int[] o,int i,int d){o=validOrder(o);int j=i+d;if(i<0||i>=o.length||j<0||j>=o.length)return o;int t=o[i];o[i]=o[j];o[j]=t;return o;}
    /** page when shown, else the next shown page in display order. */
    public static int resolve(int page){
        page=normalize(page);if(isShown(page))return page;
        int at=0;for(int i=0;i<order.length;i++)if(order[i]==page)at=i;
        for(int k=1;k<=order.length;k++){int p=order[(at+k)%order.length];if(isShown(p))return p;}
        return OVERVIEW;
    }
    public static String csv(int[] o){StringBuilder s=new StringBuilder();for(int i=0;i<o.length;i++){if(i>0)s.append(',');s.append(o[i]);}return s.toString();}
    public static int[] parse(String s){if(s==null||s.length()==0)return null;String[] p=s.split(",");int[] o=new int[p.length];try{for(int i=0;i<p.length;i++)o[i]=Integer.parseInt(p[i].trim());}catch(NumberFormatException e){return null;}return o;}

    // ---- header strip --------------------------------------------------------------------------------------------
    /** Left edge of a page's tab inside the strip content (before scrolling); -1 when the page has no tab. */
    static float contentLeft(int page){
        float x=0;
        for(int p:tabs){if(p==normalize(page))return x;x+=width(p)+GAP;}
        return -1;
    }
    public static float contentWidth(){float x=-GAP;for(int p:tabs)x+=width(p)+GAP;return Math.max(0,x);}
    public static float maxScroll(){return Math.max(0,contentWidth()-(STRIP_RIGHT-STRIP_LEFT));}
    public static float clampScroll(float scroll){return Math.max(0,Math.min(maxScroll(),scroll));}
    /** Screen left edge of a page's tab at a scroll offset. */
    public static float left(int page,float scroll){return STRIP_LEFT+contentLeft(page)-scroll;}
    public static float left(int page){return left(page,0);}
    /** Smallest scroll change that shows the whole tab of `page`. */
    public static float reveal(int page,float scroll){
        float l=contentLeft(page);if(l<0)return clampScroll(scroll);
        float r=l+width(page),view=STRIP_RIGHT-STRIP_LEFT;
        if(l<scroll+(scroll>.5f?ARROW:0))return clampScroll(l-ARROW);
        if(r>scroll+view-(scroll<maxScroll()-.5f?ARROW:0))return clampScroll(r-view+ARROW);
        return clampScroll(scroll);
    }
    public static boolean inStrip(float x,float y){return x>=STRIP_LEFT&&x<STRIP_RIGHT&&y>=0&&y<52;}
    /** Paging buttons and free scrolling use the same tab boundaries. */
    public static int arrow(float x,float y,float scroll){
        if(!inStrip(x,y))return 0;
        if(scroll>.5f&&x<STRIP_LEFT+ARROW)return -1;
        if(scroll<maxScroll()-.5f&&x>=STRIP_RIGHT-ARROW)return 1;
        return 0;
    }
    public static float shift(float scroll,int direction){
        float view=STRIP_RIGHT-STRIP_LEFT,left=0,previous=0;
        for(int tab:tabs){
            float right=left+width(tab);
            if(direction>0&&right>scroll+view-ARROW+.5f)return clampScroll(left-ARROW);
            if(direction<0&&left<scroll+ARROW-.5f)previous=right;
            left=right+GAP;
        }
        return direction>0?maxScroll():clampScroll(previous-view+ARROW);
    }
    public static int hit(float x,float y,float scroll){
        if(!inStrip(x,y)||arrow(x,y,scroll)!=0)return -1;
        for(int p:tabs){float l=left(p,scroll);if(x>=l&&x<l+width(p))return p;}
        return -1;
    }
    public static int hit(float x,float y){return hit(x,y,0);}
    public static int tap(float downX,float downY,float x,float y,float scroll){
        int page=hit(x,y,scroll);return page>=0&&page==hit(downX,downY,scroll)?page:-1;
    }
    public static int tap(float downX,float downY,float x,float y){return tap(downX,downY,x,y,0);}
}
