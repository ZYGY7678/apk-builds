SimpleContacts - פרויקט משוחזר (חבילת smali, מתאים ל-Android 4.4.4 / API 19)

מה זה: קוד המקור (Java) נמחק, אז זה הפרויקט שנבנה מתוך ה-APK. זה הקוד המדויק של האפליקציה,
בפורמט smali, והוא נבנה מחדש עם build.sh.

מבנה:
  smali/                 קוד האפליקציה (smali)
  res/, AndroidManifest.xml
  signing/contacts.keystore   מפתח החתימה (סיסמה: contacts123, alias: contacts)
  build.sh               בנייה: APKTOOL=/path/apktool.jar ./build.sh
  reference-java/        קוד Java משוחזר לקריאה בלבד - לא מיועד לבנייה (חלק מהמתודות לא פוענחו במלואן)

שינויים בגרסה הזו:
  * אנשי קשר: קריאה, כתיבה וזיהוי מאנשי הקשר של המערכת (ContactsContract)
  * יומן שיחות: קריאה מיומן השיחות של המערכת; אם המערכת לא רשמה שיחה, האפליקציה רושמת אותה ביומן של המערכת

חשוב: לעדכון עתידי חתמו תמיד עם אותו keystore, כדי שההתקנה תתעדכן מעל הקיימת בלי הסרה.