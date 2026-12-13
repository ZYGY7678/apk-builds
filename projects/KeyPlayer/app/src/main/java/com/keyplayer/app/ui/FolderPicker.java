package com.keyplayer.app.ui;

import com.keyplayer.app.ui.widget.OverlayMenu;
import com.keyplayer.app.util.Storage;

import java.io.File;
import java.io.FileFilter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * שלב 11: בורר תיקיית יעד (להעברה/העתקה), בנוי על OverlayMenu (↑↓ OK Back). מתבסס על מערכת הקבצים ולא על הספרייה,
 * כך שאפשר לבחור גם תיקייה שעדיין אין בה שירים. שורה ראשונה = "בחר כאן", אחריה "למעלה" ותתי תיקיות.
 */
final class FolderPicker {
    interface Listener {
        void onPick(String dir);
    }

    private static final int PICK = 0;
    private static final int UP = 1;
    private static final int ENTER = 2;

    private final MainActivity host;
    private final List<Storage.Root> roots;
    private String title = "";
    private Listener listener;

    FolderPicker(MainActivity host) {
        this.host = host;
        this.roots = Storage.roots(host);
    }

    void show(String title, Listener l) {
        this.title = title;
        this.listener = l;
        if (roots.isEmpty()) {
            host.showHint("לא נמצא אחסון");
            return;
        }
        browse(roots.size() == 1 ? roots.get(0).dir : null);
    }

    private boolean isRoot(File dir) {
        String p = dir.getAbsolutePath();
        for (Storage.Root r : roots) {
            if (p.equals(r.abs) || p.equals(r.canon)) return true;
        }
        return false;
    }

    private String nameOf(File dir) {
        String p = dir.getAbsolutePath();
        for (Storage.Root r : roots) {
            if (p.equals(r.abs) || p.equals(r.canon)) return r.label;
        }
        return dir.getName();
    }

    /** dir == null: רשימת האחסונים. */
    private void browse(File dir) {
        final ArrayList<String> labels = new ArrayList<String>();
        final ArrayList<File> files = new ArrayList<File>();
        final ArrayList<Integer> kinds = new ArrayList<Integer>();
        if (dir == null) {
            for (Storage.Root r : roots) {
                labels.add(r.label);
                files.add(r.dir);
                kinds.add(Integer.valueOf(ENTER));
            }
        } else {
            labels.add("\u2714 בחר כאן");
            files.add(dir);
            kinds.add(Integer.valueOf(PICK));
            boolean atRoot = isRoot(dir);
            if (!atRoot || roots.size() > 1) {
                labels.add("\u2191 למעלה");
                files.add(atRoot ? null : dir.getParentFile());
                kinds.add(Integer.valueOf(UP));
            }
            File[] kids = dir.listFiles(new FileFilter() {
                @Override public boolean accept(File f) {
                    return f.isDirectory() && !f.getName().startsWith(".");
                }
            });
            if (kids != null) {
                Arrays.sort(kids, new Comparator<File>() {
                    @Override public int compare(File a, File b) {
                        return a.getName().compareToIgnoreCase(b.getName());
                    }
                });
                for (File k : kids) {
                    labels.add("\u25B8 " + k.getName());
                    files.add(k);
                    kinds.add(Integer.valueOf(ENTER));
                }
            }
        }
        String t = dir == null ? title + " \u00B7 אחסון" : title + " \u00B7 " + nameOf(dir);
        host.showMenu(t, labels.toArray(new String[labels.size()]), new OverlayMenu.Listener() {
            @Override public void onPick(int index) {
                int k = kinds.get(index).intValue();
                File f = files.get(index);
                if (k == PICK) listener.onPick(f.getAbsolutePath());
                else browse(f);
            }

            @Override public void onDismiss() {}
        });
    }
}