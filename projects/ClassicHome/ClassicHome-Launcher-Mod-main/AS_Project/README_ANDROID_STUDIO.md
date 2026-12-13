# ClassicHome Launcher Mod — פרויקט Android Studio (Gradle)

## מה זה
פרויקט Gradle רגיל שנבנה מתוך הקוד המקורי (jadx decompile מלא) + כל השינויים
שביצענו (תפריט לחיצה ארוכה: הסר התקנה / הסתר יישום / השבתה ברוט) + כל המשאבים
המקוריים (`res/`) והמניפסט.

## ⚠️ שלב קריטי לפני שמפתחים ה-Build — SDK מותאם
האפליקציה משתמשת ב-API-ים חבויים (hidden APIs) שקיימים רק ב-`android.jar`
המותאם של Duoqin/Spreadtrum ל-API 19 (למשל `android.app.EventRecordManager`,
`FeatureBarHelper` וכו') — הם **לא קיימים** ב-SDK הציבורי הרגיל של גוגל.
בלעדיהם ה-build ייכשל עם שגיאות "cannot find symbol".

הקובץ המותאם נמצא אצלכם כבר ב-`tools/android-19/android.jar` (בתיקיית הפרויקט
המקורית, לא כאן).

**הדרך הנכונה** להתקין אותו כ"פלטפורמה" אמיתית ב-SDK, כדי ש-Android Studio,
Lint וה-build כולם יזהו אותו:

1. אתרו את תיקיית ה-Android SDK שלכם (בד"כ
   `C:\Users\<שם משתמש>\AppData\Local\Android\Sdk`).
2. אם אין לכם `platforms\android-19`, פתחו את SDK Manager והתקינו
   "Android 4.4.4 (API 19)" פעם אחת (רק כדי ליצור את התיקייה עם שאר קבצי
   הפלטפורמה — build.prop, framework aidl וכו').
3. **החליפו** את הקובץ `platforms\android-19\android.jar` בקובץ
   `tools\android-19\android.jar` מהפרויקט המקורי שלכם (גבו קודם את המקורי).
4. פתחו את הפרויקט ב-Android Studio, `File > Sync Project with Gradle Files`.

לאחר מכן `compileSdkVersion 19` ב-`app/build.gradle` יפנה אוטומטית לקובץ
המותאם, ללא צורך בשום שינוי נוסף.

### אופציה חלופית (מהירה יותר, פחות "נקייה")
אם אתם לא רוצים לגעת ב-SDK הגלובלי שלכם: העתיקו את `tools/android-19/android.jar`
מהפרויקט המקורי לתוך `app/libs/` כאן (למשל בשם `android-19-vendor.jar`), ואז
פתחו את `app/build.gradle` והסירו את ה-`//` משורת:
```groovy
compileOnly files('libs/android-19-vendor.jar')
```
זה יעבוד ל-compile, אבל Lint והשלמת קוד (autocomplete) ב-IDE לא תמיד יזהו
נכון את המחלקות החבויות (ייתכנו קווים אדומים מטעים בעורך, גם אם ה-build
עצמו מצליח).

## חתימה
`debug.keystore` המקורי שלכם כבר מוגדר כ-`signingConfig` של ה-debug build,
כך שה-APK שייבנה יתאים לחתימה שכבר מותקנת במכשיר (אין צורך בהסרת התקנה קודמת
אם אתם ממשיכים עם אותו keystore).

## שיטת העבודה המומלצת בפועל
עדכון: כל המשאבים החסרים של Duoqin (`duoqin_list_padding_horizontal`,
`duoqin_color_button_bar_background`, `Theme.Holo.Light.NewUI` וכו') כבר
טופלו ישירות בפרויקט הזה — פירקנו את `tools/framework/1.apk` המקורי
וחילצנו את הערכים האמיתיים (dimens/colors), הגדרנו אותם מקומית ב-
`res/values`, ושינינו את ההפניות מ-`@android:...` ל-`@...` הרגילות. את
`Theme.Holo.Light.NewUI` הגדרנו כ-stand-in שיורש מ-`Theme.Holo.Light`
הציבורי (בלי כל עשרות ה-override-ים הפנימיים של Duoqin, שרובם ממילא
תלויים בעוד ועוד משאבים לא-ציבוריים) — זה מספיק כדי לקמפל ולראות preview
סביר ב-IDE. את `duoqin_list_divider_inset` (drawable — קובץ PNG בפועל)
לא הצלחנו לחלץ מהפריימוורק, אז הוא הוחלף בקו דק גנרי כ-placeholder.

**המשמעות:** `Build → Make Project` אמור לעבוד עכשיו. עם זאת, ה-**מראה
בפועל על המכשיר האמיתי** עדיין ייקבע לפי ה-framework המותאם האמיתי רק
כשתבנו עם `build_and_deploy.py` (הסקריפט המקורי) — כי הוא מזין ל-aapt2
את `tools/framework/1.apk` האמיתי, לא את ה-stand-in-ים שהגדרנו כאן. כלומר:
- **build כאן ב-AS** → טוב לקומפילציה/עריכה/preview משוער.
- **build עם הסקריפט המקורי** → נותן את המראה האמיתי והמדויק על המכשיר.

אם תיתקלו עוד בשגיאת "resource ... not found" על עוד משאב `duoqin_*`
שפספסנו — תגידו לי איזה, ואני אחלץ גם אותו מהפריימוורק באותה שיטה.

## שינוי נתיב ה-SDK
כבר יצרתי לכם `local.properties` עם ניחוש סביר לנתיב הסטנדרטי
(`C:/Users/Owner/AppData/Local/Android/Sdk`). אם ה-SDK אצלכם מותקן
במיקום אחר, פתחו את הקובץ `local.properties` (בתיקיית השורש של הפרויקט,
ליד `build.gradle`) ותעדכנו את השורה `sdk.dir=` בהתאם. את הנתיב המדויק
אפשר לבדוק ב-Android Studio תחת File → Settings → Appearance & Behavior
→ System Settings → Android SDK.

## מבנה
```
app/
  src/main/
    java/          <- כל קוד המקור (jadx decompile + השינויים שלנו)
    res/           <- כל המשאבים המקוריים (כולל public.xml עם ה-IDs המקוריים)
    AndroidManifest.xml
  libs/               <- ריק; ראו README לגבי android-19-vendor.jar
  build.gradle
build.gradle
settings.gradle
gradle.properties
```

## הערה לגבי jadx
רוב הקוד הגיע מפירוק (`jadx`) של ה-APK המקורי. ברוב המקרים זה מקמפל ישר,
אבל אם תתקלו בשגיאת קומפילציה בקובץ ספציפי (jadx לפעמים מייצר תחביר לא
תקני לחלוטין בקבצים מורכבים/obfuscated) — תעדכנו אותי איזה קובץ ואיזו
שגיאה ואני אתקן אותו ידנית.

## תיקונים נוספים שבוצעו
- `HebrewDatePicker.java` השתמש ב-`libcore.icu.ICU` — מחלקה פנימית של
  המערכת שאף אפליקציה לא יכולה לגשת אליה (גם לא ב-AOSP רגיל), למרות
  ש-jadx הצליח לפרק אותה. הוחלף ב-API הציבורי המקביל
  (`android.text.format.DateFormat.getBestDateTimePattern`, זמין מ-API 18)
  + מימוש מקומי קטן שמחליף את `ICU.getDateFormatOrder`.

## המשך העבודה כרגיל
כל התהליך הישן (`build_and_deploy.py`, `tools/`) עדיין קיים ותקף בתיקיית
הפרויקט המקורית אם תעדיפו להמשיך לעבוד כך — זה לא נמחק, רק נוסף מבנה
Gradle מקביל.
