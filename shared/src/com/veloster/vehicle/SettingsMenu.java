package com.veloster.vehicle;

import android.graphics.Canvas;
import static com.veloster.i18n.UiText.t;
import static com.veloster.vehicle.SettingsPanel.*;
import static com.veloster.vehicle.MenuArt.TEXT;
import static com.veloster.vehicle.MenuArt.SUB;
import static com.veloster.vehicle.MenuArt.KEY;

/** Shared geometry for the category grid, display settings and navigation in other panes. */
final class SettingsMenu {
    private static final int[][] GROUPS={{SCREENS,THEME,FLOAT,FONT},{DRIVE,SPEED,NAVI,SOUND},{RECORDS,BACKUP,LANGUAGE,INFO}};
    private static final String[] GROUP_NAMES={"디스플레이","주행 / Drive","시스템"};
    private static final int[] ICONS={MenuArt.DISPLAY,MenuArt.LANG,MenuArt.PALETTE,MenuArt.WINDOW,MenuArt.DRIVE,MenuArt.AUDIO,MenuArt.LOG,MenuArt.SAVE,MenuArt.TYPE,MenuArt.NAV,MenuArt.INFO,DashboardPage.GAUGES};
    private static final String[] SCREEN_TABS={"상단 바","화면 관리"},FLOAT_TABS={"창 설정","표시 항목","색감"};
    private static final String[] FILTERS={"전체","고딕","명조","손글씨","추가 설치"};
    private static final String[] BUILT_IN=java.util.Arrays.copyOf(FILTERS,4);
    private static final int[] KIND={-1,BundledFonts.GOTHIC,BundledFonts.MYEONGJO,BundledFonts.HANDWRITING,-1};
    private final State s;
    private final MenuArt a;
    private final Canvas c;
    private final float x,y;
    private int result=NONE;
    private SettingsMenu(MenuArt art,Canvas canvas,State state,float x,float y){
        a=art;c=canvas;s=state;this.x=x;this.y=y;
    }
    static void draw(MenuArt art,Canvas c,State s,long now){new SettingsMenu(art,c,s,-1,-1).layout(now);}
    static int hit(State s,float x,float y){
        SettingsMenu m=new SettingsMenu(null,null,s,x,y);
        m.layout(0);return m.result;
    }
    static boolean wide(int cat){return cat==MENU||cat==SCREENS||cat==FONT||cat==THEME||cat==FLOAT;}
    private void target(int code,float l,float top,float w,float h){
        if(c==null&&x>=l&&x<l+w&&y>=top&&y<top+h)result=code;
    }
    private void key(int id,String label,float l,float top,float w,float h,boolean on){
        if(c!=null)a.key(c,label,l,top,w,h,on,16);
        else target(id,l,top,w,h);
    }
    private void choices(int id,String[] names,float l,float top,float w,float h,int selected){
        float step=(w+5)/names.length;
        for(int i=0;i<names.length;i++)key(id+i,t(names[i]),l+i*step,top,step-5,h,i==selected);
    }
    private void layout(long now){
        if(!wide(s.cat)){rail();return;}
        if(s.cat==FLOAT&&s.floatFull){preview(now,true);return;}
        if(s.cat==MENU){
            if(c!=null){
                a.icon(c,MenuArt.GEAR,30,82,26,a.light());
                a.text(c,t("설정"),56,90,23,180,TEXT,false,true);
            }
        }else{
            key(BACK,"‹   "+t("설정"),14,61,98,42,false);
            if(c!=null)a.text(c,t(CAT_NAMES[s.cat]),129,90,22,s.cat==FONT?84:162,TEXT,false,true);
        }
        key(CLOSE,t("닫기")+"   ×",692,61,94,42,false);
        switch(s.cat){
            case MENU:home();break;
            case SCREENS:
                choices(SECTION,SCREEN_TABS,308,61,338,42,s.section);
                if(s.section==0)shortcuts();else screens();
                break;
            case THEME:themes();break;
            case FONT:fonts();break;
            case FLOAT:
                choices(SECTION,FLOAT_TABS,278,61,376,42,s.section);
                floating();preview(now,false);break;
        }
    }
    private void rail(){
        key(BACK,"‹   "+t("설정"),14,62,149,46,false);
        for(int i=0;i<GROUPS.length;i++)for(int id:GROUPS[i])if(id==s.cat){
            if(c!=null)a.text(c,t(GROUP_NAMES[i]),20,145,15,134,a.light(),false,true);
            for(int j=0;j<4;j++){
                int cat=GROUPS[i][j];
                key(CAT+cat,t(CAT_NAMES[cat]),14,160+j*59,149,50,cat==s.cat);
            }
        }
        key(CLOSE,t("닫기")+"   ×",14,420,149,46,false);
    }
    private String detail(int id){
        switch(id){
            case SCREENS:return t("즐겨찾기")+" "+DashboardPage.layout().stars+"  /  "+DashboardPage.layout().page.length;
            case THEME:return Theme.current().label;
            case FLOAT:return t(FloatPanel.SHAPE_NAMES[FloatPanel.shape]);
            case FONT:return s.fonts==null?t("미리보기"):s.fonts.currentName;
            case SPEED:return t(SpeedSource.NAMES[s.speedSource]);
            case DRIVE:return t("모드별 화면");
            case NAVI:return t("길 안내");
            case SOUND:return t("변속음·차임");
            case RECORDS:return t("기록실");
            case BACKUP:return t("설정 되돌리기");
            case LANGUAGE:return "ko".equals(s.language)?"한국어":"en".equals(s.language)?"English":"System";
            default:return s.version;
        }
    }
    private void home(){
        for(int i=0;i<3;i++){
            int l=14+i*260;
            if(c!=null){
                a.text(c,t(GROUP_NAMES[i]),l+6,132,16,124,a.light(),false,true);
                a.line(c,l+131,126,l+248,126,MenuArt.LINE,1);
            }
            for(int j=0;j<4;j++){
                int id=GROUPS[i][j],top=144+j*83;
                target(CAT+id,l,top,250,75);
                if(c==null)continue;
                a.surface(c,l,top,250,75,9,MenuArt.PANEL,MenuArt.LINE);
                a.icon(c,ICONS[id],l+32,top+37,29,a.light());
                a.text(c,t(id==LANGUAGE?"언어":CAT_NAMES[id]),l+60,top+33,20,158,TEXT,false,true);
                a.text(c,detail(id),l+60,top+56,14,158,SUB,false,false);
                a.text(c,"›",l+231,top+45,25,20,SUB,true,false);
            }
        }
    }
    private void shortcuts(){
        boolean one=DashboardPage.count()==1;
        if(c!=null){
            a.surface(c,14,119,772,346,10,MenuArt.PANEL,MenuArt.LINE);
            a.text(c,t("오른쪽 고정 버튼"),36,160,21,420,TEXT,false,true);
            String help=one?"기능 하나를 고르세요. 나머지는 시계 메뉴에 표시됩니다.":"바꿀 버튼과 새 기능을 하나씩 누르세요.";
            if(s.pending>=0)help=DashboardPage.slot(s.pending)>=0?"새 기능을 고르세요. 다시 누르면 취소됩니다.":"교체할 자리를 고르세요. 다시 누르면 취소됩니다.";
            a.text(c,t(help),36,189,15,442,s.pending<0?SUB:a.light(),false,false);
            a.line(c,36,359,764,359,MenuArt.LINE,1);
            a.text(c,t("시계 표시"),36,402,20,410,TEXT,false,true);
            a.text(c,t("상단 시계를 길게 눌러도 바꿀 수 있습니다."),36,430,15,420,SUB,false,false);
        }
        key(COUNT,t("1개"),495,144,130,52,one);
        key(COUNT+1,t("2개"),632,144,130,52,!one);
        key(CLOCK,t("24시간"),495,385,130,52,!s.clock12);
        key(CLOCK+1,t("12시간"),632,385,130,52,s.clock12);
        for(int i=0;i<4;i++){
            float l=34+i*185;
            target(PIN+i,l,218,176,119);
            if(c==null)continue;
            int slot=DashboardPage.slot(i);
            boolean on=slot>=0,pending=s.pending==i;
            int ink=on?a.ink():TEXT;
            a.surface(c,l,218,176,119,8,on?a.accent():KEY,pending?a.light():MenuArt.LINE);
            a.icon(c,MenuArt.REAR+i,l+88,262,35,ink);
            a.text(c,t(DashboardPage.ACTION_NAMES[i]),l+88,313,19,156,ink,true,true);
            if(on){
                if(one)a.check(c,l+155,238,ink);
                else a.text(c,Integer.toString(slot+1),l+156,244,17,20,ink,true,true);
            }
            if(pending){
                a.surface(c,l+7,225,54,25,5,MenuArt.BG,0);
                a.text(c,t(on?"교체":"새 기능"),l+34,243,13,48,a.light(),true,true);
            }
        }
    }
    private void pager(int prev,int next,int start,int n,int step,int l,int top,int w){
        int pages=Math.max(1,(n+step-1)/step);
        key(start>0?prev:NONE,"‹",l,top,60,44,false);
        key(start+step<n?next:NONE,"›",l+w-60,top,60,44,false);
        if(c!=null)a.text(c,(start/step+1)+"  /  "+pages,l+w/2,top+29,17,w-128,TEXT,true,true);
    }
    private void screens(){
        int[] order=DashboardPage.order();
        for(int k=0;k<SCREEN_ROWS&&s.screenTop+k<order.length;k++){
            int i=s.screenTop+k,id=order[i],l=14+k/5*390,top=116+k%5*60;
            boolean on=DashboardPage.isShown(id),star=i<DashboardPage.fav();
            boolean up=i>0&&i!=DashboardPage.fav(),down=i+1<order.length&&i+1!=DashboardPage.fav();
            target(STAR+i,l+173,top,51,54);
            target(SCREEN_TOGGLE+i,l+224,top,51,54);
            if(up)target(SCREEN_UP+i,l+275,top,51,54);
            if(down)target(SCREEN_DOWN+i,l+326,top,54,54);
            if(c==null)continue;
            a.surface(c,l,top,380,54,7,MenuArt.PANEL,MenuArt.LINE);
            int n=DashboardPage.number(id);
            a.text(c,(n<10?"0":"")+n,l+10,top+33,14,24,SUB,false,true);
            a.text(c,t(DashboardPage.NAMES[id]),l+40,top+33,17,132,on?TEXT:SUB,false,true);
            a.star(c,l+198,top+27,12,star,star?a.light():SUB);
            a.icon(c,MenuArt.EYE,l+249,top+27,24,on?a.light():SUB);
            if(!on)a.line(c,l+239,top+16,l+259,top+38,SUB,2);
            for(int j=0;j<2;j++){
                int mid=l+300+j*51,d=j==0?4:-4,color=(j==0?up:down)?TEXT:MenuArt.LINE;
                a.line(c,mid-7,top+27+d,mid,top+27-d,color,2.2f);
                a.line(c,mid,top+27-d,mid+7,top+27+d,color,2.2f);
            }
        }
        if(c!=null){
            a.star(c,31,446,10,true,a.light());
            a.text(c,t("즐겨찾기")+"   "+DashboardPage.layout().stars,53,452,16,176,TEXT,false,true);
            a.icon(c,MenuArt.EYE,234,446,21,a.light());
            a.text(c,t("표시")+"   "+DashboardPage.layout().page.length,255,452,16,185,TEXT,false,true);
        }
        pager(SCREEN_PREV,SCREEN_NEXT,s.screenTop,order.length,SCREEN_ROWS,545,423,239);
    }
    private void themes(){
        for(int i=0;i<Theme.IDS.length;i++){
            float l=14+i%5*156,top=115+i/5*89;
            target(THEME_PICK+i,l,top,148,81);
            if(c==null)continue;
            Theme th=Theme.of(Theme.IDS[i]);
            boolean selected=th==Theme.current();
            a.surface(c,l,top,148,81,8,th.map(0xff101315),selected?th.accent:MenuArt.LINE);
            a.slash(c,l+14,top+14,52,18,6,th.accent);
            a.slash(c,l+65,top+14,20,18,6,th.map(0xff91a5ae));
            a.slash(c,l+84,top+14,12,18,6,th.map(0xffe1edf2));
            if(selected)a.check(c,l+126,top+22,a.light());
            a.text(c,t(THEME_NAMES[i]),l+14,top+62,18,120,th.map(0xffe1edf2),false,true);
        }
    }
    /** Keep indices into the scan, never extra font faces or decoded previews. */
    static final class FontRows {
        private FontManager.Snapshot source;
        private int filter=-1;
        private int[] indices=new int[0];
        int size;boolean installed;
        void update(State state){
            if(source==state.fonts&&filter==state.fontFilter)return;
            source=state.fonts;filter=state.fontFilter;size=0;installed=false;
            if(source==null)return;
            int n=source.entries.size();
            if(indices.length<n)indices=new int[n];
            for(int i=0;i<n;i++){
                FontManager.Entry e=source.entries.get(i);
                boolean device=e.bundled==null&&!e.stock();
                if(device)installed=true;
                if(filter==0||(e.bundled!=null?KIND[filter]==e.bundled.kind:filter==4&&device))indices[size++]=i;
            }
        }
        int index(int row){return row>=0&&row<size?indices[row]:-1;}
    }
    private void fonts(){
        target(FONT_APPLY,FP_L,FA_T,FA_SPLIT-4-FP_L,FA_H);
        target(FONT_REBOOT,FA_SPLIT+4,FA_T,PANE_R-FA_SPLIT-4,FA_H);
        FontRows rows=s.fontRows;
        rows.update(s);
        choices(FILTER,rows.installed?FILTERS:BUILT_IN,218,61,453,42,s.fontFilter);
        for(int i=0;i<FONT_ROWS;i++){
            int index=rows.index(s.fontTop+i);
            if(index<0)break;
            float l=14+i/6*232,top=112+i%6*50;
            target(FONT_PICK+i,l,top,225,45);
            if(c==null)continue;
            FontManager.Entry e=s.fonts.entries.get(index);
            boolean on=index==s.fontPick,current=index==s.fonts.current;
            a.surface(c,l,top,225,45,6,on?a.accent():MenuArt.PANEL,on?0:MenuArt.LINE);
            a.text(c,e.name,l+11,top+28,16,current?176:203,on?a.ink():e.usable?TEXT:SUB,false,true);
            if(current)a.check(c,l+205,top+22,on?a.ink():a.light());
        }
        if(c!=null){
            if(rows.size==0)a.text(c,t(s.fontBusy?"글꼴을 찾는 중…":"표시할 글꼴이 없습니다"),241,251,17,413,SUB,true,false);
            a.text(c,t("전체")+"  "+rows.size,22,449,15,87,SUB,false,true);
        }
        int pages=(rows.size+FONT_ROWS-1)/FONT_ROWS;
        if(pages>5){
            pager(FONT_UP,FONT_DOWN,s.fontTop,rows.size,FONT_ROWS,118,420,230);
            target(FONT_JUMP,182,420,102,44);
            if(c!=null)a.line(c,201,459,265,459,a.light(),1);
        }else if(pages>1){
            for(int i=0;i<pages;i++)key(FONT_PAGE+i,Integer.toString(i+1),348-(pages-i)*47,420,43,44,i==s.fontTop/FONT_ROWS);
        }
        key(FONT_SCAN,t("새로고침"),357,420,114,44,false);
    }
    private void row(int i,String label,int id,String[] options,int selected){
        float top=125+i*57;
        if(c!=null)a.text(c,t(label),26,top+28,16,86,SUB,false,true);
        choices(id,options,120,top,256,45,selected);
    }
    private static int shape(){return FloatPanel.shape==FloatPanel.OFF?FloatPanel.lastShape:FloatPanel.shape;}
    private void floating(){
        int shape=shape();
        boolean off=FloatPanel.shape==FloatPanel.OFF,player=FloatPanel.musicOnly(shape,FloatPanel.count);
        if(c!=null)a.surface(c,14,111,374,356,9,MenuArt.PANEL,MenuArt.LINE);
        if(s.section==0){
            row(0,"창 표시",F_ON,new String[]{"켜기","끄기"},off?1:0);
            int preset=-1;
            for(int i=0;i<PRESET_NAMES.length;i++)if(FloatPanel.presetMatch(i))preset=i;
            choices(F_PRESET,PRESET_NAMES,26,182,350,45,preset);
            row(2,"모양",F_SHAPE,new String[]{t(FloatPanel.SHAPE_NAMES[shape])+"   ›"},-1);
            int[] counts=FloatPanel.counts(shape);
            String[] labels=new String[counts.length];
            int selected=-1;
            for(int i=0;i<counts.length;i++){
                labels[i]=counts[i]==0?t("음악만"):Integer.toString(counts[i]);
                if(counts[i]==FloatPanel.count)selected=i;
            }
            row(3,"칸 수",F_COUNT,labels,selected);
            row(4,"투명도",F_ALPHA,FloatPanel.ALPHA_NAMES,FloatPanel.alpha);
            if(shape!=FloatPanel.MUSIC)key(F_MUSIC,t("음악 띠")+"    "+t(FloatPanel.musicStrip?"켜짐":"꺼짐"),26,410,350,44,FloatPanel.musicStrip);
        }else if(s.section==1){
            if(player){
                if(c!=null){
                    a.icon(c,MenuArt.AUDIO,201,207,40,a.light());
                    a.text(c,t("음악만"),201,264,22,328,TEXT,true,true);
                    a.text(c,t("곡명 · 가수 · 앨범 표지"),201,301,16,326,SUB,true,false);
                    a.text(c,t("재생 상태 · 시간 · 진행률"),201,326,16,326,SUB,true,false);
                    a.text(c,t("차량 정보를 함께 보려면 1칸 또는 2칸을 고르세요"),201,384,15,334,SUB,true,false);
                }
            }else{
                for(int i=0;i<FloatPanel.CONTENT_NAMES.length;i++)
                    key(F_CONTENT+i,t(FloatPanel.CONTENT_NAMES[i]),29+i%2*176,130+i/2*72,168,63,i==FloatPanel.content);
                key(F_CELLS,t("내 구성 편집")+"   ›",29,294,344,58,false);
                if(c!=null){
                    a.text(c,t("한 번 누르면 계기판"),201,399,16,330,TEXT,true,false);
                    a.text(c,t("길게 누르면 내 앱"),201,430,16,330,SUB,true,false);
                }
            }
        }else{
            boolean round=FloatPanel.round(shape),own=FloatPanel.skin>=0;
            row(0,"색감",F_FOLLOW,new String[]{"테마 연동","직접 선택","N 스타일"},round?-1:FloatPanel.skin==FloatPanel.N_STYLE?2:own?1:0);
            row(1,"낮/밤",F_DN,DN_NAMES,own&&!round?FloatPanel.dn:-1);
            row(2,"낮",F_SKIN_DAY,new String[]{t(FloatPanel.SKIN_NAMES[FloatPanel.skinDay])+"   ›"},-1);
            row(3,"밤",F_SKIN_NIGHT,new String[]{t(FloatPanel.SKIN_NAMES[FloatPanel.skinNight])+"   ›"},-1);
            if(c!=null){
                a.line(c,29,370,373,370,MenuArt.LINE,1);
                a.text(c,t("미리보기"),30,404,15,150,SUB,false,true);
                a.text(c,t(FloatPanel.SHAPE_NAMES[shape])+"   ·   "+t(FloatPanel.ALPHA_NAMES[FloatPanel.alpha]),30,435,18,330,TEXT,false,true);
            }
        }
    }
    static FloatBounds bounds(){
        int shape=shape(),n=FloatPanel.count,size=FloatPanel.size;
        return new FloatBounds(FloatPanel.width(shape,n,size),FloatPanel.height(shape,n,size));
    }
    /** A schematic road background gives translucent windows the same frame of reference at both scales. */
    private void map(){
        a.fill(c,0,0,800,480,0xff18252f);
        for(int i=-1;i<10;i++)a.line(c,i*106,0,i*106-124,480,0xff263945,9);
        for(int i=0;i<7;i++)a.line(c,0,i*94-78,800,i*94+29,0xff263945,10);
        a.line(c,493,0,591,273,0xff173e52,44);
        a.line(c,591,273,800,336,0xff173e52,44);
        a.line(c,0,419,800,155,0xff455665,22);
        a.line(c,352,480,417,282,0xff70acdf,12);
        a.line(c,417,282,800,155,0xff70acdf,12);
        a.line(c,365,395,382,375,TEXT,6);a.line(c,382,375,382,400,TEXT,6);
    }
    private void preview(long now,boolean full){
        int size=FloatPanel.size;
        FloatBounds b=bounds();
        if(c!=null){
            int save=c.save();
            if(!full){c.translate(400,155);c.scale(.48f,.48f);}
            c.clipRect(0,0,800,480);
            map();
            float l=full?b.x(s.floatX):(800-b.w)*.5f,top=full?b.y(s.floatY):(480-b.h)*.5f;
            c.translate(l,top);c.scale(b.scale,b.scale);
            try{FloatPanel.drawStill(c,shape(),FloatPanel.count,size,FloatPanel.example(),VehicleProfile.VELOSTER_N,now);}
            catch(RuntimeException e){android.util.Log.w("VehicleDash","floating preview",e);}
            finally{c.restoreToCount(save);}
        }
        String dimensions=b.w+" × "+b.h;
        if(full){
            // Keep the controls on the opposite side of the draggable window when possible.
            int top=b.y(s.floatY)+b.h/2<240?414:10;
            if(c!=null){
                a.surface(c,10,top,780,56,7,MenuArt.BG,MenuArt.LINE);
                a.text(c,t("미리보기")+"   "+dimensions,28,top+35,18,220,TEXT,false,true);
            }
            choices(F_SIZE,FloatPanel.SIZE_NAMES,261,top+6,368,44,size);
            key(FULL,t("닫기")+"  ×",646,top+6,135,44,false);
        }else{
            if(c!=null){
                a.text(c,t("미리보기"),405,140,18,130,TEXT,false,true);
                a.text(c,dimensions,531,140,15,110,a.light(),false,true);
            }
            key(FULL,t("실제 크기")+"   ›",651,111,133,40,false);
            target(FULL,400,155,384,231);
            choices(F_SIZE,FloatPanel.SIZE_NAMES,400,402,384,55,size);
        }
    }
}
