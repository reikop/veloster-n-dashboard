package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import com.veloster.i18n.UiText;
import static com.veloster.vehicle.EcoReadings.*;

/** JSN redesign of the ECO instruments by sung9155 (i30 PD Dashboard, MIT, see NOTICE.md).
 * The split compares fuel used moving and stationary over the same interval as the graph. */
final class EcoCluster {
    static final int DEFAULT_PRICE=1650;
    private static final int BG=0xff071017, PANEL=0xff0f1c25, EDGE=0xff253944,
        WHITE=0xffedf5f6, SOFT=0xffa6b8be, MINT=0xff50e6ad, GOLD=0xffffbc51, ICE=0xff8fdaf2;
    private static final Paint.Align L=Paint.Align.LEFT,C=Paint.Align.CENTER,R=Paint.Align.RIGHT;
    private static final int[] STEP={-100,-10,10,100};
    private static final String[] KEYS={"−100","−10","+10","+100"};
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    private final KeyPath shape=new KeyPath();
    private final float[] outline=new float[4*BARS];
    private final Frame frame=new Frame();
    private final float[] v=frame.value;
    private EcoGraphs graphs;
    void trim(){graphs=null;}
    private static final class DialStyle {
        final int ink;
        final String label;
        final Shader rim,face;
        DialStyle(String label,int ink,int edge,int shade){
            this.ink=ink;this.label=label;
            rim=new LinearGradient(0,-120,0,120,ink,edge,Shader.TileMode.CLAMP);
            face=new LinearGradient(0,-120,0,120,shade,0xff080f16,Shader.TileMode.CLAMP);
        }
    }
    private static final DialStyle NEUTRAL=new DialStyle(null,ICE,0xff358ea7,0xff192f3a),
        GREEN=new DialStyle("좋음",0xff88fbb0,0xff11cf93,0xff123c33),
        YELLOW=new DialStyle("중간",0xffffeb79,0xffebbb24,0xff393421),
        ORANGE=new DialStyle("나쁨",0xffffa76b,0xffff632a,0xff42271e);
    private Efficiency efficiency=Efficiency.NONE;
    private final Shader barFill=new LinearGradient(0,374,0,442,
        new int[]{0xffffb351,0xffbfe96a,0xff39dbac,0xff17646a},
        new float[]{0,.24f,.55f,1},Shader.TileMode.CLAMP);
    private final Shader trace=new LinearGradient(0,374,0,442,
        new int[]{0xffffcc71,0xffd3ff9a,0xff61f3c7},new float[]{0,.30f,1},Shader.TileMode.CLAMP);
    private static final int BACK=1,EDIT=2,ADJUST=3,OPEN_ENGINE=7;
    private static final int EDIT_GOAL=8,SAVE_GOAL=9,DISABLE_GOAL=10,SHOW_PERCENT=11,SHOW_RATE=12;
    private static final String[] GOAL_KEYS={"−1","−0.1","+0.1","+1"};
    private static final int[] GOAL_STEP={-10,-1,1,10};
    private boolean engine,editing,changed,settingGoal;
    private int goalTenths,draft,chartMode;
    private int price=DEFAULT_PRICE;

    void price(int value){price=value>=500 && value<=4000?value:DEFAULT_PRICE;}
    int price(){return price;}
    boolean priceChanged(){boolean save=changed;changed=false;return save;}
    private static int clampGoal(int tenths){return Math.max(10,Math.min(999,tenths));}
    void goal(int tenths){goalTenths=tenths==clampGoal(tenths)?tenths:0;}
    int goal(){return goalTenths;}
    void leave(){trim();settingGoal=editing=engine=false;efficiency=Efficiency.NONE;}
    boolean back(){
        if(editing || settingGoal){editing=settingGoal=false;return true;}
        if(!engine)return false;
        leave();return true;
    }
    private int target(float x,float y){
        if(engine)return x<=108 && y>=52 && y<=110?BACK:0;
        if(x>=6 && x<=142 && y>=145 && y<=235)return EDIT_GOAL;
        if(y>=327 && y<370 && x>=18 && x<242)return x<130?SHOW_PERCENT:SHOW_RATE;
        if(x>=554 && x<=792 && y>=409 && y<=476)return OPEN_ENGINE;
        if(x>=548 && x<=800 && y>=52){
            if(!editing && !settingGoal)return y<=176?EDIT:0;
            if(y>=188 && y<243 && x>=556 && x<788)return ADJUST+(int)((x-556)/58);
            if(y>=246 && y<=301){
                if(!settingGoal)return EDIT;
                return x<672?DISABLE_GOAL:SAVE_GOAL;
            }
        }
        return 0;
    }
    boolean tap(float x,float y,float dx,float dy){
        int key=target(x,y);
        if(key==0 || key!=target(dx,dy))return false;
        if(key==BACK)leave();
        else if(key==OPEN_ENGINE){engine=true;editing=settingGoal=false;}
        else if(key==SHOW_RATE || key==SHOW_PERCENT)chartMode=key;
        else if(key==EDIT_GOAL){
            editing=false;settingGoal=!settingGoal;
            draft=goalTenths>0?goalTenths:frame.sessionAverage>0?clampGoal(Math.round(frame.sessionAverage*10)):100;
        }
        else if(key==SAVE_GOAL || key==DISABLE_GOAL){
            goal(key==SAVE_GOAL?draft:0);
            settingGoal=false;
        }
        else if(settingGoal)draft=clampGoal(draft+GOAL_STEP[key-ADJUST]);
        else if(key==EDIT)editing=!editing;
        else{
            int next=Math.max(500,Math.min(4000,price+STEP[key-ADJUST]));
            changed=next!=price;price=next;
        }
        return true;
    }
    private static String fmt(float x,String format){
        return Float.isNaN(x)?"—":Fmt.f(format,x);
    }
    private static String won(double amount){return Fmt.f("%,d",Math.round(amount));}
    private void text(Canvas c,String s,float x,float y,float size,int ink,float max,Paint.Align align){
        pen.setColor(ink);pen.setTextSize(size);pen.setTextAlign(align);
        pen.setTypeface(size>=21 && Fonts.BOLD!=null ? Fonts.BOLD:Typeface.DEFAULT_BOLD);
        float w=pen.measureText(s);
        if(w>max)pen.setTextSize(size*max/w);
        c.drawText(s,x,y,pen);
    }
    private void line(Canvas c,float x,float y,float a,float b,float w,int ink){
        pen.setStrokeWidth(w);pen.setColor(ink);c.drawLine(x,y,a,b,pen);
    }
    private void box(Canvas c,float l,float t,float r,float b,float radius,int color,int border){
        rect.set(l,t,r,b);
        pen.setColor(color);c.drawRoundRect(rect,radius,radius,pen);
        if(border==0)return;
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(1.2f);pen.setColor(border);
        c.drawRoundRect(rect,radius,radius,pen);pen.setStyle(Paint.Style.FILL);
    }
    private void metric(Canvas c,int x,int y,String label,String value,String unit,int color){
        text(c,UiText.t(label),x,y,16,SOFT,123,C);
        text(c,value,x,y+32,29,color,116,C);
        text(c,unit,x,y+52,15,SOFT,112,C);
    }
    private void meter(Canvas c,int x,String label,float pct,int ink){
        text(c,UiText.t(label),x,257,16,SOFT,120,C);
        text(c,fmt(pct,"%.0f%%"),x,286,25,ink,116,C);
        for(int i=0;i<20;i++){
            int start=x-49+i*5;
            line(c,start,307,start+2,296,3,pct>=i*5+2.5f?ink:EDGE);
        }
    }
    private void instruments(Canvas c,Telemetry.Sample pedal){
        for(int y=145;y<=235;y+=90){
            line(c,24,y,124,y,1,EDGE);
            line(c,420,y,520,y,1,EDGE);
        }
        boolean waiting=v[SPEED]>=5 && !(frame.sessionAverage>0);
        metric(c,74,81,waiting?"평균 연비 대기":"실행 후 연비",
            waiting?"—":fmt(frame.sessionAverage,"%.1f"),"km/L",WHITE);
        int goal=settingGoal?draft:goalTenths;
        int accent=settingGoal?MINT:ICE;
        text(c,UiText.t("목표 연비"),65,170,16,accent,87,C);
        line(c,111,169,120,160,3,accent);line(c,109,171,112,169,2,accent);
        if(goal>0){
            text(c,fmt(goal/10f,"%.1f"),74,202,29,accent,116,C);
            text(c,"km/L",74,222,15,SOFT,112,C);
            float progress=frame.sessionAverage*1000/goal;
            meter(c,74,"달성률",progress,progress>=100?MINT:ICE);
        }else{
            text(c,UiText.t("설정하기"),74,206,20,WHITE,113,C);
            metric(c,74,257,"최근 2분",fmt(frame.averageRate,"%.2f"),"L/h",WHITE);
        }
        metric(c,470,81,"속도",fmt(v[SPEED],"%.0f"),"km/h",WHITE);
        metric(c,470,170,"엔진 회전수",fmt(v[RPM],"%.0f"),"RPM",WHITE);
        meter(c,470,"가속 페달",pedal.valid && pedal.ageMs<1500?pedal.value:v[PEDAL],MINT);
    }
    private String instant(){
        if(v[SPEED]<5 || Float.isNaN(v[SPEED]))return fmt(v[RATE],"%.2f");
        return v[RATE]==0?"∞":fmt(frame.kmPerLitre(),"%.1f");
    }
    // The dashboard stretches its 800 x 480 canvas to the viewport. Fit a true circle
    // inside the available square, including during the page entry sweep.
    static void alignDial(Canvas c,float aspect){
        c.translate(272,189);
        c.scale(Math.min(1,aspect),Math.min(1,1/aspect));
    }
    private static final float[] MAJOR=ticks(true),MINOR=ticks(false);
    private static float[] ticks(boolean major){
        float[] result=new float[(major?9:56)*4];
        int n=0;
        for(int i=0;i<=64;i++){
            if((i%8==0)!=major)continue;
            double a=Math.toRadians(4.5*i-144);
            float x=(float)Math.sin(a),y=-(float)Math.cos(a),r=major?96:i%2==0?101:105;
            result[n++]=110*x;result[n++]=110*y;
            result[n++]=r*x;result[n++]=r*y;
        }
        return result;
    }
    private DialStyle style(float consumption){
        efficiency=efficiency.update(consumption);
        switch(efficiency){
            case GOOD:return GREEN;
            case AVERAGE:return YELLOW;
            case POOR:return ORANGE;
            default:return NEUTRAL;
        }
    }
    private void dial(Canvas c,float fraction,DialStyle style){
        pen.setColor(0xff354f5d);c.drawCircle(0,0,127,pen);
        pen.setColor(0xff0b151d);c.drawCircle(0,0,125,pen);
        pen.setColor(EDGE);c.drawCircle(0,0,121,pen);
        pen.setShader(style.face);c.drawCircle(0,0,113,pen);pen.setShader(null);
        rect.set(-117,-117,117,117);
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(8);
        pen.setShader(style.rim);
        c.drawArc(rect,126,288,false,pen);pen.setShader(null);
        pen.setStrokeWidth(1);pen.setColor(0xff344954);c.drawCircle(0,0,90,pen);
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(0xff849fad);pen.setStrokeWidth(1.35f);c.drawLines(MINOR,pen);
        pen.setColor(WHITE);pen.setStrokeWidth(2.5f);c.drawLines(MAJOR,pen);
        if(Float.isNaN(fraction))return;
        c.save();c.rotate(288*fraction-144);
        shape.reset();shape.moveTo(0,-125);shape.lineTo(9,-92);
        shape.lineTo(0,-82);shape.lineTo(-9,-92);shape.close();
        pen.setColor(0xff061018);c.drawPath(shape.kept(),pen);
        shape.reset();shape.moveTo(0,-121);shape.lineTo(6,-92);
        shape.lineTo(0,-86);shape.lineTo(-6,-92);shape.close();
        pen.setColor(WHITE);c.drawPath(shape.kept(),pen);
        shape.reset();shape.moveTo(0,-121);shape.lineTo(6,-92);shape.lineTo(0,-86);shape.close();
        pen.setColor(0xffafd6e5);c.drawPath(shape.kept(),pen);
        c.restore();
    }
    private void gauge(Canvas c,Telemetry.Sample gear,float aspect){
        boolean moving=v[SPEED]>=5;
        float consumption=frame.relativeConsumption();
        float position=moving?consumption/2:Math.min(1,v[RATE]/2);
        DialStyle style=style(consumption);
        c.save();alignDial(c,aspect);
        dial(c,position,style);
        if(style.label!=null){
            box(c,-32,-76,32,-52,12,style.ink,0);
            text(c,UiText.t(style.label),0,-58,16,BG,52,C);
        }
        text(c,UiText.t(moving?"순간 연비":"순간 연료소모"),0,-32,17,SOFT,132,C);
        text(c,instant(),0,moving?18:25,58,WHITE,153,C);
        text(c,moving?"km/L":"L/h",0,moving?39:52,16,style.ink,90,C);
        if(moving){
            float index=frame.efficiencyPercent();
            text(c,UiText.t("효율 지수"),-25,61,14,SOFT,62,C);
            text(c,Float.isInfinite(index)?"∞":fmt(index,"%.0f%%"),32,62,18,style.ink,49,C);
        }else{
            text(c,"0",-49,70,14,ICE,28,C);
            text(c,"1",0,-64,14,ICE,28,C);
            text(c,"2+",49,70,14,ICE,28,C);
        }
        box(c,-18,74,18,107,7,0xff17333b,0xff335565);
        text(c,gear.valid && gear.ageMs<1500?Telemetry.gearLabel((int)gear.value):"—",0,99,22,MINT,29,C);
        c.restore();
    }
    private void fuelUse(Canvas c){
        String total=frame.litres<1?Fmt.f("%.0f mL",frame.litres*1000):Fmt.f("%.2f L",frame.litres);
        text(c,UiText.t("사용 연료"),565,205,16,SOFT,92,L);
        text(c,frame.started?total:"—",776,206,26,WHITE,119,R);
        text(c,UiText.t("최근 2분"),565,232,15,SOFT,96,L);
        text(c,Float.isNaN(frame.recentMl)?"—":Fmt.f("%.0f mL",frame.recentMl),776,232,17,WHITE,111,R);

        int stopped=frame.stoppedPercent;
        boolean known=stopped>=0;
        float split=565+211*(100-stopped)/100f;
        if(!known)box(c,565,243,776,252,3,EDGE,0);
        else{
            if(stopped<100)box(c,565,243,split-(stopped>0?1:0),252,3,MINT,0);
            if(stopped>0)box(c,split+(stopped<100?1:0),243,776,252,3,GOLD,0);
        }
        text(c,UiText.t("주행 중")+" "+(known?(100-stopped)+"%":"—"),565,276,15,known?MINT:SOFT,102,L);
        text(c,UiText.t("정차 중")+" "+(known?stopped+"%":"—"),776,276,15,known?GOLD:SOFT,102,R);
    }
    private void row(Canvas c,int y,String key,String value,int ink){
        text(c,UiText.t(key),565,y,16,SOFT,92,L);
        text(c,value,776,y,19,ink,117,R);
    }
    private static String goalText(int tenths){return fmt(tenths/10f,"%.1f")+" km/L";}
    private void adjustKeys(Canvas c,String[] labels){
        for(int i=0;i<4;i++){
            int x=556+58*i;
            box(c,x+2,189,x+56,241,6,0xff203741,0xff385663);
            text(c,labels[i],x+29,222,16,WHITE,49,C);
        }
    }
    private void goalKeys(Canvas c){
        text(c,UiText.t("목표 설정"),672,85,18,ICE,208,C);
        text(c,goalText(draft),672,131,34,WHITE,214,C);
        text(c,UiText.t("실행 후 연비")+"  "+fmt(frame.sessionAverage,"%.1f")+" km/L",672,166,16,SOFT,218,C);
        adjustKeys(c,GOAL_KEYS);
        box(c,558,248,670,296,6,0xff203741,0xff385663);
        text(c,UiText.t("사용 안 함"),614,279,16,SOFT,100,C);
        box(c,674,248,785,296,6,0xff143d35,0xff316558);
        text(c,UiText.t("완료"),730,279,18,MINT,100,C);
    }
    private void priceKeys(Canvas c){
        text(c,UiText.t("리터당 가격"),672,177,17,SOFT,200,C);
        adjustKeys(c,KEYS);
        box(c,558,248,785,296,6,0xff143d35,0xff316558);
        text(c,UiText.t("완료"),672,279,18,MINT,196,C);
    }
    private void cost(Canvas c){
        text(c,UiText.t("주행 연료비"),564,85,16,SOFT,98,L);
        text(c,"₩"+won(price)+"/L",755,85,15,GOLD,91,R);
        line(c,764,84,774,74,3,GOLD);line(c,762,86,765,84,2,GOLD);
        text(c,"₩",563,130,24,GOLD,28,L);
        text(c,frame.started?won(frame.litres*price):"—",598,133,43,GOLD,178,L);
        if(editing)priceKeys(c);
        else{
            text(c,(Float.isNaN(v[RATE])?"—":won(v[RATE]*price/60))+UiText.t("원 / 분"),565,159,16,WHITE,124,L);
            text(c,UiText.t("추정값"),776,159,14,SOFT,85,R);
            line(c,564,174,776,174,1,EDGE);
            fuelUse(c);
            line(c,564,290,776,290,1,EDGE);
        }
    }
    private void trip(Canvas c){
        pen.setColor(PANEL);c.drawRect(544,52,800,480,pen);
        line(c,544,52,544,480,1,EDGE);
        if(settingGoal)goalKeys(c);else cost(c);
        row(c,322,"엔진 부하",fmt(v[LOAD],"%.1f%%"),WHITE);
        row(c,359,"거리",(frame.started?Fmt.f("%.2f",frame.km):"—")+" km",WHITE);
        row(c,396,"주행 가능",fmt(v[RANGE],"%.0f")+" km",MINT);
        box(c,561,415,782,465,9,0xff153936,0xff27645a);
        line(c,578,445,585,437,2,MINT);line(c,585,437,592,442,2,MINT);line(c,592,442,601,431,2,MINT);
        text(c,UiText.t("엔진 그래프"),674,447,17,MINT,133,C);
        line(c,758,434,764,440,2,MINT);line(c,764,440,758,446,2,MINT);
    }
    private void chartTab(Canvas c,int left,String key,boolean selected){
        box(c,left,331,left+108,363,6,selected?0xff143d35:PANEL,selected?0xff316558:EDGE);
        text(c,UiText.t(key),left+54,353,16,selected?MINT:SOFT,98,C);
    }
    private void chart(Canvas c){
        line(c,24,326,521,326,1,EDGE);
        // Show flow until a comparison is possible. An explicit choice always wins.
        boolean compare=chartMode==SHOW_PERCENT || (chartMode==0 && frame.sessionAverage>0);
        chartTab(c,20,"평균 대비",compare);
        chartTab(c,132,"연료 소모",!compare);
        float scale=200;
        if(compare){
            if(frame.sessionAverage>0)
                text(c,UiText.t("최근 2분")+"  ·  100% = "+fmt(frame.sessionAverage,"%.1f")+" km/L",518,353,16,SOFT,266,R);
        }else{
            float peak=0;
            for(float bar:frame.bars)if(bar>peak)peak=bar;
            scale=2*Math.max(1,(float)Math.ceil(peak/2));
            boolean stopped=v[SPEED]<5 && !Float.isNaN(frame.averageRate);
            String rate=UiText.t(stopped?"최고 연료소모":"순간 연료소모")+" "+fmt(stopped?peak:v[RATE],"%.2f")+" L/h";
            if(!Float.isNaN(frame.averageRate))rate+="  ·  "+UiText.t("평균")+" "+fmt(frame.averageRate,"%.2f");
            text(c,rate,518,353,16,SOFT,266,R);
        }
        for(int i=0;i<=4;i++){
            float y=442-i*17;
            line(c,57,y,515,y,1,0xff1b303c);
            if(i%2==0){
                String tick=compare?(i==4?"200+":i==2?"100%":"0"):fmt(scale*i/4,"%.0f");
                text(c,tick,48,y+5,13,compare && i==2?WHITE:SOFT,44,R);
            }
            float x=57+114.5f*i;
            line(c,x,374,x,442,1,0xff1b303c);
        }
        text(c,"−120 s",57,465,13,SOFT,72,L);
        text(c,"−60",286,465,13,SOFT,62,C);
        text(c,"0 s",515,465,13,SOFT,62,R);
        if(Float.isNaN(frame.averageRate) || (compare && !(frame.sessionAverage>0))){
            text(c,UiText.t(Float.isNaN(frame.averageRate)?"수신 대기":"평균 연비 대기"),286,413,16,SOFT,240,C);
            return;
        }
        if(compare)efficiencyChart(c);else rateChart(c,scale);
    }
    private void efficiencyChart(Canvas c){
        line(c,57,408,515,408,1,SOFT);
        for(int i=0;i<BARS;i++){
            float pct=frame.efficiencyBars[i];
            if(Float.isNaN(pct))continue;
            float x=57+i*458f/(BARS-1),y=442-.34f*Math.min(200,pct);
            pen.setColor(pct>100?MINT:pct<100?ORANGE.ink:WHITE);
            c.drawRect(x-1.35f,Math.min(y,407),x+1.35f,Math.max(y,409),pen);
        }
    }
    private void rateChart(Canvas c,float scale){
        // Bar tops and the outline use the same one-second observations. Break the line across gaps.
        // Lines, not a Path: 4.2 would rasterise the whole outline again every frame.
        boolean connected=false;
        float endX=0,endY=0;
        int n=0;
        pen.setColor(WHITE);pen.setShader(barFill);
        for(int i=0;i<BARS;i++){
            float value=frame.bars[i];
            if(Float.isNaN(value)){connected=false;continue;}
            float x=57+i*458f/(BARS-1),y=442-68*value/scale;
            c.drawRect(x-1.35f,Math.min(y,440),x+1.35f,442,pen);
            if(connected){outline[n++]=endX;outline[n++]=endY;outline[n++]=x;outline[n++]=y;}
            connected=true;endX=x;endY=y;
        }
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(2.1f);
        pen.setShader(trace);c.drawLines(outline,0,n,pen);
        pen.setShader(null);pen.setStyle(Paint.Style.FILL);
        float y=442-frame.averageRate*68/scale;
        for(int x=57;x<515;x+=10)line(c,x,y,x+5,y,1,0x99ffffff);
        if(endX>510 && !Float.isNaN(v[RATE])){
            pen.setColor(0x4439dbac);c.drawCircle(endX,endY,8,pen);
            pen.setColor(WHITE);c.drawCircle(endX,endY,3.5f,pen);
        }
    }
    void draw(Canvas c,Telemetry data,Telemetry.Sample[] samples,long now,float aspect){
        if(engine){
            if(graphs==null)graphs=new EcoGraphs();
            graphs.draw(c,data,now);return;
        }
        data.ecoFrame(frame,now);
        pen.setColor(BG);c.drawRect(0,52,800,480,pen);
        gauge(c,samples[8],aspect);
        instruments(c,samples[9]);
        chart(c);
        trip(c);
    }
}
