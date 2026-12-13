import com.snake.xenzia.*;
import java.lang.reflect.*;
public class Smoke {
  static Object get(Object o,String f) throws Exception { Field x=o.getClass().getDeclaredField(f); x.setAccessible(true); return x.get(o); }
  static void set(Object o,String f,Object v) throws Exception { Field x=o.getClass().getDeclaredField(f); x.setAccessible(true); x.set(o,v); }
  @SuppressWarnings("unchecked")
  public static void main(String[] a) throws Exception {
    android.content.Context ctx=new android.content.Context();
    SnakeView v=new SnakeView(ctx);
    Method size=SnakeView.class.getDeclaredMethod("onSizeChanged",int.class,int.class,int.class,int.class); size.setAccessible(true);
    size.invoke(v,360,640,0,0);
    Method draw=SnakeView.class.getDeclaredMethod("onDraw",android.graphics.Canvas.class); draw.setAccessible(true);
    Method tick=SnakeView.class.getDeclaredMethod("tick"); tick.setAccessible(true);
    int RIGHT=22,LEFT=21,UP=19,DOWN=20,OK=23;
    v.onKeyDown(DOWN,null);
    int s0=(Integer)get(v,"speed"); int[] seen=new int[9];
    for(int i=0;i<8;i++){ v.onKeyDown(RIGHT,null); seen[(Integer)get(v,"speed")]++; }
    for(int i=1;i<=8;i++) if(seen[i]!=1) throw new Error("speed cycle broken "+i);
    if((Integer)get(v,"speed")!=s0) throw new Error("speed no wrap");
    set(v,"speed",1); v.onKeyDown(LEFT,null); if((Integer)get(v,"speed")!=8) throw new Error("1->8");
    v.onKeyDown(RIGHT,null); if((Integer)get(v,"speed")!=1) throw new Error("8->1");
    v.onKeyDown(DOWN,null); v.onKeyDown(DOWN,null);
    boolean s=(Boolean)get(v,"sound"); v.onKeyDown(OK,null); if((Boolean)get(v,"sound")==s) throw new Error("sound");
    v.onKeyDown(OK,null); if((Boolean)get(v,"sound")!=s) throw new Error("sound2");
    set(v,"sound",false); android.media.ToneGenerator.beeps=0;
    java.util.Random r=new java.util.Random(1);
    int[] keys={RIGHT,LEFT,UP,DOWN};
    for(int g=0;g<300;g++){
      set(v,"sel",0); set(v,"state",0); v.onKeyDown(OK,null);
      for(int t=0;t<3000 && (Integer)get(v,"state")==2;t++){
        android.os.SystemClock.t+=100;
        if(r.nextInt(4)==0) v.onKeyDown(keys[r.nextInt(4)],null); else tick.invoke(v);
        draw.invoke(v,new android.graphics.Canvas());
        java.util.ArrayList<int[]> sn=(java.util.ArrayList<int[]>)get(v,"snake");
        for(int[] c:sn) if(c[0]<0||c[0]>=12||c[1]<0||c[1]>=(Integer)get(v,"rows")) throw new Error("out of grid");
      }
      v.onKeyDown(OK,null);
    }
    if(android.media.ToneGenerator.beeps!=0) throw new Error("beeped while muted");
    int[] best=(int[])get(v,"best");
    System.out.println("top5 after 300 random games: "+java.util.Arrays.toString(best));
    for(int i=1;i<5;i++) if(best[i]>best[i-1]) throw new Error("unsorted");
    SnakeView v2=new SnakeView(ctx); System.out.println("reloaded: "+java.util.Arrays.toString((int[])get(v2,"best"))+" speed="+get(v2,"speed")+" sound="+get(v2,"sound"));
    size.invoke(v,360,640,0,0); set(v,"sound",true);
    set(v,"sel",0); set(v,"state",0); v.onKeyDown(OK,null);
    java.util.ArrayList<int[]> sn=(java.util.ArrayList<int[]>)get(v,"snake");
    int crossed=0; for(int i=0;i<30;i++){ android.os.SystemClock.t+=300; int bx=sn.get(0)[0]; tick.invoke(v); if(sn.get(0)[0]<bx) crossed++; if((Integer)get(v,"state")!=2) break; }
    System.out.println("right-edge crossings in straight run: "+crossed+" state="+get(v,"state"));
    System.out.println("SMOKE OK");
  }
}