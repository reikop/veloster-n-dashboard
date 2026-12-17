import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Draw the 800 x 428 Korean meter housing once, off the head unit.
 * Run from the repository root with java -Djava.awt.headless=true scripts/BakeTaxiFace.java
 * Coordinates include the dashboard header, as in TaxiRenderer.
 */
public final class BakeTaxiFace {
    private static final int W=800, H=428;
    private final BufferedImage image=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
    private final Graphics2D g=image.createGraphics();

    private void fill(int x,int y,int w,int h,int radius,Paint ink) {
        g.setPaint(ink);
        g.fillRoundRect(x,y,w,h,radius*2,radius*2);
    }
    private void box(int x,int y,int w,int h,int radius,int... stops) {
        if (stops.length==1) { fill(x,y,w,h,radius,new Color(stops[0])); return; }
        float[] at=new float[stops.length];
        Color[] colors=new Color[stops.length];
        for (int i=0;i<at.length;i++) {
            at[i]=i/(float)(at.length-1);
            colors[i]=new Color(stops[i]);
        }
        fill(x,y,w,h,radius,new LinearGradientPaint(x,y,x,y+h,at,colors));
    }
    private void screw(int x,int y) {
        box(x-8,y-8,16,17,8,0x030303,0x474646);
        box(x-7,y-7,14,14,7,0x080807);
        box(x-5,y-5,10,10,5,0x666663,0x27282a,0x100f0e);
        g.rotate(.38,x,y);
        box(x-4,y-1,8,2,0,0x070708);
        box(x-1,y-4,2,8,0,0x070708);
        g.rotate(-.38,x,y);
    }
    private static int tint(int rgb,float f) {
        int out=0;
        for(int i=0;i<=16;i+=8)out|=Math.min(255,Math.round((rgb>>i&255)*f))<<i;
        return out;
    }
    private void key(int x,int color) {
        // Raised black surround, separate legend window and recessed, dished cap.
        box(x-43,322,86,79,3,0x4e5050,0x232322,0x111110);
        box(x-42,324,84,76,2,0x282827,0x161619);
        box(x-39,326,78,23,2,0x050607,0x383838);
        box(x-38,327,76,21,1,0x161818,0x202122,0x131415);
        box(x-40,351,80,47,3,0x030404,0x090909,0x4f5051);
        box(x-39,352,78,45,2,0x030303);
        box(x-36,355,72,39,3,tint(color,1.13f),tint(color,.78f),tint(color,.45f));
        box(x-35,355,70,35,3,tint(color,1.24f),color,tint(color,.81f));
        box(x-32,358,64,29,2,color,tint(color,.93f),tint(color,1.04f));
        fill(x-31,358,62,1,0,new Color(255,251,239,105));
        fill(x-31,387,62,1,0,new Color(18,14,17,48));
        for (int i=-1;i<=1;i++) {
            fill(x-13,371+i*4,26,1,0,new Color(30,20,14,56));
            fill(x-13,372+i*4,26,1,0,new Color(255,253,242,86));
        }
    }

    // Separate smoked availability sign on the case lip. TaxiRenderer lights the same 4 px grid.
    private void sign() {
        box(295,56,210,61,8,0x070708,0x030303);
        box(297,56,206,58,7,0x797977,0x242427,0x141414,0x555453);
        box(299,58,202,54,6,0x353537,0x161718,0x232325);
        for (int x:new int[]{309,491}) screw(x,85);
        box(318,59,164,52,4,0x100f0e,0x554f41,0x948b76);
        box(319,60,162,50,3,0x040405);
        box(321,62,158,46,2,0x211918,0x0d0909,0x130e0e);
        for (int y=65;y<=105;y+=4) for (int x=324;x<=476;x+=4) {
            g.setColor(new Color(0x332323));
            g.fillOval(x-1,y-1,2,2);
        }
    }

    private void nameplate() {
        box(503,319,250,85,2,0x9e9682,0x686151,0x988f7a);
        box(504,320,248,83,1,0x242527,0x131417);
        box(505,365,246,1,0,0x857c6a);
        box(506,367,244,34,1,0x0b1013,0x161a1b);
        box(627,372,1,24,0,0x524f45);
    }
    private void draw() throws Exception {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(0,-52);
        // Dash recess and horizontal ribs behind the case.
        box(0,52,800,428,0,0x343437,0x111214,0x29292b);
        for(int y=58;y<480;y+=13)box(0,y,800,11,1,0x444446,0x212123,0x151617,0x080809);
        box(4,91,792,359,22,0x050607,0x161618,0x494949);
        box(7,95,786,351,19,0x050506);
        box(15,99,770,338,13,0x7d7c79,0x28282a,0x131316,0x0a0a0b);
        box(17,102,766,332,11,0x363739,0x18191a,0x292a2b);
        box(22,107,756,323,8,0x090a0b,0x292929,0x444344);
        box(23,109,754,320,7,0x232322,0x191a1b,0x1c1b1b);
        for(int x:new int[]{34,766})for(int y:new int[]{120,417})screw(x,y);
        sign();

        // Smoked glass and a fine warm metal rule around the instrument opening.
        box(44,119,712,192,5,0x080808,0x272829,0x646465);
        box(46,122,708,186,3,0x958c76,0x504b41,0xafa58d);
        box(47,123,706,184,2,0x020303);
        box(51,127,698,176,2,0x142022,0x071111,0x040a0b,0x050d0e,0x0c1314);
        fill(52,128,696,173,2,new LinearGradientPaint(106,126,652,303,
            new float[]{0,.16f,.165f,.57f,.76f,.99f},
            new Color[]{new Color(180,209,215,13),new Color(180,209,215,7),new Color(255,255,255,1),
                        new Color(255,255,255,0),new Color(179,220,220,7),new Color(165,207,215,1)}));
        for(int x:new int[]{213,599})box(x,139,1,152,0,0x1f2c2e,0x48514f,0x223030);
        box(47,319,442,85,3,0xb6ae9a,0x685f50,0xa09983);
        box(48,320,440,83,2,0x080909);
        int[] caps={0xd2cabb,0x68acbc,0xe3be69,0xdd7763,0xabb4c4};
        for(int i=0;i<caps.length;i++)key(92+88*i,caps[i]);

        nameplate();

        // Deterministic fine grain on the molded plastic, barely visible through the glass.
        Random rng=new Random(1991);
        for(int y=0;y<H;y++)for(int x=0;x<W;x++) {
            boolean glass=x>48&&x<751&&y>72&&y<254;
            int grain=(int)Math.round(rng.nextGaussian()*(glass?.78:3.2));
            int rgb=image.getRGB(x,y),out=0;
            for(int i=0;i<=16;i+=8)out|=Math.max(0,Math.min(255,(rgb>>i&255)+grain))<<i;
            image.setRGB(x,y,out);
        }

        // Use the complete Hyundai N Performance Shop artwork, including its original lettering.
        BufferedImage mark=ImageIO.read(new File("apps/dashboard/art/n-performance.png"));
        int height=24, width=Math.round(height*mark.getWidth()/(float)mark.getHeight());
        g.drawImage(mark.getScaledInstance(width,height,Image.SCALE_AREA_AVERAGING),628-width/2,330,null);
        g.dispose();
    }
    public static void main(String[] args)throws Exception {
        BakeTaxiFace plate=new BakeTaxiFace();
        plate.draw();
        ImageIO.write(plate.image,"png",new File("apps/dashboard/assets/taxi/kr.png"));
    }
}
