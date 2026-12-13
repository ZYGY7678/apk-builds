# Xiaomi Keys Controller

אפליקציה אנדרואיד **אופליין לחלוטין** לשיואמי מקשים.  
מינימום SDK: Android 4.4.4 (API 19)  
אין תלויות חיצוניות — רק Android SDK טהור.

---

## פיצ'רים

- **מקש כוכבית (✱)** — לחיצה אחת מחליפה בין מצב עכבר למצב מקשים, **ישירות מהמסך הראשי** ללא כניסה להגדרות
- **תפריט הגדרות מלא:**
  - סרגל גלילה למהירות הסמן (1–10) + פריסטים איטי/רגיל/מהיר
  - סרגל גלילה למהירות גלילה (1–8) + פריסטים שורה/רגיל/דף
  - בחירת האצה: כבויה / נמוכה / גבוהה
  - Fn = מהירות מהירה, Shift = מהירות איטית
  - תנועה חלקה, תנועה אלכסונית, Fn Lock, לחיצה בעצירה
- **שמירת הגדרות** ב-SharedPreferences (נשמר גם אחרי סגירה)
- **ממשק עברי RTL** עם ערכת צבעים כהה

---

## איך לבנות (Android Studio)

1. פתח Android Studio
2. **File → Open** → בחר את התיקייה `XiaomiKeysController`
3. המתן שגראדל יסנכרן (Sync Now)
4. **Build → Make Project** (Ctrl+F9)
5. **Run → Run 'app'** או בנה APK דרך **Build → Build APK(s)**

### דרישות
- Android Studio 1.x ומעלה
- Android SDK עם API 19 מותקן  
  (SDK Manager → Android 4.4 (API 19) → SDK Platform)
- Build Tools 19.1.0  
  (SDK Manager → Build Tools → 19.1.0)

---

## מבנה הפרויקט

```
app/src/main/
├── AndroidManifest.xml
├── java/com/xiaomikeys/controller/
│   ├── MainActivity.java         ← מסך ראשי + לכידת מקש ✱
│   ├── SettingsActivity.java     ← תפריט הגדרות מלא
│   └── KeyInterceptService.java  ← שירות רקע (ניתן להרחבה)
└── res/
    ├── layout/
    │   ├── activity_main.xml
    │   ├── activity_settings.xml
    │   └── row_key_map.xml
    ├── values/
    │   ├── strings.xml
    │   └── styles.xml
    ├── drawable/
    │   ├── card_bg.xml
    │   ├── bg_btn_mouse.xml / bg_btn_keys.xml
    │   ├── ic_mouse.xml / ic_keyboard.xml
    │   └── ...
    └── menu/main_menu.xml
```

---

## הערות טכניות

- `onKeyDown(KEYCODE_STAR)` ב-MainActivity לוכד את לחיצת הכוכבית בזמן שהאפליקציה פעילה
- ההגדרות נשמרות ב-SharedPreferences תחת `XiaomiKeysPrefs`
- `KeyInterceptService` ניתן להרחבה עם AccessibilityService כדי ללכוד את המקש גם ברקע
