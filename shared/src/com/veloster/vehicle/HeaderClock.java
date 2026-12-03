package com.veloster.vehicle;

/**
 * The header's clock, at the bar's left end (where the logo was): "16:52", or "4:52 PM" (no leading zero; the mark much
 * smaller than the digits, on their baseline). Holding it changes between the two (VehicleDash keeps the choice). From
 * the i30 PD build (sung9155/i30-pd-dashboard v1.22, PR #7 by EddieHyun, MIT). Its
 * cell runs from the bar's left end to the tab strip, as wide as the form needs, and the strip gives way to it
 * (DashboardPage.clockCell, set by PitRenderer each frame); PitRenderer draws the 24-hour text centred in the cell and
 * the 12-hour text against its right end (textLeft), shrinking it when a wide font would not fit. Every digit stands in
 * a slot as wide as the font's widest digit (digitsWidth, lead): the unit's default bold face (Mobis Bold) has a narrow
 * "1", and with the digits at their own widths the colon and the hour moved 4 px for every "1" in the minutes. The fixed
 * places are the i30 PD build's PRs #8 and #9 (fork commits abc41c0, fef0213), by Eddie Hyun: thank you.
 * No Android: host-tested.
 */
public final class HeaderClock {
    /** Free space either side of the text. */
    public static final float PAD=6;
    /** Digits and the AM / PM mark, in px of the 800 x 480 layout, and the space between them. */
    public static final float SIZE=27,MARK_SIZE=14,GAP=5;
    private HeaderClock(){}
    /** The cell's width, for the unit's default bold face (Mobis Bold at SIZE: a digit slot 16.9 px, the colon 8.4 px,
     *  "AM" 22.3 px at MARK_SIZE; measured from the unit's font file). Four slots and the colon are 75.9 px: the 24-hour
     *  cell leaves 8 px either side. With the gap and the mark the 12-hour text is 103.2 px: RIGHT12 on the right and
     *  about 8 px on the left; 112 px was too little for it. Never less than PAD. */
    public static float cell(boolean twelve){return twelve?120:92;}
    /** The digits' width with every digit in a slot this wide: four slots and the colon, on both clocks. A one-digit hour
     *  on the 12-hour clock ("4:52") is laid out as a two-digit one with its first slot empty (lead), so the text is
     *  placed, and shrunk when it must be, the same way whatever the hour. */
    public static float digitsWidth(float slot,float colon){return 4*slot+colon;}
    /** The empty slots before the first digit: 1 for a one-digit hour ("4:52"), else 0. */
    public static int lead(String digits){return digits.indexOf(':')==1?1:0;}
    /** Where the text's baseline goes so that digits of this size stand in the middle of the header's buttons (their
     *  centre, TOP + H / 2): digits and capitals are about 0.71 of the size tall in the unit's bold face, so half of that
     *  below the centre, on a whole pixel. The button labels follow the same rule (14 px: centre + 5). */
    public static float baseline(float size){return Math.round((DashboardPage.TOP+DashboardPage.BOTTOM)/2+size*0.356f);}
    /** The cell's right edge (the strip's left one, as DashboardPage.clockCell last placed it) and its centre. */
    public static float right(){return DashboardPage.STRIP_LEFT;}
    public static float cx(){return right()/2;}
    /** Free space kept between the 12-hour text and the tab strip. */
    public static final float RIGHT12=9;
    /** The left edge of a text this wide (digitsWidth, gap and the mark's slot). 24-hour: centred in the cell. 12-hour:
     *  its right end RIGHT12 short of the strip, so the colon, the minutes and the mark stay where they are and the
     *  hour's first digit comes and goes on the left; never closer than PAD to the left end. */
    public static float textLeft(float width,boolean twelve){return twelve?Math.max(PAD,right()-RIGHT12-width):cx()-width/2;}
    public static boolean hit(float x,float y){return x>=0&&x<right()&&y>=DashboardPage.TOP&&y<=DashboardPage.BOTTOM;}
    /** "16:52" / "04:52" on the 24-hour clock (as before); "4:52" / "12:05" on the 12-hour one. */
    public static String digits(int hour,int minute,boolean twelve){
        int h=twelve?(hour%12==0?12:hour%12):hour;
        return (twelve||h>=10?"":"0")+h+":"+(minute<10?"0":"")+minute;
    }
    /** "AM" / "PM" on the 12-hour clock (midnight is 12 AM, noon 12 PM); nothing on the 24-hour one. */
    public static String mark(int hour,boolean twelve){return !twelve?"":hour<12?"AM":"PM";}
    /** How much to shrink both texts so that digits + GAP + mark fit a cell less PAD on either side; 1 when they fit. */
    public static float fit(float digitsWidth,float markWidth,float cell){
        float want=digitsWidth+(markWidth>0?GAP+markWidth:0),room=cell-2*PAD;
        return want>room&&want>0?room/want:1;
    }
}
