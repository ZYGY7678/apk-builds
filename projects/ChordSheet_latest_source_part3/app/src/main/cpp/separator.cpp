#include "separator.h"

#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <math.h>
#include <ctime>
#include <vector>

#include "onnxruntime_c_api.h"
#include "winport.h"

#ifdef __ANDROID__
#include <android/log.h>
#define SLOG(...) __android_log_print(ANDROID_LOG_INFO, "OzerSep", __VA_ARGS__)
#else
#define SLOG(...) do { std::fprintf(stderr, __VA_ARGS__); std::fprintf(stderr, "\n"); } while (0)
#endif

namespace sep {
namespace {

const int kN = 4096;                      // n_fft = אורך חלון
const int kHop = 1024;
const int kBins = 1024;                   // המודל משתמש רק ב-1024 הבינים הראשונים (עד ~11kHz)
const int kFrames = 512;                  // פריימים בקטע
const int64_t kChunkHop = static_cast<int64_t>(kFrames) * kHop;           // 524288 דגימות
const int kSpan = (kFrames - 1) * kHop + kN;                              // 527360 דגימות
const double kPi = 3.14159265358979323846;

const OrtApi* Api() {
    static const OrtApi* api = OrtGetApiBase()->GetApi(ORT_API_VERSION);
    return api;
}

std::string TakeError(OrtStatus* st) {
    std::string m = Api()->GetErrorMessage(st);
    Api()->ReleaseStatus(st);
    return m;
}

// ---------- FFT מרוכב, radix-2 ----------
struct Fft {
    int n;
    std::vector<float> cs, sn;
    std::vector<int> rev;
    explicit Fft(int n_) : n(n_), cs(n_ / 2), sn(n_ / 2), rev(n_) {
        for (int i = 0; i < n / 2; ++i) {
            cs[i] = static_cast<float>(std::cos(2.0 * kPi * i / n));
            sn[i] = static_cast<float>(std::sin(2.0 * kPi * i / n));
        }
        int bits = 0;
        while ((1 << bits) < n) ++bits;
        for (int i = 0; i < n; ++i) {
            int r = 0;
            for (int b = 0; b < bits; ++b) if (i & (1 << b)) r |= 1 << (bits - 1 - b);
            rev[i] = r;
        }
    }
    // inverse=false: e^{-i...}; inverse=true: e^{+i...} ללא נרמול (הקורא מחלק ב-n)
    void Run(float* re, float* im, bool inverse) const {
        for (int i = 0; i < n; ++i) {
            const int j = rev[i];
            if (j > i) { std::swap(re[i], re[j]); std::swap(im[i], im[j]); }
        }
        const float sgn = inverse ? 1.f : -1.f;
        for (int len = 2; len <= n; len <<= 1) {
            const int half = len >> 1, stride = n / len;
            for (int base = 0; base < n; base += len) {
                for (int k = 0; k < half; ++k) {
                    const float wr = cs[k * stride], wi = sgn * sn[k * stride];
                    const int a = base + k, b = a + half;
                    const float tr = re[b] * wr - im[b] * wi;
                    const float ti = re[b] * wi + im[b] * wr;
                    re[b] = re[a] - tr; im[b] = im[a] - ti;
                    re[a] += tr;        im[a] += ti;
                }
            }
        }
    }
};

}  // namespace

struct Sep {
    OrtEnv* env = nullptr;
    OrtSession* voc = nullptr;
    OrtSession* acc = nullptr;
    OrtMemoryInfo* mem = nullptr;
    int threads = 1;
};

namespace {

OrtSession* OpenSession(Sep* s, const std::string& path, std::string* err) {
    OrtSessionOptions* so = nullptr;
    OrtStatus* st = Api()->CreateSessionOptions(&so);
    if (st) { *err = TakeError(st); return nullptr; }
    OrtSession* out = nullptr;
    st = Api()->SetIntraOpNumThreads(so, s->threads);
    if (!st) st = Api()->SetInterOpNumThreads(so, 1);
    if (!st) st = Api()->SetSessionGraphOptimizationLevel(so, ORT_ENABLE_ALL);
    if (!st) st = Api()->DisableCpuMemArena(so);
    if (!st) st = Api()->DisableMemPattern(so);
    if (!st) st = Api()->CreateSession(s->env, winport::OrtPath(path).c_str(), so, &out);
    if (st) { *err = path + ": " + TakeError(st); out = nullptr; }
    Api()->ReleaseSessionOptions(so);
    return out;
}

// מריץ מודל על קלט [2,1,512,1024] ומעתיק את הפלט (אותו גודל) ל-dst
bool RunModel(Sep* s, OrtSession* sess, std::vector<float>& x, float* dst, std::string* err) {
    const int64_t shape[4] = {2, 1, kFrames, kBins};
    OrtValue* in = nullptr;
    OrtStatus* st = Api()->CreateTensorWithDataAsOrtValue(s->mem, x.data(), x.size() * sizeof(float), shape, 4,
                                                          ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in);
    if (st) { *err = TakeError(st); return false; }
    const char* inNames[1] = {"x"};
    const char* outNames[1] = {"y"};
    OrtValue* out = nullptr;
    st = Api()->Run(sess, nullptr, inNames, &in, 1, outNames, 1, &out);
    Api()->ReleaseValue(in);
    if (st) { *err = TakeError(st); return false; }
    float* data = nullptr;
    st = Api()->GetTensorMutableData(out, reinterpret_cast<void**>(&data));
    if (st) { *err = TakeError(st); Api()->ReleaseValue(out); return false; }
    std::memcpy(dst, data, static_cast<size_t>(2) * kFrames * kBins * sizeof(float));
    Api()->ReleaseValue(out);
    return true;
}

void PutU32(FILE* f, uint32_t v) { for (int i = 0; i < 4; ++i) std::fputc((v >> (8 * i)) & 255, f); }
void PutU16(FILE* f, uint16_t v) { std::fputc(v & 255, f); std::fputc((v >> 8) & 255, f); }

void WavHeader(FILE* f, int64_t frames) {
    const uint32_t data = static_cast<uint32_t>(frames * 4);
    std::fwrite("RIFF", 1, 4, f); PutU32(f, 36 + data);
    std::fwrite("WAVE", 1, 4, f);
    std::fwrite("fmt ", 1, 4, f); PutU32(f, 16);
    PutU16(f, 1); PutU16(f, 2); PutU32(f, 44100); PutU32(f, 44100 * 4); PutU16(f, 4); PutU16(f, 16);
    std::fwrite("data", 1, 4, f); PutU32(f, data);
}

// קורא count פריימים סטריאו החל מ-start; מעבר לסוף הקובץ - אפסים
void ReadStereo(FILE* f, int64_t totalFrames, int64_t start, int count, float* L, float* R) {
    std::vector<int16_t> buf(static_cast<size_t>(count) * 2, 0);
    int64_t avail = std::min<int64_t>(count, std::max<int64_t>(0, totalFrames - start));
    if (avail > 0) {
        std::fseek(f, static_cast<long>(start * 4), SEEK_SET);
        size_t got = std::fread(buf.data(), 4, static_cast<size_t>(avail), f);
        if (got < static_cast<size_t>(avail)) std::memset(buf.data() + got * 2, 0, (avail - got) * 4);
    }
    for (int i = 0; i < count; ++i) {
        L[i] = buf[2 * i] / 32768.f;
        R[i] = buf[2 * i + 1] / 32768.f;
    }
}

}  // namespace

Sep* Open(const std::string& vocalsModel, const std::string& accompanimentModel, int threads, std::string* err) {
    if (Api() == nullptr) { *err = "ORT API version mismatch"; return nullptr; }
    Sep* s = new Sep();
    s->threads = threads > 0 ? threads : 1;
    OrtStatus* st = Api()->CreateEnv(ORT_LOGGING_LEVEL_WARNING, "ozer-sep", &s->env);
    if (st) { *err = TakeError(st); delete s; return nullptr; }
    st = Api()->CreateCpuMemoryInfo(OrtArenaAllocator, OrtMemTypeDefault, &s->mem);
    if (st) { *err = TakeError(st); Close(s); return nullptr; }
    s->voc = OpenSession(s, vocalsModel, err);
    if (s->voc) s->acc = OpenSession(s, accompanimentModel, err);
    if (!s->voc || !s->acc) { Close(s); return nullptr; }
    return s;
}

void Close(Sep* s) {
    if (!s) return;
    if (s->voc) Api()->ReleaseSession(s->voc);
    if (s->acc) Api()->ReleaseSession(s->acc);
    if (s->mem) Api()->ReleaseMemoryInfo(s->mem);
    if (s->env) Api()->ReleaseEnv(s->env);
    delete s;
}

bool Run(Sep* s, const std::string& pcmIn, int64_t frames, const std::string& wavOut,
         std::atomic<float>* progress, std::atomic<bool>* cancel, std::string* err) {
    if (frames <= 0) { *err = "empty audio"; return false; }
    FILE* fin = winport::Fopen(pcmIn, "rb");
    if (!fin) { *err = "cannot open " + pcmIn; return false; }
    FILE* fout = winport::Fopen(wavOut, "wb");
    if (!fout) { std::fclose(fin); *err = "cannot write " + wavOut; return false; }
    WavHeader(fout, frames);

    static const Fft fft(kN);
    static std::vector<float> win;
    if (win.empty()) {
        win.resize(kN);
        for (int i = 0; i < kN; ++i) win[i] = static_cast<float>(0.5 - 0.5 * std::cos(2.0 * kPi * i / kN));
    }

    const int64_t len = std::max<int64_t>(frames, kN);
    const int64_t nFrames = 1 + (len - kN) / kHop;                 // כמו STFT עם center=false
    const int64_t nChunks = (nFrames + kFrames - 1) / kFrames;

    const size_t plane = static_cast<size_t>(kFrames) * kBins;
    std::vector<float> inL(kSpan), inR(kSpan);
    std::vector<float> specLr(plane), specLi(plane), specRr(plane), specRi(plane);
    std::vector<float> x(2 * plane), V(2 * plane), A(2 * plane);
    std::vector<float> accL(kSpan, 0.f), accR(kSpan, 0.f), wacc(kSpan, 0.f);
    std::vector<float> re(kN), im(kN);
    std::vector<int16_t> outBuf;
    int64_t written = 0;
    bool ok = true;
    const clock_t t0 = clock();

    for (int64_t k = 0; k < nChunks && ok; ++k) {
        if (cancel && cancel->load()) { *err = "cancelled"; ok = false; break; }
        const int64_t g0 = k * kFrames;
        const int nf = static_cast<int>(std::min<int64_t>(kFrames, nFrames - g0));
        const int64_t s0 = k * kChunkHop;
        const int span = (nf - 1) * kHop + kN;
        ReadStereo(fin, frames, s0, span, inL.data(), inR.data());

        std::fill(x.begin(), x.end(), 0.f);
        // --- STFT: שני הערוצים בחישוב FFT אחד (L ממשי, R מדומה)
        for (int i = 0; i < nf; ++i) {
            const float* l = inL.data() + static_cast<size_t>(i) * kHop;
            const float* r = inR.data() + static_cast<size_t>(i) * kHop;
            for (int j = 0; j < kN; ++j) { re[j] = l[j] * win[j]; im[j] = r[j] * win[j]; }
            fft.Run(re.data(), im.data(), false);
            for (int b = 0; b < kBins; ++b) {
                const int nb = (kN - b) & (kN - 1);
                const float lr = 0.5f * (re[b] + re[nb]), li = 0.5f * (im[b] - im[nb]);
                const float rr = 0.5f * (im[b] + im[nb]), ri = 0.5f * (re[nb] - re[b]);
                const size_t o = static_cast<size_t>(i) * kBins + b;
                specLr[o] = lr; specLi[o] = li; specRr[o] = rr; specRi[o] = ri;
                x[o] = std::sqrt(lr * lr + li * li);
                x[plane + o] = std::sqrt(rr * rr + ri * ri);
            }
        }

        if (!RunModel(s, s->voc, x, V.data(), err) || !RunModel(s, s->acc, x, A.data(), err)) { ok = false; break; }

        // --- מסכת יחס + iSTFT (overlap-add)
        for (int i = 0; i < nf; ++i) {
            std::fill(re.begin(), re.end(), 0.f);
            std::fill(im.begin(), im.end(), 0.f);
            for (int b = 0; b < kBins; ++b) {
                const size_t o = static_cast<size_t>(i) * kBins + b;
                const float vl = V[o], al = A[o], vr = V[plane + o], ar = A[plane + o];
                const float ml = (vl * vl + 5e-11f) / (vl * vl + al * al + 1e-10f);
                const float mr = (vr * vr + 5e-11f) / (vr * vr + ar * ar + 1e-10f);
                const float ylr = ml * specLr[o], yli = ml * specLi[o];
                const float yrr = mr * specRr[o], yri = mr * specRi[o];
                // W = Yl + i*Yr ; W[N-b] = conj(Yl) + i*conj(Yr)
                re[b] = ylr - yri;  im[b] = yli + yrr;
                if (b > 0) { re[kN - b] = ylr + yri; im[kN - b] = -yli + yrr; }
            }
            fft.Run(re.data(), im.data(), true);
            float* aL = accL.data() + static_cast<size_t>(i) * kHop;
            float* aR = accR.data() + static_cast<size_t>(i) * kHop;
            float* aW = wacc.data() + static_cast<size_t>(i) * kHop;
            const float inv = 1.f / kN;
            for (int j = 0; j < kN; ++j) {
                aL[j] += re[j] * inv * win[j];
                aR[j] += im[j] * inv * win[j];
                aW[j] += win[j] * win[j];
            }
        }

        // --- פולטים את הדגימות הסופיות של הקטע
        const bool last = (k == nChunks - 1);
        int emit = last ? span : static_cast<int>(kChunkHop);
        emit = static_cast<int>(std::min<int64_t>(emit, frames - written));
        if (emit < 0) emit = 0;
        outBuf.resize(static_cast<size_t>(emit) * 2);
        for (int j = 0; j < emit; ++j) {
            const float w = std::max(wacc[j], 1e-4f);
            const float l = std::max(-1.f, std::min(1.f, accL[j] / w));
            const float r = std::max(-1.f, std::min(1.f, accR[j] / w));
            outBuf[2 * j] = static_cast<int16_t>(::lrintf(l * 32767.f));
            outBuf[2 * j + 1] = static_cast<int16_t>(::lrintf(r * 32767.f));
        }
        if (emit > 0) std::fwrite(outBuf.data(), 4, static_cast<size_t>(emit), fout);
        written += emit;
        if (!last) {
            const int tail = kSpan - static_cast<int>(kChunkHop);
            std::memmove(accL.data(), accL.data() + kChunkHop, tail * sizeof(float));
            std::memmove(accR.data(), accR.data() + kChunkHop, tail * sizeof(float));
            std::memmove(wacc.data(), wacc.data() + kChunkHop, tail * sizeof(float));
            std::fill(accL.begin() + tail, accL.end(), 0.f);
            std::fill(accR.begin() + tail, accR.end(), 0.f);
            std::fill(wacc.begin() + tail, wacc.end(), 0.f);
        }
        if (progress) progress->store(static_cast<float>(k + 1) / static_cast<float>(nChunks));
        SLOG("chunk %lld/%lld  %.1fs elapsed", static_cast<long long>(k + 1), static_cast<long long>(nChunks),
             static_cast<double>(clock() - t0) / CLOCKS_PER_SEC);
    }

    // משלימים באפסים עד האורך המקורי (פחות מ-1024 דגימות בסוף שלא נכנסו לפריים שלם)
    if (ok) {
        std::vector<int16_t> zeros(8192, 0);
        while (written < frames) {
            const int64_t n = std::min<int64_t>(frames - written, 4096);
            std::fwrite(zeros.data(), 4, static_cast<size_t>(n), fout);
            written += n;
        }
    }
    std::fclose(fin);
    std::fclose(fout);
    if (!ok) winport::Remove(wavOut);
    return ok;
}

}  // namespace sep
