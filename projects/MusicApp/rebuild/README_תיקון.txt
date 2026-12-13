תיקון APK - MusicApp
======================

מה מצאתי:
- קובץ ה-APK ב-app/build/outputs/apk/debug נבנה עם android:debuggable="true"
  ב-<application> (זה מה שקורה כשבונים דרך כפתור ה-Run הירוק ב-Android Studio).
- android:testOnly לא היה קיים במניפסט הזה, אז זה לא היה חלק מהבעיה הפעם.
- ה-APK היה חתום עם v1+v2 signing (JAR + APK Signature Scheme v2) עם מפתח debug.

מה עשיתי:
1. פירקתי את ה-APK וניתחתי את ה-AndroidManifest.xml הבינארי (AXML) ברמת בייטים
   (בלי apktool, כי אין גישה לרשת שלו בסביבה הזו) ואיתרתי את הבית המדויק של
   android:debuggable בתגית <application> ושיניתי אותו מ-true ל-false.
2. הסרתי את קבצי החתימה הישנים (META-INF/*.SF, *.RSA, MANIFEST.MF).
3. יצרתי keystore חדש (musicapp_release.keystore, alias: musicapp,
   סיסמה: musicapp123) וחתמתי מחדש עם jarsigner בחתימת v1 בלבד
   (בלי v2), כדי להבטיח תאימות מקסימלית עם מכשירים ישנים ברמת API 19.

קובץ החתום המוכן להתקנה: MusicApp_fixed_signed.apk
(package: com.musicapp.app, minSdk/targetSdk: 19)

חשוב לזכור:
- אם יש לך גרסה קודמת של האפליקציה מותקנת על המכשיר עם חתימה אחרת -
  צריך להסיר אותה קודם (הסר התקנה) לפני שמתקינים את הגרסה הזו, כי אנדרואיד
  לא מאפשר עדכון בין שתי חתימות שונות.
- שמרתי את הקובץ musicapp_release.keystore בתוך הזיפ - כדאי לשמור אותו
  במקום בטוח, כי בפעם הבאה שתרצה לעדכן את האפליקציה (ולא להסיר את הגרסה
  הקיימת קודם) תצטרך לחתום עם אותו keystore בדיוק.
