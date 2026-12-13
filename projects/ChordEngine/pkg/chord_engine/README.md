# מנוע זיהוי אקורדים לאנדרואיד (On-device)

זיהוי אקורדים מקובץ שמע, לגמרי על המכשיר, בלי אינטרנט. מבוסס על ChordMini / BTC (רישיון MIT) בפורמט ONNX.

## מה בפנים
| נתיב | תיאור |
|---|---|
| `android/chordengine/` | מודול ספרייה לאנדרואיד (Java). כולל את המודלים ב-`src/main/assets` |
| `android/UsageExample.java` | דוגמת שימוש |
| `desktop_test/` | בדיקות על מחשב (Java רגיל) מול librosa ו-numpy |
| `python/` | סקריפטים: ייצוא ל-ONNX, בניית קרנל ה-CQT, השוואת מנועים |
| `model_config.json` | חוזה הקלט/פלט ורשימת 170 האקורדים |

## התקנה
1. העתק את התיקייה `android/chordengine` לפרויקט שלך.
2. ב-`settings.gradle`: `include ':chordengine'`
3. ב-`app/build.gradle`: `implementation project(':chordengine')`
4. השתמש לפי `android/UsageExample.java`. דורש Android 8.0 (API 26) ומעלה. קריאה מ-thread רקע.

## בחירת מודל
- `CHORDNET_2E1D` (9.6MB): קל ומהיר, תוצאה כמעט זהה. ברירת המחדל המומלצת.
- `BTC` (13MB): מודל BTC משופר מ-ChordMini, קצת כבד יותר.

על 4 השירים של נפתלי קמפה שהעלית שני המודלים הגיעו ל-92% פריימים באקורד שקיים בדף האקורדים (תבניות כרומה פשוטות: 70%).
זה לא דיוק אמיתי (אין זמני אקורדים מתויגים), אלא מדד השוואה.

## איך זה עובד
קובץ שמע -> PCM מונו 22050Hz (`AudioDecoder`) -> CQT (`CqtExtractor`, 144 בינים, 24 לאוקטבה, hop 2048) -> log -> ONNX (חלונות של 108 פריימים, כ-10 שניות) -> `Decoder` -> רשימת `ChordSegment` עם זמני התחלה/סיום.
כל פריים הוא כ-93ms. תוויות: `C`, `C:min`, `C:7`, `C:maj7`, `C:hdim7` וכו'; `N` = אין אקורד. `segment.display()` נותן שם בסגנון גיטרה (Cm7b5, Am7...).

## אימות שבוצע
- ONNX מול PyTorch: הפרש מקסימלי כ-5e-6, 100% אותם אקורדים.
- CQT ב-Java מול `librosa.cqt`: הפרש לוג ממוצע 0.03; 98.9%-99.8% מהפריימים מקבלים בדיוק אותו אקורד כמו עם CQT של librosa.
- Decoder ב-Java מול numpy: 700/700 פריימים זהים.
- מהירות CQT ב-Java על מחשב: 20 שניות שמע ב-0.17 שניות. **לא נבדק על מכשיר אנדרואיד אמיתי** (אין לי כאן אמולטור): ההרצה של ONNX Runtime ופענוח השמע ב-`MediaCodec` נכתבו לפי התיעוד ולא נבדקו.

## בדיקה על מחשב (אופציונלי)
```
javac -d out android/chordengine/src/main/java/com/chordengine/{Fft,CqtExtractor,ChordSegment,Decoder}.java desktop_test/*.java
java -cp out CqtTest android/chordengine/src/main/assets/cqt_kernel.bin desktop_test/clip.f32 desktop_test/expected.f32
```

## רישיונות
ChordMini: MIT. BTC המקורי (jayg996/BTC-ISMIR19): MIT. ONNX Runtime: MIT. משקלי המודלים אומנו על מערכי נתונים ציבוריים של אקורדים; בדוק את תנאי המערכים אם אתה מתכנן הפצה מסחרית.