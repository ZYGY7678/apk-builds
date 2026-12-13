import com.example.navmaps.OfflineRouter;
import com.example.navmaps.OfflineRouter.*;
import java.util.*;

public class RouterTest {
    static List<RawWay> ways = new ArrayList<RawWay>();
    static int reads = 0;

    static double r6(double v) { return Math.round(v * 1e6) / 1e6; }

    static RawWay way(String hw, String name, double[][] pts) {
        RawWay w = new RawWay();
        w.highway = hw; w.name = name;
        w.lat = new double[pts.length]; w.lon = new double[pts.length];
        for (int i = 0; i < pts.length; i++) { w.lat[i] = r6(pts[i][0]); w.lon[i] = r6(pts[i][1]); }
        ways.add(w);
        return w;
    }

    static double tileLon(int x, int z) { return x / Math.pow(2, z) * 360.0 - 180.0; }
    static double tileLat(int y, int z) {
        double n = Math.PI - 2.0 * Math.PI * y / Math.pow(2, z);
        return Math.toDegrees(Math.atan(Math.sinh(n)));
    }

    static class Src implements RoadSource {
        public int minZoom() { return 5; }
        public int maxZoom() { return 21; }
        public void readTile(int x, int y, int z, int qz, List<RawWay> out) {
            reads++;
            double minLon = tileLon(x, z), maxLon = tileLon(x + 1, z), maxLat = tileLat(y, z), minLat = tileLat(y + 1, z);
            for (RawWay w : ways) {
                if (z <= 10 && !"primary".equals(w.highway) && !"motorway".equals(w.highway)) continue;
                boolean hit = false;
                double wMinLa = 999, wMaxLa = -999, wMinLo = 999, wMaxLo = -999;
                for (int i = 0; i < w.lat.length; i++) {
                    wMinLa = Math.min(wMinLa, w.lat[i]); wMaxLa = Math.max(wMaxLa, w.lat[i]);
                    wMinLo = Math.min(wMinLo, w.lon[i]); wMaxLo = Math.max(wMaxLo, w.lon[i]);
                }
                hit = wMaxLa >= minLat && wMinLa <= maxLat && wMaxLo >= minLon && wMinLo <= maxLon;
                if (hit) out.add(w);
            }
        }
    }

    static void fail(String m) { System.out.println("FAIL: " + m); System.exit(1); }
    static void ok(String m) { System.out.println("OK: " + m); }

    static void dump(Result r) {
        System.out.printf("  dist=%.0f dur=%.0f pts=%d%n", r.dist, r.dur, r.lat.length);
        for (Step s : r.steps) System.out.printf("  step %-10s %-14s exit=%d d=%.0f name='%s'%n", s.type, s.mod, s.exit, s.dist, s.name);
    }

    public static void main(String[] a) throws Exception {
        // ---- רשת עירונית 11x11, צעד 0.002 ----
        double la0 = 32.0, lo0 = 34.8, st = 0.002;
        for (int i = 0; i <= 10; i++) {
            double[][] p = new double[11][];
            for (int j = 0; j <= 10; j++) p[j] = new double[]{la0 + i * st, lo0 + j * st};
            way("residential", "H" + i, p);
        }
        for (int j = 0; j <= 10; j++) {
            double[][] p = new double[11][];
            for (int i = 0; i <= 10; i++) p[i] = new double[]{la0 + i * st, lo0 + j * st};
            way("residential", "V" + j, p);
        }
        Src src = new Src();
        Cancel nc = new Cancel() { public boolean isCancelled() { return false; } };

        // 1. מסלול רגיל: מ-(H0,V0) ל-(H5,V6)
        Result r = OfflineRouter.route(src, la0, lo0, la0 + 5 * st, lo0 + 6 * st, 0, nc);
        dump(r);
        double expect = (5 * st * 110574) + (6 * st * 111320 * Math.cos(Math.toRadians(32.005)));
        if (Math.abs(r.dist - expect) > expect * 0.03) fail("dist " + r.dist + " vs " + expect);
        if (r.steps.size() < 3) fail("expected a turn step");
        if (!"arrive".equals(r.steps.get(r.steps.size() - 1).type)) fail("no arrive");
        double sum = 0; for (Step s : r.steps) sum += s.dist;
        if (Math.abs(sum - r.dist) > 1) fail("step dist sum " + sum + " vs " + r.dist);
        ok("grid route + steps");

        // 2. נקודות מחוץ לכביש (הצמדה לקטע באמצע)
        r = OfflineRouter.route(src, la0 + 0.0003, lo0 + 0.0011, la0 + 7 * st + 0.0005, lo0 + 3 * st + 0.0004, 0, nc);
        dump(r);
        ok("off-road snap");

        // 3. חד-סטרי: רחוב H2 חד-סטרי מזרחה; נוסעים מערבה ממזרח -> חייב לעקוף
        ways.get(2).oneway = "yes";
        Result east = OfflineRouter.route(src, la0 + 2 * st, lo0, la0 + 2 * st, lo0 + 10 * st, 0, nc);
        Result west = OfflineRouter.route(src, la0 + 2 * st, lo0 + 10 * st, la0 + 2 * st, lo0, 0, nc);
        System.out.printf("  east=%.0f west=%.0f%n", east.dist, west.dist);
        if (west.dist <= east.dist + 100) fail("oneway ignored");
        ok("oneway");
        // הליכה מתעלמת מחד-סטרי
        Result walk = OfflineRouter.route(src, la0 + 2 * st, lo0 + 10 * st, la0 + 2 * st, lo0, 2, nc);
        if (Math.abs(walk.dist - east.dist) > 5) fail("foot should ignore oneway");
        ok("foot ignores oneway");

        // 4. חיתוך בגבול אריח: דרך ארוכה שנחתכה לשני חלקים בלי צומת משותף
        ways.clear();
        double clat = 33.0, clon = 35.0;
        way("residential", "Long", new double[][]{{clat, clon}, {clat, clon + 0.004}}); // A..C1
        way("residential", "Long", new double[][]{{clat, clon + 0.003}, {clat, clon + 0.008}}); // C2..B
        r = OfflineRouter.route(src, clat, clon, clat, clon + 0.008, 0, nc);
        dump(r);
        if (Math.abs(r.dist - 0.008 * 111320 * Math.cos(Math.toRadians(33))) > 40) fail("clip bridge dist " + r.dist);
        ok("clipped way bridging");

        // 5. כיכר: כניסה מדרום, יציאה ממזרח (יציאה שנייה אחרי יציאה צפונית? בנה 4 זרועות)
        ways.clear();
        double rl = 32.5, ro = 34.9, rr = 0.0003;
        double[][] ring = new double[9][];
        for (int i = 0; i < 8; i++) {
            double ang = Math.toRadians(-90 - i * 45); // נגד כיוון השעון? ננסה כיוון קבוע
            ring[i] = new double[]{rl + rr * Math.sin(ang), ro + rr * Math.cos(ang) / Math.cos(Math.toRadians(rl))};
        }
        ring[8] = ring[0];
        RawWay rw = way("residential", "Kikar", ring);
        rw.junction = "roundabout";
        // ארבע זרועות בנקודות 0 (דרום), 2 (מזרח), 4 (צפון), 6 (מערב)
        way("residential", "Sarm", new double[][]{{rl - 0.003, ring[0][1]}, ring[0]});
        way("residential", "Earm", new double[][]{ring[2], {ring[2][0], ring[2][1] + 0.003}});
        way("residential", "Narm", new double[][]{ring[4], {rl + 0.003, ring[4][1]}});
        way("residential", "Warm", new double[][]{ring[6], {ring[6][0], ring[6][1] - 0.003}});
        r = OfflineRouter.route(src, rl - 0.003, ring[0][1], ring[2][0], ring[2][1] + 0.003, 0, nc);
        dump(r);
        boolean haveRound = false;
        for (Step s : r.steps) if ("roundabout".equals(s.type)) haveRound = true;
        if (!haveRound) fail("no roundabout step");
        ok("roundabout step");

        // 6. מסלול ארוך היררכי: כביש ראשי 70 ק"מ + רחובות מקומיים בקצוות
        ways.clear();
        double bla = 32.0, blo = 34.8;
        int N = 70;
        double[][] main = new double[N + 1][];
        for (int i = 0; i <= N; i++) main[i] = new double[]{bla + 0.00005 * Math.sin(i / 7.0) * 100 * 0.01, blo + i * 0.0106};
        way("primary", "Main", main);
        // רחוב מקומי בצד מערב: מחבר את הנקודה (bla+0.01, blo-0.0) אל main[0]
        way("residential", "LocalA", new double[][]{{bla + 0.01, blo}, {bla + 0.005, blo}, main[0]});
        double endLon = main[N][1];
        way("residential", "LocalB", new double[][]{main[N], {bla + 0.004, endLon}, {bla + 0.009, endLon}});
        reads = 0;
        long t0 = System.currentTimeMillis();
        r = OfflineRouter.route(src, bla + 0.01, blo, bla + 0.009, endLon, 0, nc);
        System.out.println("  hierarchical ms=" + (System.currentTimeMillis() - t0) + " reads=" + reads);
        dump(r);
        double lineM = 70 * 0.0106 * 111320 * Math.cos(Math.toRadians(32));
        if (r.dist < lineM * 0.99 || r.dist > lineM * 1.15) fail("long dist " + r.dist + " vs " + lineM);
        ok("hierarchical long route");

        // 7. אין דרך
        try {
            OfflineRouter.route(src, 10, 10, 10.01, 10.01, 0, nc);
            fail("should have thrown");
        } catch (Exception e) { ok("no-road error: " + e.getMessage()); }
        System.out.println("ALL OK");
    }
}
