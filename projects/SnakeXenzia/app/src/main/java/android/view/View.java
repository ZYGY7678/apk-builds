package android.view;
public class View { public int W=360,H=640; public View(android.content.Context c){} public void setFocusable(boolean b){} public void setFocusableInTouchMode(boolean b){}
 public int getWidth(){return W;} public int getHeight(){return H;} public void invalidate(){} public boolean requestFocus(){return true;}
 protected void onSizeChanged(int w,int h,int ow,int oh){} protected void onDraw(android.graphics.Canvas c){}
 public boolean onKeyDown(int k,KeyEvent e){return false;} protected void onDetachedFromWindow(){} }