package bs;

import java.util.*;

public class Oracle {
    static int bad = 0;
    static void chk(boolean ok, String msg) { if (!ok) { bad++; if (bad < 40) System.out.println("MISMATCH: " + msg); } }
    static boolean eq(int[] a, int[] b) { return Arrays.equals(a, b); }

    public static void main(String[] args) throws Exception {
        String path = "/mnt/user-data/uploads/1794414380096-bus.dat";
        Card c1 = new Card("file://" + path, "ILBS");
        Dat d1 = new Dat(c1);
        com.bustimes.app.data.Card c2 = new com.bustimes.app.data.Card(path, "ILBS");
        com.bustimes.app.data.Dat d2 = new com.bustimes.app.data.Dat(c2);

        chk(d1.firstDate == d2.firstDate, "firstDate");
        chk(d1.days == d2.days, "days");
        chk(Arrays.equals(d1.agencies, d2.agencies), "agencies");
        chk(d1.built.equals(d2.built), "built");
        chk(d1.nStops == d2.nStops && d1.nLines == d2.nLines && d1.nPats == d2.nPats, "counts");
        for (int i = 0; i < d1.dsLo.length; i++) chk(d1.dsLo[i] == d2.dsLo[i] && d1.dsHi[i] == d2.dsHi[i], "ds " + i);
        System.out.println("header ok: " + d2.firstDate + " days=" + d2.days + " stops=" + d2.nStops + " lines=" + d2.nLines + " pats=" + d2.nPats + " sets=" + d2.dsLo.length);

        // stops + links
        for (int i = 0; i < d1.nStops; i++) {
            Dat.Stop a = d1.stop(i);
            com.bustimes.app.data.Dat.Stop b = d2.stop(i);
            chk(a.name.equals(b.name) && a.city.equals(b.city) && a.street.equals(b.street) && a.en.equals(b.en), "stop strings " + i);
            chk(a.lat == b.lat && a.lon == b.lon && a.code == b.code, "stop nums " + i);
            chk(eq(a.refP, b.refP) && eq(a.refPos, b.refPos) && eq(a.wStop, b.wStop) && Arrays.equals(a.wMin, b.wMin), "stop refs " + i);
            chk(eq(d1.links(i), d2.links(i)), "links " + i);
        }
        System.out.println("stops/links compared: " + d1.nStops + " bad=" + bad);
        // lines
        for (int i = 0; i < d1.nLines; i++) {
            Dat.Line a = d1.line(i);
            com.bustimes.app.data.Dat.Line b = d2.line(i);
            chk(a.num.equals(b.num) && a.from.equals(b.from) && a.to.equals(b.to) && a.agency == b.agency && a.type == b.type && eq(a.pats, b.pats), "line " + i);
        }
        System.out.println("lines compared: " + d1.nLines + " bad=" + bad);
        // patterns
        for (int i = 0; i < d1.nPats; i++) {
            Dat.Pat a = d1.pat(i);
            com.bustimes.app.data.Dat.Pat b = d2.pat(i);
            chk(a.line == b.line && a.head.equals(b.head) && eq(a.stops, b.stops), "pat " + i);
            chk(a.cum.length == b.cum.length, "pat groups " + i);
            for (int g = 0; g < a.cum.length; g++) {
                chk(eq(a.cum[g], b.cum[g]) && eq(a.start[g], b.start[g]) && eq(a.ds[g], b.ds[g]), "pat data " + i + "/" + g);
            }
        }
        System.out.println("patterns compared: " + d1.nPats + " bad=" + bad);
        d1.dropPats(); d2.dropCaches();

        Random rnd = new Random(42);
        // on()
        for (int i = 0; i < 2000; i++) {
            int s = rnd.nextInt(d1.dsLo.length), day = rnd.nextInt(40) - 3;
            chk(d1.on(s, day) == d2.on(s, day), "on " + s + "," + day);
        }
        // findLines
        String[] nums = {"1", "5", "18", "480", "7", "100", "29", "99א", "x", "13", "2"};
        for (String n : nums) for (int pre = 0; pre < 2; pre++) {
            Vector v1 = d1.findLines(n, pre == 1);
            List<com.bustimes.app.data.Dat.Line> v2 = d2.findLines(n, pre == 1);
            boolean same = v1.size() == v2.size();
            for (int i = 0; same && i < v1.size(); i++) same = ((Dat.Line) v1.get(i)).id == v2.get(i).id;
            chk(same, "findLines " + n + " " + pre + " " + v1.size() + " vs " + v2.size());
        }
        // findStops
        String[] pre = {"תל אביב", "ירושלים", "בן גוריון", "הרצל", "רמת גן", "ת", "דיזנגוף", "חיפה", "קניון", "אשדוד"};
        for (String p : pre) {
            String q = Places.norm(p);
            Vector v1 = d1.findStops(q, 60);
            List<Integer> v2 = d2.findStops(q, 60);
            chk(v1.equals(new Vector(v2)), "findStops " + p + " " + v1.size() + " vs " + v2.size());
            chk(Places.norm(p).equals(com.bustimes.app.data.Places.norm(p)), "norm " + p);
        }
        // byCode
        for (int i = 0; i < 300; i++) {
            int code = d1.stop(rnd.nextInt(d1.nStops)).code;
            chk(d1.byCode(code) == d2.byCode(code), "byCode " + code);
        }
        chk(d1.byCode(1) == d2.byCode(1), "byCode1");
        // coords/near
        d1.coords(); d2.coords();
        for (int i = 0; i < 400; i++) {
            Dat.Stop s = d1.stop(rnd.nextInt(d1.nStops));
            int r = new int[]{400, 700, 1000, 800}[rnd.nextInt(4)];
            int mx = rnd.nextBoolean() ? 30 : 40;
            Vector v1 = d1.near(s.lat, s.lon, r, mx);
            List<Integer> v2 = d2.near(s.lat, s.lon, r, mx);
            chk(v1.equals(new Vector(v2)), "near " + s.id + " r=" + r + " " + v1.size() + " vs " + v2.size());
            chk(Dat.dist(s.lat, s.lon, s.lat + 5000, s.lon - 7000) == com.bustimes.app.data.Dat.dist(s.lat, s.lon, s.lat + 5000, s.lon - 7000), "dist");
        }
        System.out.println("lookups compared, bad=" + bad);

        // planner
        Planner p1 = new Planner(d1);
        com.bustimes.app.data.Planner p2 = new com.bustimes.app.data.Planner(d2);
        int nq = Integer.parseInt(args.length > 0 ? args[0] : "60");
        int withJ = 0;
        long t1 = 0, t2 = 0;
        for (int q = 0; q < nq; q++) {
            Dat.Stop a = d1.stop(rnd.nextInt(d1.nStops));
            Dat.Stop b;
            // mix of near and far destinations
            if (rnd.nextInt(3) == 0) {
                Vector nb = d1.near(a.lat, a.lon, 6000, 40);
                b = d1.stop(((Integer) nb.get(rnd.nextInt(nb.size()))).intValue());
            } else b = d1.stop(rnd.nextInt(d1.nStops));
            boolean exactStops = rnd.nextBoolean();
            int day = rnd.nextInt(d1.days);
            int tmin = 300 + rnd.nextInt(1000);
            int rounds = 1 + rnd.nextInt(3);
            Vector o1 = new Vector(), ow1 = new Vector(), de1 = new Vector(), dw1 = new Vector();
            ends(d1, a.lat, a.lon, exactStops ? a.id : -1, o1, ow1, 700);
            ends(d1, b.lat, b.lon, exactStops ? b.id : -1, de1, dw1, 700);
            if (o1.isEmpty() || de1.isEmpty()) continue;
            int[] os = ints(o1), ow = ints(ow1), ds = ints(de1), dw = ints(dw1);
            int dPrev = dataDay(d1, day - 1), dNext = dataDay(d1, day + 1);
            p1.maxRounds = rounds; p1.destLat = b.lat; p1.destLon = b.lon;
            p2.maxRounds = rounds; p2.destLat = b.lat; p2.destLon = b.lon;
            long s0 = System.nanoTime();
            Vector r1 = p1.plan(os, ow, ds, dw, day, dPrev, dNext, tmin);
            long s1 = System.nanoTime();
            List<com.bustimes.app.data.Planner.Journey> r2 = p2.plan(os, ow, ds, dw, day, dPrev, dNext, tmin);
            long s2 = System.nanoTime();
            t1 += s1 - s0; t2 += s2 - s1;
            p1.free(); p2.free();
            boolean same = r1.size() == r2.size();
            for (int i = 0; same && i < r1.size(); i++) {
                Planner.Journey j1 = (Planner.Journey) r1.get(i);
                com.bustimes.app.data.Planner.Journey j2 = r2.get(i);
                same = j1.dep == j2.dep && j1.arr == j2.arr && j1.rides == j2.rides && j1.walkMin == j2.walkMin && j1.legs.length == j2.legs.length;
                for (int k = 0; same && k < j1.legs.length; k++) {
                    Planner.Leg l1 = j1.legs[k];
                    com.bustimes.app.data.Planner.Leg l2 = j2.legs[k];
                    same = l1.walk == l2.walk && l1.fromStop == l2.fromStop && l1.toStop == l2.toStop && l1.dep == l2.dep && l1.arr == l2.arr
                        && l1.pat == l2.pat && l1.line == l2.line && l1.boardPos == l2.boardPos && l1.alightPos == l2.alightPos
                        && l1.shift == l2.shift && l1.g == l2.g && l1.tr == l2.tr;
                }
            }
            if (!r1.isEmpty()) withJ++;
            chk(same, "plan #" + q + " " + a.name + " -> " + b.name + " day=" + day + " t=" + tmin + " rounds=" + rounds + " : " + r1.size() + " vs " + r2.size());
        }
        System.out.println("planner queries=" + nq + " with journeys=" + withJ + " origMs=" + t1 / 1000000 + " portMs=" + t2 / 1000000 + " bad=" + bad);
        System.out.println(bad == 0 ? "ALL MATCH" : "FAILURES: " + bad);
    }

    static int[] ints(Vector v) { int[] r = new int[v.size()]; for (int i = 0; i < r.length; i++) r[i] = ((Integer) v.get(i)).intValue(); return r; }

    static void ends(Dat d, int lat, int lon, int stop, Vector ids, Vector walks, int maxWalk) throws Exception {
        Vector nb = d.near(lat, lon, maxWalk, 40);
        for (int i = 0; i < nb.size(); i++) {
            Dat.Stop s = d.stop(((Integer) nb.get(i)).intValue());
            ids.addElement(Integer.valueOf(s.id));
            walks.addElement(Integer.valueOf(s.id != stop ? Planner.walkMin(Dat.dist(lat, lon, s.lat, s.lon)) : 0));
        }
        if (stop >= 0 && !ids.contains(Integer.valueOf(stop))) { ids.addElement(Integer.valueOf(stop)); walks.addElement(Integer.valueOf(0)); }
    }

    static int dataDay(Dat d, int day) {
        int firstDay = civil(d.firstDate / 10000, (d.firstDate / 100) % 100, d.firstDate % 100);
        if (day >= 0 && day < d.days) return day;
        int wd = (((firstDay + day) % 7 + 7) + 4) % 7;
        for (int i = 0; i < 7 && i < d.days; i++) {
            if ((((firstDay + i) % 7 + 7) + 4) % 7 == wd) return i + (day >= 0 ? Math.max(0, ((d.days - 1 - i) / 7) * 7) : 0);
        }
        return 0;
    }
    static int civil(int y, int m, int dd) {
        if (m <= 2) y--;
        int era = (y >= 0 ? y : y - 399) / 400;
        int yoe = y - era * 400;
        int doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + dd - 1;
        int doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }
}