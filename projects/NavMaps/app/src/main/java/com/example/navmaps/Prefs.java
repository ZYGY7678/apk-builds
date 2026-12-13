package com.example.navmaps;

import android.content.Context;
import android.content.SharedPreferences;

/** מפתחות הגדרות וגישה נוחה אליהן. */
public final class Prefs {
    public static final String FILE = "navmaps";
    public static final String MAP_PATH = "map_path";

    public static final String UI_THEME = "ui_theme";        // 0 בהיר, 1 כהה, 2 אוטומטי
    public static final String MAP_THEME = "map_theme";      // 0 Waze, 1 OSM, 2 ברירת מחדל
    public static final String TEXT_SIZE = "text_size";      // 0..2
    public static final String ROUTE_COLOR = "route_color";  // 0..4
    public static final String ROUTE_WIDTH = "route_width";  // 0..2
    public static final String SCALE_BAR = "scale_bar";
    public static final String SHOW_FABS = "show_fabs";
    public static final String PROFILE = "profile";          // 0 רכב, 1 אופניים, 2 הליכה
    public static final String ME_STYLE = "me_style";        // 0 חץ בסגנון Waze, 1 סמל כלי הנסיעה
    public static final String UNITS = "units";              // 0 ק"מ, 1 מייל
    public static final String SEARCH_SCOPE = "search_scope";// 0 ישראל, 1 העולם
    public static final String FOLLOW_START = "follow_start";
    public static final String GPS_MODE = "gps_mode";        // 0 חסכוני, 1 רגיל, 2 מדויק
    public static final String KEEP2 = "keep_screen2";       // 0 לא, 1 בניווט, 2 תמיד
    public static final String NIGHT_SHADE = "night_shade";
    public static final String SPEEDO = "speedo";
    public static final String SPEEDO_SIZE = "speedo_size";  // 0..2
    public static final String SPEED_LIMIT = "speed_limit";  // אינדקס ב-LIMITS
    public static final String SPEED_BEEP = "speed_beep";
    public static final String VOICE = "voice";
    public static final String REC_MAX = "rec_max";          // אורך הקלטה מקסימלי: 0=2ש 1=3ש 2=4ש 3=6ש 4=8ש
    public static final String REC_AUTO = "rec_auto";        // עצירה אוטומטית אחרי שתיקה
    public static final String USE_REC = "use_rec";          // להשתמש בהקלטות שלי במקום קול המכשיר
    public static final String AUTO_REROUTE = "auto_reroute";
    public static final String AUTO_ZOOM = "auto_zoom";
    public static final String AUTO_RECENTER = "auto_recenter"; // 0 כבוי, 1=5ש, 2=10ש, 3=20ש
    public static final String AUTO_START = "auto_start";
    public static final String SEARCH_LIMIT = "search_limit";   // 0=3, 1=6, 2=10
    public static final String SAVE_HISTORY = "save_history";
    public static final String START_ZOOM = "start_zoom";       // 0=גובה 200מ׳ (ברירת מחדל), 1=50מ׳, 2=100מ׳, 3=500מ׳, 4=ללא
    public static final String SEARCH_MODE = "search_mode";     // 0 מונחה: עיר > רחוב > מספר, 1 חופשי
    public static final String SEARCH_SRC = "search_src";       // 0 מפה בלבד, 1 מפה ואז אינטרנט, 2 אינטרנט בלבד
    public static final String FAVS = "favs";
    public static final String RECENTS = "recents";
    public static final String PAN_STEP = "pan_step";        // 0..2
    public static final String KEY_STAR = "key_star";        // פעולת מקש * (ברירת מחדל 0 = זום+)
    public static final String KEY_POUND = "key_pound";      // פעולת מקש # (ברירת מחדל 1 = זום-)
    public static final String SONG_BOX = "song_box";        // מלבן צף עם שם השיר
    public static final String PURGE_CACHE = "purge_cache";
    public static final String KEYS_HELP_SEEN = "keys_help_seen"; // הסבר המקשים כבר הוצג בהפעלה הראשונה

    public static final int[] ROUTE_COLORS = {0xFF7B4DFF, 0xFF2D9BFF, 0xFFE02020, 0xFF1B9E4B, 0xFFF39C12};
    public static final int[] LIMITS = {0, 50, 60, 80, 90, 100, 110, 120, 130};

    /** מהירות ממוצעת (קמ״ש) לכלי נסיעה לחישוב זמן; 0 = אוטומטי (לפי שרת הניתוב). */
    public static int vehicleKmh(Context c, int profile) {
        int def = profile >= 0 && profile < VehicleIcons.DEFAULT_KMH.length ? VehicleIcons.DEFAULT_KMH[profile] : 0;
        return sp(c).getInt("vspeed" + profile, def);
    }

    private Prefs() {}

    public static SharedPreferences sp(Context c) { return c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }
    public static int i(Context c, String k, int d) { return sp(c).getInt(k, d); }
    public static boolean b(Context c, String k, boolean d) { return sp(c).getBoolean(k, d); }

    /** מאפס את כל ההגדרות חוץ מהמפה שנבחרה. */
    public static void resetAll(Context c) {
        String map = sp(c).getString(MAP_PATH, null);
        String favs = sp(c).getString(FAVS, null), rec = sp(c).getString(RECENTS, null);
        SharedPreferences.Editor e = sp(c).edit().clear();
        if (map != null) e.putString(MAP_PATH, map);
        if (favs != null) e.putString(FAVS, favs);
        if (rec != null) e.putString(RECENTS, rec);
        e.apply();
    }
}
