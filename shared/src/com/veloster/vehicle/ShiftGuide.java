package com.veloster.vehicle;

/** Adjustable display advisory, NOT a measured optimal-shift map or ECU control. */
public final class ShiftGuide {
    public static final int MIN=6000, MAX=6700, DEFAULT=6000;
    public static int clamp(int rpm) { return Math.max(MIN,Math.min(MAX,rpm/100*100)); }
    /** The saved target (0 = never set) as the floating window's shift edge uses it. */
    public static int target(int saved,VehicleProfile p) { return saved<=0?p.shiftDefault:clamp(saved); }
    public static final class Cue {
        public final int leds;
        public final boolean shift;
        Cue(int n,boolean s) { leds=n;shift=s; }
    }
    /** When the optional shift beep sounds: on its own threshold's rising edge only, and not again within MIN_GAP ms, so rpm
     *  hovering at the target does not chirp on every flicker. Pure, host-tested; ShiftBeep plays it. */
    public static final class Beep {
        /** Zero keeps the original behaviour of following the F1 shift lights. */
        public static final int FOLLOW=0, MIN_RPM=3000, STEP=100;
        public static int clean(int saved){
            return saved<MIN_RPM||saved>MAX?FOLLOW:saved/STEP*STEP;
        }
        public static int target(int saved,int visual){
            int rpm=clean(saved);
            return rpm==FOLLOW?clamp(visual):rpm;
        }
        public static int step(int saved,int visual,int direction){
            int rpm=target(saved,visual);
            int next=Math.max(MIN_RPM,Math.min(MAX,rpm+direction*STEP));
            return next==rpm?clean(saved):next;
        }
        public boolean fire(Telemetry.Sample rpm,Telemetry.Sample speed,Telemetry.Sample gear,int saved,int visual,long now){
            return fire(reached(rpm,speed,gear,target(saved,visual)),now);
        }
        public static final long MIN_GAP=1500;
        private boolean was;private long lastAt=Long.MIN_VALUE/2;
        public boolean fire(boolean shift,long now){
            boolean edge=shift&&!was;was=shift;
            if(!edge||now-lastAt<MIN_GAP)return false;
            lastAt=now;return true;
        }
        /** Maximum volume for shift alerts, in percent. */
        public static final int MAX_VOL=300;
        /** Soft limiter for a beep turned past 100 %: straight up to KNEE of full scale, then a tanh bend that never
         *  passes 1, so 200-300 % gets louder (more of the wave sits near full scale) without the hard-clip crackle. */
        public static final float KNEE=.6f;   // lower knee = less crackle, a little less loud (ShiftBeepTest prints both)
        public static float soft(float x){
            float a=Math.abs(x);if(a<=KNEE)return x;
            float y=KNEE+(1-KNEE)*(float)Math.tanh((a-KNEE)/(1-KNEE));return x<0?-y:y;
        }
    }
    public static Cue evaluate(Telemetry.Sample[] s,int target) {
        return evaluate(s[0],s[7],s[8],target);
    }
    public static Cue evaluate(Telemetry.Sample rpm,Telemetry.Sample speed,Telemetry.Sample selected,int target) {
        target=clamp(target);
        boolean fresh=rpm.valid && rpm.ageMs<=500;
        int leds=fresh?Math.max(0,Math.min(15,(int)((rpm.value-(target-1500))/100)+1)):0;
        return new Cue(leds,reached(rpm,speed,selected,target));
    }
    private static boolean reached(Telemetry.Sample rpm,Telemetry.Sample speed,Telemetry.Sample selected,int target) {
        return rpm.valid && rpm.ageMs<=500 && rpm.value>=target
            && speed.valid && speed.ageMs<=500 && speed.value>0
            && selected.valid && selected.ageMs<=500 && selected.value>=1 && selected.value<6;
    }
}
