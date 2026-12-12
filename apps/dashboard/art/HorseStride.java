import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/**
 * Offline artwork for the Korean taximeter. Run from the repository root with
 * java -Djava.awt.headless=true apps/dashboard/art/HorseStride.java
 *
 * Study for the footfall order: Eadweard Muybridge, Animal Locomotion, plate 626
 * https://www.nga.gov/artworks/167044-plate-number-626-annie-g-galloping
 * Coordinates below are hand drawn in the meter's 72 x 48 phosphor grid.
 */
public final class HorseStride {
    static final int W = 72, H = 48, SCALE = 8;
    static final int INK = 8, SHADE = 55, FAR = 159, LIGHT = 255;
    static final File ASSETS = new File("apps/dashboard/assets/taxi");

    // 16 beats per stride, starting with the leading fore hoof landing.
    // Each row describes elbow/stifle, knee/hock, fetlock and toe. The toes
    // travel together along y=45 during ground contact. Opposite legs lead
    // by a fraction of the cycle rather than mirroring the same pose.
    static final double[][] FORE = {
        {23,26, 18,34, 15,42, 13,45},
        {24,27, 21,35, 20,43, 18,45},
        {25,27, 24,35, 25,43, 23,45},
        {26,27, 27,35, 29,43, 28,45},
        {27,26, 30,34, 34,41, 33,44},
        {27,25, 31,33, 37,38, 38,41},
        {27,25, 29,33, 37,35, 40,36},
        {26,25, 25,33, 33,33, 36,32},
        {24,25, 21,33, 28,35, 31,34},
        {22,25, 17,32, 23,36, 26,36},
        {21,25, 14,30, 18,36, 21,38},
        {20,25, 12,28, 13,35, 16,38},
        {20,25, 11,28,  9,35, 10,38},
        {20,25, 12,29,  6,35,  5,38},
        {21,25, 14,30,  8,37,  5,40},
        {22,26, 16,32, 11,39,  8,43}
    };
    static final double[][] HIND = {
        {50,27, 58,31, 65,36, 68,37},
        {50,27, 58,31, 65,34, 68,34},
        {49,27, 57,30, 63,35, 66,35},
        {47,27, 55,29, 61,36, 64,37},
        {44,27, 52,29, 55,37, 58,39},
        {41,26, 49,30, 49,38, 52,40},
        {39,26, 46,31, 44,38, 46,41},
        {38,26, 43,32, 39,39, 39,42},
        {38,27, 42,34, 36,41, 34,44},
        {39,27, 43,35, 39,42, 37,45},
        {40,27, 45,35, 44,43, 42,45},
        {42,27, 48,35, 48,43, 47,45},
        {44,27, 51,34, 53,42, 52,45},
        {46,27, 54,33, 58,42, 57,45},
        {48,27, 56,32, 61,39, 62,43},
        {49,27, 57,32, 64,38, 66,40}
    };
    static final double[][] REST = {
        {26,27, 26,35, 27,42, 25,45}, {24,27, 22,35, 21,42, 19,45},
        {43,28, 47,35, 45,42, 43,45}, {45,28, 51,35, 52,42, 50,45}
    };
    // Vertical travel of the chest, croup and poll. The head follows the
    // weight shift a little later. Both feet clear the ground under the body.
    static final double[][] BODY = {
        { .6,-.7,1.8}, {1.2,-1,2.6}, {1.4,-1.4,2.8}, { .9,-1.8,2.2},
        {-.2,-2,1.2}, {-1.4,-2,0}, {-2.2,-1.8,-1.1}, {-2.3,-1,-1.6},
        {-1.9,0,-1.7}, {-1.1,1,-1.1}, {-.5,1.4,-.3}, {0,1.3,.4},
        {-.2,1,.6}, {-.5,.4,.4}, {-.6,-.2,.3}, {-.3,-.5,.9}
    };

    // Periodic Catmull-Rom keeps joint velocities continuous across the cut.
    static double sample(double[][] track, double t, int joint) {
        int i = (int) floor(t);
        double u = t - i;
        double a = track[(i+15)%16][joint], b = track[i%16][joint];
        double c = track[(i+1)%16][joint], d = track[(i+2)%16][joint];
        return b + .5*u*((c-a) + u*((2*a-5*b+4*c-d) + u*(3*(b-c)+d-a)));
    }

    final BufferedImage field = new BufferedImage(W*SCALE, H*SCALE, BufferedImage.TYPE_INT_RGB);
    final Graphics2D g = field.createGraphics();

    HorseStride() {
        g.scale(SCALE, SCALE);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    void paint(Shape s, int fill, int edge, double width) {
        if (fill >= 0) {
            g.setColor(new Color(fill,fill,fill));
            g.fill(s);
        }
        if (width > 0) {
            g.setColor(new Color(edge,edge,edge));
            g.setStroke(new BasicStroke((float)width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(s);
        }
    }

    void curve(int light, double w, double... p) {
        paint(new CubicCurve2D.Double(p[0],p[1],p[2],p[3],p[4],p[5],p[6],p[7]), -1, light, w);
    }

    void leg(int id, double t, double amp, double y) {
        boolean near = id%2 != 0, hind = id>=2;
        int edge = near ? LIGHT : FAR;
        double[] xy = REST[id].clone();
        for (int j=0; j<xy.length; j++)
            xy[j] += amp * (sample(hind ? HIND : FORE,t,j)-xy[j]);
        double x = hind ? 46 : 24;
        // Taper from the shoulder or hip to the cannon bone. The upper
        // limb has a dark centre, the far pair is recessed behind it.
        Path2D.Double limb = new Path2D.Double();
        limb.moveTo(x,y);
        limb.lineTo(xy[0],xy[1]);
        limb.lineTo(xy[2],xy[3]);
        limb.lineTo(xy[4],xy[5]);
        limb.lineTo(xy[6],xy[7]);
        paint(limb,-1,INK,3.2);
        paint(limb,-1,edge,near ? 1.85 : 1.7);
        double a=xy[0], b=xy[1], k=xy[2], h=xy[3];
        double radius = hind ? 4.4 : 2.9;
        Path2D.Double muscle = new Path2D.Double();
        muscle.moveTo(x-radius,y);
        muscle.curveTo(x-radius,y+3, a-radius,b-1, a-radius*.65,b+1);
        muscle.quadTo(a,b+3, k-.7,h+.5);
        muscle.lineTo(k+.7,h-.5);
        muscle.quadTo(a+radius,b+1, a+radius,b-1);
        muscle.quadTo(x+radius,y+2, x+radius,y);
        paint(muscle,near ? INK : SHADE,edge,1.6);
        if (near) curve(FAR,1.15, x+radius,y,x+radius,y-2,x+radius-2,y-3,x,y-3);
        paint(new Ellipse2D.Double(xy[2]-1.25,xy[3]-1.25,2.5,2.5),edge,0,0);
        double dx=xy[6]-xy[4], dy=xy[7]-xy[5];
        double len=hypot(dx,dy);
        if (len>0) paint(new Line2D.Double(xy[6],xy[7],xy[6]-1.65*dx/len,xy[7]-1.65*dy/len),-1,edge,2.9);
    }

    void pose(double t, double amp) {
        g.setColor(Color.BLACK);
        g.fillRect(0,0,W,H);
        double chest = sample(BODY,t,0)*amp, rump = sample(BODY,t,1)*amp;
        double poll = (sample(BODY,t,2)+2)*amp;
        double reach = -1.4*amp;
        double w = 2*PI*t/16;
        leg(0,t+2.7,amp,22+chest);
        leg(2,t,amp,22+rump);

        // Tail root follows the croup. Each lock lags the preceding one.
        double trail = 14*(1-amp), tip = trail+3*amp*sin(w-2);
        double bow = 1.9*amp*sin(w-.7);
        for (int i=0; i<5; i++) {
            curve(i==0 || i==3 ? LIGHT : FAR, i==2 ? 2.5 : 1.3,
                49,18+rump, 58,14+bow+i*1.3, 61-trail*.55,20+tip+i*1.25,
                69-trail*.7-abs(2-i)*1.7,15+tip+i*1.7+amp*1.6*sin(w-i*.6));
        }
        curve(FAR,1.25, 54,19+bow,58,22+tip,62-trail*.35,25+tip,66-trail*.58,22+tip);
        // A single outline joins the muzzle, arched neck, back and breast.
        Path2D.Double body = new Path2D.Double();
        body.moveTo(9+reach,8+poll);
        body.curveTo(16+reach,4+poll, 21,14+chest, 28,15.5+chest);
        body.curveTo(36,17.6+chest, 38,15.6+rump, 44,15.3+rump);
        body.curveTo(54,14+rump, 56,24+rump, 48,28+rump);
        body.curveTo(45,30+rump, 43,28+rump, 41,27+rump);
        body.curveTo(36,29.3+rump, 32,30+chest, 26,30+chest);
        body.curveTo(19,30+chest, 19,24+chest, 18,21+chest);
        body.quadTo(16,16+poll, 13+reach,14+poll);
        body.quadTo(11+reach,16.4+poll, 9+reach,16+poll);
        body.lineTo(5.9+reach,19+poll);
        body.quadTo(2.6+reach,19+poll, 3.6+reach,16+poll);
        body.lineTo(8+reach,10+poll);
        body.lineTo(8+reach,5.5+poll);
        body.lineTo(10+reach,8+poll);
        body.closePath();
        paint(body,INK,LIGHT,1.75);
        curve(LIGHT,1.4, 10+reach,8+poll,11+reach,6+poll,12+reach,6+poll,12+reach,4.6+poll);
        curve(FAR,1, 12+reach,11+poll,14+reach,12+poll,13+reach,14+poll,11+reach,15+poll);
        paint(new Ellipse2D.Double(8.6+reach,10.9+poll,2.1,2.0),LIGHT,0,0);
        paint(new Ellipse2D.Double(4.2+reach,15.8+poll,1.6,1.6),LIGHT,0,0);
        for (int i=0; i<4; i++) {
            curve(i%2==0 ? LIGHT : FAR,1.2,
                11+reach,7+poll,17,4+poll+i,21,12+chest+i,
                24+amp*(2+sin(w-i*.6))+i,10+chest+1.9*i+amp*cos(w-i*.6));
        }
        curve(SHADE,.95, 15+reach,10+poll,19,12+poll,19,17+chest,24,18+chest);
        curve(SHADE,1, 38,24+rump,39,21+rump,40,19+rump,43,18+rump);
        leg(3,t+13.6,amp,22+rump);
        leg(1,t,amp,22+chest);
    }

    // Integrate coverage over each phosphor instead of switching a whole
    // dot on and off when an outline crosses the pixel boundary.
    void tile(BufferedImage sheet, int index, double t, double amp) {
        pose(t,amp);
        for (int y=0; y<H; y++) for (int x=0; x<W; x++) {
            int sum=0;
            for (int j=0; j<SCALE; j++) for (int i=0; i<SCALE; i++)
                sum+=field.getRGB(x*SCALE+i,y*SCALE+j)&255;
            double light = pow(sum/(255.0*SCALE*SCALE),.78);
            int red=(int)(2+129*light), green=(int)(12+243*light), blue=(int)(13+225*light);
            sheet.setRGB(index%12*W+x,index/12*H+y,red<<16|green<<8|blue);
        }
    }

    public static void main(String[] args) throws Exception {
        HorseStride horse = new HorseStride();
        BufferedImage sheet = new BufferedImage(W*12,H*12,BufferedImage.TYPE_INT_RGB);
        for (int i=0; i<48; i++) horse.tile(sheet,i,i/3.0,1);
        for (int level=0; level<6; level++) for (int i=0; i<16; i++)
            horse.tile(sheet,48+level*16+i,i,level/6.0);
        horse.g.dispose();
        ImageIO.write(sheet,"png",new File(ASSETS,"stride.png"));

        // One shared glass layer lets every pose use a single texel per dot.
        BufferedImage screen = new BufferedImage(W*3,H*3,BufferedImage.TYPE_INT_ARGB);
        for (int y=0; y<H*3; y++) for (int x=0; x<W*3; x++) {
            int r = abs(x%3-1)+abs(y%3-1);
            screen.setRGB(x,y,(r==2 ? 131 : r==1 ? 12 : 0)<<24);
        }
        ImageIO.write(screen,"png",new File(ASSETS,"dots.png"));
    }
}
