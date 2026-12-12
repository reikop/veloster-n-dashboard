package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import com.veloster.i18n.UiText;
import java.util.Locale;

/**
 * Taxi meter page below the common header: a Korean colour LCD meter (galloping horse, white fare)
 * or a Japanese meter (空車/賃走/支払 window, green fare in 円), a KR/JP switch, illuminated buttons (vacant, hired,
 * surcharge, pay) and a paper receipt after paying. Draws {@link TaxiMeter} state only.
 */
public final class TaxiRenderer {
    // Native size of each face is 800 x 428. All hit boxes include the dashboard header's 52 px.
    private static final int WHITE = 0xffedfaff, MUTED = 0xff99adba, OFF = 0xff61727e, INK = 0xff100f12,
        ICE = 0xff97e7ff, MINT = 0xff83ffcc, RED = 0xffff484e, AMBER = 0xffffaf4c;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private Bitmap face;
    private int loadedRegion = -1;

    public static final int VACANT_BUTTON = 0, HIRE_BUTTON = 1, SURCHARGE_BUTTON = 2, PAY_BUTTON = 3,
        REGION_BUTTON = 4, RECEIPT_BUTTON = 5;
    public static final RectF[] BUTTONS = {
        new RectF(39,375,211,453), new RectF(224,375,394,453),
        new RectF(408,375,576,453), new RectF(590,375,761,453)};
    public static final RectF REGION = new RectF(626,90,748,132), JP_REGION = new RectF(436,402,625,448);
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
    private static final int[] KEY_TINT = {0xffeadfc8,0xfffa7782,0xffd9f38e,0xffffb978};
    private static final int[] JP_TINT = {0xffc91721,0xff2474be,0xffe6e0d4,0xfff8ac2b,0xffb5b4b4};

    /** Decode once at entry or on a region switch. Keep just the visible face in memory. */
    public void load(android.content.Context context, int region) {
        if (face != null && loadedRegion == region) return;
        trim();
        loadedRegion = region;
        String asset = region == TaxiMeter.JAPAN ? "taxi/jp.png" : "taxi/kr.png";
        try {
            java.io.InputStream stream = context.getAssets().open(asset);
            try { face = android.graphics.BitmapFactory.decodeStream(stream); }
            finally { stream.close(); }
        } catch (java.io.IOException e) {
            android.util.Log.w("TaxiMeter",asset,e);
        } catch (OutOfMemoryError e) {
            android.util.Log.w("TaxiMeter","Cannot load " + asset);
        }
    }

    /** Action under a touch for the region's layout, or -1. */
    public static int hit(float x, float y, int region) {
        if (region == TaxiMeter.JAPAN) {
            for (int i = 0; i < JP_KEYS.length; i++) if (JP_KEYS[i].contains(x, y)) return JP_KEY_ACTION[i];
            for (int i = 0; i < JP_SOFT.length; i++) if (JP_SOFT[i].contains(x, y)) return JP_SOFT_ACTION[i];
            return JP_REGION.contains(x, y) ? REGION_BUTTON : -1;
        }
        for (int i = 0; i < BUTTONS.length; i++) if (BUTTONS[i].contains(x, y)) return i;
        if (REGION.contains(x, y)) return REGION_BUTTON;
        return -1;
    }

    /**
     * Touch slot under a point, for the pressed look: Korean buttons 0-3, Japanese keys 10-14, soft keys 20-21,
     * region switch 30; -1 for none.
     */
    public static int slot(float x, float y, int region) {
        if (region == TaxiMeter.JAPAN) {
            for (int i = 0; i < JP_KEYS.length; i++) if (JP_KEYS[i].contains(x, y)) return 10 + i;
            for (int i = 0; i < JP_SOFT.length; i++) if (JP_SOFT[i].contains(x, y)) return 20 + i;
            return JP_REGION.contains(x, y) ? 30 : -1;
        }
        for (int i = 0; i < BUTTONS.length; i++) if (BUTTONS[i].contains(x, y)) return i;
        return REGION.contains(x, y) ? 30 : -1;
    }

    /** Whether an action does something in the meter's current state (disabled buttons are drawn dim). */
    public static boolean enabled(int action, TaxiMeter m) {
        int state = m.state();
        if (action == HIRE_BUTTON) return state != TaxiMeter.HIRED;
        if (action == PAY_BUTTON) return state != TaxiMeter.VACANT;
        if (action == RECEIPT_BUTTON) return state == TaxiMeter.PAID;
        return true;   // vacant (clear) and surcharge always respond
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
        boolean jp = m.region() == TaxiMeter.JAPAN;
        if (face != null && loadedRegion == m.region()) c.drawBitmap(face,0,52,bmpPaint);
        else {
            // Keep all keys usable even if a low-memory device could not decode the artwork.
            round(c,0,52,800,480,0,0xff151619);
            if (jp) {
                round(c,25,109,623,383,9,0xff0b030d);
                for (int i=0;i<JP_KEYS.length;i++) cap(c,JP_KEYS[i],JP_TINT[i]);
                for (RectF box:JP_SOFT) cap(c,box,KEY_TINT[0]);
                cap(c,JP_REGION,KEY_TINT[0]);
            } else {
                round(c,40,82,760,347,12,0xff020507);
                for (int i=0;i<BUTTONS.length;i++) cap(c,BUTTONS[i],KEY_TINT[i]);
            }
        }
        if (jp) japan(c,m,speed,hour);
        else korea(c,m,speed,hour,now);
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

    // The Korean LCD has tall white numerals. The Japanese VFD uses narrower, green phosphor glyphs.
    private void fare(Canvas c, TaxiMeter m, boolean jp) {
        boolean vacant = m.state() == TaxiMeter.VACANT;
        String price = Fmt.f("%,d",vacant ? m.tariff().baseFare : m.fare());
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setTypeface(jp && Fonts.BOLD != null ? Fonts.BOLD : Typeface.DEFAULT_BOLD);
        p.setTextSize(jp ? 144 : 150);
        float width = p.measureText(price), room = jp ? 368 : 396;
        float sx = Math.min(1,room/width);
        // Keep commas clear of the lamps below, even at seven digits.
        float sy = Math.min(.87f,sx*1.45f);
        c.save();
        c.translate(jp ? 548 : 683, (jp ? 209 : 202)+sy*49);
        c.scale(sx,sy);
        int color = jp ? (vacant ? 0xff79cfaa : MINT) : (vacant ? 0xffa7c4d3 : WHITE);
        p.setColor(jp ? 0x554affb6 : 0x4426a4ff);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3);
        c.drawText(price,0,0,p);
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        c.drawText(price,0,0,p);
        c.restore();
        if (jp) text(c,"円",580,252,38,MINT,Paint.Align.CENTER,true);
        else fit(c,UiText.t("원"),718,247,38,54,ICE,Paint.Align.CENTER);
    }

    private void lamp(Canvas c, float x, float y, int color, boolean on) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(on ? (color & 0xffffff) | 0x33000000 : 0xff14202b);
        c.drawCircle(x,y,7,p);
        p.setColor(on ? color : 0xff37444a);
        c.drawCircle(x,y,4.2f,p);
    }

    private void steps(Canvas c, TaxiMeter m, int hour, float x, float y, float width, int count, int color) {
        float fraction = m.state()==TaxiMeter.HIRED ? Math.max(0,1-m.toNextStepM(hour)/m.tariff().stepM) : 0;
        float dx = width/count;
        for (int i=0;i<count;i++) round(c,x+i*dx,y,x+(i+1)*dx-2,y+6,1,i<count*fraction ? color : 0xff223139);
    }

    private static String speedText(float speed) {
        return (Float.isNaN(speed) ? "—" : Fmt.f("%.1f",speed)) + " km/h";
    }

    private String note, noteLanguage;
    private TaxiMeter.Tariff noteTable;
    private boolean noteGps, noteOutside;

    private void korea(Canvas c, TaxiMeter m, float speed, int hour, long now) {
        int state = m.state();
        boolean running = state == TaxiMeter.HIRED, night = m.nightNow(hour)>0, outside = m.outOfCity();
        int light = running ? MINT : state == TaxiMeter.VACANT ? RED : AMBER;
        int active = state==TaxiMeter.PAID ? PAY_BUTTON : running ? HIRE_BUTTON : VACANT_BUTTON;
        round(c,56,95,146,129,3,light);
        fit(c,UiText.t(KR_LABELS[active]),101,121,24,82,INK,Paint.Align.CENTER);
        fit(c,UiText.t(m.area()),203,121,22,97,ICE,Paint.Align.CENTER);
        lamp(c,276,113,AMBER,night);
        fit(c,UiText.t("심야"),291,120,19,66,night?AMBER:OFF,Paint.Align.LEFT);
        lamp(c,387,113,RED,outside);
        fit(c,UiText.t("시계외"),402,120,19,100,outside?RED:OFF,Paint.Align.LEFT);
        fit(c,Math.round(m.rate(hour)*100)+"%",601,122,28,84,night||outside?AMBER:MUTED,Paint.Align.RIGHT);
        round(c,629,95,744,129,5,0xff202c38);
        round(c,631,97,686,127,4,0xffaadfff);
        text(c,"KR",659,119,18,INK,Paint.Align.CENTER,true);
        text(c,"JP",715,119,18,WHITE,Paint.Align.CENTER,true);
        if (pressed==30) cap(c,REGION,0x66000000);
        round(c,57,136,743,137,0,0xff23333d);

        horse(c,57,142,running,speed,now,state==TaxiMeter.VACANT);
        fare(c,m,false);
        steps(c,m,hour,291,276,251,26,ICE);
        String next = running ? Fmt.f(UiText.t("다음 100원까지 %.0f m"),m.toNextStepM(hour))
                              : UiText.t(state==TaxiMeter.VACANT?"기본요금":"합계");
        fit(c,next,742,284,15,188,ICE,Paint.Align.RIGHT);

        fit(c,speedText(speed),158,312,22,196,ICE,Paint.Align.CENTER);
        fit(c,Fmt.f("%.2f km",m.distanceKm()),289,312,22,142,WHITE,Paint.Align.LEFT);
        fit(c,UiText.t("운행 시간")+" "+time(m.elapsedMs()),525,312,18,180,WHITE,Paint.Align.CENTER);
        fit(c,ui("저속","Slow")+" "+time(m.slowMs()),743,312,17,126,MUTED,Paint.Align.RIGHT);
        if (noteTable!=m.tariff() || noteGps!=m.located() || noteOutside!=m.autoOutside() || !UiText.language().equals(noteLanguage)) {
            note=tariffNote(m); noteTable=m.tariff(); noteGps=m.located(); noteOutside=m.autoOutside(); noteLanguage=UiText.language();
        }
        fit(c,note,400,335,13,680,MUTED,Paint.Align.CENTER);
        for (int i=0;i<BUTTONS.length;i++) {
            RectF r=BUTTONS[i];
            boolean on = i==active || (i==SURCHARGE_BUTTON && outside);
            float offset = keyFace(c,r,i,on,enabled(i,m));
            fit(c,UiText.t(KR_LABELS[i]),r.centerX(),r.centerY()+12+offset,34,140,INK,Paint.Align.CENTER);
        }
    }

    /** Draw legends and key feedback over the photographed caps at their true touch positions. */
    private float keyFace(Canvas c, RectF r, int slot, boolean on, boolean enabled) {
        boolean down=pressed==slot;
        if (!on) cap(c,r,enabled ? 0x42100e13 : 0x70100e13);
        if (down) cap(c,r,0x5a000000);
        if (on) {
            float x=r.centerX(),y=r.bottom-8;
            round(c,x-24,y-3,x+24,y+3,3,0xff312a27);
            round(c,x-20,y-2,x+20,y+2,2,0xffecfff8);
        }
        return down ? 3 : 0;
    }

    private void japan(Canvas c, TaxiMeter m, float speed, int hour) {
        int state=m.state();
        boolean vacant=state==TaxiMeter.VACANT, paid=state==TaxiMeter.PAID, night=m.nightNow(hour)>0;
        int status=vacant?RED:paid?AMBER:ICE;
        text(c,"タクシーメーター",47,87,19,0xffdedad2,Paint.Align.LEFT,true);
        text(c,"東京 23区",606,87,17,0xffd7d4cd,Paint.Align.RIGHT,true);
        fit(c,vacant?"空車":paid?"支払":"賃走",107,169,43,121,status,Paint.Align.CENTER);
        fit(c,paid?"合計":"運賃",107,224,32,105,MINT,Paint.Align.CENTER);
        fit(c,paid?ui("합계","Total"):ui("요금","Fare"),107,251,18,110,0xff89bba6,Paint.Align.CENTER);
        lamp(c,199,140,AMBER,night);
        text(c,"深夜",215,148,20,night?AMBER:OFF,Paint.Align.LEFT,true);
        lamp(c,293,140,AMBER,m.outOfCity());
        text(c,"割増",310,148,20,m.outOfCity()?AMBER:OFF,Paint.Align.LEFT,true);
        fit(c,Math.round(m.rate(hour)*100)+"%",428,148,21,67,m.rate(hour)>0?AMBER:OFF,Paint.Align.RIGHT);
        fit(c,speedText(speed),603,148,21,163,ICE,Paint.Align.RIGHT);
        fare(c,m,true);
        steps(c,m,hour,49,279,555,48,MINT);
        fit(c,Fmt.f("%.2f km",m.distanceKm()),51,319,25,150,MINT,Paint.Align.LEFT);
        fit(c,"時間  "+time(m.elapsedMs()),329,318,22,212,WHITE,Paint.Align.CENTER);
        fit(c,"低速  "+time(m.slowMs()),600,318,19,156,ICE,Paint.Align.RIGHT);
        fit(c,ui("도쿄 23구 기준(2022.11): 첫 1.096km 500엔 · 255m마다 100엔 · 10km/h 이하 95초마다 100엔 · 심야 22–5시 20% · 참고용",
                "Tokyo (Nov 2022): 500 yen/1.096 km · 100 yen per 255 m or 95 s at ≤10 km/h · night 22–5 h +20% · reference"),
                326,357,13,556,MUTED,Paint.Align.CENTER);

        for (int i=0;i<JP_KEYS.length;i++) {
            RectF r=JP_KEYS[i];
            boolean on=vacant?i==0:paid?i==2:i==1;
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

    // ------------------------------------------------------------ horse
    /**
     * Galloping horse as a VFD-style dot matrix: each frame of the line-art strip
     * (res/drawable-nodpi/taxi_horse.png) is reduced once to a grid of dots (a dot is lit when any pixel of
     * its cell is bright, so thin lines stay continuous). Lit dots glow cyan, unlit ones show faintly.
     */
    static final int DOT_COLS = 72;
    static final float DOT_PITCH = 3f;
    /** Mean cell alpha (0-255) needed to light a dot. */
    private static final int DOT_LEVEL = 45;
    private boolean[][] dotFrames;
    private int dotRows;

    public void setHorse(Bitmap strip, int frames) {
        dotFrames = null; clearHorse();
        if (strip == null) return;
        int n = Math.max(1, frames), cw = strip.getWidth() / n, ch = strip.getHeight();
        dotRows = Math.max(1, Math.round(DOT_COLS * ch / (float) cw));
        int[] px = new int[cw * ch];
        boolean[][] out = new boolean[n][DOT_COLS * dotRows];
        for (int f = 0; f < n; f++) {
            strip.getPixels(px, 0, cw, f * cw, 0, cw, ch);
            for (int r = 0; r < dotRows; r++) {
                int y0 = r * ch / dotRows, y1 = Math.max(y0 + 1, (r + 1) * ch / dotRows);
                for (int col = 0; col < DOT_COLS; col++) {
                    int x0 = col * cw / DOT_COLS, x1 = Math.max(x0 + 1, (col + 1) * cw / DOT_COLS);
                    // Mean brightness of the cell: bright main contours light a dot, faint inner strokes do not.
                    int sum = 0, count = 0;
                    for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) { sum += px[y * cw + x] >>> 24; count++; }
                    out[f][r * DOT_COLS + col] = sum > DOT_LEVEL * count;
                }
            }
        }
        dotFrames = out;
    }

    private Bitmap[] horseBmp;
    private boolean horseDim;
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    /** Release the device face and rendered horse frames on exit or a region change. */
    public void trim() {
        if (face != null) { face.recycle(); face = null; }
        clearHorse();
        horseLast = -1; horsePhase = 0; horseFps = 0;
    }

    private void clearHorse() {
        if (horseBmp != null) for (int i = 0; i < horseBmp.length; i++) if (horseBmp[i] != null) { horseBmp[i].recycle(); horseBmp[i] = null; }
        horseBmp = null;
    }
    /** One frame of dots at x, y (lit dots with their glow, unlit ones faint). */
    private void dots(Canvas c, float x, float y, boolean[] dots, boolean dim) {
        int lit = dim ? 0xff4ec6be : 0xff7bfff0, glow = dim ? 0 : 0x443bffdb;
        float r = DOT_PITCH * 0.36f;
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setStyle(Paint.Style.FILL);
        for (int row = 0; row < dotRows; row++) {
            for (int col = 0; col < DOT_COLS; col++) {
                float cx = x + col * DOT_PITCH + DOT_PITCH / 2, cy = y + row * DOT_PITCH + DOT_PITCH / 2;
                if (dots[row * DOT_COLS + col]) {
                    if (glow != 0) { q.setColor(glow); c.drawCircle(cx, cy, r * 1.9f, q); }
                    q.setColor(lit); c.drawCircle(cx, cy, r * 1.1f, q);
                } else {
                    q.setColor(0xff0a1819); c.drawCircle(cx, cy, r * 0.75f, q);
                }
            }
        }
    }
    // Hoof contact, collection, push-off and extension in the eight-pose strip.
    private static final int[] STRIDE = {5,2,7,4,6,0,1,3};
    private double horsePhase;
    private float horseFps;
    private long horseLast = -1;

    /** Redraw only the visible Korean horse, independently of the vehicle data polling interval. */
    boolean galloping() { return horseFps>0; }

    private void horse(Canvas c, float x, float y, boolean running, float speed, long now, boolean dim) {
        if (dotFrames == null) return;
        int n = dotFrames.length;
        float dt = horseLast < 0 || now < horseLast ? 0f : Math.min(0.25f,(now-horseLast)/1000f);
        horseLast = now;
        float target = running ? TaxiMeter.gallopFps(speed) : 0f;
        if (target==0) {
            horsePhase=0;
            horseFps=0;
        } else {
            horseFps += (target-horseFps)*Math.min(1,dt*4);
            horsePhase = (horsePhase+dt*horseFps)%n;
        }
        int frame = n==STRIDE.length ? STRIDE[(int)horsePhase] : (int)horsePhase;
        // Build each phosphor frame once. Subsequent strides take just one bitmap draw per frame.
        if (horseBmp == null || horseDim != dim) { clearHorse(); horseBmp = new Bitmap[n]; horseDim = dim; }
        Bitmap b = horseBmp[frame];
        if (b == null) {
            float pad = DOT_PITCH;   // room for the glow past the outer dots
            b = Bitmap.createBitmap((int) Math.ceil(DOT_COLS * DOT_PITCH + 2 * pad), (int) Math.ceil(dotRows * DOT_PITCH + 2 * pad), Bitmap.Config.ARGB_8888);
            dots(new Canvas(b), pad, pad, dotFrames[frame], dim);
            horseBmp[frame] = b;
        }
        c.drawBitmap(b, x - DOT_PITCH, y - DOT_PITCH, bmpPaint);
    }

    // ------------------------------------------------------------ helpers
    private static String time(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? Fmt.f("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60) : Fmt.f("%d:%02d", s / 60, s % 60);
    }

    private void round(Canvas c, float l, float t, float r, float b, float rad, int fill) {
        p.setStyle(Paint.Style.FILL); p.setColor(fill); rect.set(l, t, r, b); c.drawRoundRect(rect, rad, rad, p);
    }

    private void text(Canvas c, String s, float x, float y, float size, int colour, Paint.Align align, boolean bold) {
        p.setStyle(Paint.Style.FILL); p.setColor(colour); p.setTextAlign(align); p.setTextSize(size);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT); c.drawText(s, x, y, p);
    }
}
