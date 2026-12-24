package com.veloster.vehicle;

import java.util.Arrays;

/** JSN V141 read-only HSCAN fields for the ECO page. Access under Telemetry's lock.
 * Only the parked capture has been checked. Keep these estimates out of saved trips and alerts. */
final class EcoReadings {
    static final int SPEED=0, RPM=1, RATE=2, AVG=3, RANGE=4, RAIL=5, MAP=6,
        SHORT=7, LONG=8, SPARK=9, IDLE=10, LOAD=11, PEDAL=12, COUNT=13;
    static final int STEP_MS=250, POINTS=30000/STEP_MS+1;
    private static final int[] PLOTS={RATE,LOAD,RAIL,MAP,SPARK,SHORT,LONG};
    static final int BARS=120;
    private final long[] seconds=new long[BARS];
    private final int[] duration=new int[BARS];
    private final double[] flow=new double[BARS],stoppedFlow=new double[BARS];
    private final double[] speedIntegral=new double[BARS];
    private double litres,km;
    private long last=-1;
    private float previousSpeed,previousRate;
    private static final long FRESH_MS=1500;
    private final float[] values=new float[COUNT];
    private final long[] times=new long[COUNT];
    private final int[] amounts=new int[100];
    private int next, used, sum;
    // Each channel has its own timestamps. A late or missing field leaves a gap on that trace.
    private final float[][] history=new float[COUNT][];
    private final long[][] ticks=new long[COUNT][];

    // The dial measures consumption per distance, the inverse of km/L. Keep a two
    // percentage point margin when returning to the middle to avoid colour chatter.
    enum Efficiency {
        NONE, GOOD, AVERAGE, POOR;

        Efficiency update(float consumption){
            if(Float.isNaN(consumption))return NONE;
            if(consumption<=1f/(this==GOOD?1.08f:1.10f))return GOOD;
            if(consumption>=1f/(this==POOR?.92f:.90f))return POOR;
            return AVERAGE;
        }
    }

    static final class Frame {
        final float[] bars=new float[BARS],efficiencyBars=new float[BARS];
        double litres,km;
        float sessionAverage;
        boolean started;
        float averageRate,recentMl;
        int stoppedPercent; // -1 if the window has no fuel to apportion
        final float[] value=new float[COUNT];
        final float[][] trend=new float[COUNT][];
        Frame(){ for(int id:PLOTS)trend[id]=new float[POINTS]; }
        // Relative fuel per distance. One is the app session average, two is the high stop.
        // Multiplying instead of dividing by the flow keeps fuel cut at the low stop.
        float relativeConsumption(){
            float speed=value[SPEED], avg=sessionAverage;
            return speed>=5 && avg>0 ? Math.min(2,value[RATE]*avg/speed) : Float.NaN;
        }
        // Do not invert the clamped needle position: the index can be below 50%.
        float efficiencyPercent(){
            return value[SPEED]>=5 ? percent(value[SPEED],value[RATE]) : Float.NaN;
        }
        private float percent(double distance,double fuel){
            if(!(sessionAverage>0) || !(fuel>=0))return Float.NaN;
            if(fuel==0)return distance>0?Float.POSITIVE_INFINITY:Float.NaN;
            return (float)(100*distance/(fuel*sessionAverage));
        }
        float kmPerLitre(){
            float speed=value[SPEED], rate=value[RATE];
            return speed>=5 && rate>0 ? speed/rate : Float.NaN;
        }
    }
    EcoReadings(){
        for(int id:PLOTS){
            history[id]=new float[POINTS];
            ticks[id]=new long[POINTS];
        }
        clear();
    }
    void clear(){
        litres=km=0;
        restartSamples();
    }
    private boolean selectedSpeed;
    void selectedSpeed(boolean on){
        if(selectedSpeed==on)return;
        selectedSpeed=on;restartSamples();
    }
    void speed(float kmh,long now){
        if(!selectedSpeed)return;
        set(SPEED,now,kmh);trip(now);
    }
    // Drop live data and the last integration endpoint on reconnect. Never integrate a gap.
    void restartSamples(){
        Arrays.fill(values,Float.NaN);
        Arrays.fill(seconds,-1);
        last=-1;
        for(int id:PLOTS)Arrays.fill(ticks[id],-1);
        next=used=sum=0;
    }
    void copy(Frame out,long now){
        // The UI thread reads its clock before taking the lock, so a record received meanwhile is newer than now
        // (a GC pause on the head unit makes that every value). Newer is fresh, as in Telemetry.sample.
        for(int i=0;i<COUNT;i++)out.value[i]=now-times[i]<FRESH_MS ? values[i] : Float.NaN;
        out.started=litres>0 || km>0 || last>=0;
        out.km=km;
        out.litres=litres;
        out.sessionAverage=litres>0 ? (float)(km/litres) : Float.NaN;
        double integral=0,stopped=0;
        int millis=0;
        for(int i=0;i<BARS;i++){
            long second=now/1000-BARS+1+i;
            int j=(int)((second+BARS)%BARS);
            if(second>=0 && seconds[j]==second){
                out.bars[i]=(float)(flow[j]/duration[j]);
                // Both sums use identical valid milliseconds, including stopped fuel.
                out.efficiencyBars[i]=out.percent(speedIntegral[j],flow[j]);
                integral+=flow[j];
                stopped+=stoppedFlow[j];
                millis+=duration[j];
            }else out.bars[i]=out.efficiencyBars[i]=Float.NaN;
        }
        out.averageRate=millis>0?(float)(integral/millis):Float.NaN;
        out.recentMl=millis>0?(float)(integral/3600):Float.NaN;
        out.stoppedPercent=integral>0?(int)Math.round(100*stopped/integral):-1;
        long tick=now/STEP_MS;
        for(int id:PLOTS){
            int j=(int)((tick+1)%POINTS);
            for(int i=0;i<POINTS;i++){
                long wanted=tick-POINTS+1+i;
                out.trend[id][i]=wanted>=0 && ticks[id][j]==wanted ? history[id][j] : Float.NaN;
                if(++j==POINTS)j=0;
            }
        }
    }
    // Integrate once per CLU11 observation, independent of drawing or the page in front.
    // A transport dropout cannot add distance or fuel. Split at whole seconds for the bar chart.
    private void trip(long now){
        float speed=values[SPEED], rate=values[RATE];
        if(Float.isNaN(speed) || Float.isNaN(rate) || now-times[RATE]>500 || now<times[RATE]){
            last=-1;
            return;
        }
        if(last>=0 && now>last && now-last<=500){
            double meanRate=(previousRate+rate)*.5;
            // Use the same endpoint weights as total fuel. A stopped sample has zero road speed.
            double stoppedRate=((previousSpeed==0?previousRate:0)+(speed==0?rate:0))*.5;
            litres+=meanRate*(now-last)/3600000;
            double meanSpeed=(previousSpeed+speed)*.5;
            km+=meanSpeed*(now-last)/3600000;
            while(last<now){
                long second=last/1000;
                int j=(int)(second%BARS);
                if(seconds[j]!=second){
                    seconds[j]=second;
                    duration[j]=0;
                    flow[j]=stoppedFlow[j]=speedIntegral[j]=0;
                }
                int dt=(int)(Math.min(now,(second+1)*1000)-last);
                flow[j]+=meanRate*dt;
                speedIntegral[j]+=meanSpeed*dt;
                stoppedFlow[j]+=stoppedRate*dt;
                duration[j]+=dt;
                last+=dt;
            }
        }
        previousSpeed=speed;
        previousRate=rate;
        last=now;
    }
    private void set(int i,long now,float v){
        values[i]=v;
        times[i]=now;
        if(history[i]!=null){
            long tick=now/STEP_MS;
            int j=(int)(tick%POINTS);
            history[i][j]=v;
            ticks[i][j]=tick;
        }
    }
    // A batch commonly contains eight zero and nonzero injection samples with the same timestamp.
    // Average by record, never by the number of UI refreshes or transport packets.
    private void fuel(int raw,long now){
        if(now<times[RATE] || now-times[RATE]>=FRESH_MS || raw==65535)next=used=sum=0;
        if(raw==65535){last=-1;set(RATE,now,Float.NaN);return;}
        if(used==amounts.length)sum-=amounts[next];
        else used++;
        amounts[next]=raw;
        next=(next+1)%amounts.length;
        sum+=raw;
        set(RATE,now,used>=20 ? sum*.04608f/used : Float.NaN);
    }
    private static int le(byte[] b,int i){return (b[i]&255)|((b[i+1]&255)<<8);}
    void accept(int fn,byte[] b,long now){
        if(fn==0x76 && b.length==6){fuel(le(b,0),now);return;}
        if(fn==0x10 && b.length==4){
            if(selectedSpeed)return;
            int speed=(b[1]&255)|((b[2]&1)<<8);
            set(SPEED,now,speed==511 ? Float.NaN : speed*.5f*((b[2]&2)==0?1f:1.609344f));
            trip(now);
            return;
        }
        if(b.length!=8)return;
        switch(fn){
            case 0x73: // EMS12, verified accelerator position on JSN
                int pedal=b[6]&255;
                set(PEDAL,now,pedal<255 ? pedal*.390625f : Float.NaN);
                break;
            case 0x20: // EMS11
                int rpm=le(b,2);
                set(RPM,now,rpm<65535 ? rpm*.25f : Float.NaN);
                break;
            case 0x12: // CLU13: withhold unknown economy units
                int avg=le(b,0)>>>6, range=le(b,3)&1023;
                set(AVG,now,avg<1023 && (b[0]&24)==0 ? avg*.1f : Float.NaN);
                set(RANGE,now,range<1023 && ((b[4]>>2)&3)==1 ? range : Float.NaN);
                break;
            case 0x2d: // 0x557, bank 1 trims, absolute manifold and gauge rail pressure
                int rail=le(b,5), map=b[4]&255, st=b[0]&255, lt=b[1]&255;
                set(RAIL,now,rail>0 && rail<65535 ? rail*.1f : Float.NaN);
                set(MAP,now,map>0 && map<255 ? map : Float.NaN);
                set(SHORT,now,st>0 && st<255 ? st*.78125f-100 : Float.NaN);
                set(LONG,now,lt>0 && lt<255 ? lt*.78125f-100 : Float.NaN);
                break;
            case 0x24:
                int spark=b[6]&255;
                set(SPARK,now,spark>0 && spark<255 ? spark*.375f-35.625f : Float.NaN);
                break;
            case 0x2b:
                int idle=b[5]&255;
                set(IDLE,now,idle>0 && idle<255 ? idle*10 : Float.NaN);
                break;
            case 0x2c: // Probable PID 04 layout. Reject empty records and invalid companion RPM.
                int revs=le(b,2);
                set(LOAD,now,revs>0 && revs<65535 ? (b[0]&255)*(100f/255) : Float.NaN);
                break;
        }
    }
}
