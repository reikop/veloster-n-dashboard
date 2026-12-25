"""Project Java2D doubles: real Canvas geometry, host font/raster approximations."""
GRAPHICS = {
'Bitmap': '''public class Bitmap {public enum Config{ARGB_8888,RGB_565,ALPHA_8}boolean recycled;
 private Config config=Config.ARGB_8888;
 public void setPixels(int[] px,int off,int stride,int x,int y,int w,int h){image.setRGB(x,y,w,h,px,off,stride);}
 public Config getConfig(){return config;}
 private Bitmap(int w,int h,Config c){
  config=c;
  image=new java.awt.image.BufferedImage(w,h,c==Config.RGB_565?java.awt.image.BufferedImage.TYPE_USHORT_565_RGB:java.awt.image.BufferedImage.TYPE_INT_ARGB);
 }
 public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap(w,h,c);}
 public static Bitmap createScaledBitmap(Bitmap b,int w,int h,boolean filter){Bitmap x=new Bitmap(w,h);java.awt.Graphics2D g=x.image.createGraphics();g.setComposite(java.awt.AlphaComposite.Src);if(filter)g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.drawImage(b.image,0,0,w,h,null);g.dispose();return x;}public void recycle(){recycled=true;}public boolean isRecycled(){return recycled;}public void eraseColor(int c){for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)image.setRGB(x,y,c);}java.awt.image.BufferedImage image;public Bitmap(int w,int h){this(w,h,Config.ARGB_8888);java.awt.Graphics2D g=image.createGraphics();g.setPaint(new java.awt.GradientPaint(0,0,new java.awt.Color(0x285c74),w,h,new java.awt.Color(0xc86757)));g.fillRect(0,0,w,h);g.setColor(java.awt.Color.WHITE);g.setFont(new java.awt.Font("Dialog",1,18));g.drawString("ARTWORK PREVIEW",16,h/2);g.dispose();}public int getWidth(){return image.getWidth();}public int getHeight(){return image.getHeight();}public void getPixels(int[] px,int off,int stride,int x,int y,int w,int h){image.getRGB(x,y,w,h,px,off,stride);}}''',
'Rect': '''public class Rect{public int left,top,right,bottom;public Rect(){}public Rect(int a,int b,int c,int d){set(a,b,c,d);}public void set(int a,int b,int c,int d){left=a;top=b;right=c;bottom=d;}}''',
'RectF': '''public class RectF {float l,t,r,b;public float left,top,right,bottom;public RectF(){}public RectF(float a,float y,float c,float d){set(a,y,c,d);}public void set(float a,float y,float c,float d){l=left=a;t=top=y;r=right=c;b=bottom=d;}public boolean contains(float x,float y){return x>=l&&x<r&&y>=t&&y<b;}public float centerX(){return (l+r)/2;}public float centerY(){return (t+b)/2;}public float width(){return r-l;}public float height(){return b-t;}}''',
'Typeface': '''public class Typeface {
 public static final int NORMAL=0,BOLD=1,ITALIC=2,BOLD_ITALIC=3;
 final int style;
 private Typeface(int style){this.style=style;}
 public static final Typeface DEFAULT=new Typeface(NORMAL),DEFAULT_BOLD=new Typeface(BOLD),MONOSPACE=new Typeface(NORMAL);
 public static Typeface create(Typeface f,int style){return style==BOLD?DEFAULT_BOLD:style==NORMAL?DEFAULT:new Typeface(style);}
}''',
'Matrix': '''public class Matrix {
 float x,y;
 public void setTranslate(float a,float b){x=a;y=b;}
}''',
'Shader': '''public class Shader {
 public enum TileMode {CLAMP}
 java.awt.Paint paint;
 // Android spaces the colours evenly when the positions array is omitted.
 static float[] positions(int count,float[] at){
  if(at!=null)return at;
  float[] result=new float[count];
  for(int i=0;i<count;i++)result[i]=(float)i/(count-1);
  return result;
 }
 static java.awt.Color[] colors(int[] argb){
  java.awt.Color[] result=new java.awt.Color[argb.length];
  for(int i=0;i<argb.length;i++)result[i]=new java.awt.Color(argb[i],true);
  return result;
 }
 public void setLocalMatrix(Matrix m){}
}''',
'BitmapShader': '''public class BitmapShader extends Shader {
 public BitmapShader(Bitmap b,TileMode x,TileMode y){
  paint=new java.awt.TexturePaint(b.image,new java.awt.Rectangle(b.getWidth(),b.getHeight()));
 }
}''',
'ColorMatrixColorFilter': '''public class ColorMatrixColorFilter {
 private final float[] matrix;
 public ColorMatrixColorFilter(float[] m){matrix=m;}
 private int channel(int i,int rgb){
  float v=matrix[i]*(rgb>>16&255)+matrix[i+1]*(rgb>>8&255)+matrix[i+2]*(rgb&255)+matrix[i+3]*(rgb>>>24)+matrix[i+4];
  return Math.max(0,Math.min(255,Math.round(v)));
 }
 java.awt.Paint apply(java.awt.TexturePaint texture){
  java.awt.image.BufferedImage src=texture.getImage();
  java.awt.image.BufferedImage out=new java.awt.image.BufferedImage(src.getWidth(),src.getHeight(),java.awt.image.BufferedImage.TYPE_INT_ARGB);
  for(int y=0;y<src.getHeight();y++)for(int x=0;x<src.getWidth();x++){
   int v=src.getRGB(x,y);
   out.setRGB(x,y,channel(15,v)<<24|channel(0,v)<<16|channel(5,v)<<8|channel(10,v));
  }
  return new java.awt.TexturePaint(out,texture.getAnchorRect());
 }
}''',
'LinearGradient': '''public class LinearGradient extends Shader {
 float x0,y0,x1,y1;
 float[] stops;java.awt.Color[] shades;
 public LinearGradient(float a,float b,float c,float d,int x,int y,TileMode t){
  this(a,b,c,d,new int[]{x,y},new float[]{0,1},t);
 }
 public LinearGradient(float a,float b,float c,float d,int[] argb,float[] at,TileMode t){
  x0=a;y0=b;x1=c;y1=d;stops=positions(argb.length,at);shades=colors(argb);setLocalMatrix(new Matrix());
 }
 public void setLocalMatrix(Matrix m){
  paint=new java.awt.LinearGradientPaint(x0+m.x,y0+m.y,x1+m.x,y1+m.y,stops,shades);
 }
}''',
'RadialGradient': '''public class RadialGradient extends Shader {
 public RadialGradient(float a,float b,float r,int[] argb,float[] at,TileMode t){
  paint=new java.awt.RadialGradientPaint(a,b,r,positions(argb.length,at),colors(argb));
 }
}''',
'Paint': '''public class Paint {
 public static int ANTI_ALIAS_FLAG=1,FILTER_BITMAP_FLAG=2,DITHER_FLAG=4;int color=0xff000000;float size=12,width=1;Typeface type=Typeface.DEFAULT;Shader shader;Style style=Style.FILL;Align align=Align.LEFT;public enum Align{LEFT,CENTER,RIGHT}public void setTextAlign(Align a){align=a;}
 public enum Style{FILL,STROKE}public enum Cap{BUTT,ROUND,SQUARE}public enum Join{MITER,ROUND,BEVEL}Cap cap=Cap.BUTT;public void setStrokeCap(Cap c){cap=c;}public void setStrokeJoin(Join j){}public void setAntiAlias(boolean b){}public void setFilterBitmap(boolean b){}public void setAlpha(int a){color=(color&0xffffff)|(a<<24);}public int getColor(){return color;}public Paint(){}public Paint(int f){} public void setColor(int c){color=c;}public void setTextSize(float s){size=s;}public void setTypeface(Typeface t){type=t;}
 public ColorMatrixColorFilter filter;public void setColorFilter(ColorMatrixColorFilter f){filter=f;}
 public void setShader(Shader s){shader=s;}public void setStyle(Style s){style=s;}public void setStrokeWidth(float w){width=w;}
 java.awt.Font font(){return new java.awt.Font("Dialog",type.style,12).deriveFont(size);}
 public float ascent(){return -.8f*size;}public float descent(){return .2f*size;}
 public float measureText(String s){return (float)font().getStringBounds(s,new java.awt.font.FontRenderContext(null,true,true)).getWidth();}
 void apply(java.awt.Graphics2D g){g.setPaint(filter!=null&&shader instanceof BitmapShader?filter.apply((java.awt.TexturePaint)shader.paint):shader!=null?shader.paint:new java.awt.Color(color,true));g.setFont(font());g.setStroke(new java.awt.BasicStroke(width,cap==Cap.ROUND?1:cap==Cap.SQUARE?2:0,0));}
}''',
'Path': '''public class Path {java.awt.geom.Path2D.Float path=new java.awt.geom.Path2D.Float();public Path(){}public Path(Path src){addPath(src);}public void addPath(Path src){path.append(src.path,false);}public void reset(){path.reset();}public void moveTo(float x,float y){path.moveTo(x,y);}public void lineTo(float x,float y){path.lineTo(x,y);}public void close(){path.closePath();}public void arcTo(RectF r,float start,float sweep){path.append(new java.awt.geom.Arc2D.Float(r.l,r.t,r.r-r.l,r.b-r.t,-start,-sweep,java.awt.geom.Arc2D.OPEN),true);}public void quadTo(float a,float b,float c,float d){path.quadTo(a,b,c,d);}public void cubicTo(float a,float b,float c,float d,float e,float f){path.curveTo(a,b,c,d,e,f);}}''',
'Canvas': '''public class Canvas {
 java.awt.image.BufferedImage image;java.awt.Graphics2D g;java.util.Stack<java.awt.geom.AffineTransform> stack=new java.util.Stack<java.awt.geom.AffineTransform>();
 java.util.Stack<java.awt.Shape> clips=new java.util.Stack<java.awt.Shape>();public java.util.List<String> texts=new java.util.ArrayList<String>();
 public Canvas(Bitmap b){image=b.image;g=image.createGraphics();}
 public void drawBitmap(Bitmap b,float x,float y,Paint p){g.drawImage(b.image,(int)x,(int)y,null);}public void drawBitmap(Bitmap b,Rect s,RectF d,Paint p){g.drawImage(b.image,(int)d.l,(int)d.t,(int)d.r,(int)d.b,s==null?0:s.left,s==null?0:s.top,s==null?b.getWidth():s.right,s==null?b.getHeight():s.bottom,null);}public void drawBitmap(Bitmap b,Rect s,Rect d,Paint p){g.drawImage(b.image,d.left,d.top,d.right,d.bottom,s==null?0:s.left,s==null?0:s.top,s==null?b.getWidth():s.right,s==null?b.getHeight():s.bottom,null);}
 public Canvas(int w,int h){image=new java.awt.image.BufferedImage(w,h,java.awt.image.BufferedImage.TYPE_INT_ARGB);g=image.createGraphics();g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,java.awt.RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(java.awt.RenderingHints.KEY_FRACTIONALMETRICS,java.awt.RenderingHints.VALUE_FRACTIONALMETRICS_ON);}
 public final java.util.List<float[]> meshes=new java.util.ArrayList<float[]>();
 // Horizontal perspective rows (the deck hinge) can be projected scanline by
 // scanline. Retain the pinned bounds approximation for the curved CRT mesh.
 public void drawBitmapMesh(Bitmap b,int cols,int rows,float[] xy,int offset,int[] colors,int colorOffset,Paint p){
  int end=offset+2*((cols+1)*(rows+1)-1);
  meshes.add(java.util.Arrays.copyOfRange(xy,offset,end+2));
  int stride=2*(cols+1);
  boolean flat=true;
  for(int i=offset;i<=end;i+=stride)for(int j=1;j<=cols;j++)if(xy[i+2*j+1]!=xy[i+1])flat=false;
  if(flat){
   java.awt.Graphics2D row=(java.awt.Graphics2D)g.create();
   row.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
   java.awt.Shape clip=row.getClip();
   for(int k=0;k<rows;k++){
    int a=offset+stride*k,z=a+stride;
    float y0=xy[a+1],y1=xy[z+1];
    for(int y=Math.round(y0);y<Math.round(y1);y++){
     float f=(y+.5f-y0)/(y1-y0);
     float x=xy[a]+(xy[z]-xy[a])*f;
     float r=xy[a+2*cols]+(xy[z+2*cols]-xy[a+2*cols])*f;
     java.awt.geom.AffineTransform m=java.awt.geom.AffineTransform.getTranslateInstance(x,y0-k*(y1-y0));
     m.scale((r-x)/b.getWidth(),(y1-y0)*rows/b.getHeight());
     row.setClip(clip);row.clipRect((int)Math.floor(x),y,(int)Math.ceil(r-x)+1,1);
     row.drawImage(b.image,m,null);
    }
   }
   row.dispose();return;
  }
  g.drawImage(b.image,Math.round(xy[offset]),Math.round(xy[offset+1]),Math.round(xy[end]),Math.round(xy[end+1]),0,0,b.getWidth(),b.getHeight(),null);
 }
 public void drawBitmap(Bitmap b,Object source,RectF d,Paint p){g.drawImage(b.image,(int)d.l,(int)d.t,(int)d.r,(int)d.b,0,0,b.getWidth(),b.getHeight(),null);}public int save(){int n=stack.size()+1;stack.push(g.getTransform());clips.push(g.getClip());return n;}public void restore(){g.setTransform(stack.pop());g.setClip(clips.pop());}public void restoreToCount(int n){while(stack.size()>=n)restore();}public boolean clipRect(float a,float b,float c,float d){g.clip(new java.awt.geom.Rectangle2D.Float(a,b,c-a,d-b));return true;}public void translate(float x,float y){g.translate(x,y);}public void rotate(float d,float x,float y){g.rotate(Math.toRadians(d),x,y);}public void rotate(float d){g.rotate(Math.toRadians(d));}public void scale(float x,float y){g.scale(x,y);}
 public void drawColor(int c){g.setColor(new java.awt.Color(c,true));g.fillRect(0,0,image.getWidth(),image.getHeight());}
 public void drawText(String s,float x,float y,Paint p){texts.add(s);p.apply(g);float at=x;if(p.align==Paint.Align.CENTER)at-=p.measureText(s)/2;else if(p.align==Paint.Align.RIGHT)at-=p.measureText(s);g.drawString(s,at,y);}
 private static Paint fill(Paint p){Paint q=new Paint();q.color=p.color;return q;}private void shape(java.awt.Shape s,Paint p){
  p.apply(g);
  java.awt.Composite old=g.getComposite();
  if(p.shader!=null)g.setComposite(java.awt.AlphaComposite.SrcOver.derive((p.color>>>24)/255f));
  if(p.style==Paint.Style.FILL)g.fill(s);else g.draw(s);
  g.setComposite(old);
 }
 public int pixel(int x,int y){return image.getRGB(x,y);}
 public void drawArc(RectF r,float start,float sweep,boolean center,Paint p){shape(new java.awt.geom.Arc2D.Float(r.l,r.t,r.r-r.l,r.b-r.t,-start,-sweep,center?java.awt.geom.Arc2D.PIE:java.awt.geom.Arc2D.OPEN),p);}public void drawRoundRect(RectF r,float rx,float ry,Paint p){shape(new java.awt.geom.RoundRectangle2D.Float(r.l,r.t,r.r-r.l,r.b-r.t,rx*2,ry*2),p);}public void drawRect(float a,float b,float c,float d,Paint p){shape(new java.awt.geom.Rectangle2D.Float(a,b,c-a,d-b),p);}
 public void drawPath(Path path,Paint p){shape(path.path,p);}public void drawLine(float a,float b,float c,float d,Paint p){p.apply(g);g.draw(new java.awt.geom.Line2D.Float(a,b,c,d));}public void drawLines(float[] pts,int off,int n,Paint p){for(int i=off;i+3<off+n;i+=4)drawLine(pts[i],pts[i+1],pts[i+2],pts[i+3],p);}public void drawLines(float[] pts,Paint p){drawLines(pts,0,pts.length,p);}public void drawPoints(float[] pts,int off,int n,Paint p){for(int i=off;i+1<off+n;i+=2){float r=p.width/2;shape(new java.awt.geom.Ellipse2D.Float(pts[i]-r,pts[i+1]-r,2*r,2*r),fill(p));}}
 public void drawCircle(float a,float b,float c,Paint p){shape(new java.awt.geom.Ellipse2D.Float(a-c,b-c,2*c,2*c),p);}
 public void write(String file)throws Exception{javax.imageio.ImageIO.write(image,"png",new java.io.File(file));g.dispose();}
}''',
}
