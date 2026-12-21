package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import com.veloster.i18n.UiText;

/** Apex keeps the primary instruments in one place as the driver changes the right-hand panel.
 * The dial is drawn once at head-unit resolution. Tyre readings keep the same order across three selectable views. */
final class ApexCluster {
    private static final int ICE=0xff96e6ff,WHITE=0xfff4faff,BLUE=0xff55caff,RED=0xffff3956,
        INK=0xff060b12,PLATE=0xff101d2a,EDGE=0xff2b4358,FAINT=0xff1b2b3a,MUTED=0xff9eb7ca;
    // Use the nearest RGB_565 shade of INK on both sides of the cached dial's edge.
    private static final int BACKDROP=0xff080c10;
    private static final float X=207,Y=260,START=135,SWEEP=270,MAX_RPM=8000;
    private static final String[] TABS={"코너","엔진","타이어"};
    private static final String[] CORNERS={"FL","FR","RL","RR"};
    private static final int[] TEMPS={1,2,Telemetry.INTAKE,Telemetry.AMBIENT};
    private static final String[] TEMP_NAMES={"오일","냉각수","흡기","외기온"};
    private static final float[] COS=new float[81],SIN=new float[81];
    private static final float[] DIVIDERS=new float[79*4];
    static{
        for(int i=0;i<=80;i++){
            double a=Math.toRadians(START+i*SWEEP/80);
            COS[i]=(float)Math.cos(a);SIN[i]=(float)Math.sin(a);
            if(i>0&&i<80){
                int j=(i-1)*4;
                DIVIDERS[j]=X+175*COS[i];DIVIDERS[j+1]=Y+175*SIN[i];
                DIVIDERS[j+2]=X+187*COS[i];DIVIDERS[j+3]=Y+187*SIN[i];
            }
        }
    }
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF r=new RectF();
    private final Path needle=new Path();
    /** The rpm band runs from blue at the lower left to ice at the upper right. */
    private static int bandColor(float degrees){
        double a=Math.toRadians(degrees);
        float dx=312,dy=-176,x=X+181*(float)Math.cos(a)-34,y=Y+181*(float)Math.sin(a)-284;
        return ClusterKit.mix(0xffbbf4ff,0xff008dd9,clamp((x*dx+y*dy)/(dx*dx+dy*dy)));
    }
    private Bitmap plate;
    private static final String[] TYRE_VIEWS={"측면","탑뷰","숫자"};
    private static final int VIEW_X=533,VIEW_Y=124,VIEW_W=82,VIEW_H=38;
    private int plateTarget,panel,tyreView;
    int tyreView(){return tyreView;}
    void tyreView(int index){tyreView=index>=0&&index<TYRE_VIEWS.length?index:0;}
    private long now,slideAt;
    private float tabFrom,tabX;
    private Telemetry.Sample[] q;
    private DashMotion motion;
    private Telemetry.Series lateral,longitudinal;
    private long trailAt;
    ApexCluster(){
        needle.moveTo(148,0);needle.lineTo(170,-5);needle.lineTo(189,0);needle.lineTo(170,5);needle.close();
    }
    int selected(){return panel;}
    void restore(int index){panel=index>=0&&index<TABS.length?index:0;tabFrom=tabX=panel;slideAt=-1;}
    boolean tap(float x,float y){
        if(panel==2&&y>=VIEW_Y&&y<VIEW_Y+VIEW_H&&x>=VIEW_X&&x<VIEW_X+TYRE_VIEWS.length*VIEW_W){
            tyreView=(int)((x-VIEW_X)/VIEW_W);
            return true;
        }
        if(y<63||y>111||x<415||x>=787)return false;
        int next=(int)((x-415)/124);
        if(next!=panel){tabFrom=tabX;slideAt=now;panel=next;}
        return true;
    }
    void trim(){
        plate=null;q=null;lateral=longitudinal=boost=null;motion=null;trailAt=0;
        restore(panel);
    }
    private float v(int id){
        Telemetry.Sample s=q[id];
        if(s==null||!s.valid||Float.isNaN(s.value)||Float.isInfinite(s.value))return Float.NaN;
        // Continuous streams expire quickly. Speed and TPMS may only arrive on change.
        if(s.ageMs>1000&&(id==0||id>=3&&id<=6||id>=8&&id<=13||id>=15&&id<=17))return Float.NaN;
        return Telemetry.displayValue(id,s.value);
    }
    private static float clamp(float v){return Math.max(0,Math.min(1,v));}
    private static String fmt(String f,float value){return Float.isNaN(value)?"—":Telemetry.format(f,value);}
    private static int warn(int id,float value,int normal){
        int level=Tiles.level(id,value);
        return Float.isNaN(value)?MUTED:level==2?RED:level==1?0xffffb94a:normal;
    }
    private void line(Canvas c,float x,float y,float x2,float y2,float w,int color){
        p.setStrokeWidth(w);p.setColor(color);c.drawLine(x,y,x2,y2,p);
    }
    private void box(Canvas c,float l,float t,float right,float b,float radius,int color){
        p.setColor(color);r.set(l,t,right,b);c.drawRoundRect(r,radius,radius,p);
    }
    private void dot(Canvas c,float x,float y,float radius,int color){p.setColor(color);c.drawCircle(x,y,radius,p);}
    private void arc(Canvas c,float x,float y,float radius,float start,float sweep,float width,int color){
        r.set(x-radius,y-radius,x+radius,y+radius);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setColor(color);
        c.drawArc(r,start,sweep,false,p);p.setStyle(Paint.Style.FILL);
    }
    private void text(Canvas c,String s,float x,float y,float size,int color,float max,Paint.Align align,boolean numeric){
        p.setTypeface(numeric&&Fonts.BOLD!=null?Fonts.BOLD:Typeface.DEFAULT_BOLD);
        p.setColor(color);p.setTextSize(size);p.setTextAlign(align);
        float w=p.measureText(s);
        if(w>max)p.setTextSize(size*max/w);
        c.drawText(s,x,y,p);
    }
    private void center(Canvas c,String s,float x,float y,float size,int col,float w){
        text(c,s,x,y,size,col,w,Paint.Align.CENTER,true);
    }
    private void label(Canvas c,String s,float x,float y,float w){
        text(c,UiText.t(s),x,y,13,MUTED,w,Paint.Align.LEFT,false);
    }
    private void number(Canvas c,String s,float x,float y,float size,float w,int col){
        text(c,s,x,y,size,col,w,Paint.Align.RIGHT,true);
    }
    void draw(Canvas c,Telemetry.Sample[] samples,Telemetry model,long time,int target,ShiftGuide.Cue cue,DashMotion movement){
        q=samples;now=time;motion=movement;
        p.setColor(BACKDROP);c.drawRect(0,52,800,480,p);
        dial(c,target,cue);
        tabs(c);
        if(panel==0)corner(c,model);
        else if(panel==1)engine(c,model);
        else tyres(c);
    }
    private void tabs(Canvas c){
        float f=slideAt<0?1:clamp((now-slideAt)/180f);
        tabX=panel+(tabFrom-panel)*(1-f)*(1-f)*(1-f);
        box(c,415,63,787,111,12,PLATE);
        float l=418+124*tabX;
        box(c,l,66,l+118,108,9,ICE);
        for(int i=0;i<3;i++){
            float x=477+124*i;
            int color=Math.abs(tabX-i)<.5f?INK:MUTED;
            text(c,UiText.t(TABS[i]),x+10,93,16,color,81,Paint.Align.CENTER,false);
            float a=x-36;
            if(i==0){
                arc(c,a,87,8,0,360,1.5f,color);dot(c,a+3,84,2.4f,color);
                line(c,a-10,87,a+10,87,1,color);line(c,a,77,a,97,1,color);
            }else if(i==1){
                for(int j=0;j<4;j++)line(c,a-7+4*j,94,a-5+4*j,89-j*3,2.6f,color);
            }else{
                arc(c,a,87,8,0,360,2.5f,color);arc(c,a,87,3,0,360,1.6f,color);
            }
        }
    }
    private void tick(Canvas c,int i,float from,float to,float width,int color){
        line(c,X+from*COS[i],Y+from*SIN[i],X+to*COS[i],Y+to*SIN[i],width,color);
    }
    private void buildPlate(int target){
        plate=ClusterKit.opaqueBitmap(410,428);plate.eraseColor(BACKDROP);plateTarget=target;
        Canvas c=new Canvas(plate);c.translate(0,-52);
        // Dither the baked gradient without changing the paint used on every frame.
        Paint dial=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
        dial.setShader(new RadialGradient(X,Y,199,new int[]{0xff0a131f,0xff0d1a28,0xff142c40,0xff0b1523,BACKDROP},
            new float[]{0,.53f,.76f,.94f,1},Shader.TileMode.CLAMP));
        c.drawCircle(X,Y,199,dial);
        float stop=SWEEP*target/MAX_RPM;
        arc(c,X,Y,191,START-2,SWEEP+4,1.3f,EDGE);
        arc(c,X,Y,181,START,stop,11,0xff21394c);
        arc(c,X,Y,181,START+stop,SWEEP-stop,11,0xff672036);
        arc(c,X,Y,189,START+stop,SWEEP-stop,2,RED);
        arc(c,X,Y,116,START,SWEEP,1,0xff456c83);
        arc(c,X,Y,111,START,SWEEP,4,0xff203444);
        DialArt.ticks(c,X,Y,197,START,SWEEP,160,10,7,0xff6897b7);
        DialArt.plate(c,112,397,302,445,17,0xff112535,EDGE);
        for(int i=0;i<=80;i++){
            boolean major=i%10==0,hot=i*100>=target;
            tick(c,i,major?151:i%5==0?157:163,171,major?3:1.5f,hot?RED:major?WHITE:0xff7793ad);
            if(major)center(c,Integer.toString(i/10),X+135*COS[i],Y+135*SIN[i]+8,24,hot?RED:WHITE,30);
        }
        center(c,"×1000",X,163,11,MUTED,66);
        StartupBadge.mark(c,X-48,179,40);
        text(c,"APEX",X+1,195,19,ICE,57,Paint.Align.LEFT,true);
        center(c,"km/h",X,298,17,MUTED,94);
        line(c,49,422,117,422,1.2f,EDGE);line(c,297,422,365,422,1.2f,EDGE);
        center(c,"RPM",X,457,14,MUTED,80);
    }
    private void dial(Canvas c,int target,ShiftGuide.Cue cue){
        if(plate==null||plateTarget!=target)buildPlate(target);
        c.drawBitmap(plate,0,52,null);
        float rpm=v(0),f=motion.gauge(0,clamp(rpm/MAX_RPM),now);
        if(!Float.isNaN(f)){
            float stop=SWEEP*target/MAX_RPM,sweep=SWEEP*f;
            float end=Math.min(stop,sweep);
            for(float a=0;a<end;a+=6){
                float from=Math.max(0,a-.3f);
                DialArt.sweep(c,X,Y,181,START+from,Math.min(end,a+6)-from,11,bandColor(START+a+3));
            }
            if(sweep>stop)DialArt.sweep(c,X,Y,181,START+stop,sweep-stop,11,RED);
        }
        p.setStrokeWidth(1.6f);p.setColor(INK);c.drawLines(DIVIDERS,0,DIVIDERS.length,p);
        if(!Float.isNaN(f)){
            c.save();c.rotate(START+SWEEP*f,X,Y);c.translate(X,Y);
            p.setColor(rpm>=target?RED:WHITE);c.drawPath(needle,p);
            line(c,174,0,188,0,2.5f,RED);c.restore();
        }
        center(c,fmt("%.0f",v(7)),X,278,100,WHITE,213);
        int gearColor=cue.shift?RED:ICE;
        DialArt.plate(c,143,310,271,369,17,gearColor,0);
        for(int side=-1;side<=1;side+=2)for(int k=0;k<2;k++){
            float x=X+side*(70+k*7);line(c,x,340,x+side*5,321,4,gearColor);
        }
        text(c,"GEAR",168,345,13,INK,37,Paint.Align.LEFT,true);
        center(c,fmt("%.0f",v(8)),228,356,46,INK,40);
        for(int i=0;i<15;i++){
            float x=X-98+i*14;
            int col=i>=cue.leds?EDGE:i<9?BLUE:i<12?0xffffcb58:RED;
            box(c,x-5,379,x+5,389,2,col);
        }
        center(c,fmt("%.0f",rpm),X,436,46,cue.shift?RED:WHITE,166);
    }
    private void corner(Canvas c,Telemetry model){
        box(c,415,121,787,355,14,PLATE);
        float cx=526,cy=238,rad=89;
        DialArt.lens(c,cx,cy,rad+2);
        DialArt.ticks(c,cx,cy,rad,0,354,59,5,9,0xff72879b);
        for(int j=0;j<4;j++)arc(c,cx,cy,rad+4,45+j*90+4,82,3,j==1?0xff56e2c9:j==3?RED:BLUE);
        for(int i=1;i<=4;i++)arc(c,cx,cy,rad*i/4,0,360,1.2f,i==4?0xff46617a:EDGE);
        line(c,cx-rad-5,cy,cx+rad+5,cy,1.2f,0xff47647b);
        line(c,cx,cy-rad-5,cx,cy+rad+5,1.2f,0xff47647b);
        center(c,"1.0 G",cx,141,12,MUTED,70);
        center(c,"0.5",cx+35,cy-34,11,MUTED,32);
        text(c,UiText.t("2초 궤적"),cx,346,12,MUTED,108,Paint.Align.CENTER,false);
        float lat=v(11),lon=v(12);
        if(!Float.isNaN(lat)&&!Float.isNaN(lon)){
            // Both axes share the timestamp of a G frame. Never connect across a dropped packet.
            if(lateral==null||now-trailAt>=100||now<trailAt){
                lateral=model.history(11,now,2000);longitudinal=model.history(12,now,2000);trailAt=now;
            }
            float px=Float.NaN,py=0;long previous=0;
            for(int i=0,j=0;i<lateral.size()&&j<longitudinal.size();){
                long t=lateral.times[i],u=longitudinal.times[j];
                if(t!=u){if(t<u)i++;else j++;px=Float.NaN;continue;}
                if(lateral.breakBefore[i]||longitudinal.breakBefore[j]||t-previous>300)px=Float.NaN;
                if(lateral.valid[i]&&longitudinal.valid[j]&&now-t<=2000){
                    float a=lateral.values[i],b=longitudinal.values[j],k=Telemetry.pinG(a,b,1);
                    float x=cx+a*k*rad,y=cy+b*k*rad;
                    float age=clamp(1-(now-t)/2000f);
                    if(!Float.isNaN(px))line(c,px,py,x,y,2+4*age,((int)(200*age)<<24)|0x4acfff);
                    px=x;py=y;
                }else px=Float.NaN;
                previous=t;i++;j++;
            }
            float pin=Telemetry.pinG(lat,lon,1),x=cx+lat*pin*rad,y=cy+lon*pin*rad;
            line(c,cx,cy,x,y,1.5f,0xff6aa7cd);
            dot(c,x,y,14,0x4956d2ff);arc(c,x,y,10,0,360,1.6f,ICE);dot(c,x,y,5.4f,WHITE);
        }
        line(c,637,140,637,336,1,EDGE);
        cornerReading(c,148,"횡가속",lat,"G",ICE);
        cornerReading(c,216,"종가속",lon,"G",WHITE);
        cornerReading(c,284,"조향각",v(Telemetry.STEERING),"°",WHITE);
        box(c,415,365,787,468,14,PLATE);
        pedal(c,389,9,"스로틀","%",BLUE);
        pedal(c,437,10,"브레이크 압력","bar",0xffff5266);
    }
    private void cornerReading(Canvas c,int y,String name,float value,String unit,int color){
        label(c,name,655,y,119);
        number(c,fmt("°".equals(unit)?"%+.1f":"%+.2f",value),751,y+35,31,99,color);
        center(c,unit,766,y+34,16,MUTED,18);
    }
    private void pedal(Canvas c,float y,int signal,String name,String unit,int color){
        float val=v(signal),f=motion.gauge(signal,clamp(val/100),now);
        label(c,name,431,y,170);
        number(c,fmt(signal==9?"%.0f":"%.1f",val),740,y+1,22,92,WHITE);
        number(c,unit,771,y,13,26,MUTED);
        for(int i=0;i<42;i++){
            float x=433+i*8.1f;
            line(c,x,y+16,x+3,y+8,5.5f,i<Math.round(f*42)?color:EDGE);
        }
    }
    private Telemetry.Series boost;
    private long boostAt;
    private void engine(Canvas c,Telemetry model){
        DialArt.plate(c,415,121,787,255,16,PLATE,EDGE);
        box(c,568,130,780,249,9,INK);
        label(c,"부스트",431,147,136);
        number(c,fmt("%+.2f",v(Telemetry.BOOST)),539,211,39,113,ICE);
        number(c,"bar",539,236,15,74,MUTED);
        line(c,560,138,560,238,1,EDGE);
        // Last ten seconds in a fixed -1 to +2 bar range. Gaps are left blank.
        float l=577,r=769,t=148,b=222;
        for(int i=0;i<4;i++)line(c,l,t+(b-t)*i/3,r,t+(b-t)*i/3,1,i==2?0xff54718a:EDGE);
        text(c,"−10 s",l,242,12,MUTED,60,Paint.Align.LEFT,true);
        number(c,"0 s",r,242,12,56,MUTED);
        if(boost==null||now<boostAt||now-boostAt>=100){boost=model.history(Telemetry.BOOST,now,10000);boostAt=now;}
        float px=Float.NaN,py=0;
        for(int i=0;i<boost.size();i++){
            if(!boost.valid[i]||boost.times[i]<now-10000){px=Float.NaN;continue;}
            float x=r-(r-l)*(now-boost.times[i])/10000f,y=b-(b-t)*clamp((boost.values[i]+1)/3);
            if(!Float.isNaN(px)&&!boost.breakBefore[i]&&boost.times[i]-boost.times[i-1]<=350)
                line(c,px,py,x,y,2.7f,BLUE);
            px=x;py=y;
        }
        if(!Float.isNaN(px)&&!Float.isNaN(v(Telemetry.BOOST)))dot(c,px,py,4,WHITE);
        for(int i=0;i<2;i++){
            float x=415+190*i;int id=i==0?Telemetry.POWER:Telemetry.TORQUE;
            DialArt.plate(c,x,265,x+182,356,14,PLATE,EDGE);
            float f=clamp(v(id)/(i==0?350:500));
            for(int j=0;j<24;j++){
                float x0=x+15+j*6.4f;
                line(c,x0,351,x0+2,344,4,j/24f<f?ICE:EDGE);
            }
            label(c,Telemetry.LABELS[id],x+16,290,153);
            text(c,fmt("%.1f",v(id)),x+15,337,36,WHITE,109,Paint.Align.LEFT,true);
            number(c,Telemetry.UNITS[id],x+167,336,14,47,ICE);
        }
        box(c,415,366,787,468,14,PLATE);
        for(int i=0;i<4;i++){
            float x=462+i*93;int id=TEMPS[i];float val=v(id);
            if(i>0)line(c,x-47,380,x-47,454,1,EDGE);
            text(c,UiText.t(TEMP_NAMES[i]),x,393,13,MUTED,80,Paint.Align.CENTER,false);
            center(c,fmt("%.0f",val),x,432,31,warn(id,val,WHITE),84);
            center(c,"°C",x,454,14,ICE,68);
        }
    }
    /** The chart always reads front above rear and left to right in vehicle coordinates.
     * The side illustration has no leader lines to avoid suggesting that a wheel represents both sides. */
    private void tyres(Canvas c){
        DialArt.plate(c,415,121,787,386,18,PLATE,EDGE);
        center(c,"TPMS / psi",478,149,16,WHITE,105);
        int view=tyreView==0&&!TpmsCar.hasSide()?1:tyreView;
        for(int i=0;i<TYRE_VIEWS.length;i++){
            int x=VIEW_X+i*VIEW_W;
            box(c,x+2,VIEW_Y+2,x+VIEW_W-2,VIEW_Y+VIEW_H-2,7,i==view?ICE:INK);
            center(c,UiText.t(TYRE_VIEWS[i]),x+VIEW_W/2,149,15,i==view?INK:MUTED,VIEW_W-10);
        }
        if(view==0){
            line(c,439,313,764,313,1.2f,EDGE);
            TpmsCar.drawSide(c,601,264,212);
        }else if(view==1)TpmsCar.draw(c,601,166,214);
        for(int i=0;i<4;i++){
            boolean left=(i&1)==0,front=i<2;
            int id=Telemetry.TPMS_FL+i;float psi=v(id);
            int color=warn(id,psi,ICE);
            String speed=fmt("%.1f",v(3+i))+" km/h";
            String pressure=fmt("%.0f",psi);
            float temperature=v(Telemetry.TIRE_TEMP_FL+i);
            String heat=Float.isNaN(temperature)?null:fmt("%.0f",temperature)+"°C";
            if(view==0){
                float x=left?424:605,y=front?166:321;
                box(c,x,y,x+173,y+56,8,INK);
                dot(c,x+14,y+16,4,color);
                text(c,CORNERS[i],x+24,y+22,17,MUTED,45,Paint.Align.LEFT,true);
                if(heat!=null)center(c,heat,x+77,y+22,16,ICE,52);
                text(c,speed,x+10,y+45,14,WHITE,91,Paint.Align.LEFT,true);
                center(c,pressure,x+134,y+43,43,color,68);
            }else{
                float x=view==1?(left?479:723):(left?510:692),y=front?167:276,w=view==1?108:172;
                DialArt.plate(c,x-w/2,y,x+w/2,y+101,11,INK,EDGE);
                center(c,CORNERS[i],heat==null?x:x-25,y+20,16,MUTED,38);
                if(heat!=null)center(c,heat,x+17,y+20,16,ICE,56);
                center(c,pressure,x,y+66,view==1?45:54,color,w-8);
                center(c,speed,x,y+91,view==1?15:17,WHITE,w-10);
                if(view==1){
                    float hub=left?540:662;
                    line(c,left?522:680,y+49,hub,y+49,1.5f,color);
                    dot(c,hub,y+49,7,(color&0xffffff)|0x30000000);
                    dot(c,hub,y+49,3.5f,color);
                }else line(c,x-68,y+16,x-45,y+16,4,color);
            }
        }
        box(c,415,396,787,468,14,PLATE);
        line(c,600,406,600,458,1,EDGE);
        label(c,"배터리 전압",432,418,150);
        label(c,"배터리 SOC",619,418,150);
        text(c,fmt("%.2f",v(Telemetry.BAT_VOLTAGE))+" V",431,451,28,WHITE,154,Paint.Align.LEFT,true);
        text(c,fmt("%.0f",v(Telemetry.BAT_SOC))+" %",618,451,28,WHITE,150,Paint.Align.LEFT,true);
    }
}
