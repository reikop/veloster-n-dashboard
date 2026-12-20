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
    private final Path shape=new Path();
    private final Frame frame=new Frame();
    private final float[] v=frame.value;
    private final EcoGraphs graphs=new EcoGraphs();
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
    private final Shader barFill=new LinearGradient(0,366,0,442,
        new int[]{0xffffb351,0xffbfe96a,0xff39dbac,0xff17646a},
        new float[]{0,.24f,.55f,1},Shader.TileMode.CLAMP);
    private final Shader trace=new LinearGradient(0,366,0,442,
        new int[]{0xffffcc71,0xffd3ff9a,0xff61f3c7},new float[]{0,.30f,1},Shader.TileMode.CLAMP);
    private static final int BACK=1,EDIT=2,ADJUST=3,OPEN_ENGINE=7;
    private boolean engine,editing,changed;
    private int price=DEFAULT_PRICE;

    void price(int value){price=value>=500 && value<=4000?value:DEFAULT_PRICE;}
    int price(){return price;}
    boolean priceChanged(){boolean save=changed;changed=false;return save;}
    void leave(){editing=engine=false;efficiency=Efficiency.NONE;}
    boolean back(){
        if(editing){editing=false;return true;}
        if(!engine)return false;
        leave();return true;
    }
    private int target(float x,float y){
        if(engine)return x<=108 && y>=52 && y<=110?BACK:0;
        if(x>=554 && x<=792 && y>=409 && y<=476)return OPEN_ENGINE;
        if(x>=548 && x<=800 && y>=52){
            if(!editing)return y<=176?EDIT:0;
            if(y>=188 && y<243 && x>=556 && x<788)return ADJUST+(int)((x-556)/58);
            return y>=246 && y<=301?EDIT:0;
        }
        return 0;
    }
    boolean tap(float x,float y,float dx,float dy){
        int key=target(x,y);
        if(key==0 || key!=target(dx,dy))return false;
        if(key==BACK)leave();
        else if(key==OPEN_ENGINE){engine=true;editing=false;}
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
    private void driving(Canvas c,Telemetry.Sample pedal){
        float pct=pedal.valid && pedal.ageMs<1500 ? pedal.value : v[PEDAL];
        text(c,UiText.t("가속 페달"),74,224,16,SOFT,116,C);
        text(c,fmt(pct,"%.0f%%"),74,253,24,WHITE,110,C);
        for(int i=0;i<18;i++){
            int x=30+i*5;
            line(c,x,274,x+2,263,3,pct*.18f>=i+.5f?MINT:EDGE);
        }
        text(c,fmt(v[SPEED],"%.0f"),470,142,29,WHITE,110,C);
        text(c,"km/h",470,164,15,SOFT,100,C);
        text(c,fmt(v[RPM],"%.0f"),470,246,27,WHITE,110,C);
        text(c,"RPM",470,268,15,SOFT,100,C);
        line(c,26,189,122,189,1,EDGE);
        line(c,422,189,518,189,1,EDGE);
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
        pen.setColor(0xff061018);c.drawPath(shape,pen);
        shape.reset();shape.moveTo(0,-121);shape.lineTo(6,-92);
        shape.lineTo(0,-86);shape.lineTo(-6,-92);shape.close();
        pen.setColor(WHITE);c.drawPath(shape,pen);
        shape.reset();shape.moveTo(0,-121);shape.lineTo(6,-92);shape.lineTo(0,-86);shape.close();
        pen.setColor(0xffafd6e5);c.drawPath(shape,pen);
        c.restore();
    }
    private void gauge(Canvas c,Telemetry.Sample gear,float aspect){
        boolean moving=v[SPEED]>=5,comparison=moving && frame.sessionAverage>0;
        float consumption=frame.relativeConsumption();
        float position=moving?consumption/2:Math.min(1,v[RATE]/2);
        DialStyle style=style(consumption);
        if(moving&&!comparison){
            text(c,UiText.t("평균 연비 대기"),74,143,15,SOFT,126,C);
        }else{
            text(c,UiText.t(moving?"실행 후 연비":"최근 2분"),74,126,16,SOFT,120,C);
            text(c,moving?fmt(frame.sessionAverage,"%.1f")+" km/L":fmt(frame.averageRate,"%.2f")+" L/h",74,160,21,WHITE,122,C);
        }
        c.save();alignDial(c,aspect);
        dial(c,position,style);
        if(style.label!=null){
            box(c,-32,-76,32,-52,12,style.ink,0);
            text(c,UiText.t(style.label),0,-58,16,BG,52,C);
        }
        text(c,UiText.t(moving?"순간 연비":"순간 연료소모"),0,-30,17,SOFT,132,C);
        text(c,instant(),0,25,58,WHITE,153,C);
        text(c,moving?"km/L":"L/h",0,52,17,style.ink,90,C);
        if(!moving){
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
    private void priceKeys(Canvas c){
        text(c,UiText.t("리터당 가격"),672,177,17,SOFT,200,C);
        for(int i=0;i<4;i++){
            int x=556+58*i;
            box(c,x+2,189,x+56,241,6,0xff203741,0xff385663);
            text(c,KEYS[i],x+29,222,16,WHITE,49,C);
        }
        box(c,558,248,785,296,6,0xff143d35,0xff316558);
        text(c,UiText.t("완료"),672,279,18,MINT,196,C);
    }
    private void trip(Canvas c){
        pen.setColor(PANEL);c.drawRect(544,52,800,480,pen);
        line(c,544,52,544,480,1,EDGE);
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
        if(v[SPEED]>=5)row(c,322,"엔진 부하",fmt(v[LOAD],"%.1f%%"),WHITE);
        else row(c,322,"실행 후 연비",fmt(frame.sessionAverage,"%.1f")+" km/L",WHITE);
        row(c,359,"거리",(frame.started?Fmt.f("%.2f",frame.km):"—")+" km",WHITE);
        row(c,396,"주행 가능",fmt(v[RANGE],"%.0f")+" km",MINT);
        box(c,561,415,782,465,9,0xff153936,0xff27645a);
        line(c,578,445,585,437,2,MINT);line(c,585,437,592,442,2,MINT);line(c,592,442,601,431,2,MINT);
        text(c,UiText.t("엔진 그래프"),674,447,17,MINT,133,C);
        line(c,758,434,764,440,2,MINT);line(c,764,440,758,446,2,MINT);
    }
    private void chart(Canvas c){
        line(c,24,326,521,326,1,EDGE);
        float peak=0;
        for(float bar:frame.bars)if(bar>peak)peak=bar;
        boolean showPeak=v[SPEED]<5 && !Float.isNaN(frame.averageRate);
        text(c,showPeak?UiText.t("최고 연료소모"):UiText.t("순간 연료소모"),25,352,16,WHITE,112,L);
        text(c,fmt(showPeak?peak:v[RATE],"%.2f")+" L/h",148,353,21,MINT,119,L);
        if(!Float.isNaN(frame.averageRate)){
            text(c,UiText.t("최근 2분")+"  ·  "+UiText.t("평균")+" "+fmt(frame.averageRate,"%.2f")+" L/h",518,352,16,SOFT,242,R);
        }
        float scale=2*Math.max(1,(float)Math.ceil(peak/2));
        for(int i=0;i<=4;i++){
            float y=442-i*19;
            line(c,57,y,515,y,1,0xff1b303c);
            if(i%2==0)text(c,fmt(scale*i/4,"%.0f"),46,y+5,13,SOFT,39,R);
        }
        for(int i=0;i<=4;i++){
            float x=57+114.5f*i;
            line(c,x,366,x,442,1,0xff1b303c);
        }
        text(c,"−120 s",57,465,13,SOFT,72,L);
        text(c,"−60",286,465,13,SOFT,62,C);
        text(c,"0 s",515,465,13,SOFT,62,R);
        if(Float.isNaN(frame.averageRate)){
            text(c,UiText.t("수신 대기"),286,411,16,SOFT,240,C);
            return;
        }
        // Bar tops and the outline use the same one-second observations. Break the path across gaps.
        boolean connected=false;
        float endX=0,endY=0;
        shape.reset();
        pen.setColor(WHITE);pen.setShader(barFill);
        for(int i=0;i<BARS;i++){
            float value=frame.bars[i];
            if(Float.isNaN(value)){connected=false;continue;}
            float x=57+i*458f/(BARS-1),y=442-76*value/scale;
            c.drawRect(x-1.35f,Math.min(y,440),x+1.35f,442,pen);
            if(connected)shape.lineTo(x,y);else shape.moveTo(x,y);
            connected=true;endX=x;endY=y;
        }
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(2.1f);
        pen.setShader(trace);c.drawPath(shape,pen);
        pen.setShader(null);pen.setStyle(Paint.Style.FILL);
        float y=442-frame.averageRate*76/scale;
        for(int x=57;x<515;x+=10)line(c,x,y,x+5,y,1,0x99ffffff);
        if(endX>510 && !Float.isNaN(v[RATE])){
            pen.setColor(0x4439dbac);c.drawCircle(endX,endY,8,pen);
            pen.setColor(WHITE);c.drawCircle(endX,endY,3.5f,pen);
        }
    }
    void draw(Canvas c,Telemetry data,Telemetry.Sample[] samples,long now,float aspect){
        if(engine){graphs.draw(c,data,now);return;}
        data.ecoFrame(frame,now);
        pen.setColor(BG);c.drawRect(0,52,800,480,pen);
        gauge(c,samples[8],aspect);
        driving(c,samples[9]);
        chart(c);
        trip(c);
    }
}
