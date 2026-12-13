# Hebrew STT test (API 19)

בדיקה: האם מודל התמלול העברי (zipformer2-66m-streaming-he) רץ על אנדרואיד 4.

## שימוש
1. מעלים את כל הפרויקט ל-repo חדש ב-GitHub (כולל התיקייה .github).
2. Actions -> "Build Hebrew STT test (API 19)" -> Run workflow.
3. יוצאים 3 קבצי APK (לפי גרסת onnxruntime): ort1.17.1, ort1.23.2, ort1.28.2.
   מורידים מ-Artifacts. מנסים קודם 1.17.1.
4. באפליקציה: "טען מודל", ואז "בדיקת test.wav" או "הקלטה חיה".

## בדיקת קובץ
שמים /sdcard/test.wav (מונו, PCM 16-bit, עדיף 16kHz).

## בלי המודל בתוך ה-APK
מריצים את ה-workflow עם bundle_model=false, ושמים ב-/sdcard/sherpa-he/ את:
tokens.txt, encoder.int8.onnx, decoder.int8.onnx, joiner.int8.onnx
(מתוך התיקייה sherpa-onnx ב-thewh1teagle/zipformer2-66m-streaming-he ב-Hugging Face)

## יומן
נכתב גם ל-/sdcard/hestt-log.txt