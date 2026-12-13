package com.keyplayer.app.util;

import android.content.Context;
import android.os.Build;
import android.os.Environment;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** גילוי אחסונים (פנימי וכרטיס SD) בלי API חדש, לפי מה שקיים ב-API 19. */
public final class Storage {
    private Storage() {}

    public static final class Root {
        public final File dir;
        public final String abs;
        public final String canon;
        public final boolean primary;
        public final String label;

        Root(File dir, boolean primary, String label) {
            this.dir = dir;
            this.abs = dir.getAbsolutePath();
            String c;
            try {
                c = dir.getCanonicalPath();
            } catch (Exception e) {
                c = abs;
            }
            this.canon = c;
            this.primary = primary;
            this.label = label;
        }

        /** האם האחסון זמין כרגע (כרטיס שנשלף משאיר תיקייה ריקה או חסרה). */
        public boolean mounted() {
            if (!dir.exists() || !dir.canRead()) return false;
            if (primary) return true;
            String[] kids = dir.list();
            return kids != null && kids.length > 0;
        }
    }

    /** האחסון הראשי קודם, אחריו כרטיסים חיצוניים. */
    public static List<Root> roots(Context c) {
        ArrayList<Root> out = new ArrayList<Root>();
        File prim = Environment.getExternalStorageDirectory();
        if (prim != null) addRoot(out, prim, true);

        if (Build.VERSION.SDK_INT >= 19) {
            File[] dirs = c.getExternalFilesDirs(null);
            if (dirs != null) {
                for (File d : dirs) {
                    if (d == null) continue;
                    String p = d.getAbsolutePath();
                    int i = p.indexOf("/Android/data");
                    if (i > 0) addRoot(out, new File(p.substring(0, i)), false);
                }
            }
        }

        // גיבוי למכשירים ישנים/לא סטנדרטיים: כל מה שמתחת ל-/storage
        File[] kids = new File("/storage").listFiles();
        if (kids != null) {
            for (File k : kids) {
                String n = k.getName();
                if (!k.isDirectory() || n.equals("emulated") || n.equals("self")
                        || n.equals("knox-emulated") || n.startsWith(".")) continue;
                String[] inner = k.list();
                if (inner != null && inner.length > 0) addRoot(out, k, false);
            }
        }

        // תוויות
        int sd = 0;
        ArrayList<Root> labeled = new ArrayList<Root>();
        for (Root r : out) {
            if (r.primary) {
                labeled.add(new Root(r.dir, true, "אחסון פנימי"));
            } else {
                sd++;
                labeled.add(new Root(r.dir, false, sd == 1 ? "כרטיס SD" : "כרטיס SD " + sd));
            }
        }
        return labeled;
    }

    private static void addRoot(List<Root> out, File dir, boolean primary) {
        Root r = new Root(dir, primary, "");
        for (Root e : out) {
            if (e.canon.equals(r.canon) || e.abs.equals(r.abs)) return;
        }
        out.add(r);
    }

    /** הנתיב של האחסון שמכיל את path, בצורה הגולמית שבה הוא מופיע בתחילת path. null אם לא ידוע. */
    public static String rootOf(List<Root> roots, String path) {
        String best = null;
        for (Root r : roots) {
            if (isUnder(path, r.abs) && (best == null || r.abs.length() > best.length())) best = r.abs;
        }
        return best;
    }

    /** האם האחסון של הנתיב מחובר. אם לא מזהים לאיזה אחסון הוא שייך, נחשב מחובר. */
    public static boolean isMounted(List<Root> roots, String path) {
        for (Root r : roots) {
            if (isUnder(path, r.abs) || isUnder(path, r.canon)) return r.mounted();
        }
        return true;
    }

    private static boolean isUnder(String path, String dir) {
        if (path.equals(dir)) return true;
        return path.startsWith(dir.endsWith("/") ? dir : dir + "/");
    }
}