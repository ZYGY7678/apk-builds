package androidx.viewpager.widget;
import android.view.View; import android.view.ViewGroup;
public abstract class PagerAdapter {
  public abstract int getCount();
  public abstract boolean isViewFromObject(View v, Object o);
  public Object instantiateItem(ViewGroup c, int p) { return null; }
  public void destroyItem(ViewGroup c, int p, Object o) {}
  public CharSequence getPageTitle(int p) { return null; }
  public void notifyDataSetChanged() {}
}