package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import java.io.IOException;
import java.io.InputStream;

/** Formula wheel. The carbon housing and unlit lenses are static. All lenses, instruments and controls
 * are drawn in the same 800 x 480 coordinate system as the touch targets. */
final class FormulaCluster extends FormulaDisplay {
    static final int NONE=0,LOWER=1,RAISE=2,PREV=3,NEXT=4,PLAY=5,MEDIA=6,SKINS=7,CLOSE=8,PICK=10;
    private static final Shader.TileMode EDGE=Shader.TileMode.CLAMP;
    private static final Shader METAL=new LinearGradient(0,-17,0,17,
        new int[]{0xffb4bcc6,0xff485059,0xff0b0c10,0xff676971},new float[]{0,.14f,.75f,1},EDGE);
    private static final Shader GLASS=new RadialGradient(-3,-5,16,
        new int[]{0xff4a5056,0xff191f24,0xff0c1015,0xff333d44},new float[]{0,.54f,.8f,1},EDGE);
    private static final Shader[] BULBS={bulb(0xff47ff75),bulb(0xffff2438),bulb(0xff617fff),bulb(0xff70dcff)};
    private static Shader bulb(int rgb){
        int hue=rgb&0xffffff;
        return new RadialGradient(0,0,32,new int[]{0xffffffff,0xfffffff3,rgb,0xff000000|hue,
            0x82000000|hue,0x32000000|hue,hue},new float[]{0,.12f,.26f,.33f,.4f,.6f,1},EDGE);
    }
    private Bitmap wheel,logo;
    private final Bitmap[] thumbs=new Bitmap[FormulaSkin.ALL.length],marks=new Bitmap[FormulaSkin.ALL.length];
    private boolean picking,previewReady;
    boolean picking(){return picking;}
    private final Paint photo=new Paint(3);
    private int pressed;
    private long pressTime;
    FormulaCluster(){themed=true;}

    private static Bitmap read(android.content.Context context,String file){
        try{
            InputStream in=context.getAssets().open("formula/"+file);
            try{
                // Only the wheel receives baked labels. The team marks need alpha.
                if(file.endsWith(".jpg"))return decodeOpaque(in,!file.startsWith("thumb/"));
                return BitmapFactory.decodeStream(in);
            }finally{in.close();}
        }catch(IOException ex){android.util.Log.w("Formula","Unavailable wheel asset "+file,ex);return null;}
    }
    void load(android.content.Context context){
        if(wheel!=null)return;
        wheel=read(context,skin.id+".jpg");
        if(wheel!=null){
            // Bake the lenses and vinyl labels into the native-size housing, once per visit.
            Canvas plate=new Canvas(wheel);
            plate.translate(0,-52);
            hardware(plate);
        }
        if(!skin.standard())logo=read(context,"marks/"+skin.id+".png");
    }
    void open(android.content.Context context){
        if(picking)return;
        for(int i=0;i<thumbs.length;i++){
            FormulaSkin item=FormulaSkin.ALL[i];
            thumbs[i]=read(context,"thumb/"+item.id+".jpg");
            if(!item.standard())marks[i]=read(context,"marks/"+item.id+".png");
        }
        previewReady=false;
        picking=true;
    }
    boolean dismiss(){
        if(!picking)return false;
        picking=false;
        recycle(thumbs);recycle(marks);
        return true;
    }
    boolean choose(android.content.Context context,int index){
        if(!picking||index<0||index>=thumbs.length)return false;
        dismiss();
        if(skin==FormulaSkin.ALL[index])return false;
        wheel=recycle(wheel);logo=recycle(logo);
        restore(FormulaSkin.ALL[index].id);load(context);
        return true;
    }
    @Override void trim(){
        super.trim();
        dismiss();wheel=recycle(wheel);logo=recycle(logo);
        pressed=0;
    }
    void pressed(int key,long when){pressed=key;pressTime=when;}
    private static int left(int i){return 14+i%4*195;}
    private static int top(int i){return 106+i/4*121;}
    int hit(float x,float y,boolean media){
        if(picking){
            if(x>=692&&x<=790&&y>=54&&y<=102)return CLOSE;
            for(int i=0;i<thumbs.length;i++)
                if(x>=left(i)&&x<left(i)+187&&y>=top(i)&&y<top(i)+114)return PICK+i;
            return NONE;
        }
        boolean left=x<400;
        float dx=x-(left?skin.x:800-skin.x);
        if(dx*dx+(y-skin.yTop)*(y-skin.yTop)<=32*32)return left?LOWER:RAISE;
        if(dx*dx+(y-skin.yBottom)*(y-skin.yBottom)<=32*32)return left?PREV:NEXT;
        if(y>=415&&y<=471){
            if(x>=134&&x<=302)return MEDIA;
            if(x>=307&&x<=357)return PLAY;
            if(x>=362&&x<=526)return SKINS;
        }
        if(media&&x>=489&&x<=693&&y>=128&&y<=396)return MEDIA;
        return NONE;
    }

    private void mark(Canvas c,Bitmap image,float x,float y,int size){
        if(image==null)StartupBadge.mark(c,x-size*.5f,y-size*.21f,size);
        else{r.set(x-size*.5f,y-size*.5f,x+size*.5f,y+size*.5f);c.drawBitmap(image,null,r,photo);}
    }
    // Paint the actual instrument geometry at thumbnail resolution once when the grid opens.
    // Use a separate motion state so previewing another team cannot move the live needles.
    private void renderPreviews(){
        FormulaDisplay sample=new FormulaDisplay(){
            @Override protected void draw(Canvas c){skin.align(c);instruments(c);}
        };
        sample.picks.putAll(picks);
        sample.motion=new DashMotion();
        sample.cue=new ShiftGuide.Cue(0,false);
        sample.target=target;
        sample.phase=1;
        for(int i=0;i<thumbs.length;i++){
            if(thumbs[i]==null)continue;
            sample.restore(FormulaSkin.ALL[i].id);
            Canvas small=new Canvas(thumbs[i]);
            small.scale(thumbs[i].getWidth()/800f,thumbs[i].getHeight()/428f);
            small.translate(0,-52);
            sample.frame(small,s,model,st,prof,now,null);
        }
        previewReady=true;
    }
    private void gallery(Canvas c){
        if(!previewReady)renderPreviews();
        fill(c,0,52,800,480,0xff06101b);
        bold(c,t("F1 핸들 스킨"),19,86,23,TX,L);
        round(c,695,60,786,97,8,0xff20374b);
        bold(c,t("닫기"),740,85,17,TX,C);
        for(int i=0;i<thumbs.length;i++){
            FormulaSkin item=FormulaSkin.ALL[i];
            int x=left(i),y=top(i),cx=x+94;
            boolean selected=skin==item;
            round(c,x,y,x+187,y+114,9,selected?0xff22394d:0xff111f2e);
            if(thumbs[i]!=null)c.drawBitmap(thumbs[i],x+18,y+2,photo);
            mark(c,marks[i],x+26,y+97,item.standard()?27:35);
            if(selected){
                outline(c,x,y,x+187,y+114,9,2.5f,item.accent());
                dot(c,x+163,y+18,12,item.panel());
                line(c,x+157,y+18,x+161,y+22,2,item.ink());
                line(c,x+161,y+22,x+169,y+14,2,item.ink());
            }
            bold(c,item.name,cx+15,y+103,16,selected?item.accent():TX,C);
        }
    }

    @Override protected void draw(Canvas c){
        if(picking){gallery(c);return;}
        phase=motion.entering(DashboardPage.F1)?motion.phase():1;
        if(wheel!=null)c.drawBitmap(wheel,0,52,photo);
        else{fill(c,0,52,800,480,0xff121c26);hardware(c);}
        lights(c);
        controls(c);
        c.save();
        skin.align(c);
        instruments(c);
        if(media)player(c);
        c.restore();
        audio(c);
        if(pressed!=NONE)feedback(c);
    }

    private void feedback(Canvas c){
        float t=clamp((now-pressTime)/340f,0,1);
        if(t>=1){pressed=NONE;return;}
        int white=(Math.round(240*(1-t))<<24)|0xffffff;
        if(pressed==PLAY)outline(c,307,418,357,469,9,2,white);
        else if(pressed==MEDIA)outline(c,134,418,302,469,9,2,white);
        else{
            boolean rpm=pressed==LOWER||pressed==RAISE;
            int x=pressed==LOWER||pressed==PREV?skin.x:800-skin.x;
            ring(c,x,rpm?skin.yTop:skin.yBottom,19+t*10,2.5f,white);
            if(rpm)outline(c,531,418,666,469,9,2,white);
        }
    }

    static int lampX(int i){return 128+i*38+6*(i/5);}
    private void lens(Canvas c,float radius,Shader shader){
        p.setStyle(Paint.Style.FILL);p.setColor(0xffffffff);p.setShader(shader);
        c.drawCircle(0,0,radius,p);p.setShader(null);
    }
    private void rpmSticker(Canvas c,int side){
        c.save();
        c.translate(side<0?skin.decalX:800-skin.decalX,skin.decalY);
        c.rotate(side*18);
        round(c,-19,-7,19,10,2,0x99000000);
        round(c,-19,-9,19,9,2,0xff101217);
        round(c,-18,-8,18,8,1.5f,0xfff3f1e7);
        line(c,-16,-7,16,-7,1,0xffffffff);
        // A narrow fold on the outer corner of each label.
        path.reset();path.moveTo(side*18,3);path.lineTo(side*18,8);
        path.lineTo(side*13,8);path.close();poly(c,0xffaaa99f);
        line(c,side*13,7.5f,side*17.5f,3,1,0xffffffff);
        bold(c,"RPM",0,4.5f,13,0xff111317,C);
        c.restore();
    }
    private void hardware(Canvas c){
        rpmSticker(c,-1);rpmSticker(c,1);
        round(c,102,62,698,109,22,0xff060709);
        outline(c,102,62,698,109,22,1.5f,0xff474e56);
        for(int i=0;i<15;i++){
            c.save();c.translate(lampX(i),85);
            lens(c,16.5f,METAL);
            dot(c,0,0,15,0xff070809);
            lens(c,12,GLASS);
            ring(c,0,0,11.7f,1,0x68ffffff);
            DialArt.arc(c,0,0,9,214,67,2,0x95ffffff);
            dot(c,-4,-5,1.65f,0xb0ffffff);
            c.restore();
        }
    }
    private void lights(Canvas c){
        boolean flash=cue.shift&&blink(now,390);
        for(int i=0;i<15;i++){
            // The startup test yields immediately to live RPM or an upshift indication.
            float a=0;
            if(cue.leds==0&&phase<1){
                float arrival=.035f+.063f*Math.min(i,14-i);
                a=clamp((phase-arrival)/.07f,0,1)*clamp((.86f-phase)/.23f,0,1);
            }
            if(!cue.shift&&i>=cue.leds&&a<=0)continue;
            c.save();c.translate(lampX(i),85);
            p.setStyle(Paint.Style.FILL);p.setColor(0xffffffff);
            p.setAlpha(cue.shift?(flash?255:165):i<cue.leds?255:Math.round(a*235));
            p.setShader(BULBS[cue.shift?3:i/5]);
            c.drawCircle(0,0,32,p);p.setShader(null);
            ring(c,0,0,11.7f,1,0x48ffffff);
            c.restore();
        }
    }
    private void controls(Canvas c){
        for(int side=-1;side<=1;side+=2){
            int x=side<0?skin.x:800-skin.x,a=skin.yTop,b=skin.yBottom;
            if(wheel==null){
                dot(c,x,a,24,0xff8f1926);
                dot(c,x,b,24,0xff114a8c);
            }
            line(c,x-9,a,x+9,a,3,skin.topInk);
            if(side>0)line(c,x,a-9,x,a+9,3,skin.topInk);
            line(c,x+side*8,b-8,x+side*8,b+8,2.5f,skin.lowerInk);
            path.reset();path.moveTo(x+side*6,b);
            path.lineTo(x-side*7,b-8);path.lineTo(x-side*7,b+8);path.close();
            poly(c,skin.lowerInk);
        }
    }

    private void cover(Canvas c,int x,int y,int size){
        round(c,x,y,x+size,y+size,4,0xff142738);
        if(artwork!=null&&!artwork.isRecycled()){
            float factor=size/(float)Math.max(artwork.getWidth(),artwork.getHeight());
            float dx=(size-artwork.getWidth()*factor)*.5f,dy=(size-artwork.getHeight()*factor)*.5f;
            r.set(x+dx,y+dy,x+size-dx,y+size-dy);c.drawBitmap(artwork,null,r,photo);
        }else{
            if(size>80){
                float k=size*.5f;
                DialArt.lens(c,x+k,y+k,k-1);
                for(int j=0;j<5;j++)ring(c,x+k,y+k,42+6*j,1,LINE);
                float deg=playing()?now%4000*.09f:45;
                DialArt.arc(c,x+k,y+k,66,deg,55,3,BLUE);
                DialArt.arc(c,x+k,y+k,66,deg+180,55,3,RED);
            }
            bold(c,"♪",x+size*.5f,y+size*.63f,size*.41f,BLUE,C);
        }
    }
    private boolean playing(){return music!=null&&music.playState==1;}
    private String source(){return music!=null&&!music.source.isEmpty()?music.source:t("음악");}
    private String title(){return music!=null&&!music.title.isEmpty()?music.title:t("재생 중인 곡 없음");}
    private void fit(Canvas c,String value,int x,int y,int width,int size,int color,Paint.Align align){
        if(width(value,size,Typeface.DEFAULT_BOLD)>width){
            int cut=0,hi=value.length();
            while(cut+1<hi){
                int mid=(cut+hi)/2;
                if(width(value.substring(0,mid)+"…",size,Typeface.DEFAULT_BOLD)<=width)cut=mid;
                else hi=mid;
            }
            if(cut>0&&Character.isHighSurrogate(value.charAt(cut-1)))cut--;
            value=value.substring(0,cut)+"…";
        }
        bold(c,value,x,y,size,color,align);
    }
    private void player(Canvas c){
        fill(c,486,132,487,391,LINE);
        cover(c,516,135,150);
        fit(c,title(),591,312,195,18,TX,C);
        fit(c,music==null?"":music.artist,591,335,195,14,MU,C);
        if(music!=null&&music.hasProgress()){
            fill(c,501,354,681,358,LINE);
            fill(c,501,354,501+180*music.progress(),358,BLUE);
            bold(c,MediaState.time(music.positionMs),501,381,13,TX,L);
            bold(c,MediaState.time(music.durationMs),681,381,13,MU,R);
        }
    }
    private void audio(Canvas c){
        boolean announce=music!=null&&music.notice&&!media;
        round(c,134,418,302,469,9,0xff08111a);
        outline(c,134,418,302,469,9,1,announce?skin.accent():0xff50616d);
        if(media){
            bold(c,"‹ F1",144,451,20,TX,L);
            fit(c,source(),293,449,102,14,skin.accent(),R);
        }else{
            cover(c,140,424,38);
            fit(c,announce&&!music.artist.isEmpty()?music.artist:source(),185,437,111,12,skin.accent(),L);
            fit(c,title(),185,457,111,14,TX,L);
            if(music!=null&&music.hasProgress())fill(c,185,463,185+110*music.progress(),465,skin.accent());
        }
        round(c,307,418,357,469,9,0xff142434);
        outline(c,307,418,357,469,9,1,0xff526677);
        if(playing()){
            fill(c,324,434,329,453,TX);
            fill(c,335,434,340,453,TX);
        }else{
            path.reset();path.moveTo(326,433);path.lineTo(341,444);path.lineTo(326,454);path.close();
            poly(c,TX);
        }
        round(c,362,418,526,469,9,0xff070f1a);
        outline(c,362,418,526,469,9,1.5f,skin.accent());
        mark(c,logo,387,444,skin.standard()?37:46);
        float nameSize=17*Math.min(1,92f/width(skin.name,17,Typeface.DEFAULT_BOLD));
        bold(c,skin.name,457,444+nameSize*.35f,nameSize,TX,C);
        line(c,507,441,512,446,2,skin.accent());
        line(c,512,446,517,441,2,skin.accent());
        round(c,531,418,666,469,9,0xff080e14);
        outline(c,531,418,666,469,9,1,0xff48535a);
        DialArt.label(c,t("목표 ").trim(),556,449,12,MU,37);
        bold(c,String.valueOf(target),629,451,20,TX,R);
        bold(c,"rpm",657,449,12,MU,R);
    }
}
