package android.graphics;
import java.awt.image.BufferedImage;
public class Bitmap {
  public enum Config { ARGB_8888 }
  public final BufferedImage img;
  Bitmap(int w,int h){ img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB); }
  public static Bitmap createBitmap(int w,int h,Config c){ return new Bitmap(w,h); }
  public void setPixels(int[] px,int off,int stride,int x,int y,int w,int h){ img.setRGB(x,y,w,h,px,off,stride); }
  public int getWidth(){return img.getWidth();} public int getHeight(){return img.getHeight();}
}
