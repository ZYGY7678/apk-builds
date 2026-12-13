#!/usr/bin/env python3
"""Hebrew rule-based TTS from scratch: text -> phonemes (G2P) -> formant synthesis -> WAV.
Usage: python hebrew_tts.py "שָׁלוֹם עוֹלָם" out.wav
Works best with nikud; without nikud it uses simple heuristics.
"""
import sys, wave
import numpy as np
from scipy.signal import lfilter, butter

SR = 16000

# ---------- G2P ----------
VOWEL_MARKS = {0x5B1: 'e', 0x5B2: 'a', 0x5B3: 'o', 0x5B4: 'i', 0x5B5: 'e',
               0x5B6: 'e', 0x5B7: 'a', 0x5B8: 'a', 0x5B9: 'o', 0x5BA: 'o', 0x5BB: 'u'}
CONS = {'א': '', 'ע': '', 'ב': 'b', 'ג': 'g', 'ד': 'd', 'ה': 'h', 'ו': 'v', 'ז': 'z',
        'ח': 'x', 'ט': 't', 'י': 'j', 'כ': 'x', 'ך': 'x', 'ל': 'l', 'מ': 'm', 'ם': 'm',
        'נ': 'n', 'ן': 'n', 'ס': 's', 'פ': 'f', 'ף': 'f', 'צ': 'c', 'ץ': 'c',
        'ק': 'k', 'ר': 'r', 'ש': 'S', 'ת': 't'}
# letters whose dagesh switches fricative->stop (and rafe/no-dagesh default stays as listed)
DAGESH_MAP = {'ב': 'b', 'כ': 'k', 'ך': 'k', 'פ': 'p', 'ף': 'p'}

def parse_word(w):
    letters = []
    for ch in w:
        o = ord(ch)
        if 0x5D0 <= o <= 0x5EA:
            letters.append([ch, set()])
        elif 0x5B0 <= o <= 0x5C7 and letters:
            letters[-1][1].add(o)
    return letters

def word_to_phonemes(w):
    L = parse_word(w)
    if not L:
        return []
    has_nikud = any(any(0x5B0 <= m <= 0x5BB for m in marks) for _, marks in L)
    ph = []
    n = len(L)
    for i, (l, marks) in enumerate(L):
        vowel = next((VOWEL_MARKS[m] for m in sorted(marks) if m in VOWEL_MARKS), None)
        dagesh = 0x5BC in marks
        prev_marks = L[i - 1][1] if i else set()
        prev_hiriq = 0x5B4 in prev_marks
        # vav
        if l == 'ו':
            if 0x5B9 in marks and not any(m in marks for m in (0x5B7, 0x5B8)):
                ph.append('o'); continue
            if dagesh and vowel is None:
                ph.append('u'); continue
            if vowel is None and i > 0 and (not has_nikud or 0x5B0 not in marks):
                ph.append('o'); continue  # mater lectionis (heuristic)
            ph.append('v')
            if vowel: ph.append(vowel)
            continue
        # yod
        if l == 'י':
            if vowel is None and i > 0 and (prev_hiriq or not has_nikud) and i < n:
                ph.append('i'); continue
            ph.append('j')
            if vowel: ph.append(vowel)
            continue
        # shin/sin
        if l == 'ש':
            ph.append('s' if 0x5C2 in marks else 'S')
        elif l in DAGESH_MAP and dagesh:
            ph.append(DAGESH_MAP[l])
        elif l in ('ב',) and not dagesh and i > 0:
            ph.append('v' if has_nikud else 'b')
        elif l in ('כ', 'ך', 'פ', 'ף') and not dagesh and not has_nikud and i == 0:
            ph.append({'כ': 'k', 'ך': 'k', 'פ': 'p', 'ף': 'p'}[l])
        else:
            c = CONS[l]
            if c: ph.append(c)
        if l == 'ח' and vowel == 'a' and i == n - 1:  # patah gnuva: vowel before consonant
            ph.insert(len(ph) - 1, 'a'); continue
        if vowel:
            ph.append(vowel)
        elif not has_nikud and i < n - 1 and L[i + 1][0] not in ('ו', 'י', 'ה', 'א', 'ע'):
            ph.append('e')  # default vowel guess
    return ph

def text_to_phonemes(text):
    out = []
    for w in text.replace('-', ' ').replace('־', ' ').split():
        out += word_to_phonemes(w) + [' ']
    return out

# ---------- Synthesis ----------
FORM = {'a': (800, 1200, 2500), 'e': (520, 1800, 2500), 'i': (300, 2300, 3000),
        'o': (500, 900, 2500), 'u': (320, 800, 2400)}

def resonate(x, f, bw):
    r = np.exp(-np.pi * bw / SR)
    a = [1, -2 * r * np.cos(2 * np.pi * f / SR), r * r]
    return lfilter([1 - r], a, x)

def glottal(dur, f0=125, f0_end=None):
    n = int(dur * SR)
    f0_end = f0_end or f0
    f = np.linspace(f0, f0_end, n)
    phase = np.cumsum(f / SR) % 1.0
    return (1 - phase) ** 2 - 0.3  # sawtooth-like source

def env(n, a=0.12, r=0.2):
    e = np.ones(n)
    na, nr = int(n * a), int(n * r)
    if na: e[:na] = np.linspace(0, 1, na)
    if nr: e[-nr:] = np.linspace(1, 0, nr)
    return e

def voiced(forms, dur, amp=1.0, f0=125, f0_end=None):
    x = glottal(dur, f0, f0_end)
    y = x
    for f, bw in zip(forms, (80, 110, 160)):
        y = resonate(y, f, bw)
    return y * env(len(y)) * amp

def noise_band(lo, hi, dur, amp=0.3):
    n = int(dur * SR)
    b, a = butter(2, [lo / (SR / 2), min(hi, SR / 2 - 100) / (SR / 2)], 'band')
    return lfilter(b, a, np.random.randn(n)) * env(n, .2, .3) * amp

def silence(dur):
    return np.zeros(int(dur * SR))

def synth_phone(p, nxt, f0):
    V = FORM
    if p in V:
        return voiced(V[p], 0.13, 3.0, f0, f0 * 0.97)
    vf = V.get(nxt, V['a'])  # coarticulation target
    if p == 'b': return np.concatenate([silence(.03), voiced(vf, .015, .6, f0)])
    if p == 'd': return np.concatenate([silence(.03), voiced((300, 1700, 2600), .015, .6, f0)])
    if p == 'g': return np.concatenate([silence(.03), voiced((300, 1400, 2300), .018, .6, f0)])
    if p == 'p': return np.concatenate([silence(.04), noise_band(500, 2500, .015, .5)])
    if p == 't': return np.concatenate([silence(.04), noise_band(3000, 7000, .015, .5)])
    if p == 'k': return np.concatenate([silence(.04), noise_band(1200, 3500, .022, .5)])
    if p == 'c':  # ts
        return np.concatenate([silence(.025), noise_band(3500, 7500, .09, .35)])
    if p == 's': return noise_band(4500, 7500, .1, .35)
    if p == 'S': return noise_band(2200, 6000, .11, .4)
    if p == 'x': return noise_band(900, 3500, .09, .4)
    if p == 'f': return noise_band(1500, 7500, .08, .12)
    if p == 'h': return noise_band(400, 3000, .05, .12)
    if p == 'z':
        n = noise_band(4500, 7500, .09, .2)
        return n + voiced((250, 1500, 2500), .09, .5, f0)[:len(n)]
    if p == 'v': return voiced((320, 900, 2400), .06, 1.0, f0)
    if p == 'm': return voiced((250, 1000, 2200), .08, 1.0, f0)
    if p == 'n': return voiced((250, 1500, 2500), .07, 1.0, f0)
    if p == 'l': return voiced((350, 1300, 2600), .07, 1.5, f0)
    if p == 'r':
        y = voiced((450, 1300, 1900), .07, 1.5, f0)
        return y * (0.6 + 0.4 * np.sign(np.sin(2 * np.pi * 28 * np.arange(len(y)) / SR)))
    if p == 'j': return voiced((280, 2200, 3000), .06, 1.5, f0)
    return silence(.0)

def synth(phonemes, f0=125):
    segs = []
    n = len(phonemes)
    for i, p in enumerate(phonemes):
        if p == ' ':
            segs.append(silence(.09)); continue
        nxt = phonemes[i + 1] if i + 1 < n else 'a'
        # simple prosody: gentle pitch drift down over utterance
        pitch = f0 * (1 - 0.15 * i / max(n, 1))
        segs.append(synth_phone(p, nxt, pitch))
    y = np.concatenate(segs) if segs else np.zeros(1)
    y = np.append(y[0], y[1:] - 0.95 * y[:-1])  # pre-emphasis
    y /= (np.max(np.abs(y)) + 1e-9)
    return (y * 0.85 * 32767).astype(np.int16)

def save(path, pcm):
    with wave.open(path, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes(pcm.tobytes())

if __name__ == '__main__':
    text = sys.argv[1] if len(sys.argv) > 1 else 'שָׁלוֹם עוֹלָם'
    out = sys.argv[2] if len(sys.argv) > 2 else 'out.wav'
    ph = text_to_phonemes(text)
    print('phonemes:', ' '.join(ph))
    save(out, synth(ph))
    print('saved', out)
