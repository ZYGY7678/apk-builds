import java.lang.reflect.*;
import java.util.*;
import com.bustimes.app.*;
import com.bustimes.app.data.*;

public class Smoke {
    static Object call(Object o, String name, Object... args) throws Exception {
        for (Method m : o.getClass().getDeclaredMethods()) {
            if (!m.getName().equals(name) || m.getParameterTypes().length != args.length) continue;
            m.setAccessible(true);
            try { return m.invoke(o, args); } catch (InvocationTargetException e) { throw (Exception) e.getCause(); }
        }
        throw new RuntimeException("no method " + name);
    }
    static void set(Object o, String f, Object v) throws Exception { Field x = o.getClass().getDeclaredField(f); x.setAccessible(true); x.set(o, v); }
    static void dump(Scr s) {
        System.out.println("== [" + s.kind + "] " + s.title + " | " + s.sub + " | note=" + s.note);
        int n = 0;
        for (Row r : s.rows) {
            if (n++ > 8) { System.out.println("  ..." + s.rows.size() + " rows"); break; }
            System.out.println("  " + (r.kind == Row.SECTION ? "-- " : "") + (r.badge != null ? "[" + r.badge + "] " : "") + r.a + " | " + r.b + " | " + r.end + " " + (r.endSub != null ? r.endSub : "") + (r.names != null ? " chips=" + Arrays.toString(r.names) : ""));
        }
    }
    public static void main(String[] a) throws Exception {
        MainActivityHolder h = new MainActivityHolder();
        Object m = h.make();
        Card c = new Card("/mnt/user-data/uploads/1794414380096-bus.dat", "ILBS");
        Dat d = new Dat(c);
        set(m, "dat", d); set(m, "planner", new Planner(d));
        int fd = d.firstDate; set(m, "firstDay", S.civil(fd / 10000, (fd / 100) % 100, fd % 100));
        call(m, "clock");
        dump((Scr) call(m, "home"));
        List<Integer> ids = d.findStops(Places.norm("דיזנגוף"), 5);
        System.out.println("stops: " + ids);
        Scr st = (Scr) call(m, "station", ids.get(0)); dump(st);
        Scr lines = (Scr) call(m, "lines", "18"); dump(lines);
        Dat.Line l = d.findLines("18", true).get(0);
        Scr ln = (Scr) call(m, "line", l.id, -1); dump(ln);
        Dat.Pat p = d.pat(l.pats[0]);
        Scr tm = (Scr) call(m, "times", p.id, 2, 3); dump(tm);
        Scr near = (Scr) call(m, "near", 32080000, 34780000, "test"); dump(near);
        Scr sc = (Scr) call(m, "stops", "10000", 0); dump(sc);
        // journeys: Tel Aviv Dizengoff -> Jerusalem central
        List<Integer> from = d.findStops(Places.norm("דיזנגוף"), 1);
        List<Integer> to = d.findStops(Places.norm("ירושלים"), 1);
        Dat.Stop sf = d.stop(from.get(0)), sto = d.stop(to.get(0));
        Method setEnd = null;
        for (Method mm : m.getClass().getDeclaredMethods()) if (mm.getName().equals("journeys")) setEnd = mm;
        set(m, "fromSet", true); set(m, "toSet", true);
        set(m, "fromName", sf.name); set(m, "fromLat", sf.lat); set(m, "fromLon", sf.lon); set(m, "fromStop", sf.id);
        set(m, "toName", sto.name); set(m, "toLat", sto.lat); set(m, "toLon", sto.lon); set(m, "toStop", sto.id);
        long t0 = System.currentTimeMillis();
        Scr js = (Scr) call(m, "journeys"); dump(js);
        System.out.println("journeys ms=" + (System.currentTimeMillis() - t0));
        for (Row r : js.rows) if (r.obj == null && r.click != null) { r.click.run(); break; }
    }
}