package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import com.veloster.i18n.UiText;
import java.util.Locale;

/**
 * Taxi meter page below the common header: a Korean VFD meter (galloping horse, segmented fare)
 * or a Japanese meter (空車/賃走/支払 window, green fare in 円), a KR/JP switch, illuminated buttons (vacant, hired,
 * surcharge, pay) and a paper receipt after paying. Draws {@link TaxiMeter} state only.
 */
public final class TaxiRenderer {
    // Native size of each face is 800 x 428. All hit boxes include the dashboard header's 52 px.
    private static final int WHITE = 0xffedfaff, MUTED = 0xff99adba, OFF = 0xff61727e, INK = 0xff100f12,
        ICE = 0xff97e7ff, MINT = 0xff83ffcc, RED = 0xffff484e, AMBER = 0xffffaf4c,
        BLUE = 0xff509fff, GREEN = 0xff55ff80;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private Bitmap face;
    private int loadedRegion = -1;
    private float entryPhase=1, illumination=1;
    // One cold start: a weak strike, two starter dropouts, then steady phosphor.
    // Absolute phase makes skipped frames harmless and prevents a repeating flicker.
    private static final int[] STRIKE_MS={0,100,145,220,250,330,375,440,470,570,610,680,760,880,1250};
    private static final float[] STRIKE_LIGHT={0,0,.24f,.16f,0,0,.70f,.45f,0,0,1,.66f,.94f,.90f,1};

    static float powerAt(float phase,int delayMs) {
        if(phase>=1)return 1;
        float age=phase*DashMotion.TAXI_ENTRY_MS-delayMs;
        if(age<=0)return 0;
        for(int i=1;i<STRIKE_MS.length;i++)if(age<STRIKE_MS[i]){
            float t=(age-STRIKE_MS[i-1])/(STRIKE_MS[i]-STRIKE_MS[i-1]);
            t=t*t*(3-2*t);
            return STRIKE_LIGHT[i-1]+(STRIKE_LIGHT[i]-STRIKE_LIGHT[i-1])*t;
        }
        return 1;
    }

    static float riseAt(float phase,float start,float duration) {
        float t=Math.max(0,Math.min(1,(phase-start)/duration));
        return t*t*(3-2*t);
    }

    static float signAt(int state,float phase) {
        return state==TaxiMeter.VACANT?powerAt(phase,110):riseAt(phase,.12f,.30f);
    }

    private static int dim(int color,float light) {
        return (color&0xffffff)|(Math.round((color>>>24)*light)<<24);
    }
    private int ink(int color) { return dim(color,illumination); }

    public static final int VACANT_BUTTON = 0, HIRE_BUTTON = 1, SURCHARGE_BUTTON = 2, PAY_BUTTON = 3,
        REGION_BUTTON = 4, RECEIPT_BUTTON = 5, SIGN_BUTTON = 6;
    private static final RectF SIGN = new RectF(295,55,505,117);
    // The whole switch, including its legend above the 72 x 39 cap, responds to a tap.
    private static RectF koreaKey(int i) { return new RectF(49+88*i,322,135+88*i,401); }
    public static final RectF[] BUTTONS = {koreaKey(0),koreaKey(1),koreaKey(2),koreaKey(3)};
    public static final RectF REGION = koreaKey(4), JP_REGION = new RectF(436,402,625,448);
    public static final RectF[] JP_KEYS = {
        new RectF(652,104,775,169), new RectF(652,175,775,237), new RectF(652,244,775,306),
        new RectF(652,312,775,376), new RectF(652,381,775,445)};
    private static final int[] JP_KEY_ACTION = {VACANT_BUTTON,HIRE_BUTTON,PAY_BUTTON,PAY_BUTTON,RECEIPT_BUTTON};
    public static final RectF[] JP_SOFT = {new RectF(34,402,226,448), new RectF(235,402,426,448)};
    private static final int[] JP_SOFT_ACTION = {VACANT_BUTTON,SURCHARGE_BUTTON};
    private static final String[] KR_LABELS = {"빈차","주행","할증","지불"};
    private static final String[] JP_LABELS = {"空車","実車","支払","合計","領収"};
    private static final String[] JP_KO = {"빈차","주행","지불","합계","영수증"};
    private static final String[] JP_EN = {"Vacant","Hired","Pay","Total","Receipt"};
    private static final int[] KR_TINT = {0xffd2cabb,0xff68acbc,0xffe3be69,0xffdd7763,0xffabb4c4};
    private static final int[] JP_TINT = {0xffc91721,0xff2474be,0xffe6e0d4,0xfff8ac2b,0xffb5b4b4};

    /** Decode once at entry or on a region switch. Keep just the visible face in memory. */
    public void load(android.content.Context context, int region) {
        if (face != null && loadedRegion == region) return;
        trim();
        loadedRegion = region;
        face = loadBitmap(context, region == TaxiMeter.JAPAN ? "taxi/jp.png" : "taxi/kr.png");
    }

    private static Bitmap loadBitmap(android.content.Context context, String asset) {
        try {
            java.io.InputStream stream = context.getAssets().open(asset);
            try { return android.graphics.BitmapFactory.decodeStream(stream); }
            finally { stream.close(); }
        } catch (java.io.IOException e) {
            android.util.Log.w("TaxiMeter",asset,e);
        } catch (OutOfMemoryError e) {
            android.util.Log.w("TaxiMeter","Cannot load " + asset);
        }
        return null;
    }

    /** Action under a touch for the region's layout, or -1. */
    public static int hit(float x, float y, int region) {
        if (region == TaxiMeter.JAPAN) {
            for (int i = 0; i < JP_KEYS.length; i++) if (JP_KEYS[i].contains(x, y)) return JP_KEY_ACTION[i];
            for (int i = 0; i < JP_SOFT.length; i++) if (JP_SOFT[i].contains(x, y)) return JP_SOFT_ACTION[i];
            return JP_REGION.contains(x, y) ? REGION_BUTTON : -1;
        }
        for (int i = 0; i < BUTTONS.length; i++) if (BUTTONS[i].contains(x, y)) return i;
        if (SIGN.contains(x, y)) return SIGN_BUTTON;
        if (REGION.contains(x, y)) return REGION_BUTTON;
        return -1;
    }

    /**
     * Touch slot under a point, for the pressed look: Korean buttons 0-3, sign 6, Japanese keys 10-14, soft keys 20-21,
     * region switch 30; -1 for none.
     */
    public static int slot(float x, float y, int region) {
        if (region == TaxiMeter.JAPAN) {
            for (int i = 0; i < JP_KEYS.length; i++) if (JP_KEYS[i].contains(x, y)) return 10 + i;
            for (int i = 0; i < JP_SOFT.length; i++) if (JP_SOFT[i].contains(x, y)) return 20 + i;
            return JP_REGION.contains(x, y) ? 30 : -1;
        }
        int action = hit(x, y, region);
        return action == REGION_BUTTON ? 30 : action;
    }

    /** Whether an action does something in the meter's current state (disabled buttons are drawn dim). */
    public static boolean enabled(int action, TaxiMeter m) {
        int state = m.state();
        if (action == HIRE_BUTTON) return state != TaxiMeter.HIRED;
        if (action == SIGN_BUTTON) return m.region() == TaxiMeter.KOREA && waiting(state);
        if (action == PAY_BUTTON) return !waiting(state);
        if (action == RECEIPT_BUTTON) return state == TaxiMeter.PAID;
        return true;   // vacant (clear) and surcharge always respond
    }

    private static boolean waiting(int state) {
        return state == TaxiMeter.VACANT || TaxiMeter.manualStartOnly(state);
    }

    private int pressed = -1;
    /** Slot currently held down (see {@link #slot}), -1 for none. */
    public void setPressed(int slot) { pressed = slot; }

    /** Korean meters show the receipt on 지불; Japanese ones settle on 支払 and print with 領収. */
    public static boolean payShowsReceipt(int region) { return region != TaxiMeter.JAPAN; }

    /**
     * Draws the page; speed is the received km/h (NaN when unknown); hour is the wall-clock hour; now drives
     * the horse; receipt shows the paper receipt over the meter (after paying).
     */
    public void draw(Canvas c, TaxiMeter m, float speed, int hour, long now, boolean receipt) {
        draw(c,m,speed,hour,now,receipt,1);
    }

    /** Each display has its own entrance; only the vacant sign uses a fluorescent starter. */
    public void draw(Canvas c, TaxiMeter m, float speed, int hour, long now, boolean receipt, float phase) {
        entryPhase=phase;
        illumination=1;
        boolean jp = m.region() == TaxiMeter.JAPAN;
        if (face != null && loadedRegion == m.region()) c.drawBitmap(face,0,52,bmpPaint);
        else {
            // Keep all keys usable even if a low-memory device could not decode the artwork.
            round(c,0,52,800,480,0,0xff151619);
            if (jp) {
                round(c,25,109,623,383,9,0xff0b030d);
                for (int i=0;i<JP_KEYS.length;i++) cap(c,JP_KEYS[i],JP_TINT[i]);
                for (RectF box:JP_SOFT) cap(c,box,0xffeadfc8);
                cap(c,JP_REGION,0xffeadfc8);
            } else {
                round(c,319,60,481,110,3,0xff100a09);
                round(c,46,122,754,308,3,0xff060e0f);
                for (int i=0;i<BUTTONS.length;i++) keyCap(c,BUTTONS[i],KR_TINT[i]);
                keyCap(c,REGION,KR_TINT[4]);
            }
        }
        if (jp) japan(c,m,hour);
        else korea(c,m,speed,hour,now);
        illumination=1;
        if (receipt && m.state() == TaxiMeter.PAID) receipt(c,m,hour,jp);
    }

    private void cap(Canvas c, RectF box, int color) {
        round(c,box.left,box.top,box.right,box.bottom,7,color);
    }

    /** The table in use on one line: area (GPS or not), base fare and distance, step distance and time. */
    static String tariffNote(TaxiMeter m) {
        TaxiMeter.Tariff t = m.tariff();
        String area = UiText.t(m.area()) + (t.area != null && t.area.borrowed ? "(" + UiText.t("서울 요금") + ")" : "");
        String gps = m.located() ? UiText.t("GPS 지역") : UiText.t("GPS 없음 · 마지막 지역");
        return String.format(Locale.US,UiText.t("%s 중형 (%s): 기본 %,d원/%.1fkm · %.0fm당 100원 · %.2fkm/h 이하 %.0f초당 100원"),
            area, gps, t.baseFare, t.baseM / 1000f, t.stepM, t.slowKmh, t.stepS)
            + (m.autoOutside() ? " · " + UiText.t("시계외 자동") : "");
    }

    private static String ui(String ko, String en) { return "ko".equals(UiText.language()) ? ko : en; }

    private void fit(Canvas c, String s, float x, float y, float size, float room, int color, Paint.Align align) {
        p.setTextSize(size); p.setTypeface(Typeface.DEFAULT_BOLD);
        float w = p.measureText(s);
        text(c,s,x,y,w > room ? size*room/w : size,color,align,true);
    }

    // Reuse the cluster's slanted segments and cached paths for the six-place Korean fare.
    private static final class FareDisplay extends ClusterKit {
        private int won=-1, places;
        private String digits;
        float phase=1;
        private static final String[] DIGITS={"0","1","2","3","4","5","6","7","8","9"};
        void amount(int value) {
            if (won==value) return;
            won=value;
            digits=String.valueOf(value);
            places=digits.length();
            while (digits.length()<6) digits=" "+digits;
        }
        @Override protected void draw(Canvas c) {
            // Shrink unusually long totals to fit instead of dropping a leading digit.
            float h=Math.min(78,301/(digits.length()*.67f-.17f));
            segGlow=5;
            boolean settled=phase>=.24f+.05f*(digits.length()-1);
            if(settled)seg7(c,digits,534,211-h/2,h,0xffbafaff,0xff132523,false);
            else {
                // Actual digits rise into their slots one by one. Never roll through false fares.
                segGlow=0;
                seg7(c,digits,534,211-h/2,h,0xff132523,0xff132523,false);
                c.save();c.clipRect(226,165,544,265);
                for(int i=0;i<digits.length();i++) {
                    char digit=digits.charAt(i);
                    float light=riseAt(phase,.08f+.05f*i,.16f);
                    if(digit==' '||light<=0)continue;
                    float x=534-(digits.length()-1-i)*.67f*h;
                    segGlow=5*light;
                    seg7(c,DIGITS[digit-'0'],x,211-h/2+12*(1-light)*(1-light),h,dim(0xffbafaff,light),0,false);
                }
                c.restore();
            }
            // Each gap is .17 h wide. Put the thousands separators inside those gaps.
            for (int i=3;i<places;i+=3) {
                float light=settled?1:riseAt(phase,.08f+.05f*(digits.length()-i-1),.16f);
                float x=534-(i*.67f-.085f)*h, y=211+h/2;
                dot(c,x,y-2,h*.05f,dim(0xffbafaff,light));
                line(c,x+1,y-2,x-h*.045f,y+h*.09f,h*.042f,dim(0xffbafaff,light));
            }
        }
        void clock(Canvas c,String value,float y) {
            int colons=value.indexOf(':')==value.lastIndexOf(':')?1:2;
            float width=(value.length()-colons)*.67f+colons*.184f-.17f;
            float h=Math.min(25,116/width);
            float reveal=riseAt(phase,y>200?.33f:.25f,.30f);
            if(reveal<=0)return;
            float left=673-h*width/2;
            if(reveal<1){c.save();c.clipRect(left-3,y-3,left-3+(h*width+6)*reveal,y+h+3);}
            segGlow=2;
            seg7(c,value,left,y,h,0xff9de7e4,0,true);
            if(reveal<1)c.restore();
        }
    }
    private final FareDisplay display=new FareDisplay();

    private void japanFare(Canvas c, TaxiMeter m, int hour) {
        boolean idle = waiting(m.state());
        String price = Fmt.f("%,d",idle ? m.startingFare(hour) : m.fare());
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setTypeface(Fonts.BOLD != null ? Fonts.BOLD : Typeface.DEFAULT_BOLD);
        p.setTextSize(144);
        float sx = Math.min(1,368/p.measureText(price));
        float sy = Math.min(.87f,sx*1.45f);
        c.save();
        float reveal=riseAt(entryPhase,.10f,.38f);
        c.translate(548,209+sy*49+12*(1-reveal)*(1-reveal));
        c.scale(sx,sy);
        illumination=reveal;
        p.setColor(ink(0x554affb6));
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3);
        c.drawText(price,0,0,p);
        p.setStyle(Paint.Style.FILL); p.setColor(ink(idle ? 0xff79cfaa : MINT));
        c.drawText(price,0,0,p);
        c.restore();
        illumination=1;
        text(c,"円",580,252,38,MINT,Paint.Align.CENTER,true);
    }

    private void lamp(Canvas c, float x, float y, int color, boolean on) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(ink(on ? (color & 0xffffff) | 0x33000000 : 0xff14202b));
        c.drawCircle(x,y,7,p);
        p.setColor(ink(on ? color : 0xff37444a));
        c.drawCircle(x,y,4.2f,p);
    }

    private void steps(Canvas c, TaxiMeter m, int hour, float x, float y, float width, int count, int color) {
        float fraction = m.state()==TaxiMeter.HIRED ? Math.max(0,1-m.toNextStepM(hour)/m.tariff().stepM) : 0;
        float dx = width/count;
        for (int i=0;i<count;i++) round(c,x+i*dx,y,x+(i+1)*dx-2,y+6,1,i<count*fraction ? color : 0xff223139);
    }

    // Two 11 x 11 Hangul cells on the dot grid in BakeTaxiFace. Cache the lit points once.
    private static final class Sign {
        static final float[] VACANT = dots(
            "#.....#..#.     ..###...#..",
            "#.....#..#.     ........#..",
            "#.....#..#.     #######.#..",
            "#######..#.     ...#....#..",
            "#.....#..#.     ...#....#..",
            "#.....#..#.     ...#....###",
            "#######..#.     ..#.#...#..",
            ".........#.     ..#.#...#..",
            ".#.........     .#...#..#..",
            ".#.........     #.....#.#..",
            ".##########     ........#..");
        static final float[] RESERVED = dots(
            ".......#..#     .####...#..",
            ".###...#..#     #....#..###",
            "#...#..#..#     #....#..#..",
            "#...#.##..#     #....#..#..",
            "#...#..#..#     #....#..###",
            "#...#..#..#     .####...#..",
            "#...#..#..#     ........#..",
            "#...#.##..#     ...........",
            "#...#..#..#     .########..",
            ".###...#..#     ........#..",
            ".......#..#     ........#..");
        static final float[] OFF_DUTY = dots(
            "....###....     .#########.",
            "...........     .#.......#.",
            ".#########.     .#.......#.",
            "...........     .#.......#.",
            "...#####...     .#.......#.",
            "..#.....#..     .#########.",
            "...#####...     ...........",
            "...........     ###########",
            "###########     .....#.....",
            "...#...#...     .....#.....",
            "...#...#...     .....#.....");

        private static float[] dots(String... rows) {
            float[] points = new float[rows.length * rows[0].length() * 2];
            int n = 0;
            for (int y=0; y<rows.length; y++) for (int x=0; x<rows[y].length(); x++) {
                if (rows[y].charAt(x) != '#') continue;
                points[n++] = 348 + 4*x;
                points[n++] = 65 + 4*y;
            }
            return java.util.Arrays.copyOf(points,n);
        }
    }

    private static int statusColor(int state, int hired) {
        switch (state) {
            case TaxiMeter.RESERVED: return BLUE;
            case TaxiMeter.OFF_DUTY: return GREEN;
            case TaxiMeter.VACANT: return RED;
            case TaxiMeter.PAID: return AMBER;
            default: return hired;
        }
    }

    private void sign(Canvas c, int state, int color) {
        float[] dots = state == TaxiMeter.RESERVED ? Sign.RESERVED
            : state == TaxiMeter.OFF_DUTY ? Sign.OFF_DUTY : Sign.VACANT;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(8);
        p.setColor(ink(state == TaxiMeter.RESERVED ? 0x480054ff
            : state == TaxiMeter.OFF_DUTY ? 0x3900ff36 : 0x39ff1400));
        c.drawPoints(dots,0,dots.length,p);
        p.setStrokeWidth(3.4f);
        p.setColor(ink(color));
        c.drawPoints(dots,0,dots.length,p);
        if (pressed==SIGN_BUTTON) round(c,319,60,481,110,3,0x66000000);
    }

    private String note, noteLanguage;
    private TaxiMeter.Tariff noteTable;
    private boolean noteGps, noteOutside;

    private void korea(Canvas c, TaxiMeter m, float speed, int hour, long now) {
        int state = m.state();
        boolean idle = waiting(state);
        boolean running = state == TaxiMeter.HIRED, night = m.nightNow(hour)>0, outside = m.outOfCity();
        int light = statusColor(state,MINT);
        int active = state==TaxiMeter.PAID ? PAY_BUTTON : running ? HIRE_BUTTON : VACANT_BUTTON;
        String label = state==TaxiMeter.RESERVED ? ui("예약","Reserved")
            : state==TaxiMeter.OFF_DUTY ? ui("휴무","Off duty") : UiText.t(KR_LABELS[active]);
        illumination=signAt(state,entryPhase);
        if (idle) sign(c,state,light);
        illumination=1;
        final int print=0xffc7bea7;
        fit(c,UiText.t(m.area()),67,154,17,66,print,Paint.Align.LEFT);
        illumination=riseAt(entryPhase,.12f,.22f);
        fit(c,label,198,154,18,63,light,Paint.Align.RIGHT);
        horse.draw(c,state,speed,now,riseAt(entryPhase,.10f,.16f),entryPhase);
        illumination=riseAt(entryPhase,.38f,.22f);
        fit(c,Fmt.f("%.2f km",m.distanceKm()),132,288,20,140,0xffbafaff,Paint.Align.CENTER);

        illumination=1;
        round(c,234,148,322,149,0,0xff625f53);
        round(c,490,148,578,149,0,0xff625f53);
        fit(c,ui("승 차 요 금   FARE","T A X I    F A R E"),406,154,16,157,print,Paint.Align.CENTER);
        display.amount(idle ? m.startingFare(hour) : m.fare());
        display.phase=entryPhase;
        display.draw(c);
        fit(c,UiText.t("원"),568,221,20,43,print,Paint.Align.CENTER);
        text(c,"WON",568,241,12,print,Paint.Align.CENTER,true);
        illumination=riseAt(entryPhase,.32f,.24f);
        steps(c,m,hour,234,278,146,21,0xff91e0dc);
        String next = running ? Fmt.f(UiText.t("다음 100원까지 %.0f m"),m.toNextStepM(hour))
                              : UiText.t(idle?"기본요금":"합계");
        fit(c,next,580,287,15,190,ICE,Paint.Align.RIGHT);

        illumination=1;
        fit(c,UiText.t("운행 시간"),674,152,14,120,print,Paint.Align.CENTER);
        display.clock(c,time(m.elapsedMs()),160);
        fit(c,ui("저속","Slow"),674,207,14,120,print,Paint.Align.CENTER);
        display.clock(c,time(m.slowMs()),215);
        illumination=riseAt(entryPhase,.40f,.20f);
        lamp(c,618,260,AMBER,night);
        fit(c,UiText.t("심야"),630,265,14,56,night?AMBER:MUTED,Paint.Align.LEFT);
        lamp(c,618,282,RED,outside);
        fit(c,UiText.t("시계외"),630,287,14,60,outside?RED:MUTED,Paint.Align.LEFT);
        fit(c,Math.round(m.rate(hour)*100)+"%",739,280,20,44,night||outside?AMBER:MUTED,Paint.Align.RIGHT);
        illumination=1;
        if (noteTable!=m.tariff() || noteGps!=m.located() || noteOutside!=m.autoOutside() || !UiText.language().equals(noteLanguage)) {
            note=tariffNote(m); noteTable=m.tariff(); noteGps=m.located(); noteOutside=m.autoOutside(); noteLanguage=UiText.language();
        }
        fit(c,note,400,422,13,692,0xffbcb7a9,Paint.Align.CENTER);

        for (int i=0;i<BUTTONS.length;i++) {
            RectF r=BUTTONS[i];
            boolean on = (!TaxiMeter.manualStartOnly(state) && i==active) || (i==SURCHARGE_BUTTON && outside);
            boolean down=pressed==i;
            int ink=on||down ? 0xffff885d : enabled(i,m) ? 0xffe2dccd : 0xff958e82;
            // Printed legends remain readable with no power; only their backlight strikes.
            if(on&&!down&&entryPhase<1)fit(c,UiText.t(KR_LABELS[i]),r.centerX(),343,16,70,0xff958e82,Paint.Align.CENTER);
            illumination=on&&!down?riseAt(entryPhase,.26f+.045f*i,.20f):1;
            if (on||down) round(c,r.left+5,327,r.right-5,348,2,0xff40221b);
            fit(c,UiText.t(KR_LABELS[i]),r.centerX(),343,16,70,ink,Paint.Align.CENTER);
            illumination=1;
            if (down) keyCap(c,r,0x6a080706);
        }
        text(c,"KR",426,343,15,0xffff885d,Paint.Align.CENTER,true);
        text(c,"/",444,343,14,OFF,Paint.Align.CENTER,true);
        text(c,"JP",461,343,15,print,Paint.Align.CENTER,true);
        if (pressed==30) keyCap(c,REGION,0x6a080706);
        // Preview this hour's starting fare while waiting, then keep the actual charged base.
        charge(c,516,ui("기본","Base"),idle?m.startingFare(hour):m.baseCharged());
        charge(c,639,ui("추가","Extra"),idle?0:m.stepsCharged());
        illumination=1;
    }

    private void charge(Canvas c,float x,String label,int amount) {
        fit(c,label,x,390,14,36,0xffc7bea7,Paint.Align.LEFT);
        illumination=riseAt(entryPhase,.44f,.22f);
        fit(c,Fmt.f("%,d",amount)+ui("원",""),x+102,390,17,66,0xffbafaff,Paint.Align.RIGHT);
        illumination=1;
    }

    private void keyCap(Canvas c,RectF r,int color) {
        round(c,r.left+7,r.top+33,r.right-7,r.bottom-7,3,color);
    }

    /** Draw legends and key feedback over the photographed caps at their true touch positions. */
    private float keyFace(Canvas c, RectF r, int slot, boolean on, boolean enabled) {
        boolean down=pressed==slot;
        if (!on) cap(c,r,enabled ? 0x42100e13 : 0x70100e13);
        if (down) cap(c,r,0x5a000000);
        if (on) {
            float x=r.centerX(),y=r.bottom-8;
            round(c,x-24,y-3,x+24,y+3,3,0xff312a27);
            illumination=riseAt(entryPhase,.30f+.025f*(slot%10),.20f);
            round(c,x-20,y-2,x+20,y+2,2,0xffecfff8);
            illumination=1;
        }
        return down ? 3 : 0;
    }

    private void japan(Canvas c, TaxiMeter m, int hour) {
        int state=m.state();
        boolean vacant=state==TaxiMeter.VACANT, paid=state==TaxiMeter.PAID, night=m.nightNow(hour)>0;
        String status=state==TaxiMeter.RESERVED ? "予約" : state==TaxiMeter.OFF_DUTY ? "回送"
            : vacant ? "空車" : paid ? "支払" : "賃走";
        text(c,"タクシーメーター",47,87,19,0xffdedad2,Paint.Align.LEFT,true);
        text(c,"東京 23区",606,87,17,0xffd7d4cd,Paint.Align.RIGHT,true);
        illumination=signAt(state,entryPhase);
        fit(c,status,107,169,43,121,statusColor(state,ICE),Paint.Align.CENTER);
        illumination=riseAt(entryPhase,.18f,.25f);
        fit(c,paid?"合計":"運賃",107,224,32,105,MINT,Paint.Align.CENTER);
        fit(c,paid?ui("합계","Total"):ui("요금","Fare"),107,251,18,110,0xff89bba6,Paint.Align.CENTER);
        lamp(c,199,140,AMBER,night);
        text(c,"深夜",215,148,20,night?AMBER:OFF,Paint.Align.LEFT,true);
        lamp(c,365,140,AMBER,m.outOfCity());
        text(c,"割増",381,148,20,m.outOfCity()?AMBER:OFF,Paint.Align.LEFT,true);
        fit(c,Math.round(m.rate(hour)*100)+"%",600,148,21,80,m.rate(hour)>0?AMBER:OFF,Paint.Align.RIGHT);
        japanFare(c,m,hour);
        illumination=riseAt(entryPhase,.32f,.24f);
        steps(c,m,hour,49,279,555,48,MINT);
        illumination=riseAt(entryPhase,.38f,.22f);
        fit(c,Fmt.f("%.2f km",m.distanceKm()),51,319,25,150,MINT,Paint.Align.LEFT);
        float clockReveal=riseAt(entryPhase,.28f,.30f);
        if(clockReveal<1){c.save();c.clipRect(220,292,220+390*clockReveal,325);}
        illumination=1;
        fit(c,"時間  "+time(m.elapsedMs()),329,318,22,212,WHITE,Paint.Align.CENTER);
        fit(c,"低速  "+time(m.slowMs()),600,318,19,156,ICE,Paint.Align.RIGHT);
        if(clockReveal<1)c.restore();
        illumination=1;
        fit(c,ui("도쿄 23구 기준(2022.11): 첫 1.096km 500엔 · 255m마다 100엔 · 10km/h 이하 95초마다 100엔 · 심야 22–5시 20% · 참고용",
                "Tokyo (Nov 2022): 500 yen/1.096 km · 100 yen per 255 m or 95 s at ≤10 km/h · night 22–5 h +20% · reference"),
                326,357,13,556,MUTED,Paint.Align.CENTER);

        for (int i=0;i<JP_KEYS.length;i++) {
            RectF r=JP_KEYS[i];
            boolean on=!TaxiMeter.manualStartOnly(state) && (vacant?i==0:paid?i==2:i==1);
            float dy=keyFace(c,r,10+i,on,enabled(JP_KEY_ACTION[i],m));
            int color=i<2?WHITE:INK;
            fit(c,JP_LABELS[i],r.centerX(),r.centerY()-1+dy,24,88,color,Paint.Align.CENTER);
            fit(c,ui(JP_KO[i],JP_EN[i]),r.centerX(),r.centerY()+15+dy,13,96,color,Paint.Align.CENTER);
        }
        for(int i=0;i<JP_SOFT.length;i++) {
            RectF r=JP_SOFT[i];
            float dy=keyFace(c,r,20+i,i==1&&m.outOfCity(),true);
            String label=i==0?"取消   "+ui("취소","Clear"):"割増   "+ui("할증","Surcharge");
            fit(c,label,r.centerX(),r.centerY()+6+dy,20,161,INK,Paint.Align.CENTER);
        }
        float dy=keyFace(c,JP_REGION,30,false,true);
        text(c,"KR",488,432+dy,19,INK,Paint.Align.CENTER,true);
        round(c,531,411+dy,599,440+dy,3,0xff233039);
        text(c,"JP",565,432+dy,19,WHITE,Paint.Align.CENTER,true);
    }

    // ------------------------------------------------------------ receipt
    private final android.graphics.Path tear = new android.graphics.Path();
    private final java.text.SimpleDateFormat receiptDate = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final java.text.SimpleDateFormat receiptTime = new java.text.SimpleDateFormat("HH:mm", Locale.US);

    /** Paper receipt over the meter after paying: ride times, distance, fare breakdown and total. Tap closes it. */
    private void receipt(Canvas c, TaxiMeter m, int hour, boolean japan) {
        if (japan) { receiptJapan(c, m, hour); return; }
        p.setStyle(Paint.Style.FILL); p.setColor(0xb0000000); c.drawRect(0, 52, 800, 480, p);
        float l = 262, r = 538, t = 60, b = 472;
        p.setColor(0x55000000); c.drawRect(l + 5, t + 6, r + 5, b + 6, p);
        p.setColor(0xfffbfaf4); c.drawRect(l, t, r, b, p);
        // Torn bottom edge.
        p.setColor(0xb0000000);
        for (float x = l; x < r; x += 12) { tear.reset(); tear.moveTo(x, b); tear.lineTo(x + 6, b - 6); tear.lineTo(x + 12, b); tear.close(); c.drawPath(tear, p); }
        int ink = 0xff26282c, soft = 0xff6b6f76;
        String unit = japan ? "円" : UiText.t("원");
        receiptDate.setTimeZone(java.util.TimeZone.getDefault()); receiptTime.setTimeZone(java.util.TimeZone.getDefault());
        long start = m.startWall(), end = m.endWall();
        float y = t + 40;
        mono(c, japan ? "領 収 書" : UiText.t("영수증"), 400, y, 24, ink, Paint.Align.CENTER, true);
        y += 22; mono(c, japan ? "タクシー料金(参考表示)" : UiText.t("택시 요금 (참고용)"), 400, y, 13, soft, Paint.Align.CENTER, false);
        y += 16; dash(c, l + 16, r - 16, y);
        y += 26; row(c, japan ? "日付" : UiText.t("날짜"), start > 0 ? receiptDate.format(new java.util.Date(start)) : "—", y, ink);
        y += 24; row(c, japan ? "乗車" : UiText.t("승차"), start > 0 ? receiptTime.format(new java.util.Date(start)) : "—", y, ink);
        y += 24; row(c, japan ? "降車" : UiText.t("하차"), end > 0 ? receiptTime.format(new java.util.Date(end)) : "—", y, ink);
        y += 24; row(c, japan ? "時間" : UiText.t("운행 시간"), time(m.elapsedMs()), y, ink);
        y += 24; row(c, japan ? "距離" : UiText.t("거리"), Fmt.f("%.2f km", m.distanceKm()), y, ink);
        y += 14; dash(c, l + 16, r - 16, y);
        y += 26; row(c, japan ? "初乗運賃" : UiText.t("기본요금"), Fmt.f("%,d", m.baseCharged()) + " " + unit, y, ink);
        y += 24; row(c, japan ? "加算運賃" : UiText.t("거리·시간 요금"), Fmt.f("%,d", m.stepsCharged()) + " " + unit, y, ink);
        float rate = m.rate(hour);
        y += 24; row(c, japan ? "割増" : UiText.t("할증"), rate > 0 ? Math.round(rate * 100) + "%" : (japan ? "なし" : UiText.t("없음")), y, ink);
        y += 14; dash(c, l + 16, r - 16, y);
        y += 36;
        mono(c, japan ? "合計" : UiText.t("합계"), l + 22, y, 20, ink, Paint.Align.LEFT, true);
        mono(c, Fmt.f("%,d", m.fare()) + " " + unit, r - 22, y, 26, ink, Paint.Align.RIGHT, true);
        y += 30; mono(c, japan ? "ご乗車ありがとうございました" : UiText.t("이용해 주셔서 감사합니다"), 400, y, 13, soft, Paint.Align.CENTER, false);
        y += 20; mono(c, japan ? "画面をタッチすると閉じます" : UiText.t("화면을 누르면 닫힙니다"), 400, y, 11, soft, Paint.Align.CENTER, false);
    }

    private final java.text.SimpleDateFormat jpDate = new java.text.SimpleDateFormat("yyyy年MM月dd日", Locale.US);

    /**
     * Japanese thermal receipt (領収書): narrow paper, receipt number, date and times, fare lines with yen
     * amounts written "¥1,900円", fare total and tolls, a large 合計, and "上記の通り領収致しました".
     */
    private void receiptJapan(Canvas c, TaxiMeter m, int hour) {
        float l = 290, r = 510, t = 58, b = 474, cx = (l + r) / 2;
        p.setStyle(Paint.Style.FILL); p.setColor(0xb0000000); c.drawRect(0, 52, 800, 480, p);
        p.setColor(0x55000000); c.drawRect(l + 5, t + 6, r + 5, b + 6, p);
        p.setColor(0xfffdfdfb); c.drawRect(l, t, r, b, p);
        int ink = 0xff2e3034, soft = 0xff6b6f76;
        jpDate.setTimeZone(java.util.TimeZone.getDefault()); receiptTime.setTimeZone(java.util.TimeZone.getDefault());
        long start = m.startWall(), end = m.endWall();
        float y = t + 34;
        mono(c, "領 収 書", cx, y, 22, ink, Paint.Align.CENTER, true);
        mono(c, Fmt.f("No.%04d", m.receiptNo()), r - 10, y - 10, 11, soft, Paint.Align.RIGHT, false);
        y += 22; mono(c, start > 0 ? jpDate.format(new java.util.Date(start)) : "", cx + 30, y, 13, ink, Paint.Align.CENTER, false);
        y += 22; jpLine(c, l, r, "日付", start > 0 ? receiptTime.format(new java.util.Date(start)) + "–" + (end > 0 ? receiptTime.format(new java.util.Date(end)) : "") : "", y, ink);
        y += 19; jpLine(c, l, r, "距離", Fmt.f("%.2fkm", m.distanceKm()), y, ink);
        y += 19; jpLine(c, l, r, "時間", time(m.elapsedMs()), y, ink);
        y += 19; jpLine(c, l, r, "初乗運賃", yen(m.baseCharged()), y, ink);
        y += 19; jpLine(c, l, r, "加算運賃", yen(m.stepsCharged()), y, ink);
        float rate = m.rate(hour);
        y += 19; jpLine(c, l, r, "割増", rate > 0 ? Math.round(rate * 100) + "%" : "なし", y, ink);
        y += 10; dash(c, l + 12, r - 12, y);
        y += 22; jpLine(c, l, r, "運賃料金計", yen(m.fare()), y, ink);
        y += 19; jpLine(c, l, r, "通行料他", yen(0), y, ink);
        y += 40;
        mono(c, "合 計", l + 14, y, 20, ink, Paint.Align.LEFT, true);
        String total = yen(m.fare());
        float room = r - 12 - (l + 14 + p.measureText("合 計") + 8);
        p.setTextSize(26);
        float width = p.measureText(total);
        mono(c, total, r - 12, y, width > room ? 26 * room / width : 26, ink, Paint.Align.RIGHT, true);
        y += 22; mono(c, "上記の通り領収致しました", cx, y, 12, ink, Paint.Align.CENTER, false);
        y += 14; dash(c, l + 12, r - 12, y);
        y += 26; mono(c, "VELOSTER N TAXI METER", cx, y, 13, ink, Paint.Align.CENTER, true);
        y += 18; mono(c, "参考表示 · 公認メーターではありません", cx, y, 10, soft, Paint.Align.CENTER, false);
        y += 26; mono(c, "画面をタッチすると閉じます", cx, y, 11, soft, Paint.Align.CENTER, false);
    }

    private static String yen(int v) { return "¥" + Fmt.f("%,d", v) + "円"; }

    private void jpLine(Canvas c, float l, float r, String label, String value, float y, int ink) {
        mono(c, label, l + 14, y, 13, ink, Paint.Align.LEFT, false);
        mono(c, value, r - 12, y, 13, ink, Paint.Align.RIGHT, false);
    }

    private void row(Canvas c, String label, String value, float y, int ink) {
        mono(c, label, 284, y, 15, ink, Paint.Align.LEFT, false);
        mono(c, value, 516, y, 15, ink, Paint.Align.RIGHT, false);
    }

    private void dash(Canvas c, float x0, float x1, float y) {
        p.setColor(0xff9a9ea6);
        for (float x = x0; x < x1; x += 8) c.drawRect(x, y, Math.min(x + 4, x1), y + 1.5f, p);
    }

    private void mono(Canvas c, String s, float x, float y, float size, int colour, Paint.Align align, boolean bold) {
        p.setStyle(Paint.Style.FILL); p.setColor(colour); p.setTextAlign(align); p.setTextSize(size);
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL)); c.drawText(s, x, y, p);
    }

    private final TaxiHorse horse = new TaxiHorse();
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);

    /** Release the visible face and reset the lamps on exit or a region change. */
    public void trim() {
        if (face != null) { face.recycle(); face = null; }
        horse.reset();
        display.trim();
    }

    // ------------------------------------------------------------ helpers
    private static String time(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? Fmt.f("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60) : Fmt.f("%d:%02d", s / 60, s % 60);
    }

    private void round(Canvas c, float l, float t, float r, float b, float rad, int fill) {
        p.setStyle(Paint.Style.FILL); p.setColor(ink(fill)); rect.set(l, t, r, b); c.drawRoundRect(rect, rad, rad, p);
    }

    private void text(Canvas c, String s, float x, float y, float size, int colour, Paint.Align align, boolean bold) {
        p.setStyle(Paint.Style.FILL); p.setColor(ink(colour)); p.setTextAlign(align); p.setTextSize(size);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT); c.drawText(s, x, y, p);
    }
}
