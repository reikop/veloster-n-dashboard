package com.veloster.vehicle;

import static com.veloster.vehicle.Telemetry.*;

/** LCD geometry in the unscaled wheel coordinate system. Each field owns its drawing and hold target. */
enum FormulaLayout {
    CARBON(box(313,132,174,198),new Box[]{field(1,107,269,199,61),field(2,494,269,199,61)},
           box(225,132,134,198),new Box[]{field(1,107,269,111,61),field(2,366,269,115,61)}),
    FERRARI(box(316,132,168,181),
        field(1,107,320,191,72),field(2,304,320,192,72),field(INTAKE,502,320,191,72)),
    MERCEDES(box(109,153,206,206),
        field(POWER,328,251,179,67),field(TORQUE,513,251,180,67),
        field(BAT_VOLTAGE,328,325,179,67),field(BAT_SOC,513,325,180,67)),
    MCLAREN(box(504,132,189,178),
        field(BOOST,107,317,221,75),field(INTAKE,334,317,165,75),field(9,505,317,188,75)),
    RED_BULL(box(107,132,161,178),
        field(12,107,318,161,74),field(BOOST,275,318,205,74),field(POWER,487,318,206,74)),
    ASTON(box(286,145,228,228),
        field(2,107,248,170,69),field(1,523,248,170,69),
        field(INTAKE,107,323,170,69),field(AMBIENT,523,323,170,69)),
    ALPINE(box(313,132,159,178),
        field(11,107,317,199,75),field(12,313,317,159,75),field(STEERING,479,317,214,75)),
    WILLIAMS(box(353,132,145,260),
        field(TPMS_FL,107,153,115,106),field(TPMS_FR,230,153,115,106),
        field(TPMS_RL,107,267,115,106),field(TPMS_RR,230,267,115,106)),
    AUDI(box(526,132,167,260),
        field(10,107,244,201,71),field(9,314,244,205,71),
        field(12,107,321,201,71),field(STEERING,314,321,205,71)),
    RACING_BULLS(box(107,132,174,180),
        field(STEERING_SPEED,107,319,174,73),field(11,288,319,197,73),field(9,492,319,201,73)),
    HAAS(box(311,132,165,180),
        field(1,107,319,181,73),field(INTAKE,294,319,182,73)),
    CADILLAC(box(316,132,168,177),
        field(AMBIENT,107,318,188,74),field(BAT_VOLTAGE,304,318,192,74),field(2,505,318,188,74));

    static final class Box {
        final int x,y,w,h,signal;
        Box(int signal,int x,int y,int w,int h){
            this.signal=signal;this.x=x;this.y=y;this.w=w;this.h=h;
        }
        int cx(){return x+w/2;}
        int cy(){return y+h/2;}
        boolean contains(float u,float v){return u>=x&&u<=x+w&&v>=y&&v<=y+h;}
    }
    private static Box field(int signal,int x,int y,int w,int h){return new Box(signal,x,y,w,h);}
    private static Box box(int x,int y,int w,int h){return field(8,x,y,w,h);}

    final Box gear,smallGear;
    final Box[] fields,smallFields;
    FormulaLayout(Box gear,Box[] fields,Box smallGear,Box[] smallFields){
        this.gear=gear;this.fields=fields;
        this.smallGear=smallGear;this.smallFields=smallFields;
    }
    FormulaLayout(Box gear,Box... fields){
        this.gear=gear;this.fields=fields;
        // Leave the right side free for the cover and timeline. Keep the gear on its usual side.
        int x=gear.cx()<300?107:gear.cx()>500?353:230;
        int height=fields.length==4?133:181;
        smallGear=box(x,132,128,height);
        smallFields=new Box[fields.length];
        int columns=fields.length==3?3:2;
        int step=380/columns;
        for(int i=0;i<fields.length;i++)
            smallFields[i]=field(fields[i].signal,107+i%columns*step,
                    fields.length==4?271+i/2*63:320,step-6,fields.length==4?58:72);
    }
    Box gear(boolean media){return media?smallGear:gear;}
    Box[] fields(boolean media){return media?smallFields:fields;}
    int tileAt(float x,float y,boolean media){
        Box[] cells=fields(media);
        for(int i=0;i<cells.length;i++)if(cells[i].contains(x,y))return i;
        return -1;
    }
}
