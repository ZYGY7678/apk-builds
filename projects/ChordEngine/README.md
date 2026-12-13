# מזהה אקורדים (אפליקציית אנדרואיד)

אפליקציה שמזהה אקורדים מקובץ שמע, לגמרי על המכשיר. מבוססת על ChordMini / BTC (MIT) דרך ONNX Runtime.

## קומפילציה בגיטהאב
1. צור ריפו חדש בגיטהאב והעלה אליו את כל תוכן התיקייה (חשוב שהתיקייה `.github/workflows/build.yml` תעלה גם היא).
2. ה-Action "Build APK" ירוץ אוטומטית על כל push (או ידנית: Actions -> Build APK -> Run workflow).
3. בסיום: ברשימת ה-run תחת Artifacts הורד `ChordApp-apk`, חלץ והתקן את `app-debug.apk`.

ה-APK חתום בחתימת debug, אז מתקין ישירות. דורש Android 8.0 ומעלה (arm64 / arm32).

## שימוש
"בחר שיר" -> בוחרים קובץ (או "שתף" משיר באפליקציה אחרת לאפליקציה הזו) -> מקבלים רשימת אקורדים עם זמנים, אפשרות לאקורדים פשוטים (מז'ור/מינור), העתקה ושיתוף.

## מבנה
- `app/src/main/java/com/chordengine/` - המנוע: CQT, הרצת ONNX, פענוח שמע.
- `app/src/main/java/com/chordengine/app/MainActivity.java` - המסך.
- `app/src/main/assets/` - המודלים (`chordnet_2e1d.onnx`, `btc_chordmini.onnx`), קרנל ה-CQT והתוויות.