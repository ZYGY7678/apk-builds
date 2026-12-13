# איך לבנות APK שאפשר להתקין ישירות (ללא ADB)

## הבעיה שתוקנה
הפרויקט המקורי לא כלל הגדרת signing — ולכן ה-APK שנבנה לא ניתן להתקנה ישירה.
עכשיו ה-`build.gradle` כולל `signingConfig` עם debug keystore.

---

## שלב 1: צור את ה-debug.keystore

פתח טרמינל בתוך תיקיית `app/` והרץ:

```bash
keytool -genkey -v \
  -keystore app/debug.keystore \
  -alias androiddebugkey \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -storepass android \
  -keypass android \
  -dname "CN=Android Debug, O=Android, C=US"
```

> ✅ `keytool` כלול ב-JDK — אם מותקן Android Studio, הוא כבר אצלך.

---

## שלב 2: בנה את ה-APK

### דרך Android Studio:
1. פתח את הפרויקט
2. תפריט: **Build → Build Bundle(s) / APK(s) → Build APK(s)**
3. ה-APK יימצא ב: `app/build/outputs/apk/debug/app-debug.apk`

### דרך שורת פקודה:
```bash
./gradlew assembleRelease
```
ה-APK יימצא ב: `app/build/outputs/apk/release/app-release.apk`

---

## שלב 3: התקנה על המכשיר

1. **העבר את ה-APK** למכשיר (Bluetooth, כבל, Google Drive, וכו')
2. פתח את הקובץ במנהל הקבצים של המכשיר
3. אם מבקש הרשאה: **הגדרות → אפליקציות → התקנה ממקורות לא ידועים → אפשר**
4. לחץ **התקן** ✅

---

## מה השתנה ב-build.gradle

נוסף בלוק `signingConfigs` עם הגדרות debug keystore סטנדרטיות,
ושני `buildTypes` (debug + release) מקושרים אליו.
