package com.simplelauncher.app;

import java.util.ArrayList;
import java.util.List;

/**
 * Master list of every square that can appear on the home screen.
 * Which ones are enabled (and therefore shown) is controlled entirely
 * from the in-app Settings > "עריכת מסך הבית" screen — nothing here
 * touches the system launcher list.
 */
public class WidgetRegistry {

    public static class WidgetDef {
        public final String id;
        public final String label;
        public final String icon;
        public final Class<?> targetActivity;

        WidgetDef(String id, String label, String icon, Class<?> targetActivity) {
            this.id = id;
            this.label = label;
            this.icon = icon;
            this.targetActivity = targetActivity;
        }
    }

    public static List<WidgetDef> all() {
        List<WidgetDef> list = new ArrayList<>();
        list.add(new WidgetDef("music", "\u05DE\u05D5\u05D6\u05D9\u05E7\u05D4", "\u266A", PlayerActivity.class));
        list.add(new WidgetDef("disc", "\u05E8\u05E9\u05D9\u05DE\u05EA \u05D4\u05E9\u05DE\u05E2\u05D4", "\u25C9", PlaylistActivity.class));
        list.add(new WidgetDef("folder", "\u05E7\u05D1\u05E6\u05D9\u05DD", "\u25A4", FilesActivity.class));
        list.add(new WidgetDef("record", "\u05D4\u05E7\u05DC\u05D8\u05D4", "\u25CF", RecordActivity.class));
        list.add(new WidgetDef("apps", "\u05D0\u05E4\u05DC\u05D9\u05E7\u05E6\u05D9\u05D5\u05EA", "\u2261", AppsActivity.class));
        list.add(new WidgetDef("settings", "\u05D4\u05D2\u05D3\u05E8\u05D5\u05EA", "\u2699", SettingsActivity.class));
        list.add(new WidgetDef("bluetooth", "\u05D1\u05DC\u05D5\u05D8\u05D5\u05EA'", "\u25E6", BluetoothActivity.class));
        list.add(new WidgetDef("display", "\u05EA\u05E6\u05D5\u05D2\u05D4", "\u2600", DisplayActivity.class));
        list.add(new WidgetDef("about", "\u05D0\u05D5\u05D3\u05D5\u05EA", "\u2139", AboutActivity.class));
        return list;
    }

    public static WidgetDef byId(String id) {
        for (WidgetDef w : all()) {
            if (w.id.equals(id)) return w;
        }
        return null;
    }
}
