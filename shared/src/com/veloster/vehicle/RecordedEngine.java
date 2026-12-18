package com.veloster.vehicle;

/** PCM loop player. Uses a separately installed recording pack; no generated engine voices. */
public final class RecordedEngine {
    public static final int RATE=11025;
    public static final String[] IDS={"gt","v8","honda","bac","ferrari","procar"};
    public static final String[] NAMES={"NEMESIS · GT FUSION V8","NEMESIS · V8","NEMESIS · Honda 3.2 V6",
        "NEMESIS · BAC Mono","NEMESIS · Ferrari 458","NEMESIS · BMW M1 Procar"};
    static final class Layer {
        final short[] pcm;final double recorded,band;double position;
        Layer(short[] p,double r,double b){pcm=p;recorded=r;band=b;}
        float read(double rpm){
            int a=(int)position,b=(a+1)%pcm.length;double f=position-a;
            float value=(float)((pcm[a]*(1-f)+pcm[b]*f)/32768.0);
            position=(position+Math.max(.05,Math.min(8,rpm/recorded)))%pcm.length;
            return value;
        }
    }
    private final Layer[] on,off;
    private final Layer limiter;
    private double rpm=750,pedal,gain;
    RecordedEngine(Layer[] a,Layer[] b,Layer l){on=a;off=b;limiter=l;}
    public static int index(String id){for(int i=0;i<IDS.length;i++)if(IDS[i].equals(id))return i;return 0;}
    private static int lower(Layer[] set,double rpm){int i=0;while(i+1<set.length&&set[i+1].band<=rpm)i++;return i;}
    private static float sample(Layer[] set,int lo,double rpm){
        int hi=Math.min(lo+1,set.length-1);double blend=hi==lo?0:Math.max(0,Math.min(1,(rpm-set[lo].band)/(set[hi].band-set[lo].band)));
        float a=set[lo].read(rpm),b=hi==lo?a:set[hi].read(rpm);return (float)(a+(b-a)*blend);
    }
    /** Fresh real RPM controls pitch; invalid RPM fades out. Throttle crossfades the recorded on/off layers. */
    public void render(float[] out,int offset,int length,double inputRpm,double inputPedal,double volume){
        boolean live=!Double.isNaN(inputRpm)&&!Double.isInfinite(inputRpm)&&inputRpm>300;
        double target=live?Math.min(16000,inputRpm):rpm;
        double throttle=Double.isNaN(inputPedal)?0:Math.max(0,Math.min(1,inputPedal));
        double master=live?Math.max(0,Math.min(2,volume)):0;
        final double pitchK=1-Math.exp(-1.0/(RATE*.02)),pedalK=1-Math.exp(-1.0/(RATE*.025)),gainK=1-Math.exp(-1.0/(RATE*.04));
        int a=lower(on,target),b=lower(off,target);
        for(int i=0;i<length;i++){
            rpm+=(target-rpm)*pitchK;pedal+=(throttle-pedal)*pedalK;gain+=(master-gain)*gainK;
            float coast=sample(off,b,rpm),load=sample(on,a,rpm);
            double value=coast+(load-coast)*pedal;
            if(limiter!=null&&rpm>=limiter.band)value=limiter.read(rpm);
            value*=gain*(.45+.55*pedal);
            out[offset+i]=(float)Math.max(-1,Math.min(1,value));
        }
    }
}
