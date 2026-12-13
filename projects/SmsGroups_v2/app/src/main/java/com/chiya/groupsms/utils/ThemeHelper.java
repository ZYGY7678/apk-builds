package com.chiya.groupsms.utils;

import android.content.Context;
import android.graphics.Typeface;
import android.widget.TextView;

public class ThemeHelper {

    public static void applyTextStyle(Context context, TextView textView) {
        int color = DataManager.getTextColor(context);
        int size = DataManager.getFontSize(context);
        String fontFamily = DataManager.getFontFamily(context);

        textView.setTextColor(color);
        textView.setTextSize(size);
        applyFont(context, textView, fontFamily);
    }

    public static void applyFont(Context context, TextView textView, String fontFamily) {
        Typeface typeface;
        switch (fontFamily) {
            case "serif":
                typeface = Typeface.SERIF;
                break;
            case "monospace":
                typeface = Typeface.MONOSPACE;
                break;
            default:
                typeface = Typeface.SANS_SERIF;
                break;
        }
        textView.setTypeface(typeface);
    }

    public static int[] getColorOptions() {
        return new int[]{
                0xFF212121, // Black
                0xFF1565C0, // Blue
                0xFF2E7D32, // Green
                0xFFC62828, // Red
                0xFF6A1B9A, // Purple
                0xFFE65100, // Orange
                0xFF00838F, // Teal
                0xFF795548  // Brown
        };
    }

    public static String[] getColorNames() {
        return new String[]{"שחור", "כחול", "ירוק", "אדום", "סגול", "כתום", "טורקיז", "חום"};
    }

    public static String[] getFontFamilies() {
        return new String[]{"default", "serif", "monospace"};
    }

    public static String[] getFontFamilyNames() {
        return new String[]{"ברירת מחדל", "Serif", "Monospace"};
    }
}
