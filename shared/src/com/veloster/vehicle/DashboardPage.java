package com.veloster.vehicle;

/**
 * Stable preference IDs, the screen list (which screens are shown and in what order) and the header in the dashboard's
 * 800x480 space. Header (i30 PD build v1.22, sung9155/i30-pd-dashboard, MIT): the clock at the left end (HeaderClock),
 * a horizontally scrollable strip of the favourite screens, then rear view, the list of every screen, phone, gear and home.
 * The favourites are the shown screens above the line in 설정 → 화면 (fav entries of the order); the screen on show
 * rides at the end of the strip when it is not one of them. `scroll` is the strip offset in pixels (0 = first tab at the
 * left edge). No Android: host-tested.
 */
public final class DashboardPage {
    public static final int OVERVIEW=0,F1=1,GAUGES=2,GRAPHS=3,PERFORMANCE=4,TAXI=5,RECORDS=6,RACE=7,LAMBDA=8,TACHO=9,NEON=10,
        NIGHT=11,LEGACY_VFD=12,HUD=13,GCIRCLE=14,WARP=15,DRAG=16,CASSETTE=17,SHOW=18,CIRCUIT=19,CAR3D=20,RETRO=21,APEX=22,RACER=23,ECO=24,NAMP=25,CAR_AUDIO=26;
    // Screen IDs are persisted in preferences, drive-mode targets and bit masks.
    // Keep 12 reserved so an update never shifts HUD through Apex onto another page.
    public static final int ID_LIMIT=CAR_AUDIO+1,COUNT=ID_LIMIT-1,RETRO_VFD=8;
    /** Strip bounds and tab spacing. The strip's left edge is where the clock's cell ends: wider on the 12-hour clock
     *  (clockCell), so it is not a constant. */
    public static float STRIP_LEFT=92;
    public static final float STRIP_RIGHT=538,GAP=6,TOP=8,BOTTOM=46;
    /** The clock's cell runs from the bar's left end to the strip (HeaderClock.cell). */
    public static void clockCell(float width){STRIP_LEFT=width;}
    /** Right of the strip, five buttons BTN_W wide: rear, list, phone, settings and home (the
     *  dashboard goes behind; it was the 돌아가기 text button). */
    public static final float REAR_LEFT=546,LIST_LEFT=594,PHONE_LEFT=642,GEAR_LEFT=690,HOME_LEFT=738,BTN_W=44,GEAR_WIDTH=BTN_W;
    /** Favourites when none are saved: the first seven shown screens. */
    public static final int FAV_DEFAULT=7;
    /** The favourites line's row in 설정 → 화면 (rows). */
    public static final int LINE=-1;
    /** No visible favourites. Show the picker without opening any dashboard underneath. */
    static final int PICKER=-1;
    /** Each page's tab width, by page id. */
    private static final int[] WIDTH={100,72,84,110,120,84,72,84,84,72,120,84,0,72,72,72,84,84,60,72,72,84,114,124,76,124,112};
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
    public static int width(int page){return WIDTH[normalize(page)];}
    private static boolean btn(float l,float x,float y){return x>=l&&x<=l+BTN_W&&y>=TOP&&y<=BOTTOM;}
    public static boolean rear(float x,float y){return btn(REAR_LEFT,x,y);}
    public static boolean list(float x,float y){return btn(LIST_LEFT,x,y);}
    public static boolean phone(float x,float y){return btn(PHONE_LEFT,x,y);}
    public static boolean gear(float x,float y){return btn(GEAR_LEFT,x,y);}
    public static boolean home(float x,float y){return btn(HOME_LEFT,x,y);}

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
    public static void configure(int[] newOrder,int newHidden,int newFav){order=validOrder(newOrder);hidden=validHidden(newHidden);fav=validFav(newFav);shown=slots(order,hidden);tabs=tabs(order,hidden,fav,current);}
    /** The screen on show (VehicleDash.setPage): it gets a tab at the end of the strip when it is not a favourite. */
    public static void setCurrent(int page){current=page==PICKER?PICKER:normalize(page);tabs=tabs(order,hidden,fav,current);}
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
    /** A saved count of favourites: at least one, at most every screen. */
    public static int validFav(int f){return Math.max(1,Math.min(COUNT,f));}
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
    /** 설정 → 화면 rows (COUNT+1): the order with the favourites line (LINE) after its first f screens. */
    public static int[] rows(int[] o,int f){
        o=validOrder(o);f=validFav(f);int[] r=new int[COUNT+1];int n=0;
        for(int i=0;i<COUNT;i++){if(i==f)r[n++]=LINE;r[n++]=o[i];}
        if(f>=COUNT)r[n++]=LINE;
        return r;
    }
    public static int[] rows(){return rows(order,fav);}
    public static int favOf(int[] rows){for(int i=0;i<rows.length;i++)if(rows[i]==LINE)return validFav(i);return FAV_DEFAULT;}
    public static int[] orderOf(int[] rows){int[] o=new int[COUNT];int k=0;for(int p:rows)if(p>=0&&k<COUNT)o[k++]=p;return validOrder(o);}
    /** The row at i swapped with its neighbour i+d (d = ±1): a screen crossing the line joins or leaves the favourites;
     *  the line itself moves the same way. The line never goes above the first screen. Out of range keeps the rows. */
    public static int[] moveRow(int[] r,int i,int d){
        int j=i+d;if(i<0||i>=r.length||j<0||j>=r.length)return r;
        int[] out=r.clone();int t=out[i];out[i]=out[j];out[j]=t;
        return out[0]==LINE?r:out;
    }

    // ---- the list of every screen (the header's list button, or a long press on the strip) -------------------------
    /** Related screens are grouped in the list (from the grouped-tabs draft, 2026-11-28): each group under its name, in
     *  the 설정 → 화면 order; hidden screens leave their group and a group with none shown is left out. 기록·택시 and
     *  내 차·네온 share a line. */
    public static final int G_DRIVE=0,G_RACE=1,G_STYLE=2,G_LOG=3,G_CAR=4,G_AUDIO=5,GROUPS=6;
    public static final String[] GROUP_NAMES={"주행 데이터","레이스","스타일","기록·택시","내 차·네온","오디오"};
    private static final int[] GROUP_OF=new int[ID_LIMIT];
    static{
        member(G_DRIVE,OVERVIEW,GAUGES,GRAPHS,PERFORMANCE,APEX,ECO);
        member(G_RACE,F1,RACE,LAMBDA,TACHO,DRAG,GCIRCLE,SHOW,CIRCUIT);
        member(G_STYLE,RETRO,NIGHT,HUD,WARP,RACER);
        member(G_AUDIO,CASSETTE,NAMP,CAR_AUDIO);
        member(G_LOG,RECORDS,TAXI);
        member(G_CAR,CAR3D,NEON);
    }
    private static void member(int g,int... pages){for(int p:pages)GROUP_OF[p]=g;}
    public static int group(int page){return GROUP_OF[normalize(page)];}
    private static final int[][] LINES={{G_DRIVE},{G_RACE,G_AUDIO},{G_STYLE},{G_LOG,G_CAR}};
    public static final int COLS=6;
    public static final float GRID_L=17,GRID_T=56,TILE_W=121,TILE_H=55,TILE_GAP=8,LABEL_H=17;
    /** The screens you go into rather than dashboards (tinted in the list). */
    public static boolean own(int page){return GROUP_OF[normalize(page)]==G_CAR;}
    /** The shown screens of a group, in display order. */
    public static int[] groupPages(int g){int n=0;for(int p:shown)if(GROUP_OF[p]==g)n++;int[] r=new int[n];n=0;for(int p:shown)if(GROUP_OF[p]==g)r[n++]=p;return r;}
    /** The list laid out: one tile per shown screen (page, left, top) and one name per shown group (group, left, top =
     *  its text baseline). */
    public static final class Layout{public float width(int i){return TILE_W;}public int[] page,label;public float[] left,top,labelX,labelY;}
    public static Layout layout(){
        Layout o=new Layout();o.page=new int[COUNT];o.left=new float[COUNT];o.top=new float[COUNT];
        o.label=new int[GROUPS];o.labelX=new float[GROUPS];o.labelY=new float[GROUPS];
        int n=0,k=0;float y=GRID_T+LABEL_H;
        final float step=TILE_H+TILE_GAP+LABEL_H;
        for(int[] line:LINES){
            int col=0;
            for(int g:line){
                int[] in=groupPages(g);if(in.length==0)continue;
                // The three audio tiles fit after the second race row, separated by one empty cell.
                if(col>0){
                    if(col+1+in.length<=COLS)col++;
                    else{col=0;y+=step;}
                }
                o.label[k]=g;o.labelX[k]=GRID_L+col*(TILE_W+TILE_GAP)+2;o.labelY[k]=y-5;k++;
                for(int p:in){if(col==COLS){col=0;y+=step;}
                    o.page[n]=p;o.left[n]=GRID_L+col*(o.width(n)+TILE_GAP);o.top[n]=y;n++;col++;}
            }
            if(col>0)y+=step;
        }
        o.page=java.util.Arrays.copyOf(o.page,n);o.left=java.util.Arrays.copyOf(o.left,n);o.top=java.util.Arrays.copyOf(o.top,n);
        o.label=java.util.Arrays.copyOf(o.label,k);o.labelX=java.util.Arrays.copyOf(o.labelX,k);o.labelY=java.util.Arrays.copyOf(o.labelY,k);
        return o;
    }
    /** The screen whose list tile is under the point, or -1. */
    public static int tileAt(float x,float y){
        Layout o=layout();
        for(int i=0;i<o.page.length;i++)if(x>=o.left[i]&&x<=o.left[i]+o.width(i)&&y>=o.top[i]&&y<=o.top[i]+TILE_H)return o.page[i];
        return -1;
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
        for(int p:tabs){if(p==normalize(page))return x;x+=WIDTH[p]+GAP;}
        return -1;
    }
    public static float contentWidth(){float x=-GAP;for(int p:tabs)x+=WIDTH[p]+GAP;return Math.max(0,x);}
    public static float maxScroll(){return Math.max(0,contentWidth()-(STRIP_RIGHT-STRIP_LEFT));}
    public static float clampScroll(float scroll){return Math.max(0,Math.min(maxScroll(),scroll));}
    /** Screen left edge of a page's tab at a scroll offset. */
    public static float left(int page,float scroll){return STRIP_LEFT+contentLeft(page)-scroll;}
    public static float left(int page){return left(page,0);}
    /** Smallest scroll change that shows the whole tab of `page`. */
    public static float reveal(int page,float scroll){
        float l=contentLeft(page);if(l<0)return clampScroll(scroll);
        float r=l+width(page),view=STRIP_RIGHT-STRIP_LEFT;
        if(l<scroll)return clampScroll(l);
        if(r>scroll+view)return clampScroll(r-view);
        return clampScroll(scroll);
    }
    public static boolean inStrip(float x,float y){return x>=STRIP_LEFT&&x<=STRIP_RIGHT&&y>=TOP&&y<=BOTTOM;}
    public static int hit(float x,float y,float scroll){
        if(!inStrip(x,y))return -1;
        for(int p:tabs){float l=left(p,scroll);if(x>=l&&x<=l+WIDTH[p])return p;}
        return -1;
    }
    public static int hit(float x,float y){return hit(x,y,0);}
    public static int tap(float downX,float downY,float x,float y,float scroll){
        int page=hit(x,y,scroll);return page>=0&&page==hit(downX,downY,scroll)?page:-1;
    }
    public static int tap(float downX,float downY,float x,float y){return tap(downX,downY,x,y,0);}
}
