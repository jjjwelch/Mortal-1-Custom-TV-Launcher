import android.graphics.Bitmap; import java.awt.*; import java.awt.image.*; import java.io.*; import javax.imageio.ImageIO;
public class Preview { public static void main(String[] a) throws Exception {
  
  


  java.lang.reflect.Field fo=Class.forName("dev.mortal1.launcher.BodyArt").getDeclaredField("ORDER"); fo.setAccessible(true); java.lang.reflect.Method m=Class.forName("dev.mortal1.launcher.BodyArt").getDeclaredMethod("render",String.class,int.class); m.setAccessible(true);
  String[] order=(String[]) fo.get(null); int S=260, cols=7, rows=(order.length+cols-1)/cols; BufferedImage sheet=new BufferedImage(cols*S, rows*(S+20), BufferedImage.TYPE_INT_RGB); Graphics2D g=sheet.createGraphics(); long t0=System.currentTimeMillis();
  for(int i=0;i<order.length;i++){ Bitmap b=(Bitmap)m.invoke(null,order[i],S-10); g.drawImage(b.img,(i%cols)*S+5,(i/cols)*(S+20)+5,null);
    g.setColor(Color.CYAN); g.drawString(order[i],(i%cols)*S+8,(i/cols)*(S+20)+S+12); }
  System.out.println("ms per body: "+(System.currentTimeMillis()-t0)/order.length);
  ImageIO.write(sheet,"png",new File("/tmp/bodies.png")); } }
