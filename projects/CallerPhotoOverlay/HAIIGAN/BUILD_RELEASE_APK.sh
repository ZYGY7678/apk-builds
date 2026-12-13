#!/bin/bash
# ============================================================
# סקריפט לבניית APK להתקנה ישירה (ללא ADB)
# הרץ מתוך תיקיית HAIIGAN/
# ============================================================

echo "=== יוצר keystore לחתימה ==="
if [ ! -f "release.keystore" ]; then
  keytool -genkeypair \
    -keystore release.keystore \
    -alias callerphotokey \
    -keypass callerphoto123 \
    -storepass callerphoto123 \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=CallerPhoto, OU=App, O=HAIIGAN, L=IL, S=IL, C=IL"
  echo "✓ keystore נוצר"
else
  echo "✓ keystore קיים"
fi

echo ""
echo "=== בונה Release APK ==="
./gradlew assembleRelease

echo ""
APK_PATH="app/build/outputs/apk/release/app-release.apk"
if [ -f "$APK_PATH" ]; then
  echo "✅ הצלחה! APK נמצא ב:"
  echo "   $APK_PATH"
  echo ""
  echo "📱 הוראות התקנה:"
  echo "   1. העבר את ה-APK לטלפון (WhatsApp / כבל / Google Drive)"
  echo "   2. פתח את הקובץ בטלפון"
  echo "   3. אם מבקש: הגדרות > התקן מאפליקציות לא ידועות > אפשר"
  echo "   4. לחץ 'התקן'"
else
  echo "❌ הבנייה נכשלה — בדוק שגיאות למעלה"
fi