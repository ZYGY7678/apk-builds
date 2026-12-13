import com.bustimes.app.*;
public class MainActivityHolder {
    Object make() throws Exception {
        Object m = new MainActivity();
        java.lang.reflect.Field f = MainActivity.class.getDeclaredField("prefs"); f.setAccessible(true);
        f.set(m, new Prefs((android.content.Context) m));
        return m;
    }
}