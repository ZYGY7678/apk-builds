# 📍 GPS אופליין ישראל - Android App

אפליקציית GPS לאנדרואיד 4.4.4+ שעובדת **ללא אינטרנט** עם מפות מובנות.

---

## 🚀 התקנה ב-Android Studio

### דרישות מערכת:
- Android Studio 3.6+
- JDK 8
- Android SDK 28 (API 28)

### שלבים:
1. פתח Android Studio
2. **File → Open** → בחר את תיקיית `GPSOfflineApp`
3. המתן ל-Gradle Sync
4. לחץ **Run ▶** להרצה על המכשיר

---

## 🗺️ הוספת מפות אופליין לישראל

האפליקציה משתמשת ב-**osmdroid** שיכול לקרוא מפות מהקאש המקומי.

### שיטה 1: קובץ MBTiles (מומלץ)
1. הורד מפת ישראל בפורמט `.mbtiles` מ:
   - https://extract.bbbike.org/ (בחר Israel)
   - https://download.geofabrik.de/asia/israel-and-palestine.html
2. העתק את הקובץ למכשיר לנתיב:
   ```
   /sdcard/Android/data/com.gpsoffline.app/files/osmdroid/israel.mbtiles
   ```
3. הפעל מחדש את האפליקציה

### שיטה 2: הורדת tiles מראש
הורד tiles של ישראל ב-zoom levels 7-16 ושמור בתיקייה:
```
/sdcard/Android/data/com.gpsoffline.app/files/osmdroid/tiles/
```

### שיטה 3: MOBAC (Mobile Atlas Creator)
1. הורד MOBAC: https://mobac.sourceforge.io/
2. בחר Atlas Format: **OsmDroid ZIP**
3. בחר אזור ישראל
4. Zoom levels: 7-16
5. יצא ושמור ב-`/sdcard/Android/data/com.gpsoffline.app/files/osmdroid/`

---

## 🎮 מקשי הניווט

| מקש | פעולה |
|-----|--------|
| Volume Up | זום נכנס (קרוב) |
| Volume Down | זום יוצא (רחוק) |
| D-Pad Up | הזז מפה למעלה (צפון) |
| D-Pad Down | הזז מפה למטה (דרום) |
| D-Pad Left | הזז מפה שמאלה (מערב) |
| D-Pad Right | הזז מפה ימינה (מזרח) |
| כפתור מרכזי | חזרה למיקום שלי |

---

## 📱 כפתורי המסך

- **+/-** : זום נכנס/יוצא
- **▲▼◀▶** : הזזת מפה
- **📍** : מרכז מפה על המיקום שלי
- **ℹ** : מידע ועזרה

---

## 🔧 מבנה הפרויקט

```
GPSOfflineApp/
├── app/
│   ├── src/main/
│   │   ├── java/com/gpsoffline/app/
│   │   │   └── MainActivity.java     ← קוד ראשי
│   │   ├── res/
│   │   │   ├── layout/activity_main.xml  ← ממשק
│   │   │   ├── drawable/             ← כפתורים
│   │   │   └── values/               ← צבעים, מחרוזות
│   │   └── AndroidManifest.xml       ← הרשאות
│   └── build.gradle                  ← תלויות
└── build.gradle
```

---

## ⚙️ הגדרות GPS

- **עדכון מיקום**: כל 3 שניות
- **דיוק מינימלי**: 5 מטר
- **ספק**: GPS Hardware בלבד (ללא רשת)

---

## 📦 תלויות (Dependencies)

```gradle
implementation 'org.osmdroid:osmdroid-android:6.1.6'
implementation 'com.android.support:appcompat-v7:28.0.0'
```

---

## ❗ הרשאות נדרשות

```xml
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" />
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" />
```

---

## 🐛 פתרון בעיות

**המפה לא מציגה תוכן:**
→ ייתכן שאין מפות אופליין. ראה הוראות הוספת מפות למעלה.

**GPS לא עובד:**
→ וודא שה-GPS מופעל בהגדרות הטלפון.

**שגיאת הרשאות:**
→ הגדרות → אפליקציות → GPS אופליין → הרשאות → הפעל מיקום ואחסון.
