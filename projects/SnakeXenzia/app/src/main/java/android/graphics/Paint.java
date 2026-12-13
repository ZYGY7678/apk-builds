package android.graphics;
public class Paint { public static final int ANTI_ALIAS_FLAG=1; public enum Align{LEFT,CENTER,RIGHT}
 public Paint(int f){} public void setTypeface(Typeface t){} public void setTextSize(float s){} public void setColor(int c){} public void setTextAlign(Align a){} }