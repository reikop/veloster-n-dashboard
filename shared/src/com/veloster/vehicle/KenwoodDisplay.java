package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * DPX-MP4030 spectrum window. The manual (p.11) lists the choices and scan
 * order, but not the individual patterns. These use the same projected LCD
 * matrix throughout, with two banks of seven columns as on the faceplate.
 */
final class KenwoodDisplay {
    static final int OFF=10;
    private static final int WIDTH=14,HEIGHT=11,SHORE=9,SCAN=11;
    private static final long SCAN_MS=5000;
    private static final String[] LABEL={
        "SPEANA 1","SPEANA 2","SPEANA 3","SPEANA 4","SPEANA 5",
        "SPEANA 6","SPEANA 7","SPEANA 8","SPEANA 9","Seashore","S.A Off"
    };
    private static final int INK=CarAudioFace.LCD, GHOST=CarAudioFace.alpha(INK,26);
    // Four single-pixel strokes per skewed cell. Batch all unlit segments and
    // then all lit segments, avoiding Path tessellation on the API 17 renderer.
    private static final int CELL=4*4;
    private final float[] glass=new float[WIDTH*HEIGHT*CELL],lit=new float[glass.length];
    private final Paint pen=new Paint(0);
    private final int[] cells=new int[WIDTH];
    private long scanStart=-1;
    private int lastMode=-1;

    KenwoodDisplay(){
        pen.setStrokeWidth(1);
        pen.setStyle(Paint.Style.STROKE);
        int at=0;
        for(int x=0;x<WIDTH;x++)for(int y=0;y<HEIGHT;y++)for(int row=0;row<4;row++){
            float pitch=28f-(y*5+3-row)*.218f;
            float cy=187.5f-y*5+row;
            glass[at++]=Math.round(400+(x-WIDTH/2)*pitch)+1;
            glass[at++]=cy;
            glass[at++]=Math.round(400+(x+1-WIDTH/2)*pitch)-1;
            glass[at++]=cy;
        }
    }

    void reset(){lastMode=-1;scanStart=-1;}

    void draw(CarAudioFace f,Canvas c,int mode,float[] bars,float[] caps,String source,String status){
        if(mode!=lastMode||scanStart>f.now){lastMode=mode;scanStart=f.now;}
        boolean scan=mode==SCAN;
        int pattern=scan?(int)(((f.now-scanStart)/SCAN_MS)%(SHORE+1)):mode;
        f.text(c,source,165,148,14,INK,CarAudioFace.C,CarAudioFace.LED);
        f.text(c,LABEL[pattern],631,148,13,INK,CarAudioFace.C,CarAudioFace.LED);
        if(scan)f.text(c,"S.A Scan",631,164,12,INK,CarAudioFace.C,CarAudioFace.LED);
        if(pattern==OFF)return;
        if(status!=null){
            f.text(c,status,400,172,20,INK,CarAudioFace.C,CarAudioFace.LED);
            return;
        }

        float loudest=0;
        for(int i=0;i<bars.length;i++)loudest=Math.max(loudest,bars[i]);
        int level=Math.round(6*loudest);
        for(int i=0;i<6;i++)f.fill(c,145+i*7,182-i*4,150+i*7,190,i<level?INK:GHOST);
        if(f.hold)f.text(c,"HOLD",631,187,12,INK,CarAudioFace.C,CarAudioFace.LED);

        if(pattern==4||pattern==5)horizontal(pattern,bars,caps,f.hold);
        else if(pattern==SHORE)shore(f.now,bars,caps,f.hold);
        else vertical(pattern,bars,caps,f.hold);
        pen.setColor(GHOST);
        c.drawLines(glass,pen);
        int n=0;
        for(int i=0;i<WIDTH;i++){
            int bits=cells[i];
            while(bits!=0){
                int index=i*HEIGHT+Integer.numberOfTrailingZeros(bits);
                System.arraycopy(glass,index*CELL,lit,n,CELL);
                n+=CELL;
                bits&=bits-1;
            }
        }
        if(n!=0){pen.setColor(INK);c.drawLines(lit,0,n,pen);}
    }

    // Average the log-scaled FFT bins covered by this physical segment.
    private static int value(float[] signal,int band,int count,int steps){
        int first=band*signal.length/count,end=(band+1)*signal.length/count;
        float sum=0;
        for(int i=first;i<end;i++)sum+=signal[i];
        return Math.round(steps*sum/(end-first));
    }
    private static int run(int n){return (1<<n)-1;}
    private static int tip(int n){return n>0?1<<(n-1):0;}

    private void vertical(int pattern,float[] bars,float[] caps,boolean hold){
        for(int i=0;i<WIDTH;i++){
            int band=i,count=WIDTH;
            if(pattern==7){ // Paired bass-to-treble banks, bass at centre.
                count=WIDTH/2;
                band=i<count?count-1-i:i-count;
            }
            int n=value(bars,band,count,HEIGHT);
            int peak=hold?value(caps,band,count,HEIGHT):0;
            cells[i]=shape(pattern,n,false)|(peak>n?shape(pattern,peak,true):0);
        }
    }
    private static int shape(int pattern,int n,boolean cap){
        if(n==0)return 0;
        int bits=cap?tip(n):run(n);
        switch(pattern){
            case 1:return (cap?1:bits)<<(HEIGHT-n);
            case 2: // Expand away from the middle segment.
                int half=n/2;
                return cap?(1<<(5-half))|(1<<(5+half)):run(half*2+1)<<(5-half);
            case 3: // Fill inward from the two ends.
                int h=(n+1)/2;
                return cap?tip(h)|(1<<(HEIGHT-h)):run(h)|(run(h)<<(HEIGHT-h));
            case 6:return cap?tip(n):tip(n)|tip(n-1);
            case 8:return cap?tip(n):bits&0x555;
            default:return bits;
        }
    }

    // Turn the frequency axis through 90 degrees. The two half-width banks
    // measure adjacent frequency groups, never inferred left/right channels.
    private void horizontal(int pattern,float[] bars,float[] caps,boolean hold){
        java.util.Arrays.fill(cells,0);
        for(int i=0;i<HEIGHT*2;i++){
            int n=value(bars,i,HEIGHT*2,WIDTH/2);
            int peak=hold?value(caps,i,HEIGHT*2,WIDTH/2):0;
            int row=1<<(i%HEIGHT);
            for(int j=0;j<WIDTH/2;j++){
                if(j>=n&&j!=peak-1)continue;
                int x=pattern==4?WIDTH/2-1-j:j;
                cells[i<HEIGHT?x:WIDTH-1-x]|=row;
            }
        }
    }

    // A shallow travelling wave rides on the current signal, with detached
    // foam at the held peaks. Silence produces no crest.
    private void shore(long now,float[] bars,float[] caps,boolean hold){
        double phase=(now%3600)*Math.PI/1800;
        for(int i=0;i<WIDTH;i++){
            int n=value(bars,i,WIDTH,HEIGHT);
            int peak=hold?value(caps,i,WIDTH,HEIGHT):0;
            double wave=.68+.32*Math.sin(i*.67-phase);
            int crest=(int)Math.round(wave*n);
            cells[i]=tip(crest)|tip(crest-1)|(run(Math.max(0,crest-2))&0x155);
            if(peak>n)cells[i]|=tip((int)Math.round(peak*wave));
        }
    }
}
