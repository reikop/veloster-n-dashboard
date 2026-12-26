import com.veloster.vehicle.ShiftGuide;
import com.veloster.vehicle.ShiftGuide.Beep;
import com.veloster.vehicle.Telemetry.Sample;

/** Optional shift beep timing: one beep per rising edge of the shift cue, none again within 1.5 s. */
public final class ShiftBeepTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    static final int RATE=22050;static final double F=1760;
    static double[] tone(float v,boolean soft){double[] w=new double[RATE/10];
        for(int i=0;i<w.length;i++){float x=(float)(.6*Math.sin(2*Math.PI*F*i/RATE))*v;w[i]=soft?ShiftGuide.Beep.soft(x):Math.max(-1,Math.min(1,x));}return w;}
    static double rms(double[] w){double e=0;for(double x:w)e+=x*x;return Math.sqrt(e/w.length);}
    static double amp(double[] w,double f){double re=0,im=0;for(int i=0;i<w.length;i++){re+=w[i]*Math.cos(2*Math.PI*f*i/RATE);im+=w[i]*Math.sin(2*Math.PI*f*i/RATE);}return Math.hypot(re,im);}
    /** Everything above the 3rd harmonic (the 5th and the folded-back 7th, 9th ... = the crackle) over the fundamental;
     *  0.1 s holds whole cycles of 1760 and 5280 Hz, so the single-bin amplitudes are exact. */
    static double harsh(double[] w){double n=w.length,a1=2*amp(w,F)/n,a3=2*amp(w,3*F)/n,r=rms(w);return Math.sqrt(Math.max(0,r*r-a1*a1/2-a3*a3/2))/(a1/Math.sqrt(2));}
    static Sample reading(float value,long age){return new Sample(value,true,false,true,false,age);}
    static Sample live(float value){return reading(value,0);}
    static void rpmChecks(){
        check(Beep.target(0,6300)==6300&&Beep.target(0,6600)==6600,"existing settings follow F1");
        check(Beep.target(5400,6300)==5400&&Beep.target(5400,6600)==5400,"manual ignores F1");
        check(Beep.target(2999,6400)==6400&&Beep.target(6701,6400)==6400,"bad override follows F1");
        check(Beep.clean(4579)==4500&&Beep.clean(3000)==3000&&Beep.clean(6700)==6700,"range and step");
        check(Beep.step(0,6200,-1)==6100&&Beep.step(0,6200,1)==6300,"adjust from linked RPM");
        check(Beep.step(0,6700,1)==0,"no-op at upper bound keeps link");
        check(Beep.step(3000,6000,-1)==3000&&Beep.step(6700,6000,1)==6700,"manual bounds");
        Sample speed=live(55),gear=live(3);
        for(int target=3000;target<=6700;target+=100){
            Beep b=new Beep();
            check(!b.fire(live(target-1),speed,gear,target,6200,0),"below "+target);
            check(b.fire(live(target),speed,gear,target,6200,10),"at "+target);
            check(!b.fire(live(target+10),speed,gear,target,6200,2000),"held "+target);
        }
        check(!ShiftGuide.evaluate(live(5400),speed,gear,6200).shift,"early sound leaves lights alone");
        check(ShiftGuide.evaluate(live(6300),speed,gear,6200).shift&&
            !new Beep().fire(live(6300),speed,gear,6500,6200,10),"lights can lead sound");
        Beep linked=new Beep();
        check(!linked.fire(live(6199),speed,gear,0,6200,0)&&linked.fire(live(6200),speed,gear,0,6200,50),"linked edge");
        Beep b=new Beep();
        Sample rpm=live(5400),missing=new Sample(5400,false,false,false,false,0);
        check(!b.fire(missing,speed,gear,5400,6200,0)&&!b.fire(reading(5400,501),speed,gear,5400,6200,0),"missing or old RPM");
        check(!b.fire(rpm,reading(55,501),gear,5400,6200,0)&&!b.fire(rpm,speed,reading(3,501),5400,6200,0),"old speed or gear");
        check(!b.fire(rpm,live(0),gear,5400,6200,0),"stationary");
        for(int g:new int[]{-1,0,6})check(!b.fire(rpm,speed,live(g),5400,6200,0),"gear "+g);
        check(b.fire(reading(5400,500),speed,live(5),5400,6200,0),"5th at freshness boundary");
    }
    public static void main(String[] args){
        rpmChecks();
        ShiftGuide.Beep b=new ShiftGuide.Beep();
        check(!b.fire(false,0),"no cue, no beep");
        check(b.fire(true,1000),"the cue lights: beep");
        check(!b.fire(true,1100)&&!b.fire(true,5000),"held cue: no repeat");
        check(!b.fire(false,5100)&&b.fire(true,5200),"off and on again after 1.5 s: beep");
        check(!b.fire(false,5300)&&!b.fire(true,5400),"flicker 0.2 s after a beep: quiet");
        check(!b.fire(false,6000)&&b.fire(true,6800),"next shift 1.6 s later: beep");
        // 300 % ceiling and the soft limiter (2026-12-01): a 삐빅 note (1760 Hz sine at .6 of full scale) at 100/200/300 %
        check(ShiftGuide.Beep.MAX_VOL==300,"beep volume goes to 300 %");
        check(ShiftGuide.Beep.soft(.5f)==.5f&&ShiftGuide.Beep.soft(-.6f)==-.6f,"below the knee: untouched (100 % sounds as before)");
        double lastRms=0;
        for(int pct:new int[]{100,200,250,300}){double[] soft=tone(pct/100f,true),hard=tone(pct/100f,false);
            double peak=0;for(double x:soft)peak=Math.max(peak,Math.abs(x));
            check(peak<=1,pct+" %: never past full scale");
            check(rms(soft)>lastRms,pct+" %: louder than the step below");lastRms=rms(soft);
            if(pct>100)check(harsh(soft)<.75*harsh(hard),pct+" %: well under the hard clip's crackle");
            System.out.printf("%d %%: RMS %.3f (%+.1f dB vs 100 %%) peak %.3f crackle %.1f %% | hard clip RMS %.3f crackle %.1f %%%n",pct,rms(soft),20*Math.log10(rms(soft)/.6*Math.sqrt(2)),peak,100*harsh(soft),rms(hard),100*harsh(hard));}
        System.out.println("PASS "+checks+" shift beep checks");
    }
}
