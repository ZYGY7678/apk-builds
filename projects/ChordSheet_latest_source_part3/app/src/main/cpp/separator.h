// הפרדת קול (vocals) על המכשיר: Spleeter 2stems (ONNX fp16), אותו תהליך כמו sherpa-onnx:
//  STFT (n_fft 4096, hop 1024, hann), עד 1024 הבינים הראשונים, קטעים של 512 פריימים,
//  שני המודלים (vocals + accompaniment) -> מסכת יחס -> iSTFT.
// כל הקטעים נעבדים בזרימה (streaming) כך שהזיכרון קבוע, בלי קשר לאורך השיר.
#pragma once
#include <atomic>
#include <cstdint>
#include <string>

namespace sep {

struct Sep;

// מחזיר nullptr בשגיאה (err מכיל הסבר)
Sep* Open(const std::string& vocalsModel, const std::string& accompanimentModel, int threads, std::string* err);
void Close(Sep* s);

// pcmIn: קובץ raw של int16 סטריאו משולב (L,R,L,R...) ב-44100Hz באורך frames פריימים.
// wavOut: קובץ WAV סטריאו 16 ביט 44100Hz של הקול בלבד (באותו אורך).
// progress (0..1) ו-cancel נקראים/נכתבים בין קטעים.
bool Run(Sep* s, const std::string& pcmIn, int64_t frames, const std::string& wavOut,
         std::atomic<float>* progress, std::atomic<bool>* cancel, std::string* err);

}  // namespace sep
