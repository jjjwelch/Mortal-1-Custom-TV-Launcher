package android.graphics;
public class Paint { public static final int ANTI_ALIAS_FLAG=1; public enum Style{STROKE,FILL}
  int color; float sw=1; public Paint(int f){} public void setStyle(Style s){} public void setStrokeWidth(float w){sw=w;} public void setColor(int c){color=c;} }
