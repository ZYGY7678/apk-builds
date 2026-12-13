# Music Player - הוראות בנייה והתקנה

## מיפוי מקשים:
- **0** = הנמכת עוצמה
- **8** = הגברת עוצמה
- **9** = האצת מהירות
- **7** = האטת מהירות
- **6** = קפיצה קדימה (זמן מוגדר בהגדרות)
- **4** = קפיצה אחורה
- **2** = כל השירים
- **5** = מועדפים
- **3** = העלאת גובה צליל
- **1** = הנמכת גובה צליל

## הוספת שיר למועדפים:
לחיצה ארוכה על שיר ברשימה

## הגדרת זמן קפיצה:
לחץ "הגדרות" ← כתוב כמה שניות לקפוץ ← שמור

## בנייה עם Android Studio:
1. פתח את תיקיית MusicPlayer ב-Android Studio
2. File → Sync Project with Gradle Files
3. Build → Build APK(s)
4. APK יהיה ב: app/build/outputs/apk/debug/

## התקנה עם ADB:
```
cd C:\Users\Owner\AppData\Local\Android\Sdk\platform-tools
adb install app-debug.apk
```

## הערות:
- מהירות וגובה צליל עובדים על Android 6+ בלבד
- על Android 4.4 יעבדו: עוצמה, קפיצה, ניגון, רשימת שירים, מועדפים
