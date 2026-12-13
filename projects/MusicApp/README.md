# אפליקציית מוזיקה לאנדרואיד

## מבנה הפרויקט
פרויקט Android Studio מלא עם:
- minSdkVersion: 19 (Android 4.4 KitKat ומעלה)
- targetSdkVersion: 33
- שפה: Java

---

## בניית APK להתקנה (ללא ADB)

### שלב 1 — יצירת Keystore (פעם אחת בלבד)
פתח Terminal / Command Prompt והרץ:

```
keytool -genkeypair -v -keystore musicapp.jks -alias musicapp -keyalg RSA -keysize 2048 -validity 10000
```
הזן סיסמה כלשהי (למשל: `musicapp123`) ואשר את הפרטים.
העתק את קובץ `musicapp.jks` לתיקייה `app/`.

### שלב 2 — עדכן את app/build.gradle
כבר מוגדר בקובץ (signingConfigs.release).
אם שינית סיסמה — ערוך את storePassword ו-keyPassword בהתאם.

### שלב 3 — בנה APK ב-Android Studio
1. פתח Android Studio → File → Open → בחר תיקיית MusicApp
2. המתן ל-Gradle Sync
3. Build → Generate Signed Bundle / APK
4. בחר APK → Next
5. בחר את קובץ ה-`app/keystore.jks`
6. הזן סיסמה: `musicapp123`, alias: `musicapp`
7. בחר release → Finish
8. ה-APK יישמר בתיקייה: `app/release/app-release.apk`

### או — בנה מהירה ב-Terminal (debug APK):
```
cd MusicApp
./gradlew assembleDebug
```
ה-APK יישמר ב: `app/build/outputs/apk/debug/app-debug.apk`

---

## התקנה על הטלפון

1. **הפעל Unknown Sources:**
   - Android 8 ומעלה: הגדרות → אפליקציות → התקנת אפליקציות לא ידועות → הפעל עבור מנהל הקבצים
   - Android 7 ומטה: הגדרות → אבטחה → מקורות לא ידועים → הפעל

2. **העבר את ה-APK לטלפון** (USB / Bluetooth / שיתוף קבצים / Google Drive)

3. **פתח את הקובץ** ממנהל הקבצים בטלפון → לחץ התקן

---

## מיפוי מקשים

| מקש | פעולה |
|-----|--------|
| 1 | הוספה / הסרה ממועדפים |
| 2 | הגברת שמע |
| 3 | מעבר לטאב מועדפים |
| 4 | שיר קודם |
| 5 | השהה / המשך |
| 6 | שיר הבא |
| 7 | קפיצה אחורה (שניות מהגדרות) |
| 8 | הנמכת שמע |
| 9 | קפיצה קדימה (שניות מהגדרות) |
| 0 | חיפוש מתקדם |
| MENU | הגדרות |
| BACK | אחורה / טאב ראשון |
| DPAD CENTER | בחירה |
| DPAD LEFT/RIGHT | מעבר בין טאבים |
| DPAD UP/DOWN | גלילה ברשימה |