package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import com.veloster.vehicle.FormulaLayout.Box;

/** The LCD only. Physical controls, wheel art, shift lamps and music stay in FormulaCluster. */
abstract class FormulaDisplay extends ClusterKit {
    static final int TX=0xfff3f9ff,MU=0xffa0b8c9,BLUE=0xffa4d9ef,
        GREEN=0xff4ff590,RED=0xffff4257,LINE=0xff2d4050;
    static final Paint.Align L=Paint.Align.LEFT,C=Paint.Align.CENTER,R=Paint.Align.RIGHT;
    private static final int DARK=0xff060b11;
    FormulaSkin skin=FormulaSkin.ALL[0];
    final java.util.EnumMap<FormulaLayout,int[]> picks=
        new java.util.EnumMap<FormulaLayout,int[]>(FormulaLayout.class);
    boolean media;
    DashMotion motion;
    ShiftGuide.Cue cue;
    int target;
    float phase;
    private int lastGear;
    private long changeAt=-1000;
    private float rpm,pop;

    FormulaSkin skin(){return skin;}
    void restore(String id){skin=FormulaSkin.find(id);}
    void pick(FormulaSkin wheel,int index,int signal){
        if(wheel.standard()){Tiles.picked[Tiles.F1][index]=signal;return;}
        int[] values=picks.get(wheel.layout);
        if(values==null){
            if(signal<0)return;
            values=new int[wheel.layout.fields.length];
            java.util.Arrays.fill(values,-1);
            picks.put(wheel.layout,values);
        }
        values[index]=signal;
    }
    int signal(int index,VehicleProfile profile){
        if(skin.standard())return Tiles.signal(Tiles.F1,index,profile);
        int[] values=picks.get(skin.layout);
        int id=values==null?-1:values[index];
        return id>=0&&Tiles.available(id,profile)?id:skin.layout.fields[index].signal;
    }

    @Override void trim(){
        super.trim();
        lastGear=0;changeAt=-1000;
    }

    final void instruments(Canvas c){
        int g=(int)v(8);
        if(g!=lastGear){
            if(g>0&&lastGear>0)changeAt=now;
            lastGear=g;
        }
        pop=1-clamp((now-changeAt)/190f,0,1);
        if(skin.standard()){carbon(c);return;}
        rpm=motion.gauge(0,clamp(v(0)/8000f,0,1),now);
        round(c,101,126,699,398,6,DARK);
        if(media)compact(c);
        else race(c);
        c.save();
        c.translate(0,6*DashMotion.remaining(phase,.03f,.45f));
        gearPlate(c,skin.layout.gear(media));
        c.restore();
        Box[] fields=skin.layout.fields(media);
        for(int i=0;i<fields.length;i++)field(c,fields[i],signal(i,prof),i);
    }

    private void carbon(Canvas c){
        int cx=media?292:400,half=media?67:87;
        float slide=DashMotion.remaining(phase,.04f,.44f);
        int bg=cue.shift?danger():skin.panel();
        int ink=cue.shift?0xffffffff:skin.ink();
        round(c,101,126,699,398,6,0xff050a10);
        c.save();c.translate(0,12*slide);
        round(c,cx-half,132,cx+half,330,6,bg);
        if(pop>0)round(c,cx-half,132,cx+half,330,6,(Math.round(102*pop)<<24)|0xffffff);
        bold(c,cue.shift?"SHIFT ↑":"GEAR",cx,156,16,ink,C);
        DialArt.label(c,gear(),cx,299+4*pop,(media?160:184)*(1+.07f*pop),ink,2*half-14);
        float fraction=motion.gauge(0,clamp(v(0)/8000f,0,1),now);
        float step=(2*half-20)/32f;
        for(int i=0;i<32;i++){
            float x=cx-half+10+step*i;
            fill(c,x,311,x+step-1,321,fraction>i/32f?ink:0x35102231);
        }
        c.restore();
        int end=media?481:693;
        cell(c,0,107,cx-half-7,"SPEED","km/h",7,slide);
        cell(c,1,cx+half+7,end,"ENGINE","rpm",0,slide);
        float mid=(107+end)*.5f;
        pedal(c,107,mid-4,9,t("스로틀"),"%",GREEN);
        pedal(c,mid+4,end,10,t("브레이크"),"bar",RED);
    }

    private void cell(Canvas c,int i,int left,int right,String name,String unit,int sig,float slide){
        float x=(left+right)*.5f,w=right-left;
        c.save();c.translate((i==0?-1:1)*slide*7,0);
        fill(c,left,134,right,137,skin.accent());
        bold(c,name,x,160,media?13:15,skin.accent(),C);
        DialArt.label(c,fmt("%.0f",v(sig)),x,media?225:234,media?(i==0?60:47):(i==0?90:73),
            i==1&&cue.shift?danger():TX,w-5);
        bold(c,unit,x,256,15,MU,C);
        round(c,left,269,right,330,4,0xff142331);
        int key=signal(i,prof);
        if(key==Tiles.TIRES){
            tyreGroup(c,x,269,w,61,MU,TX,tyresView.heat(i,key,s));
            c.restore();
            return;
        }
        key=tyresView.signal(i,key,s);
        float reading=Tiles.value(key,s,st);
        int level=Tiles.level(key,reading);
        int ink=level==2?danger():level==1?0xffffc76b:TX;
        String suffix=Tiles.unit(key);
        String caption=Tiles.caption(key);
        DialArt.label(c,caption,x,287,13,MU,w-8);
        DialArt.label(c,Tiles.text(key,reading)+(suffix.length()>0?" "+suffix:""),x,320,
            media?24:30,ink,w-10);
        c.restore();
    }
    private void pedal(Canvas c,float l,float right,int id,String caption,String unit,int color){
        float value=v(id);
        float amount=motion.gauge(id,clamp(value/GaugeRenderer.max(id,unit),0,1),now);
        bold(c,caption,l+2,359,15,MU,L);
        bold(c,fmt("%.1f",value)+" "+unit,right-2,359,17,TX,R);
        float span=(right-l)/24f;
        for(int i=0;i<24;i++){
            float x=l+i*span;
            fill(c,x,369,x+span-2,387,amount>i/24f?color:0xff233444);
        }
    }

    // Numbers remain live during entry. Only their frames, bars and reflections move.
    private void race(Canvas c){
        int a=skin.accent();
        switch(skin.layout){
            case FERRARI:
                fill(c,107,132,309,137,a);
                fill(c,491,132,693,137,a);
                readout(c,7,107,144,202,107,88,TX);
                readout(c,0,491,144,202,107,76,TX);
                input(c,9,107,260,202);
                input(c,10,491,260,202);
                break;
            case MERCEDES:
                readout(c,7,328,132,179,108,80,TX);
                readout(c,0,513,132,180,108,65,TX);
                fill(c,328,243,693,245,a);
                break;
            case MCLAREN:
                // The rising edge of the tachometer follows the cut in the gear plate.
                bold(c,"×1000",107,149,14,a,L);
                for(int i=0;i<32;i++){
                    float x=107+i*12,h=12+i*1.08f;
                    fill(c,x,179-h,x+10,179,i/32f<rpm?(i*250>=target?RED:a):0xff30281e);
                }
                for(int i=0;i<=8;i++)bold(c,""+i,112+i*46.6f,197,14,i*1000>=target?RED:MU,C);
                readout(c,7,107,204,187,105,83,TX);
                readout(c,0,301,204,190,105,70,a);
                break;
            case RED_BULL:
                readout(c,7,275,132,206,115,92,TX);
                readout(c,0,487,132,206,115,72,a);
                shiftMargin(c);
                break;
            case ASTON:
                readout(c,7,107,132,170,109,80,TX);
                readout(c,0,523,132,170,109,64,TX);
                break;
            case ALPINE:
                row(c,7,107,132,197,84,65);
                row(c,0,107,224,197,86,59);
                lateral(c,583,221);
                break;
            case WILLIAMS:
                boolean pressures=true;
                for(int i=0;i<4;i++)pressures&=tyresView.signal(i,signal(i,prof),s)==Telemetry.TPMS_FL+i;
                bold(c,pressures?"TYRE PRESSURE":"TELEMETRY",226,146,14,a,C);
                fill(c,225,156,227,388,LINE);
                row(c,7,507,132,186,123,78);
                row(c,0,507,263,186,129,64);
                break;
            case AUDI:
                fill(c,107,132,308,238,skin.panel());
                readout(c,7,107,132,201,106,85,DARK);
                readout(c,0,314,132,205,106,69,TX);
                break;
            case RACING_BULLS:
                readout(c,7,288,132,197,109,84,TX);
                readout(c,0,492,132,201,109,70,TX);
                steering(c,288,247,405);
                break;
            case HAAS:
                row(c,7,107,132,197,86,68);
                row(c,0,107,226,197,86,58);
                tower(c,9,486);tower(c,10,592);
                break;
            case CADILLAC:
                dial(c,7,208,222,260);
                dial(c,0,592,222,8000);
                break;
            default:break;
        }
    }

    private void compact(Canvas c){
        Box b=skin.layout.smallGear;
        if(b.x==230){
            readout(c,7,107,132,117,b.h,59,TX);
            readout(c,0,364,132,117,b.h,48,TX);
        }else{
            int x=b.x==107?242:107,h=(b.h-6)/2;
            row(c,7,x,132,239,h,h*.77f);
            row(c,0,x,138+h,239,h,h*.70f);
        }
    }
    private void readout(Canvas c,int id,int x,int y,int w,int h,float size,int color){
        float cx=x+w*.5f;
        float text=Math.min(size,w/(id==7?2.1f:2.75f));
        float mid=y+h*.5f-10;
        DialArt.label(c,fmt("%.0f",v(id)),cx,mid+text*.35f,text,id==0&&cue.shift?danger():color,w-4);
        bold(c,Telemetry.UNITS[id],cx,mid+text*.35f+22,17,color==DARK?DARK:skin.accent(),C);
    }
    private void row(Canvas c,int id,int x,int y,int w,int h,float size){
        int color=id==0&&cue.shift?danger():TX;
        fill(c,x,y,x+w,y+h,0xff101b28);
        if(h>90){
            readout(c,id,x,y,w,h,size,TX);
        }else{
            float mid=y+h*.5f;
            bold(c,Telemetry.UNITS[id],x+29,mid+5,15,skin.accent(),C);
            DialArt.label(c,fmt("%.0f",v(id)),x+(w+51)*.5f,mid+size*.35f,size,color,w-60);
        }
        fill(c,x,y,x+3,y+h,skin.accent());
    }

    private void gearPlate(Canvas c,Box box){
        int a=skin.accent(),face=skin.panel(),ink=skin.ink();
        int x=box.x,y=box.y,w=box.w,h=box.h,cx=box.cx(),cy=box.cy();
        float height=Math.min(h,w*1.25f);
        boolean circle=skin.layout==FormulaLayout.MERCEDES||skin.layout==FormulaLayout.ASTON;
        boolean outlined=skin.layout==FormulaLayout.CADILLAC||skin.layout==FormulaLayout.MERCEDES;
        if(outlined){face=DARK;ink=a;}
        if(cue.shift){face=danger();ink=0xffffffff;}
        if(circle){
            float radius=Math.min(w,h)*.5f-7;
            dot(c,cx,cy,radius-5,face);
            DialArt.arc(c,cx,cy,radius,134,272,7,LINE);
            DialArt.arc(c,cx,cy,radius,134,272*rpm,7,cue.shift?TX:a);
            if(!media)DialArt.ticks(c,cx,cy,radius-7,134,272,32,4,9,a);
            height=radius*1.58f;
        }else{
            switch(skin.layout){
                case MCLAREN:case RED_BULL:case ALPINE:
                    DialArt.plate(c,x,y,x+w,y+h,media?12:25,face,a);
                    break;
                case CADILLAC:
                    outline(c,x,y,x+w,y+h,7,2,a);
                    round(c,x+5,y+5,x+w-5,y+h-5,4,face);
                    break;
                default:
                    fill(c,x,y,x+w,y+h,face);
                    if(skin.layout==FormulaLayout.HAAS||skin.layout==FormulaLayout.AUDI)
                        fill(c,x,y,x+w,y+5,a);
            }
        }
        float text=Math.min(height*.90f,w*.98f)*(1+.055f*pop);
        if(circle)text*=.88f;
        bold(c,cue.shift?"SHIFT ↑":"GEAR",cx,cy-height*.375f+6,media?13:16,ink,C);
        DialArt.label(c,gear(),cx,cy+height*.059f+text*.35f+2*pop,text,ink,w-(circle?28:12));
        if(!circle&&skin.layout!=FormulaLayout.MCLAREN){
            float step=(w-32)/24f;
            for(int i=0;i<24;i++){
                float l=x+16+i*step;
                fill(c,l,y+h-16,l+step-1,y+h-9,rpm>i/24f?ink:(ink&0x00ffffff)|0x32000000);
            }
        }
    }
    private void shiftMargin(Canvas c){
        float engine=s[0].ageMs<=500?v(0):Float.NaN;
        float left=Math.max(0,target-engine);
        bold(c,"TO TARGET",275,274,15,skin.accent(),L);
        bold(c,fmt("%.0f",left)+" rpm",693,274,20,TX,R);
        for(int i=0;i<28;i++){
            int x=275+i*15;
            int ink=i<14?skin.accent():i<23?0xffff9844:RED;
            fill(c,x,285,x+12,307,target-left>i*target/28f?ink:LINE);
        }
    }
    private void input(Canvas c,int id,int x,int y,int w){
        int color=id==9?GREEN:RED;
        float value=v(id);
        bold(c,id==9?"THR":"BRK",x,y+17,15,color,L);
        bold(c,fmt("%.1f",value)+" "+Telemetry.UNITS[id],x+w,y+17,18,TX,R);
        float f=motion.gauge(id,clamp(value/100,0,1),now);
        float step=w/22f;
        for(int i=0;i<22;i++){
            float l=x+i*step;
            fill(c,l,y+27,l+step-2,y+47,f>i/22f?color:LINE);
        }
    }
    private void tower(Canvas c,int id,int x){
        int ink=id==9?GREEN:RED;
        float value=v(id),f=motion.gauge(id,clamp(value/100,0,1),now);
        fill(c,x,132,x+101,392,0xff15202d);
        bold(c,id==9?"THROTTLE":"BRAKE",x+50,154,14,ink,C);
        for(int i=0;i<20;i++){
            int bottom=326-8*i;
            fill(c,x+12,bottom-6,x+89,bottom,i/20f<f?ink:0xff293849);
        }
        DialArt.label(c,fmt("%.1f",value),x+50,361,30,TX,93);
        bold(c,Telemetry.UNITS[id],x+50,383,16,MU,C);
    }
    private void lateral(Canvas c,int cx,int cy){
        ring(c,cx,cy,84,1.5f,skin.panel());
        ring(c,cx,cy,42,1,LINE);
        line(c,cx-90,cy,cx+90,cy,1,MU);
        line(c,cx,cy-86,cx,cy+86,1,MU);
        bold(c,"1 G",cx+66,cy-62,13,MU,L);
        float lat=v(11),lon=v(12);
        if(Float.isNaN(lat)||Float.isNaN(lon))return;
        if(st!=null)for(int i=0;i<st.trailCount();i++)
            gPoint(c,cx,cy,st.trailX(i),st.trailY(i),2,0x9971bbff);
        gPoint(c,cx,cy,lat,lon,8,skin.accent());
    }
    private void gPoint(Canvas c,int cx,int cy,float lat,float lon,int size,int color){
        float scale=84f/Math.max(1,(float)Math.sqrt(lat*lat+lon*lon));
        dot(c,cx+lat*scale,cy-lon*scale,size,color);
    }
    private void steering(Canvas c,int x,int y,int w){
        float angle=v(Telemetry.STEERING);
        fill(c,x,y,x+w,y+64,0xff152340);
        bold(c,"STEER",x+10,y+21,15,skin.accent(),L);
        bold(c,fmt("%+.1f",angle)+"°",x+w-10,y+23,21,TX,R);
        for(int i=-9;i<=9;i++){
            float dx=x+w*.5f+20*i;
            fill(c,dx-1,y+(i%3==0?29:37),dx+1,y+55,i==0?TX:MU);
        }
        if(!Float.isNaN(angle)){
            float marker=x+w*.5f+clamp(angle,-180,180);
            fill(c,marker-4,y+28,marker+4,y+56,RED);
        }
    }
    private void dial(Canvas c,int id,int cx,int cy,int limit){
        int ink=id==0&&cue.shift?danger():skin.accent();
        float f=id==0?rpm:motion.gauge(7,clamp(v(7)/limit,0,1),now);
        DialArt.arc(c,cx,cy,85,132,276,5,LINE);
        DialArt.arc(c,cx,cy,85,132,276*f,5,ink);
        DialArt.ticks(c,cx,cy,78,132,276,40,5,10,ink);
        DialArt.label(c,fmt("%.0f",v(id)),cx,cy+17,id==7?68:54,id==0&&cue.shift?danger():TX,131);
        bold(c,Telemetry.UNITS[id],cx,cy+47,17,ink,C);
    }
    private int readingColor(int id,float value,int normal){
        int level=Tiles.level(id,value);
        return level==2?danger():level==1?0xffffc76b:normal;
    }
    final Tiles.TyreView tyresView=new Tiles.TyreView(12);
    private void field(Canvas c,Box b,int id,int slot){
        int x=b.x,y=b.y,w=b.w,h=b.h,cx=b.cx(),a=skin.accent();
        int text=TX,title=MU,bg=0xff12212d;
        boolean tyres=!media&&skin.layout==FormulaLayout.WILLIAMS;
        switch(skin.layout){
            case MERCEDES:case ASTON:
                bg=0xff0b2425;title=a;break;
            case RED_BULL:case RACING_BULLS:case WILLIAMS:
                bg=0xff102043;title=a;break;
            case HAAS:
                bg=skin.panel();text=DARK;title=0xff384451;break;
            case CADILLAC:
                bg=0xff1b1915;title=a;break;
            case MCLAREN:case AUDI:
                bg=0xff1b1e22;break;
            case ALPINE:
                bg=0xff171e37;title=skin.panel();break;
            default:break;
        }
        round(c,x,y,x+w,y+h,tyres?14:3,bg);
        if(tyres)outline(c,x,y,x+w,y+h,14,2,0xff2e64b3);
        if(skin.layout==FormulaLayout.AUDI)fill(c,x,y,x+4,y+h,a);
        if(id==Tiles.TIRES){tyreGroup(c,cx,y,w,h,title,text,tyresView.heat(slot,id,s));return;}
        id=tyresView.signal(slot,id,s);
        float value=Tiles.value(id,s,st);
        int ink=readingColor(id,value,text);
        String unit=Tiles.unit(id);
        String number=Tiles.text(id,value);
        String label=id==9?"THROTTLE":Tiles.caption(id);
        if(tyres){
            DialArt.label(c,label,cx,y+23,15,title,w-8);
            DialArt.label(c,number,cx,y+69,45,ink,w-10);
            DialArt.label(c,unit,cx,y+91,15,title,w-6);
        }else{
            DialArt.label(c,label,cx,y+h*.272f,media?13:15,title,w-12);
            DialArt.label(c,number+(unit.length()==0?"":" "+unit),cx,y+h*.803f,
                media?26:32,ink,w-16);
            float f=Tiles.fraction(id,value);
            if(!Float.isNaN(f)){
                int bar=id==9?GREEN:id==10?RED:ink==text?a:ink;
                fill(c,x+5,y+h-5,x+5+(w-10)*clamp(f,0,1),y+h-2,bar);
            }
        }
    }
    private void tyreGroup(Canvas c,float x,float y,float w,float h,int title,int text,boolean heat){
        bold(c,heat?"TPMS   °C":"TPMS   psi",x,y+h*.25f,13,title,C);
        for(int j=0;j<4;j++){
            int id=(heat?Telemetry.TIRE_TEMP_FL:Telemetry.TPMS_FL)+j;
            float value=v(id);
            String reading=Tiles.text(id,value);
            DialArt.label(c,reading,x+(j%2==0?-1:1)*w*.22f,
                y+h*(j<2?.57f:.9f),h*.28f,readingColor(id,value,text),w*.41f);
        }
    }
}
