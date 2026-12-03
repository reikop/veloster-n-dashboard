import com.veloster.vehicle.HeaderClock;
import com.veloster.vehicle.DashboardPage;

/** The header clock: its two forms, its cell at the bar's left end for each, and the fit of a wide text. */
public final class HeaderClockTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args){
        // 24-hour: as it was, two digits for the hour, no mark
        check(HeaderClock.digits(16,52,false).equals("16:52")&&HeaderClock.digits(4,5,false).equals("04:05")&&HeaderClock.digits(0,0,false).equals("00:00"),"24-hour digits");
        check(HeaderClock.mark(16,false).equals("")&&HeaderClock.mark(4,false).equals(""),"no mark on the 24-hour clock");
        // 12-hour: "4:52 PM", no leading zero; midnight and noon are 12
        check(HeaderClock.digits(16,52,true).equals("4:52")&&HeaderClock.mark(16,true).equals("PM"),"4:52 PM");
        check(HeaderClock.digits(4,5,true).equals("4:05")&&HeaderClock.mark(4,true).equals("AM"),"4:05 AM");
        check(HeaderClock.digits(0,7,true).equals("12:07")&&HeaderClock.mark(0,true).equals("AM"),"midnight is 12 AM");
        check(HeaderClock.digits(12,0,true).equals("12:00")&&HeaderClock.mark(12,true).equals("PM"),"noon is 12 PM");
        check(HeaderClock.digits(23,59,true).equals("11:59")&&HeaderClock.mark(23,true).equals("PM")&&HeaderClock.digits(11,59,true).equals("11:59")&&HeaderClock.mark(11,true).equals("AM"),"the last minute of each half");
        check(HeaderClock.digits(10,30,true).equals("10:30")&&HeaderClock.digits(22,30,true).equals("10:30"),"two-digit hours keep both digits");
        // the digits are seven points larger than the old 20; the mark is small beside them
        check(HeaderClock.SIZE==27&&HeaderClock.MARK_SIZE==14,"sizes");
        // up and down: the digits' middle (baseline less half their height, about 0.71 of the size) on the buttons' middle
        float mid=(DashboardPage.TOP+DashboardPage.BOTTOM)/2,base=HeaderClock.baseline(HeaderClock.SIZE);
        check(base==Math.round(base)&&Math.abs(base-0.71f*HeaderClock.SIZE/2-mid)<=0.6f,"digits stand in the middle of the header's buttons, on a whole pixel: baseline "+base);
        check(HeaderClock.baseline(14)==mid+5,"the same rule as the button labels (14 px: centre + 5)");
        check(base>33&&base+1<=DashboardPage.BOTTOM&&base-0.71f*HeaderClock.SIZE>=DashboardPage.TOP,"lower than it was, and within the buttons' height");
        // the cell, for each form: from the bar's left end to the tab strip, the text's width and a margin on both sides
        float cy=(DashboardPage.TOP+DashboardPage.BOTTOM)/2;
        for(boolean twelve:new boolean[]{false,true}){
            float cell=HeaderClock.cell(twelve);
            DashboardPage.clockCell(cell);
            check(HeaderClock.right()==DashboardPage.STRIP_LEFT&&HeaderClock.right()==cell&&HeaderClock.cx()==cell/2,"the cell runs from the bar's left end to the strip");
            // the unit's Mobis Bold: a digit slot 16.9 px, the colon 8.4 px, "AM" 22.3 px at the mark's size
            float text=HeaderClock.digitsWidth(16.9f,8.4f)+(twelve?HeaderClock.GAP+22.3f:0);
            check(HeaderClock.PAD>0&&cell-2*HeaderClock.PAD>=text&&HeaderClock.fit(HeaderClock.digitsWidth(16.9f,8.4f),twelve?22.3f:0,cell)==1,"room for the text of the form in the unit's face (about 76 px, 103 px with the mark) at its size, with a margin on both sides");
            check(HeaderClock.textLeft(text,twelve)>=7.5f&&cell-(HeaderClock.textLeft(text,twelve)+text)>=7.5f,"about 8 px or more free on either side of it");
            check(HeaderClock.hit(HeaderClock.cx(),cy)&&HeaderClock.hit(0,cy)&&!HeaderClock.hit(HeaderClock.right(),cy),"the cell is held; the strip is not part of it");
            {DashboardPage.configure(null,0,7);DashboardPage.setCurrent(DashboardPage.OVERVIEW);int first=DashboardPage.tabs()[0];
             check(DashboardPage.hit(HeaderClock.right(),cy,0)==first&&DashboardPage.hit(HeaderClock.right()-1,cy,0)==-1,"the strip begins where the clock ends");}
            check(!HeaderClock.hit(HeaderClock.cx(),DashboardPage.BOTTOM+1)&&!HeaderClock.hit(HeaderClock.cx(),DashboardPage.TOP-1),"the body below and the edge above are not the clock");
            // fit: untouched when it fits, shrunk to the room when it does not
            float room=cell-2*HeaderClock.PAD;
            check(HeaderClock.fit(room,0,cell)==1&&HeaderClock.fit(0,0,cell)==1,"a text that fits is drawn at its size");
            float k=HeaderClock.fit(100,40,cell);
            check(k<1&&Math.abs((100+HeaderClock.GAP+40)*k-room)<0.01f,"a wide face is shrunk to exactly the room");
            check(Math.abs(HeaderClock.fit(room*2,0,cell)-0.5f)<1e-6f,"digits alone: no gap is counted");
        }
        // every digit in a slot as wide as the widest digit (i30 PD PR #9): the width does not depend on the digits, and a
        // one-digit hour is a two-digit one with its first slot empty
        check(HeaderClock.digitsWidth(17,8)==4*17+8&&HeaderClock.digitsWidth(15.5f,7)==69,"four digit slots and the colon, whatever the time");
        check(HeaderClock.lead("4:52")==1&&HeaderClock.lead("12:05")==0&&HeaderClock.lead("04:52")==0&&HeaderClock.lead("00:00")==0,"only a one-digit hour leaves a slot empty");
        check(HeaderClock.lead(HeaderClock.digits(9,34,true))==1&&HeaderClock.lead(HeaderClock.digits(12,31,true))==0&&HeaderClock.lead(HeaderClock.digits(9,34,false))==0,"9:34 on the 12-hour clock, 09:34 on the 24-hour one");
        // where the text goes (i30 PD PR #8). 24-hour: centred. 12-hour: against the cell's right end, whatever the hour
        DashboardPage.clockCell(HeaderClock.cell(false));
        check(HeaderClock.textLeft(70,false)==HeaderClock.cx()-35,"the 24-hour text is centred in its cell");
        DashboardPage.clockCell(HeaderClock.cell(true));
        float w12=HeaderClock.digitsWidth(16.9f,8.4f)+HeaderClock.GAP+22.3f,left=HeaderClock.textLeft(w12,true);
        check(HeaderClock.RIGHT12>=HeaderClock.PAD&&Math.abs(left+w12-(HeaderClock.right()-HeaderClock.RIGHT12))<0.01f&&left>HeaderClock.PAD,"the 12-hour text ends a little short of the strip and stands clear of the bar's end");
        check(HeaderClock.textLeft(HeaderClock.cell(true)-2*HeaderClock.PAD,true)==HeaderClock.PAD,"a text shrunk to the room keeps PAD on the left");
        check(HeaderClock.cell(true)>HeaderClock.cell(false),"the 12-hour form takes the wider cell");
        DashboardPage.clockCell(HeaderClock.cell(false));
        System.out.println("PASS: header clock forms, cells, digit slots, text position and fit");
    }
}
