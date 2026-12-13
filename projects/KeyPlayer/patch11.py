import re, io

def rd(p):
    return open(p, encoding='utf-8').read()

def wr(p, s):
    open(p, 'w', encoding='utf-8').write(s)

def rep(s, old, new, count=1):
    n = s.count(old)
    assert n == count, "expected %d match(es), got %d for: %r" % (count, n, old[:80])
    return s.replace(old, new)

# ------------------------------------------------------------ PlaybackEngine
p = 'service/PlaybackEngine.java'
s = rd(p)
s = rep(s, "    public int queueCount() { return slots.size(); }",
"""    /**
     * שלב 11: מוסיף שירים לסוף תור כלשהו (גם תור שאינו החי, בלי להחליף אליו). התור החי: כמו addToEnd.
     */
    public void addToQueue(int q, List<Song> songs) {
        if (songs == null || songs.isEmpty() || q < 0 || q >= slots.size()) return;
        if (q == live) {
            addToEnd(songs);
            return;
        }
        Slot sl = slots.get(q);
        sl.original.addAll(songs);
        sl.active.addAll(songs);
        if (sl.index < 0) {
            sl.index = 0;
            sl.posMs = 0;
        }
        persistQueue();
        fireQueue();
    }

    public int queueCount() { return slots.size(); }""")
wr(p, s)

# ------------------------------------------------------------ Prefs
p = 'data/Prefs.java'
s = rd(p)
s = rep(s, """        sp(c).edit().putBoolean("list_show_art", v).apply();
    }
""", """        sp(c).edit().putBoolean("list_show_art", v).apply();
    }

    /** שלב 11: "סגור את הבחירה אחרי הפעולה" בבחירה מרובה. ברירת מחדל פעיל. */
    public static boolean selCloseAfter(Context c) {
        return sp(c).getBoolean("sel_close_after", true);
    }

    public static void setSelCloseAfter(Context c, boolean v) {
        sp(c).edit().putBoolean("sel_close_after", v).apply();
    }
""")
wr(p, s)

# ------------------------------------------------------------ Library
p = 'data/Library.java'
s = rd(p)
s = rep(s, "import android.net.Uri;\n", "import android.media.MediaScannerConnection;\nimport android.net.Uri;\n")
s = rep(s, """        last = r;
        if (r.error == null) Prefs.setLastScan(app, r.time, r.summary());""",
"""        if (r.error == null && notifyNext) {
            notifyNext = false;
            r.updated++;   // שלב 11: אחרי העברה/מחיקה מסכים פתוחים חייבים להיטען מחדש
        }
        last = r;
        if (r.error == null) Prefs.setLastScan(app, r.time, r.summary());""")

block = '''
    // ---------------------------------------------------------------- שלב 11: פעולות על קבוצות שירים

    /** תוצאת פעולת קבצים: מזהי השירים שהצליחו, וכמה נכשלו. */
    public static final class FileResult {
        public final ArrayList<Long> ids = new ArrayList<Long>();
        public int failed;
    }

    private final ExecutorService fileExec = Executors.newSingleThreadExecutor();
    private volatile boolean notifyNext;   // הסריקה הבאה תדווח "השתנה" כדי שהמסכים ייטענו מחדש

    private static String idList(List<Long> ids, int from, int to) {
        StringBuilder in = new StringBuilder();
        for (int i = from; i < to; i++) {
            if (in.length() > 0) in.append(',');
            in.append(ids.get(i).longValue());
        }
        return in.toString();
    }

    private void postFileResult(final Callback<FileResult> cb, final FileResult res) {
        main.post(new Runnable() {
            @Override public void run() { cb.done(res); }
        });
    }

    /** מוסיף/מסיר מועדפים לקבוצה. תוצאה: כמה השתנו (null = כשל). */
    public void setFavorites(final List<Long> ids, final boolean add, Callback<Integer> cb) {
        dbTask(new DbTask<Integer>() {
            @Override public Integer run(SQLiteDatabase d) {
                int n = 0;
                d.beginTransaction();
                try {
                    long now = System.currentTimeMillis();
                    for (Long id : ids) {
                        if (add) {
                            ContentValues v = new ContentValues();
                            v.put("song_id", id);
                            v.put("added_at", Long.valueOf(now));
                            if (d.insertWithOnConflict("favorites", null, v, SQLiteDatabase.CONFLICT_IGNORE) >= 0) n++;
                        } else {
                            n += d.delete("favorites", "song_id = ?", new String[]{String.valueOf(id.longValue())});
                        }
                    }
                    d.setTransactionSuccessful();
                } finally {
                    d.endTransaction();
                }
                return Integer.valueOf(n);
            }
        }, cb, true);
    }

    /** מוחק היסטוריית השמעה וספירות של הקבוצה. */
    public void clearHistory(final List<Long> ids, Callback<Integer> cb) {
        dbTask(new DbTask<Integer>() {
            @Override public Integer run(SQLiteDatabase d) {
                d.beginTransaction();
                try {
                    for (int from = 0; from < ids.size(); from += 400) {
                        String in = idList(ids, from, Math.min(ids.size(), from + 400));
                        d.execSQL("DELETE FROM play_log WHERE song_id IN (" + in + ")");
                        d.execSQL("DELETE FROM song_stats WHERE song_id IN (" + in + ")");
                    }
                    d.setTransactionSuccessful();
                } finally {
                    d.endTransaction();
                }
                return Integer.valueOf(ids.size());
            }
        }, cb, true);
    }

    /**
     * מוחק את הקבצים (ושורות MediaStore), ואז את השירים מהמסד ומכל ההפניות אליהם (מועדפים, רשימות, היסטוריה).
     * קובץ שלא ניתן למחוק (למשל כרטיס SD ב-API 19) נספר ב-failed ונשאר בספרייה.
     */
    public void deleteSongs(final List<Song> songs, final Callback<FileResult> cb) {
        fileExec.execute(new Runnable() {
            @Override public void run() {
                final FileResult res = new FileResult();
                for (Song s : songs) {
                    File f = new File(s.path);
                    if (!f.exists() || f.delete()) {
                        res.ids.add(Long.valueOf(s.id));
                        try {
                            app.getContentResolver().delete(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                                    MediaStore.Audio.Media.DATA + "=?", new String[]{s.path});
                        } catch (RuntimeException ignored) {
                        }
                    } else {
                        res.failed++;
                    }
                }
                if (res.ids.isEmpty()) {
                    postFileResult(cb, res);
                    return;
                }
                dbTask(new DbTask<Boolean>() {
                    @Override public Boolean run(SQLiteDatabase d) {
                        d.beginTransaction();
                        try {
                            for (int from = 0; from < res.ids.size(); from += 400) {
                                String in = idList(res.ids, from, Math.min(res.ids.size(), from + 400));
                                d.execSQL("DELETE FROM songs WHERE _id IN (" + in + ")");
                                d.execSQL("DELETE FROM favorites WHERE song_id IN (" + in + ")");
                                d.execSQL("DELETE FROM playlist_songs WHERE song_id IN (" + in + ")");
                                d.execSQL("DELETE FROM play_log WHERE song_id IN (" + in + ")");
                                d.execSQL("DELETE FROM song_stats WHERE song_id IN (" + in + ")");
                            }
                            d.setTransactionSuccessful();
                        } finally {
                            d.endTransaction();
                        }
                        return Boolean.TRUE;
                    }
                }, new Callback<Boolean>() {
                    @Override public void done(Boolean ok) {
                        notifyNext = true;
                        requestScan(500, true);
                        cb.done(res);
                    }
                }, true);
            }
        });
    }

    /**
     * מעביר (copy=false) או מעתיק קבצים לתיקייה. העברה מעדכנת את שורת השיר במקום (המזהה נשמר, ולכן מועדפים
     * ורשימות לא אובדים). העתקה יוצרת קובץ חדש שהסריקה תוסיף. שם תפוס: "שם (2).סיומת".
     */
    public void moveSongs(final List<Song> songs, final String destDir, final boolean copy,
                          final Callback<FileResult> cb) {
        fileExec.execute(new Runnable() {
            @Override public void run() {
                final FileResult res = new FileResult();
                final ArrayList<String[]> moves = new ArrayList<String[]>();   // {id, newPath, newFolder, newName}
                ArrayList<String> scanPaths = new ArrayList<String>();
                File dest = new File(destDir);
                if (!dest.isDirectory()) {
                    res.failed = songs.size();
                    postFileResult(cb, res);
                    return;
                }
                for (Song s : songs) {
                    File src = new File(s.path);
                    if (!copy && dest.equals(src.getParentFile())) {   // כבר שם
                        res.ids.add(Long.valueOf(s.id));
                        continue;
                    }
                    File dst = uniqueFile(dest, src.getName());
                    boolean ok = false;
                    if (!copy && src.renameTo(dst)) {
                        ok = true;
                    } else if (copyFile(src, dst)) {
                        ok = true;
                        if (!copy) src.delete();
                    } else {
                        dst.delete();
                    }
                    if (!ok) {
                        res.failed++;
                        continue;
                    }
                    res.ids.add(Long.valueOf(s.id));
                    scanPaths.add(dst.getAbsolutePath());
                    if (!copy) {
                        moves.add(new String[]{String.valueOf(s.id), dst.getAbsolutePath(),
                                dest.getAbsolutePath(), dst.getName()});
                        try {
                            app.getContentResolver().delete(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                                    MediaStore.Audio.Media.DATA + "=?", new String[]{s.path});
                        } catch (RuntimeException ignored) {
                        }
                    }
                }
                if (!scanPaths.isEmpty()) {
                    try {
                        MediaScannerConnection.scanFile(app, scanPaths.toArray(new String[scanPaths.size()]),
                                null, null);
                    } catch (RuntimeException ignored) {
                    }
                }
                if (moves.isEmpty()) {
                    main.post(new Runnable() {
                        @Override public void run() {
                            notifyNext = true;
                            requestScan(2000, true);
                            cb.done(res);
                        }
                    });
                    return;
                }
                dbTask(new DbTask<Boolean>() {
                    @Override public Boolean run(SQLiteDatabase d) {
                        d.beginTransaction();
                        try {
                            for (String[] m : moves) {
                                d.execSQL("UPDATE songs SET path = ?, folder = ?, file_name = ? WHERE _id = ?",
                                        new Object[]{m[1], m[2], m[3], Long.valueOf(m[0])});
                            }
                            d.setTransactionSuccessful();
                        } finally {
                            d.endTransaction();
                        }
                        return Boolean.TRUE;
                    }
                }, new Callback<Boolean>() {
                    @Override public void done(Boolean ok) {
                        notifyNext = true;
                        requestScan(2000, true);
                        cb.done(res);
                    }
                }, true);
            }
        });
    }

    private static File uniqueFile(File dir, String name) {
        File f = new File(dir, name);
        if (!f.exists()) return f;
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 2; i < 1000; i++) {
            f = new File(dir, base + " (" + i + ")" + ext);
            if (!f.exists()) return f;
        }
        return f;
    }

    private static boolean copyFile(File src, File dst) {
        FileInputStream in = null;
        FileOutputStream out = null;
        try {
            in = new FileInputStream(src);
            out = new FileOutputStream(dst);
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            out.flush();
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            try {
                if (in != null) in.close();
            } catch (Exception ignored) {
            }
            try {
                if (out != null) out.close();
            } catch (Exception ignored) {
            }
        }
    }
'''
t = s.rstrip()
assert t.endswith('}')
s = t[:-1] + block + "}\n"
wr(p, s)

# ------------------------------------------------------------ SongRow
p = 'ui/widget/SongRow.java'
s = rd(p)
s = rep(s, "    private final TextView title, sub, dur, badge;", "    private final TextView title, sub, dur, badge, check;")
s = rep(s, "        thumb = new ImageView(c);\n", """        // שלב 11: תיבת סימון לבחירה מרובה (מוסתרת מחוץ למצב בחירה)
        check = new TextView(c);
        check.setTextSize(16);
        check.setGravity(Gravity.CENTER);
        check.setVisibility(View.GONE);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(Dp.px(24), ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMarginEnd(Dp.px(6));
        addView(check, cp);

        thumb = new ImageView(c);
""")
s = rep(s, "    public void bind(Song s, boolean playing, boolean showArt) {", """    /** שלב 11: מצב בחירה מרובה. mode=false מסתיר את התיבה. */
    public void setChecked(boolean mode, boolean checked) {
        if (!mode) {
            check.setVisibility(View.GONE);
            return;
        }
        check.setVisibility(View.VISIBLE);
        check.setText(checked ? "\\u2714" : "\\u25CB");
        check.setTextColor(checked ? Theme.accent : Theme.dim);
    }

    public void bind(Song s, boolean playing, boolean showArt) {""")
wr(p, s)

# ------------------------------------------------------------ SongListView
p = 'ui/SongListView.java'
s = rd(p)
s = rep(s, "import com.keyplayer.app.data.Prefs;\n", "import com.keyplayer.app.data.Library;\nimport com.keyplayer.app.data.Prefs;\n")
s = rep(s, "import java.util.HashMap;\n", "import java.util.HashMap;\nimport java.util.HashSet;\n")
s = rep(s, "    private int grabbed = -1;", """    private final HashSet<Long> selected = new HashSet<Long>();   // שלב 11: מזהי שירים שנבחרו (בחירה מרובה)
    private boolean selMode;
    private LinearLayout selBar;
    private TextView tSel;
    private int grabbed = -1;""")
s = rep(s, "                r.setBackgroundColor(i == grabbed ? Theme.focusFill : Color.TRANSPARENT);",
"""                boolean chk = selMode && selected.contains(Long.valueOf(s.id));
                r.setChecked(selMode, chk);
                r.setBackgroundColor(i == grabbed ? Theme.focusFill
                        : (chk ? ((Theme.accent & 0x00FFFFFF) | 0x33000000) : Color.TRANSPARENT));""")
s = rep(s, "public void onItemClick(AdapterView<?> p, View v, int pos, long id) { playAt(pos); }",
        "public void onItemClick(AdapterView<?> p, View v, int pos, long id) {\n                if (selMode) toggleSelect(pos);\n                else playAt(pos);\n            }")
s = rep(s, """            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                rowMenu(pos);""", """            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                if (selMode) showGroupMenu();
                else rowMenu(pos);""")
s = rep(s, "        addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));\n",
"""        addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // שלב 11: פס תחתון של בחירה מרובה ("3 שירים נבחרו" + משך)
        selBar = new LinearLayout(host);
        selBar.setOrientation(VERTICAL);
        selBar.setBackgroundColor(Theme.surface);
        selBar.setPadding(Dp.px(12), Dp.px(3), Dp.px(12), Dp.px(3));
        tSel = new TextView(host);
        tSel.setTextColor(Theme.accent);
        tSel.setTextSize(13);
        tSel.setSingleLine(true);
        tSel.setGravity(Gravity.START);
        selBar.addView(tSel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView selHint = new TextView(host);
        selHint.setText("OK סמן \\u00B7 אפשרויות: פעולות \\u00B7 חזרה: ביטול");
        selHint.setTextColor(Theme.dim);
        selHint.setTextSize(11);
        selHint.setSingleLine(true);
        selHint.setGravity(Gravity.START);
        selBar.addView(selHint, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        selBar.setVisibility(View.GONE);
        addView(selBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
""")
s = rep(s, """    public void setSongs(List<Song> songs) {
        grabbed = -1;
        all.clear();
        for (Song s : songs) {
            Item it = new Item(s);
            it.seq = all.size();
            all.add(it);
        }
        resort();
    }""", """    public void setSongs(List<Song> songs) {
        grabbed = -1;
        all.clear();
        for (Song s : songs) {
            Item it = new Item(s);
            it.seq = all.size();
            all.add(it);
        }
        boolean hadSel = selMode;
        if (!selected.isEmpty()) {   // שלב 11: בחירה שורדת טעינה מחדש (רק שירים שעדיין קיימים)
            HashSet<Long> ids = new HashSet<Long>();
            for (Item it : all) ids.add(Long.valueOf(it.song.id));
            selected.retainAll(ids);
            selMode = !selected.isEmpty();
        }
        resort();
        if (hadSel) refreshSelection();
    }""")
s = rep(s, """        switch (a) {
            case LEFT:
            case RIGHT:
                return f != null && horizontalChips(f, a == KeyAction.LEFT);
            case OK:
                if (f == list) {
                    playAt(list.getSelectedItemPosition());
                    return true;
                }""", """        switch (a) {
            case SELECT_TOGGLE:   // שלב 11: * מסמן את השורה (ונכנס למצב בחירה מרובה)
                if (f == list && focusedSong() != null) {
                    toggleSelect(list.getSelectedItemPosition());
                    return true;
                }
                return false;
            case OPTIONS:
                if (selMode) {
                    showGroupMenu();
                    return true;
                }
                return false;
            case LEFT:
            case RIGHT:
                return f != null && horizontalChips(f, a == KeyAction.LEFT);
            case OK:
                if (f == list) {
                    if (selMode) toggleSelect(list.getSelectedItemPosition());
                    else playAt(list.getSelectedItemPosition());
                    return true;
                }""")
s = rep(s, """            case OK_LONG:
                if (f == list) {
                    rowMenu(list.getSelectedItemPosition());
                    return true;
                }""", """            case OK_LONG:
                if (f == list) {
                    if (selMode) showGroupMenu();
                    else rowMenu(list.getSelectedItemPosition());
                    return true;
                }""")
s = rep(s, """        if (grabbed >= 0) {
            releaseGrab();
            return true;
        }
        if (search.getVisibility() == View.VISIBLE) {""", """        if (grabbed >= 0) {
            releaseGrab();
            return true;
        }
        if (selMode) {   // שלב 11: Back מבטל את הבחירה
            exitSelection();
            return true;
        }
        if (search.getVisibility() == View.VISIBLE) {""")

# rowMenu: replace whole method
start = s.index("    /** תפריט שורה. שלב 11 מחליף")
end = s.index("    private void showSortMenu() {")
newrow = '''    /** תפריט שורה (⋯): נגן מכאן, בחר, פריטי רשימת משתמש, ואז התפריט המלא של השיר (SongActions). */
    private void rowMenu(int pos) {
        if (pos < 0) pos = list.getFirstVisiblePosition();
        if (pos < 0 || pos >= shown.size()) return;
        final int at = pos;
        final Song song = shown.get(pos).song;
        ArrayList<String> lead = new ArrayList<String>();
        ArrayList<Runnable> acts = new ArrayList<Runnable>();
        lead.add("נגן מכאן");
        acts.add(new Runnable() {
            @Override public void run() { playAt(at); }
        });
        lead.add("בחר (בחירה מרובה)");
        acts.add(new Runnable() {
            @Override public void run() { toggleSelect(at); }
        });
        if (hooks != null) {
            lead.add("הסר מהרשימה");
            acts.add(new Runnable() {
                @Override public void run() { hooks.onRemove(song); }
            });
            lead.add("הזז ברשימה");
            acts.add(new Runnable() {
                @Override public void run() { startGrab(at); }
            });
        }
        host.songActions().showSongMenu(song, lead.toArray(new String[lead.size()]),
                acts.toArray(new Runnable[acts.size()]), new Library.Callback<Library.FileResult>() {
                    @Override public void done(Library.FileResult r) { removeSongs(new HashSet<Long>(r.ids)); }
                });
    }

'''
s = s[:start] + newrow + s[end:]

sel = '''    // ---------------------------------------------------------------- שלב 11: בחירה מרובה

    public boolean isSelecting() { return selMode; }

    /** סימון/ביטול סימון של שורה. הסימון הראשון נכנס למצב בחירה, ובטול האחרון יוצא ממנו. */
    private void toggleSelect(int pos) {
        if (pos < 0) pos = list.getFirstVisiblePosition();
        if (pos < 0 || pos >= shown.size()) return;
        Long id = Long.valueOf(shown.get(pos).song.id);
        if (!selected.remove(id)) selected.add(id);
        selMode = !selected.isEmpty();
        refreshSelection();
    }

    private void exitSelection() {
        selected.clear();
        selMode = false;
        refreshSelection();
    }

    /** מרענן שורות, פס תחתון ומקשים רכים. הספירה כוללת גם נבחרים שהסינון מסתיר. */
    private void refreshSelection() {
        adapter.notifyDataSetChanged();
        selBar.setVisibility(selMode ? View.VISIBLE : View.GONE);
        if (selMode) {
            int n = 0;
            long ms = 0;
            for (Item it : all) {
                if (selected.contains(Long.valueOf(it.song.id))) {
                    n++;
                    ms += it.song.durationMs;
                }
            }
            tSel.setText(Fmt.count(n) + (n == 1 ? " שיר נבחר" : " שירים נבחרו") + " \\u00B7 " + Fmt.duration(ms));
        }
        host.setSelOwner(this, selMode);
        host.refreshSoftKeys();
    }

    /** הנבחרים לפי סדר הרשימה. */
    private ArrayList<Song> selectedSongs() {
        ArrayList<Song> out = new ArrayList<Song>();
        for (Item it : all) {
            if (selected.contains(Long.valueOf(it.song.id))) out.add(it.song);
        }
        return out;
    }

    /** מסיר שירים מהרשימה (אחרי מחיקה) בלי לחכות לטעינה מחדש. */
    private void removeSongs(HashSet<Long> ids) {
        for (int i = all.size() - 1; i >= 0; i--) {
            if (ids.contains(Long.valueOf(all.get(i).song.id))) all.remove(i);
        }
        selected.removeAll(ids);
        boolean was = selMode;
        selMode = !selected.isEmpty();
        applyFilter();
        if (was) refreshSelection();
    }

    private Runnable closer() {
        return new Runnable() {
            @Override public void run() {
                if (Prefs.selCloseAfter(host)) exitSelection();
            }
        };
    }

    /** פעולות לקבוצה (OK ארוך או אפשרויות בזמן בחירה). */
    private void showGroupMenu() {
        final ArrayList<Song> sel = selectedSongs();
        if (sel.isEmpty()) return;
        final SongActions sa = host.songActions();
        final Runnable close = closer();
        String[] labels = {
                "נגן",
                "ערבב ונגן",
                "נגן אחרי הנוכחי",
                "הוסף לתור…",
                "הוסף לרשימת השמעה",
                "עוד פעולות…",
                "בחירה מתקדמת…",
                "סגור את הבחירה אחרי הפעולה: " + (Prefs.selCloseAfter(host) ? "כן" : "לא"),
                "בטל בחירה"
        };
        host.showMenu(Fmt.count(sel.size()) + " נבחרו", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                switch (index) {
                    case 0: sa.play(sel, false, close); break;
                    case 1: sa.play(sel, true, close); break;
                    case 2: sa.playNext(sel, close); break;
                    case 3: sa.addToQueuePicker(sel, close); break;
                    case 4:
                        host.actions().addSongs(sel);
                        close.run();
                        break;
                    case 5: showMoreGroupMenu(sel); break;
                    case 6: showAdvancedSelect(); break;
                    case 7:
                        boolean v = !Prefs.selCloseAfter(host);
                        Prefs.setSelCloseAfter(host, v);
                        host.showHint(v ? "הבחירה תיסגר אחרי הפעולה" : "הבחירה תישאר אחרי הפעולה");
                        break;
                    default: exitSelection(); break;
                }
            }

            @Override public void onDismiss() {}
        });
    }

    /** שאר הפעולות לקבוצה. פעולות כבדות של שלב 17 מוצגות כמושבתות. */
    private void showMoreGroupMenu(final ArrayList<Song> sel) {
        final SongActions sa = host.songActions();
        final Runnable close = closer();
        final String[] labels = {
                "ערבוב מתקדם…",
                "ערבב ואז…",
                "מועדפים: הוסף",
                "מועדפים: הסר",
                "העבר לתיקייה",
                "העתק לתיקייה",
                "שתף",
                "נקה היסטוריה",
                "מחק לצמיתות",
                "ערוך תגיות (שלב 17)",
                "מהירות וגובה צליל (שלב 17)"
        };
        host.showMenu("עוד פעולות \\u00B7 " + Fmt.count(sel.size()) + " שירים", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                switch (index) {
                    case 0: sa.advancedShuffleMenu(sel, close); break;
                    case 1: sa.shuffleThenMenu(sel, close); break;
                    case 2: sa.setFavorites(sel, true, close); break;
                    case 3: sa.setFavorites(sel, false, close); break;
                    case 4: sa.moveOrCopy(sel, false, close); break;
                    case 5: sa.moveOrCopy(sel, true, close); break;
                    case 6: sa.share(sel, close); break;
                    case 7: sa.clearHistory(sel, close); break;
                    case 8:
                        sa.delete(sel, new Library.Callback<Library.FileResult>() {
                            @Override public void done(Library.FileResult r) {
                                removeSongs(new HashSet<Long>(r.ids));
                                close.run();
                            }
                        });
                        break;
                    default:
                        host.showHint(labels[index].replace(" (שלב 17)", "") + " \\u00B7 יתווסף בשלב 17");
                        break;
                }
            }

            @Override public void onDismiss() {}
        });
    }

    /** בחירה מתקדמת: בחר הכל, נקה הכל, טווח בין הראשונה לאחרונה, הפוך. פועלת על מה שמוצג כרגע (אחרי סינון). */
    private void showAdvancedSelect() {
        String[] labels = {"בחר הכל", "נקה הכל", "בחר טווח בין הראשונה לאחרונה", "הפוך בחירה"};
        host.showMenu("בחירה מתקדמת", labels, new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                if (index == 0) {
                    for (Item it : shown) selected.add(Long.valueOf(it.song.id));
                } else if (index == 1) {
                    selected.clear();
                } else if (index == 2) {
                    int first = -1;
                    int last = -1;
                    for (int i = 0; i < shown.size(); i++) {
                        if (selected.contains(Long.valueOf(shown.get(i).song.id))) {
                            if (first < 0) first = i;
                            last = i;
                        }
                    }
                    if (first < 0) {
                        host.showHint("סמן לפחות שיר אחד");
                        return;
                    }
                    for (int i = first; i <= last; i++) selected.add(Long.valueOf(shown.get(i).song.id));
                } else {
                    for (Item it : shown) {
                        Long id = Long.valueOf(it.song.id);
                        if (!selected.remove(id)) selected.add(id);
                    }
                }
                selMode = !selected.isEmpty();
                refreshSelection();
            }

            @Override public void onDismiss() {}
        });
    }

'''
anchor = "    // ---------------------------------------------------------------- מיון וסינון"
s = rep(s, anchor, sel + anchor)
wr(p, s)

# ------------------------------------------------------------ MainActivity
p = 'ui/MainActivity.java'
s = rd(p)
s = rep(s, "    private KeyDispatcher dispatcher;\n", """    private KeyDispatcher dispatcher;
    private SongActions songActions;      // שלב 11: פעולות על שירים (תפריט ⋯ ובחירה מרובה)
    private SongListView selOwner;        // שלב 11: הרשימה שנמצאת עכשיו במצב בחירה מרובה
""")
s = rep(s, "        BaseScreen s = screens[current];\n        String right = s.softRight();",
"""        if (selOwner != null && selOwner.isShown()) {   // שלב 11: בחירה מרובה פעילה
            softBar.set("פעולות", "סמן", "ביטול");
            return;
        }
        BaseScreen s = screens[current];
        String right = s.softRight();""")
s = rep(s, "    public void showHint(String message) { hint.show(message); }",
"""    /** שלב 11: פעולות על שירים וקבוצות שירים, משותפות לכל המסכים. */
    SongActions songActions() {
        if (songActions == null) songActions = new SongActions(this);
        return songActions;
    }

    /** שלב 11: רשימה נכנסה/יצאה ממצב בחירה מרובה (משנה את תוויות המקשים הרכים). */
    void setSelOwner(SongListView v, boolean on) {
        if (on) selOwner = v;
        else if (selOwner == v) selOwner = null;
    }

    public void showHint(String message) { hint.show(message); }""")
s = rep(s, """            default:
                // שלב 11 יחבר כאן סימון. בינתיים רק חיווי.
                hint.show(a.key + " · " + a.label + "  (בשלב " + a.stage + ")");""",
"""            case SELECT_TOGGLE:
                hint.show("סימון (*) זמין ברשימות שירים");
                return;
            default:
                hint.show(a.key + " · " + a.label + "  (בשלב " + a.stage + ")");""")
s = rep(s, 'showHint("KeyPlayer · שלב 10: תורים");', 'showHint("KeyPlayer · שלב 11: תפריטי פעולות ובחירה מרובה");')
wr(p, s)

# ------------------------------------------------------------ QueueScreen: גישה לתפריט המלא
p = 'ui/QueueScreen.java'
s = rd(p)
s = rep(s, '"הוסף לרשימת השמעה", "מועדף: הוסף / הסר"};', '"הוסף לרשימת השמעה", "מועדף: הוסף / הסר", "עוד פעולות…"};')
s = rep(s, """                } else if (index == 4) {
                    host.actions().toggleFavorite(it.song);
                }""", """                } else if (index == 4) {
                    host.actions().toggleFavorite(it.song);
                } else if (index == 5) {
                    host.songActions().showSongMenu(it.song, null, null, null);
                }""")
wr(p, s)

# ------------------------------------------------------------ גרסה
p = '../../../../../../build.gradle'
s = rd(p)
s = rep(s, "versionCode 10", "versionCode 11")
s = rep(s, 'versionName "0.10-stage10"', 'versionName "0.11-stage11"')
wr(p, s)
print("patched")