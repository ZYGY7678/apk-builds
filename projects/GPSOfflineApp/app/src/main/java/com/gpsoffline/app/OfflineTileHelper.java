package com.gpsoffline.app;

import android.content.Context;
import android.content.res.AssetManager;
import android.os.Environment;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * עוזר לניהול tiles אופליין
 * מכוון את osmdroid לחפש מפות מהמיקום הנכון
 */
public class OfflineTileHelper {

    // ישראל - גבולות גיאוגרפיים
    public static final double ISRAEL_NORTH = 33.3;
    public static final double ISRAEL_SOUTH = 29.5;
    public static final double ISRAEL_WEST  = 34.2;
    public static final double ISRAEL_EAST  = 35.9;
    public static final double ISRAEL_CENTER_LAT = 31.5;
    public static final double ISRAEL_CENTER_LON = 35.0;

    // Zoom levels מומלצים לישראל
    public static final int ZOOM_COUNTRY = 8;    // כל ישראל
    public static final int ZOOM_REGION  = 11;   // אזור
    public static final int ZOOM_CITY    = 14;   // עיר
    public static final int ZOOM_STREET  = 17;   // רחוב

    /**
     * מחזיר את נתיב ה-tiles האופליין
     */
    public static File getOfflineTilePath(Context context) {
        File basePath = context.getExternalFilesDir(null);
        if (basePath == null) {
            basePath = context.getFilesDir();
        }
        return new File(basePath, "osmdroid");
    }

    /**
     * שם תיקיית ה-assets שבה נמצאים קבצי המפות המובנים
     */
    private static final String ASSETS_MAPS_DIR = "maps";

    /**
     * מעתיק קבצי .mbtiles מובנים מתוך ה-APK (assets/maps) לתיקיית ה-cache
     * של osmdroid בהפעלה הראשונה. מחזיר true אם יש לפחות קובץ מפה אחד מוכן.
     */
    public static boolean ensureBundledMapsCopied(Context context) {
        File tilesDir = getOfflineTilePath(context);
        if (!tilesDir.exists()) {
            tilesDir.mkdirs();
        }

        AssetManager assetManager = context.getAssets();
        boolean copiedAny = false;

        try {
            String[] assetFiles = assetManager.list(ASSETS_MAPS_DIR);
            if (assetFiles == null) return hasOfflineTiles(context);

            for (String fileName : assetFiles) {
                String lower = fileName.toLowerCase();
                if (!lower.endsWith(".mbtiles") && !lower.endsWith(".zip") && !lower.endsWith(".sqlite")) {
                    continue; // מתעלם מ-README וקבצים אחרים
                }

                File destFile = new File(tilesDir, fileName);

                // אם הקובץ כבר הועתק ובאותו גודל - לא מעתיקים שוב
                if (destFile.exists() && destFile.length() > 0) {
                    copiedAny = true;
                    continue;
                }

                copyAssetFile(assetManager, ASSETS_MAPS_DIR + "/" + fileName, destFile);
                if (destFile.exists() && destFile.length() > 0) {
                    copiedAny = true;
                }
            }
        } catch (IOException e) {
            // אם יש שגיאה, נבדוק אם יש מפות שהמשתמש כבר הכניס בעצמו
            return hasOfflineTiles(context);
        }

        return copiedAny || hasOfflineTiles(context);
    }

    /**
     * מעתיק קובץ בודד מתוך assets ליעד בזיכרון החיצוני
     */
    private static void copyAssetFile(AssetManager assetManager, String assetPath, File destFile) throws IOException {
        InputStream in = null;
        OutputStream out = null;
        try {
            in = assetManager.open(assetPath);
            out = new FileOutputStream(destFile);

            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            out.flush();
        } finally {
            if (in != null) {
                try { in.close(); } catch (IOException ignored) {}
            }
            if (out != null) {
                try { out.close(); } catch (IOException ignored) {}
            }
        }
    }

    /**
     * בודק אם יש מפות אופליין
     */
    public static boolean hasOfflineTiles(Context context) {
        File tilesDir = getOfflineTilePath(context);
        if (!tilesDir.exists()) return false;

        // בדוק אם יש קבצי mbtiles או zip
        File[] files = tilesDir.listFiles();
        if (files == null) return false;

        for (File f : files) {
            String name = f.getName().toLowerCase();
            if (name.endsWith(".mbtiles") || name.endsWith(".zip") || name.endsWith(".sqlite")) {
                return true;
            }
        }
        return false;
    }

    /**
     * מחזיר את כל קבצי ארכיון המפות האופליין (mbtiles/sqlite/zip/gemf) שנמצאים
     * בתיקיית ה-cache, כדי שניתן יהיה להעביר אותם ל-OfflineTileProvider של osmdroid.
     */
    public static File[] getMapArchiveFiles(Context context) {
        File tilesDir = getOfflineTilePath(context);
        if (!tilesDir.exists()) return new File[0];

        File[] files = tilesDir.listFiles();
        if (files == null) return new File[0];

        List<File> archives = new ArrayList<>();
        for (File f : files) {
            String name = f.getName().toLowerCase();
            if (name.endsWith(".mbtiles") || name.endsWith(".sqlite") || name.endsWith(".zip") || name.endsWith(".gemf")) {
                archives.add(f);
            }
        }
        return archives.toArray(new File[0]);
    }

    /**
     * הסבר למשתמש כיצד להוסיף מפות
     */
    public static String getSetupInstructions(Context context) {
        File path = getOfflineTilePath(context);
        return "להוספת מפות אופליין:\n\n" +
               "1. הורד קובץ .mbtiles של ישראל\n" +
               "2. העתק לנתיב:\n" + path.getAbsolutePath() + "\n\n" +
               "3. הפעל מחדש את האפליקציה\n\n" +
               "מקור מפות חינמי:\n" +
               "extract.bbbike.org → Israel";
    }
}
