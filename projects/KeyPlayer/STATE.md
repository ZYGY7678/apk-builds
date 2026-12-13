# KeyPlayer: STATE

## הושלם: שלב 1 (שלד ומערכת מקשים)
Java, minSdk 19, בלי ספריות חיצוניות (framework בלבד). חבילה `com.keyplayer.app`.
Gradle: AGP 7.4.2, Gradle 7.5, compileSdk 33, targetSdk 28. נבדק: כל קבצי ה-Java מתקמפלים מול android.jar של API 19.
אם Android Studio מציע שדרוג AGP: לא חובה. אם יש בעיית Gradle, להחליף ב-Gradle של פרויקט קודם שהתקמפל.

## מבנה
- `ui/MainActivity`: מסגרת (כותרת, תוכן, `BottomNavBar`, `SoftKeyBar`, `ToastHint`). שומר היסטוריית כרטיסיות. `dispatchKeyEvent` מעביר הכול ל-`KeyDispatcher`.
  - `createScreen(Tab)`: **כאן מחליפים placeholder במסך אמיתי** (`switch` לפי Tab).
  - API ל-dispatcher: `currentScreen, isOverlayShowing, overlayAction, moveTab, openTab, goBack, showOptions, onUnhandledAction`. ציבורי: `showHint(String)`.
  - `onUnhandledAction(KeyAction)`: כאן יחוברו פעולות הנגן (שלב 3), מועדפים/רשימות (9), סימון (11). כרגע רק חיווי.
- `ui/KeyDispatcher`: הטיפול היחיד במקשים. סדר: תפריט צף, אז `BaseScreen.onAction`, אז גלובלי.
  OK קצר נורה בעזיבה, OK ארוך (זמן המערכת) נורה פעם אחת כ-`OK_LONG`. ↑↓ שלא טופלו חוזרים false ומערכת הפוקוס של אנדרואיד מזיזה.
  מקשי 2,7,8,9 חוזרים בהחזקה.
- `ui/BaseScreen`: חוזה מסך: `onAction(KeyAction)` (true=טופל), `onBack()`, `softLeft/softCenter/softRight` (null=ברירת מחדל), `capturesTyping()` (בזמן הקלדה ספרות עוברות לשדה), `onShow/onHide` (שומר ומשחזר פוקוס לפי אינדקס).
- `ui/PlaceholderScreen`: מסך זמני + 3 שורות בדיקה (פוקוס, OK, OK ארוך, גלילה). יוחלף שלב אחרי שלב.
- `ui/Theme`: צבעי יום/לילה (`bg, surface, text, dim, accent, focusFill, onAccent, scrim`). `Theme.load(ctx)` לפני בניית Views. `Theme.focusBackground()` + `Theme.styleRow(TextView)` = **הרקע האחיד לכל רכיב שניתן לפוקוס** (מסגרת ירוקה + רקע). להשתמש בהם בכל מסך. החלפת מצב: `Theme.setNight` ואז `recreate()`.
- `ui/Tab`: 9 הכרטיסיות לפי הסדר: תורים, מנגן עכשיו, תיקיות, אלבומים, אמנים, סגנונות, רשימות השמעה, חיפוש, עוד. מסך הבית = מנגן עכשיו.
- `ui/widget`: `IconView` (אייקוני קו בקוד), `BottomNavBar` (לא ניתן לפוקוס בכוונה), `SoftKeyBar` (תמיד LTR פיזי), `ToastHint`, `OverlayMenu` (תפריט/בורר צף: ↑↓ OK Back, בלי תלות בפוקוס; הבסיס לתפריטים ודיאלוגים בהמשך: `OverlayMenu.show(root, title, labels, listener)`).
- `util/KeyAction` (טבלת הפעולות + `stage`), `util/KeyMap` (קוד מקש -> פעולה; מקש רך שמאלי/Menu=אפשרויות, ימני/Back=חזרה), `util/Dp`.
- `data/Prefs` (כרגע רק night). `service/` ריק (שלב 3).

## התנהגות שנקבעה
- כל ה-UI RTL (`root.setLayoutDirection(RTL)`). פס מקשים רכים LTR פיזי.
- ←→ מחליפים כרטיסייה במעגל. בגלל RTL: **שמאלה = כרטיסייה הבאה, ימינה = הקודמת** (תואם את סדר האייקונים על המסך). מסך יכול לצרוך ←→ לפני כן (גריד), ובקצה מחזיר false.
- Back: קודם `screen.onBack()`, אחר כך חזרה להיסטוריית הכרטיסיות, אחר כך למנגן עכשיו, ובבית: `moveTaskToBack` (מזעור).
- 0 = מעבר לכרטיסיית חיפוש (בשלב 12 יהפוך לחיפוש גלובלי). # = מעבר למנגן עכשיו. * = `SELECT_TOGGLE` (מסך שרוצה אותו צורך ב-`onAction`).
- אפשרויות (מקש רך שמאלי/Menu): כרגע תפריט עם מעבר יום/לילה ואודות.
- משלב 3: מקשים 4-9 פועלים תמיד על ההשמעה. 1 ו-3 על השיר שבפוקוס ברשימה, ועל השיר המתנגן במסך הנגן.

## בדיקה במכשיר (שלב 1)
←→ עוברים בין כל 9 האייקונים במעגל, כותרת ומונה מתעדכנים. Back חוזר אחורה בהיסטוריה ובסוף מזער. ↑↓ מזיזים פוקוס בשורות הבדיקה (מסגרת ירוקה). OK ו-OK ארוך מציגים הודעה. מקשי 1-9, *, # מציגים הודעה עם שם הפעולה. 0 פותח חיפוש, # פותח מנגן עכשיו. מקש רך שמאלי פותח תפריט.
פוקוס חוזר לאותה שורה אחרי חזרה לכרטיסייה.

## נשאר
שלבים 2-18 לפי התוכנית. אין לשנות קוד משלב 1 אלא לתקן באגים.