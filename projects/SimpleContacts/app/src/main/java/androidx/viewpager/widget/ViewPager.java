package androidx.viewpager.widget;
import android.content.Context; import android.view.ViewGroup;
public class ViewPager extends ViewGroup {
  public ViewPager(Context c) { super(c); }
  protected void onLayout(boolean a,int b,int c,int d,int e){}
  public interface OnPageChangeListener { void onPageScrolled(int a,float b,int c); void onPageSelected(int a); void onPageScrollStateChanged(int a); }
  public static class SimpleOnPageChangeListener implements OnPageChangeListener { public void onPageScrolled(int a,float b,int c){} public void onPageSelected(int a){} public void onPageScrollStateChanged(int a){} }
  public void setAdapter(PagerAdapter a) {}
  public void setCurrentItem(int i) {}
  public void setCurrentItem(int i, boolean s) {}
  public int getCurrentItem() { return 0; }
  public void addOnPageChangeListener(OnPageChangeListener l) {}
  public void setOffscreenPageLimit(int n) {}
}