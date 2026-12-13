# אפליקציית מתמחים טופ (Android, KitKat + מקשים)

## מה זה
אפליקציה נייטיבית ל-Java (לא WebView, לא "עטיפת דפדפן") לפורום
[mitmachim.top](https://mitmachim.top/) שרץ על NodeBB. כל המסכים, הכפתורים
והניווט קיימים בתוך ה-APK; רק המידע עצמו (רשימת קטגוריות, נושאים, פוסטים)
מגיע דרך קריאות רשת ל-API הציבורי של NodeBB (`/api/...`) — בדיוק אותו JSON
שהאתר עצמו טוען לדפדפן.

## תאימות ל-Android 4.4.4 (KitKat / API 19)
- `minSdk 19`
- **OkHttp מוצמד לגרסה 3.12.13** (לא 4.x) — גרסאות 4.x דורשות API 21+ עבור ה-TLS
  שלהן ולא יעבדו על מכשיר KitKat אמיתי.
- **`TlsSocketFactory`** (ב-`network/`) מפעיל ידנית TLSv1.1/TLSv1.2 על כל
  socket, כי ב-KitKat הם קיימים במערכת אך כבויים כברירת מחדל ב-SSLSocketFactory
  הרגיל. בלי זה, חיבורי HTTPS לאתר יכשלו במכשיר אמיתי גם אם עובדים באמולטור חדש.
- Material Components מוצמד ל-1.9.0 (הגרסה האחרונה שעדיין תומכת ב-API 19;
  1.10+ קפצו ל-API 21).
- `coreLibraryDesugaring` מופעל כדי לאפשר קוד Java 8-style על ה-ART הישן.

## ניווט במקשים (D-Pad / מקלדת פיזית)
- כל שורה ב-`RecyclerView` (`item_category.xml`, `item_topic.xml`, `item_post.xml`)
  מוגדרת `focusable="true"` עם `bg_selectable_item.xml` — סלקטור שמדגיש
  ויזואלית (מסגרת + רקע צהוב) בדיוק כשהפוקוס עובר אליה עם מקשי חצים.
- `RecyclerView`/`SwipeRefreshLayout` מוגדרים `descendantFocusability="afterDescendants"`
  כדי שמקש "למטה" יעבור שורה-שורה בתוך הרשימה ולא "יברח" לרכיב אחר.
- ב-`MainActivity` מקשי המספרים **1/2/3/4** קופצים ישירות בין הלשוניות
  (בית / אחרונים / פופולרי / התחברות) — התנהגות מוכרת ממכשירי keypad.
- שדות הטופס במסך ההתחברות משתמשים ב-`nextFocusDown` לשרשור פוקוס הגיוני
  בין שם משתמש → סיסמה → כפתור התחברות.

## התחברות (login) וכתיבה
NodeBB לא דורש "מפתח מפתח" נפרד לקריאה או לכתיבה — זה בדיוק המנגנון שדפדפן
רגיל עושה:
1. `GET /api/config` → מחזיר `csrf_token`.
2. `POST /login` עם `username`, `password`, `_csrf` → השרת מחזיר cookie session.
3. ה-cookie נשמר ע"י `PrefsCookieJar` (מותאם אישית, שומר ל-SharedPreferences כדי
   שההתחברות תישאר גם אחרי סגירת האפליקציה) ומצורף אוטומטית לכל בקשה הבאה.

זה ממומש כרגע במסך ההתחברות בלבד (`LoginActivity` + `AuthRepository`).

## מה עוד חסר להשלמה מלאה (המשך טבעי)
- **כתיבת תגובה/נושא חדש**: אחרי login מוצלח, POST ל-`/api/v3/topics/{tid}`
  (תגובה) או `/api/v3/topics` (נושא חדש) עם אותו cookie+csrf.
- **התאמת המספר של הפוסטים בקטגוריה**: `/api/category/:cid` מחזיר עמוד ראשון
  בלבד — יש פרמטר `?page=` לדפדוף.
- **Room DB** (התלות כבר קיימת ב-`build.gradle`) — כרגע האפליקציה רק מציגה
  "אין חיבור" כשאין רשת; כדי שבאמת יוצג תוכן ששמור מפעם קודמת, צריך להוסיף
  Entity/DAO ולשמור את התוצאות האחרונות שהתקבלו מה-API.
- אייקון האפליקציה כרגע צורה גאומטרית פשוטה (`drawable/ic_launcher.xml`) —
  כדאי להחליף בלוגו אמיתי.

## מבנה התיקיות
```
model/      - מחלקות Java שממפות את ה-JSON של NodeBB
network/    - Retrofit, TLS fix, CookieJar, התחברות
ui/home/    - מסך הבית (רשימת קטגוריות)
ui/recent/  - "אחרונים"/"פופולרי" (משותף)
ui/topic/   - קטגוריה→נושאים, ונושא→תגובות
ui/login/   - התחברות
util/       - בדיקת חיבור לרשת
```
