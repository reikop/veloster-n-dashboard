package com.veloster.vehicle;

/**
 * 미리듣기 plays a virtual engine while the sound pane is open, even with engine sound off.
 * The model accelerates through fourth gear, downshifts with a blip, idles and repeats.
 * Our own model (i30 PD 6-speed ratios); no Android: host-tested. EngineSound steps it on its audio thread.
 */
public final class RevPreview {
    /** Toggled by a tap, cleared when leaving the engine and tuning tabs or the app. */
    public static volatile boolean held;
    static final double IDLE=720,PEDAL=.6;
    /** i30 PD 6MT (1st 3.308; the rest close to the published set): only their steps matter here. */
    static final double[] RATIO={0,3.308,1.962,1.257,0.976,0.778,0.643};
    public double rpm=IDLE,pedal,boost=-.5;public int gear=1;
    private double shiftLeft,shiftFrom,shiftTo,hold;
    private boolean foot=true;private double idle;
    /** The virtual foot after dt seconds: on the pedal? */
    public boolean foot(double dt){
        if(foot){if(gear>=4&&shiftLeft<=0&&rpm>=4000)foot=false;}
        else if(gear==1&&rpm<IDLE+80){idle+=dt;if(idle>=1){idle=0;foot=true;}}
        return foot;}
    /** Back to idle in 1st (when the preview starts). */
    public void reset(){rpm=IDLE;pedal=0;boost=-.5;gear=1;shiftLeft=0;hold=0;foot=true;idle=0;}
    /** One step of dt seconds; down = the button is held. */
    public void step(double dt,boolean down,double redline){
        double top=Math.max(3000,redline);
        pedal+=((down?PEDAL:0)-pedal)*(1-Math.exp(-dt/.08));
        double spool=down?Math.max(0,Math.min(1,(rpm-1500)/1800))*pedal/PEDAL:0;
        double want=down?-.1+1.15*spool:-.55;boost+=(want-boost)*(1-Math.exp(-dt/(want>boost?.35:.12)));
        hold=Math.max(0,hold-dt);
        if(shiftLeft>0){   // a shift: the rpm slides to the new gear's over SHIFT s
            shiftLeft=Math.max(0,shiftLeft-dt);double t=1-shiftLeft/SHIFT;rpm=shiftFrom+(shiftTo-shiftFrom)*t*t*(3-2*t);return;}
        if(down)rpm+=(700+2600*RATIO[gear]/RATIO[1])*(pedal/PEDAL)*dt;   // a low gear revs quicker
        else rpm-=(rpm>2500?1600:900)*dt;
        if(rpm>=top){rpm=top-260;}   // the cut at the redline (top gear, or before the shift lands)
        rpm=Math.max(IDLE,rpm);
        if(hold>0)return;
        if(down&&rpm>=top*.9&&gear<6)shift(gear+1);
        else if(!down&&gear>1&&rpm<=2000)shift(gear-1);
    }
    static final double SHIFT=.25;
    private void shift(int to){shiftFrom=rpm;shiftTo=Math.min(Math.max(IDLE,rpm*RATIO[to]/RATIO[gear]),6000);gear=to;shiftLeft=SHIFT;hold=1.2;}
}
