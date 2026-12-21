package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/** Cold-start animation. All artwork uses the panel's native pixels so Android 4.2
 *  can reuse the antialiased path masks at 1:1. See NOTICE.md for the badges. */
public final class StartupBadge {
    private static final Shader.TileMode CLAMP=Shader.TileMode.CLAMP;
    private static final int NIGHT=0xff020509;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix lightPosition=new Matrix();
    private final Path back=base(),chrome=face(),red=insert(),script=lettering();
    private final Shader sky=new RadialGradient(400,192,439,
        new int[]{0xff254361,0xff101f30,0xff060d16,NIGHT},
        new float[]{0,.43f,.76f,1},CLAMP);
    private final Shader rim=new LinearGradient(0,123,0,269,
        new int[]{0xfff9fdff,0xff59758e,0xffdeefff,0xff405568,0xffa3bdd5},
        new float[]{0,.29f,.47f,.68f,1},CLAMP);
    private final Shader enamel=new LinearGradient(0,130,0,265,
        new int[]{0xff374254,0xff16202e,0xff070b11,0xff000205,0xff121d2b},
        new float[]{0,.44f,.48f,.61f,1},CLAMP);
    private final Shader steel=metal(126,262,6),letters=metal(302,337,.72f);
    private final Shader lacquer=new LinearGradient(0,141,0,204,
        new int[]{0xffff6454,0xffff251f,0xffb90312,0xffff2318},
        new float[]{0,.4f,.78f,1},CLAMP);
    private final Shader sheen=new LinearGradient(-56,0,56,44,
        new int[]{0x00ddf6ff,0x45cbeaff,0xe6ffffff,0x66f2ffff,0x00bce9ff},
        new float[]{0,.37f,.49f,.55f,1},CLAMP);
    private final Shader blueGlow=glow(0xff90caff),whiteGlow=glow(0xffffffff),redGlow=glow(0xffff1926);
    private static Shader glow(int c){
        return new RadialGradient(0,0,100,new int[]{c,0x50000000|(c&0xffffff),c&0xffffff},
            new float[]{0,.42f,1},CLAMP);
    }
    private static Shader metal(float top,float bottom,float tilt){
        return new LinearGradient(400,top,400+tilt,bottom,
            new int[]{0xfffcfeff,0xffb4cada,0xfff8fdff,0xffe2effd,0xff869db5,
                      0xff32465c,0xff536e87,0xffcbdbe8,0xffffffff,0xff95b1c7},
            new float[]{0,.11f,.31f,.44f,.492f,.51f,.60f,.83f,.96f,1},CLAMP);
    }
    private static float ease(float t,float from,float to){
        float u=Math.max(0,Math.min(1,(t-from)/(to-from)));
        return u*u*(3-2*u);
    }
    private void ink(Shader shader,int color,float width){
        paint.setShader(shader);
        paint.setColor(color);
        paint.setStyle(width==0?Paint.Style.FILL:Paint.Style.STROKE);
        paint.setStrokeWidth(width);
    }
    private void fill(Canvas c,Path p,Shader shader){
        ink(shader,0xffffffff,0);c.drawPath(p,paint);
    }
    private void flare(Canvas c,float x,float y,float w,float h,Shader shader,float alpha){
        if(alpha<=0)return;
        c.save();c.translate(x,y);c.scale(w*.01f,h*.01f);
        ink(shader,0xffffffff,0);paint.setAlpha(Math.round(255*alpha));
        c.drawRect(-100,-100,100,100,paint);c.restore();
    }
    private void backdrop(Canvas c,float t){
        ink(sky,0xffffffff,0);c.drawRect(0,0,800,480,paint);
        flare(c,400,120,315,152,blueGlow,.12f);
        // Paired streaks separate as the silhouette settles.
        float reach=182+127*ease(t,.02f,.52f);
        for(int side=-1;side<=1;side+=2){
            float x=400+side*reach;
            flare(c,x,215,259,47,redGlow,.19f);
            flare(c,x,215,268,2.4f,redGlow,.98f);
            flare(c,x,215,111,1,whiteGlow,.78f);
            flare(c,x-side*46,221,135,1,redGlow,.51f);
        }
        flare(c,400,377,233,13,blueGlow,.16f);
        flare(c,400,376,144,1.6f,blueGlow,.20f);
    }
    private void emblem(Canvas c){
        // Dark extrusion and polished perimeter around the black enamel.
        c.save();c.translate(0,5);
        ink(null,0xff010306,0);c.drawPath(back,paint);
        ink(null,0xff010306,4);c.drawPath(back,paint);
        ink(rim,0xff000000,1);c.drawPath(back,paint);c.restore();
        ink(rim,0xffffffff,3);c.drawPath(back,paint);
        fill(c,back,enamel);
        fill(c,red,lacquer);
        ink(null,0xffff7b67,.9f);c.drawPath(red,paint);
        fill(c,chrome,steel);
        ink(rim,0xffffffff,2.5f);c.drawPath(chrome,paint);
        ink(null,0xfff4fcff,.85f);c.drawPath(chrome,paint);
    }
    private void wordmark(Canvas c){
        c.save();c.translate(0,2);
        ink(null,0xff000308,0);c.drawPath(script,paint);c.restore();
        fill(c,script,letters);
        ink(null,0xffe1f0fc,.7f);c.drawPath(script,paint);
    }
    /** My Car uses the same metalwork as ignition. The travelling light is indeterminate.
     * The two preparation jobs run independently, and the last segment waits for a GL swap. */
    public void garage(Canvas c,long elapsed,boolean mesh,boolean scene){
        float sweep=(elapsed%1400)/1400f;
        ink(sky,0xffffffff,0);
        c.drawRect(0,0,800,480,paint);
        float wave=1-Math.abs(2*sweep-1);
        flare(c,400,172,350,210,blueGlow,.12f+.09f*wave);
        for(int side=-1;side<=1;side+=2){
            // Receding ribs of the light tunnel, mirrored about the emblem.
            for(int i=0;i<11;i++){
                float k=(i+elapsed%900/900f)/11;
                float x=400+side*(160+260*k*k);
                ink(null,0xff6ba8e6,1+3*k*k);
                paint.setAlpha(Math.round(28*4*k*(1-k)));
                c.drawLine(x,187-120*k,x,267+108*k,paint);
                c.drawLine(x,267+108*k,x+side*145,323+115*k,paint);
            }
            float x=400+side*(190+215*sweep);
            flare(c,x,220,190,12,blueGlow,.44f);
            flare(c,x,220,170,2,whiteGlow,.55f);
            flare(c,x,225,134,1.8f,redGlow,.9f);
        }
        emblem(c);
        wordmark(c);
        lightPosition.setTranslate(145+535*sweep,180);
        sheen.setLocalMatrix(lightPosition);
        fill(c,chrome,sheen);fill(c,script,sheen);
        flare(c,190+420*sweep,223,85,2,whiteGlow,.72f*wave);
        boolean ko="ko".equals(com.veloster.i18n.UiText.language());
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        paint.setTextSize(15);
        for(int i=0;i<3;i++){
            int x=400+(i-1)*152;
            boolean ready=i==0?mesh:i==1&&scene;
            boolean active=!ready&&(i<2||mesh&&scene);
            ink(null,ready?0xff85d8ff:0xff263b51,0);
            c.drawRect(x-72,392,x+72,395,paint);
            if(active){
                float dx=x-60+120*wave;
                ink(null,0xfff3fbff,0);
                c.drawRect(dx-12,392,dx+12,395,paint);
                flare(c,dx,393,52,9,blueGlow,.64f);
            }
            String name=i==0?(ko?"차량 모델":"Model"):i==1?(ko?"배경과 반사":"Environment"):(ko?"화면 준비":"Rendering");
            ink(null,ready?0xff89dbff:active?0xffeef6ff:0xff8093a6,0);
            c.drawText(name,x,422,paint);
        }
    }

    static final float REVEAL=.81f;
    void draw(Canvas c,int width,int height,float t){
        if(t>=1||width<=0||height<=0)return;
        c.save();
        // Cross through black without a full-screen saveLayer on the head unit.
        float fade=ease(t,REVEAL,1);
        if(t>=REVEAL||width*480!=height*800){
            ink(null,NIGHT,0);paint.setAlpha(Math.round(255*(1-fade)));
            c.drawRect(0,0,width,height,paint);
        }
        if(t<REVEAL){
            float ratio=Math.min(width/800f,height/480f);
            c.translate((width-800*ratio)*.5f,(height-480*ratio)*.5f);c.scale(ratio,ratio);
            backdrop(c,t);
            float enter=1-ease(t,0,.32f);
            c.save();c.translate(0,15*enter);
            emblem(c);
            float sweep=ease(t,.16f,.70f);
            if(sweep>0&&sweep<1){
                lightPosition.setTranslate(77+624*sweep,180);
                sheen.setLocalMatrix(lightPosition);
                fill(c,chrome,sheen);
            }
            float edge=1-Math.min(1,Math.abs(sweep-.33f)*8);
            flare(c,295,142,77,2,whiteGlow,edge*.87f);
            flare(c,295,142,24,21,blueGlow,edge*.60f);
            float peak=1-Math.min(1,Math.abs(sweep-.666f)*7);
            flare(c,514,126,114,3.3f,whiteGlow,peak);
            flare(c,514,126,39,33,blueGlow,peak*.68f);
            flare(c,514,126,5,10,whiteGlow,peak);
            c.restore();
            float reveal=ease(t,.08f,.38f);
            if(reveal>0){
                c.save();c.translate(0,10*(1-reveal));
                c.clipRect(213,289,213+380*reveal,351);
                wordmark(c);
                if(sweep>0&&sweep<1)fill(c,script,sheen);
                c.restore();
                flare(c,213+380*reveal,334,60,3,blueGlow,4*reveal*(1-reveal));
            }
            float shade=1-ease(t,0,.19f)+ease(t,.71f,REVEAL);
            if(shade>0){
                ink(null,NIGHT,0);paint.setAlpha(Math.round(255*shade));
                c.drawRect(0,0,800,480,paint);
            }
        }
        c.restore();
    }

    // Flat version for the floating window. Its static background is drawn only once.
    private static final class Mark {
        static final Path WHITE=face(),RED=insert(),DARK=base();
        static final Paint INK=new Paint(Paint.ANTI_ALIAS_FLAG);
    }
    public static void mark(Canvas c,float x,float y,float w){
        c.save();c.translate(x,y);c.scale(w/335,w/335);c.translate(-233,-123);
        Mark.INK.setColor(0xff607f94);c.drawPath(Mark.DARK,Mark.INK);
        Mark.INK.setColor(0xffeffaff);c.drawPath(Mark.WHITE,Mark.INK);
        Mark.INK.setColor(0xffff243b);c.drawPath(Mark.RED,Mark.INK);
        c.restore();
    }
    // Hyundai N contours in 800 x 480 design coordinates.
    private static Path base(){
        Path p=new Path();
        p.moveTo(525.77f,139.45f);
        p.lineTo(533.37f,123.0f);
        p.lineTo(453.71f,123.31f);
        p.lineTo(446.29f,139.21f);
        p.lineTo(431.52f,139.21f);
        p.lineTo(403.24f,199.89f);
        p.cubicTo(399.96f,197.75f,396.49f,194.75f,393.02f,190.9f);
        p.cubicTo(390.96f,188.63f,388.71f,185.82f,386.4f,182.88f);
        p.cubicTo(372.47f,165.57f,351.61f,139.52f,305.4f,139.52f);
        p.cubicTo(301.63f,139.52f,292.14f,140.0f,292.14f,140.0f);
        p.lineTo(233.52f,265.03f);
        p.lineTo(303.03f,265.03f);
        p.lineTo(328.32f,209.25f);
        p.cubicTo(336.84f,209.86f,344.25f,210.84f,366.51f,230.66f);
        p.cubicTo(387.92f,249.68f,399.23f,265.28f,461.49f,265.28f);
        p.cubicTo(504.18f,265.28f,509.53f,265.4f,509.53f,265.4f);
        p.lineTo(568.34f,139.52f);
        p.lineTo(525.77f,139.52f);
        p.close();return p;
    }
    private static Path insert(){
        Path p=new Path();
        p.moveTo(433.22f,141.78f);
        p.lineTo(452.56f,141.78f);
        p.cubicTo(447.63f,152.61f,433.34f,183.68f,429.08f,192.55f);
        p.cubicTo(426.59f,197.75f,422.09f,203.86f,414.61f,203.86f);
        p.cubicTo(411.75f,203.86f,408.65f,202.95f,405.49f,201.23f);
        p.lineTo(433.22f,141.78f);
        p.close();return p;
    }
    private static Path face(){
        Path p=new Path();
        p.moveTo(461.86f,261.61f);
        p.cubicTo(458.39f,261.61f,453.65f,261.42f,450.73f,261.3f);
        p.cubicTo(432.91f,260.69f,409.02f,258.55f,389.25f,242.22f);
        p.cubicTo(362.56f,220.13f,350.82f,200.68f,327.47f,199.09f);
        p.lineTo(299.56f,259.71f);
        p.lineTo(238.87f,259.71f);
        p.lineTo(293.84f,142.51f);
        p.cubicTo(297.92f,142.27f,301.75f,142.15f,305.4f,142.15f);
        p.cubicTo(358.24f,142.15f,376.97f,176.95f,391.14f,192.67f);
        p.cubicTo(399.59f,201.97f,407.68f,206.49f,414.67f,206.49f);
        p.cubicTo(421.66f,206.49f,427.44f,202.09f,431.45f,193.71f);
        p.cubicTo(436.68f,182.82f,456.63f,139.27f,456.63f,139.27f);
        p.lineTo(449.15f,139.27f);
        p.lineTo(455.35f,126.0f);
        p.lineTo(525.47f,126.0f);
        p.close();return p;
    }
    // One continuous die-cut script with reverse-wound counters in e, o, e.
    private static Path lettering(){
        Path p=new Path();
        // V and the crossbar into the first e
        p.moveTo(219.0f,308.4f);p.lineTo(220.8f,306.0f);p.lineTo(243.2f,306.0f);
        p.lineTo(237.7f,331.4f);p.quadTo(237.1f,333.5f,241.0f,333.2f);
        p.lineTo(276.2f,306.0f);p.lineTo(289.1f,306.0f);p.lineTo(267.7f,322.5f);
        p.quadTo(266.1f,323.7f,268.6f,323.7f);p.lineTo(280.5f,323.7f);
        p.quadTo(285.1f,314.5f,294.6f,314.5f);p.lineTo(317.5f,314.5f);
        p.quadTo(326.1f,314.5f,319.7f,322.8f);p.lineTo(317.2f,326.5f);p.lineTo(290.0f,326.5f);
        p.lineTo(287.9f,330.2f);p.quadTo(286.0f,333.5f,290.6f,333.5f);
        // l
        p.lineTo(324.6f,333.5f);p.quadTo(324.6f,331.1f,327.0f,328.0f);
        p.lineTo(344.8f,302.0f);p.lineTo(357.3f,302.0f);p.lineTo(338.3f,329.8f);
        p.quadTo(335.9f,333.5f,340.2f,333.5f);p.lineTo(349.7f,333.5f);
        // o
        p.quadTo(349.7f,331.4f,351.5f,328.3f);p.lineTo(357.0f,320.1f);
        p.quadTo(360.7f,314.5f,368.6f,314.5f);p.lineTo(391.3f,314.5f);
        p.quadTo(400.2f,314.5f,394.9f,322.5f);p.lineTo(388.8f,331.7f);
        p.quadTo(387.6f,333.5f,390.4f,333.5f);
        // s
        p.lineTo(419.7f,333.5f);p.quadTo(423.7f,333.5f,425.5f,330.8f);
        p.lineTo(428.3f,326.5f);p.lineTo(402.6f,326.5f);p.lineTo(406.6f,320.4f);
        p.quadTo(410.6f,314.5f,417.9f,314.5f);p.lineTo(445.4f,314.5f);
        p.lineTo(443.6f,317.3f);p.lineTo(425.2f,317.3f);p.quadTo(421.3f,317.3f,419.4f,320.1f);
        p.lineTo(417.9f,322.5f);p.quadTo(417.0f,324.0f,418.8f,324.0f);
        p.lineTo(443.6f,324.0f);p.lineTo(437.8f,332.6f);p.quadTo(437.2f,333.5f,439.0f,333.5f);
        // t
        p.lineTo(452.2f,333.5f);p.quadTo(452.2f,331.4f,453.7f,328.9f);
        p.lineTo(461.7f,317.3f);p.lineTo(454.9f,317.3f);p.lineTo(456.8f,314.5f);p.lineTo(463.5f,314.5f);
        p.lineTo(467.5f,308.7f);p.lineTo(479.7f,308.7f);p.lineTo(475.7f,314.5f);p.lineTo(488.6f,314.5f);
        p.lineTo(486.8f,317.3f);p.lineTo(473.9f,317.3f);p.lineTo(465.6f,329.8f);
        p.quadTo(463.2f,333.5f,468.4f,333.5f);p.lineTo(485.2f,333.5f);
        // e
        p.quadTo(484.9f,331.7f,487.1f,328.3f);p.lineTo(492.6f,320.1f);
        p.quadTo(496.2f,314.5f,503.9f,314.5f);p.lineTo(526.8f,314.5f);
        p.quadTo(535.7f,314.5f,529.6f,323.4f);p.lineTo(527.4f,326.5f);p.lineTo(500.2f,326.5f);
        p.lineTo(497.8f,330.2f);p.quadTo(495.6f,333.5f,500.2f,333.5f);
        // r, then the shared baseline back to the V
        p.lineTo(534.8f,333.5f);p.lineTo(547.3f,314.5f);p.lineTo(576.1f,314.5f);
        p.quadTo(585.0f,314.5f,579.8f,322.5f);p.lineTo(577.3f,326.5f);p.lineTo(565.4f,326.5f);
        p.lineTo(568.8f,321.0f);p.quadTo(571.2f,317.3f,565.7f,317.3f);
        p.lineTo(557.7f,317.3f);p.lineTo(545.2f,336.6f);p.lineTo(279.6f,336.6f);
        p.quadTo(271.6f,336.6f,276.5f,328.9f);p.lineTo(278.1f,326.5f);p.lineTo(262.1f,326.5f);
        p.lineTo(254.5f,332.6f);p.quadTo(249.6f,336.6f,242.3f,336.6f);p.lineTo(225.1f,336.6f);
        p.lineTo(230.9f,308.4f);p.close();
        p.moveTo(293.1f,323.7f);p.lineTo(306.2f,323.7f);p.lineTo(308.0f,321.0f);
        p.quadTo(310.5f,317.3f,305.9f,317.3f);p.lineTo(299.8f,317.3f);
        p.quadTo(296.4f,317.3f,294.6f,320.4f);p.lineTo(292.7f,323.1f);p.close();
        p.moveTo(364.7f,333.5f);p.lineTo(371.1f,333.5f);p.quadTo(373.8f,333.5f,375.7f,330.8f);
        p.lineTo(382.4f,320.7f);p.quadTo(384.5f,317.3f,380.0f,317.3f);p.lineTo(373.8f,317.3f);
        p.quadTo(370.8f,317.3f,368.9f,320.1f);p.lineTo(362.2f,330.2f);p.quadTo(360.1f,333.5f,364.7f,333.5f);p.close();
        p.moveTo(503.0f,323.7f);p.lineTo(516.7f,323.7f);p.lineTo(518.6f,321.0f);
        p.quadTo(521.0f,317.3f,516.1f,317.3f);p.lineTo(510.0f,317.3f);p.quadTo(506.6f,317.3f,505.1f,320.1f);
        p.lineTo(503.0f,323.1f);p.close();
        return p;
    }
}
