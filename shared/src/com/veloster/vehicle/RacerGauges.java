package com.veloster.vehicle;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/** N Drive Racer: stable choices, scale geometry and a common clock for all three dials. */
final class RacerGauges {
    static final int BF=0,A1=1,RS=2,N2=3;
    static final String[] PRODUCTS={"BF","A1","RS II","N2+"};
    static final String[][] COLORS={{"화이트","레드","블루"},{"화이트"},
        {"블랙 · 그린","블랙 · 앰버","화이트 · 그린","화이트 · 레드"},{"블루 링","레드 링"}};
    static final float[] RADIUS={.90f,.89f,.875f,.815f};
    static final int TURBO=0,LOW=1,HIGH=2,OIL=3,WATER=4,RPM=5,HIGH_RPM=6,VOLTS=7;
    static final int[][] MENU={{TURBO,LOW,HIGH,OIL,WATER,RPM,HIGH_RPM},{TURBO,HIGH,OIL,WATER,RPM,HIGH_RPM},
        {TURBO,OIL,WATER,RPM},{TURBO,OIL,WATER,VOLTS,RPM}};
    static final String[] LABEL={"터보","터보","터보","유온","수온","회전계","회전계","전압"};
    private static final int[] SIGNAL={Telemetry.BOOST,Telemetry.BOOST,Telemetry.BOOST,1,2,0,0,Telemetry.BAT_VOLTAGE};
    private static final String[] DETAIL={"200 kPa","120 kPa","300 kPa","50–150 °C","20–120 °C","9,000 RPM","11,000 RPM","10–15 V"};
    private static final int[] DEFAULT={TURBO,OIL,WATER};
    int count=3,product,color,lighting=DayNight.AUTO,mode;
    boolean ceremony=true;
    final int[] slots=DEFAULT.clone();

    String detail(int id){return product==N2&&(id==OIL||id==WATER)?"30–150 °C":DETAIL[id];}
    void select(int p){
        if(p==product)return;
        product=p;color=0;
        for(int i=0;i<3;i++)if(!supports(slots[i])){
            int k=slots[i];
            slots[i]=k==HIGH_RPM?RPM:k==LOW||k==HIGH?TURBO:DEFAULT[i];
        }
    }
    boolean supports(int id){for(int k:MENU[product])if(k==id)return true;return false;}
    int track(){return product==N2?2:mode;}
    void remove(int slot){
        if(count<=1||slot<0||slot>=count)return;
        int old=slots[slot];
        for(int i=slot;i<count-1;i++)slots[i]=slots[i+1];
        slots[--count]=old;
    }
    String encode(){return DashboardPage.csv(new int[]{count,product,color,lighting,mode,ceremony?1:0,slots[0],slots[1],slots[2]});}
    static RacerGauges read(String stored){
        int[] a=DashboardPage.parse(stored);
        RacerGauges g=new RacerGauges();
        if(a==null||a.length!=9||a[0]<1||a[0]>3||a[1]<0||a[1]>=PRODUCTS.length||
           a[2]<0||a[2]>=COLORS[a[1]].length||a[3]<0||a[3]>2||a[4]<0||a[4]>1||a[5]<0||a[5]>1)return g;
        g.count=a[0];g.product=a[1];g.color=a[2];g.lighting=a[3];g.mode=a[4];g.ceremony=a[5]==1;
        for(int i=0;i<3;i++)if(g.supports(a[i+6]))g.slots[i]=a[i+6];
        return g;
    }

    // Key format from scripts/bake_racer.cjs. The web signal numbers are artwork
    // identifiers only. SIGNAL above is the actual native telemetry mapping.
    private static final String[] ART={"3_20","3_12","3_30","4_1500","5_1200","1_90","1_110","13_150"};
    static String asset(int product,int color,boolean night,int id){
        String name=product==N2&&id==WATER?ART[OIL]:ART[id];
        return "racer/"+product+"_"+color+"_"+(night?1:0)+"_"+name+".webp";
    }
    static float target(int product,int id,float v){
        if(Float.isNaN(v)||Float.isInfinite(v))return Float.NaN;
        float f;
        switch(id){
            // Positive boost in bar. Vacuum markings are visual only.
            case TURBO:case LOW:f=(1+2*Math.max(0,v)/(id==LOW?1.2f:2))/3;break;
            case HIGH:f=(1+Math.max(0,v))/4;break;
            case OIL:case WATER:f=product==N2?(v-30)/120:(v-(id==OIL?50:20))/100;break;
            case RPM:case HIGH_RPM:f=v/(id==RPM?9000:11000);break;
            case VOLTS:f=(v-10)/5;break;
            default:return Float.NaN;
        }
        return Math.min(1,Math.max(0,f));
    }
    float live(int slot,Telemetry.Sample[] samples){
        int id=slots[slot],sig=SIGNAL[id];
        Telemetry.Sample s=samples==null||samples.length<=sig?null:samples[sig];
        if(s==null||!s.valid||s.ageMs>=(sig==Telemetry.BAT_VOLTAGE?15000:2000))return Float.NaN;
        return target(product,id,Telemetry.displayValue(sig,s.value));
    }
    static float follow(float from,float to,long ms){
        float f=from+(to-from)*(1-(float)Math.exp(-Math.max(0,Math.min(ms,80))/150.0));
        return Math.abs(f-to)<.001f?to:f;
    }
    /** Six tracks in A / B / FLASH order, opening then closing. A closing
     *  needle is a fraction of the last reading, not of full scale. */
    static final class Tracks {
        private final byte[][] rows=new byte[6][];
        Tracks(InputStream raw)throws IOException{
            DataInputStream in=new DataInputStream(raw);
            try{
                for(int i=0;i<rows.length;i++){
                    int n=in.readUnsignedShort();
                    if(n<=0||n>500)throw new IOException("bad racer track");
                    rows[i]=new byte[n*5];in.readFully(rows[i]);
                }
            }finally{in.close();}
        }
        int duration(int mode,boolean end){return rows[mode*2+(end?1:0)].length*2;}
        boolean sample(int mode,boolean end,long elapsed,float[] out){
            if(elapsed<0||elapsed>=duration(mode,end))return false;
            byte[] data=rows[mode*2+(end?1:0)];
            int at=(int)(elapsed/10)*5;
            for(int k=0;k<5;k++)out[k]=(data[at+k]&255)/255f;
            return true;
        }
    }
}
