package android.graphics;
import java.awt.*; import java.awt.geom.*; import java.util.*;
public class Canvas { final Graphics2D g; final Deque<Object[]> st=new ArrayDeque<>();
  public Canvas(Bitmap b){ g=b.img.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON); }
  public int save(){ st.push(new Object[]{g.getTransform(), g.getClip()}); return st.size(); }
  public void restore(){ Object[] s=st.pop(); g.setTransform((AffineTransform)s[0]); g.setClip((Shape)s[1]); }
  public void rotate(float d,float x,float y){ g.rotate(Math.toRadians(d),x,y); }
  public boolean clipOutPath(Path p){ Area a=new Area(new Rectangle(-10000,-10000,20000,20000)); a.subtract(new Area(p.p)); g.clip(a); return true; }
  public void drawArc(RectF o,float start,float sweep,boolean c,Paint p){ g.setColor(new Color(p.color,true)); g.setStroke(new BasicStroke(p.sw)); g.draw(new Arc2D.Float(o.left,o.top,o.right-o.left,o.bottom-o.top,-start,-sweep,Arc2D.OPEN)); }
}
