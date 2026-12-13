#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Hebrew rule-based TTS (no training): text -> normalization -> G2P -> stress -> prosody -> formant synth -> WAV

Usage:  python hebrew_tts.py "שָׁלוֹם, מַה שְׁלוֹמְךָ?" out.wav [--rate 1.0] [--pitch 120] [--debug]

Rules implemented (from the literature, see RULES.md):
 - Standard Israeli Hebrew: 5 vowels; no pharyngeals (ע/א silent), ח/כ = [χ], ר = uvular, ת/ט = t, ק/כּ = k
 - BGDKPT: only b/v, k/x, p/f alternate; word-initial stays a stop (Chayen); ג ד ת never spirantize
 - Shva: silent by default; [e] on prefix letters (ו ב כ ל מ) at word start and on the 2nd of two consecutive shvas
 - Mater lectionis ו (o/u) and י (i / glide), final silent ה, patah gnuva, geresh letters (ג׳ ז׳ צ׳)
 - Voicing assimilation inside words (אבטחה -> aftaxa)
 - Stress: final by default; penultimate for segolates (segol in closed final syllable) and patah gnuva;
   monosyllabic function words are clitics (unstressed)
 - Stress cue = DURATION (+ some intensity, little F0); unstressed vowels are centralised
 - Phrase-final lengthening, lower final intensity, pitch reset at phrase start, declination
 - Intonation: statement = final fall; yes/no question = steep rise on last accent + boundary rise;
   wh-question = higher register, final fall; comma = continuation rise; "!" = wider range, stronger accents;
   "..." = slow fall + long pause
 - Numbers 0-9999 read as Hebrew words (feminine/abstract form)
"""
import re, sys, wave
import numpy as np
from scipy.signal import lfilter

SR = 16000
FMS = 5                      # frame length in ms
FR = SR * FMS // 1000        # samples / frame

# ======================================================================
# 1. TEXT NORMALIZATION (numbers, common unvocalised words)
# ======================================================================
S2 = '\u05C2'  # sin dot
def _s(t): return t.replace('$', S2)

ONES = ['', 'אַחַת', 'שְׁתַּיִם', 'שָׁלוֹשׁ', 'אַרְבַּע', 'חָמֵשׁ', 'שֵׁשׁ', 'שֶׁבַע', 'שְׁמוֹנֶה', 'תֵּשַׁע']
TEENS = [_s(x) for x in ['עֶש$ֶר', 'אַחַת עֶש$ְרֵה', 'שְׁתֵּים עֶש$ְרֵה', 'שְׁלוֹשׁ עֶש$ְרֵה', 'אַרְבַּע עֶש$ְרֵה',
                          'חֲמֵשׁ עֶש$ְרֵה', 'שֵׁשׁ עֶש$ְרֵה', 'שְׁבַע עֶש$ְרֵה', 'שְׁמוֹנֶה עֶש$ְרֵה', 'תְּשַׁע עֶש$ְרֵה']]
TENS = ['', '', _s('עֶש$ְרִים'), 'שְׁלוֹשִׁים', 'אַרְבָּעִים', 'חֲמִשִּׁים', 'שִׁשִּׁים', 'שִׁבְעִים', 'שְׁמוֹנִים', 'תִּשְׁעִים']
HUND = ['', 'מֵאָה', 'מָאתַיִם', 'שְׁלוֹשׁ מֵאוֹת', 'אַרְבַּע מֵאוֹת', 'חֲמֵשׁ מֵאוֹת', 'שֵׁשׁ מֵאוֹת', 'שְׁבַע מֵאוֹת',
        'שְׁמוֹנֶה מֵאוֹת', 'תְּשַׁע מֵאוֹת']
THOU = ['', 'אֶלֶף', 'אַלְפַּיִם', 'שְׁלוֹשֶׁת אֲלָפִים', 'אַרְבַּעַת אֲלָפִים', 'חֲמֵשֶׁת אֲלָפִים', 'שֵׁשֶׁת אֲלָפִים',
        'שִׁבְעַת אֲלָפִים', 'שְׁמוֹנַת אֲלָפִים', 'תִּשְׁעַת אֲלָפִים']
DIGITS = ['אֶפֶס'] + ONES[1:]

def num_he(n):
    if n == 0: return 'אֶפֶס'
    parts = []
    th, rest = divmod(n, 1000)
    if th: parts.append(THOU[th])
    h, r = divmod(rest, 100)
    if h: parts.append(HUND[h])
    if r:
        if r < 10: parts.append(ONES[r])
        elif r < 20: parts.append(TEENS[r - 10])
        else:
            t, o = divmod(r, 10)
            parts.append(TENS[t])
            if o: parts.append(ONES[o])
    if len(parts) > 1:
        last = parts[-1]
        parts[-1] = ('וּ' if '\u05B0' in last[:3] else 'וְ') + last
    return ' '.join(parts)

def expand_numbers(text):
    def f(m):
        s = m.group(0)
        if len(s) <= 4: return ' ' + num_he(int(s)) + ' '
        return ' ' + ' '.join(DIGITS[int(c)] for c in s) + ' '
    return re.sub(r'\d+', f, text)

LEX = {  # common function words without nikud -> vocalised
 'שלום': 'שָׁלוֹם', 'מה': 'מָה', 'לא': 'לֹא', 'כן': 'כֵּן', 'את': 'אֶת', 'של': 'שֶׁל', 'על': 'עַל', 'אל': 'אֶל',
 'עם': 'עִם', 'כי': 'כִּי', 'אם': 'אִם', 'גם': 'גַּם', 'או': 'אוֹ', 'אבל': 'אֲבָל', 'אני': 'אֲנִי', 'אתה': 'אַתָּה',
 'הוא': 'הוּא', 'היא': 'הִיא', 'אנחנו': 'אֲנַחְנוּ', 'אתם': 'אַתֶּם', 'הם': 'הֵם', 'זה': 'זֶה', 'זאת': 'זֹאת',
 'יש': 'יֵשׁ', 'אין': 'אֵין', 'מי': 'מִי', 'איפה': 'אֵיפֹה', 'למה': 'לָמָּה', 'מתי': 'מָתַי', 'איך': 'אֵיךְ',
 'כמה': 'כַּמָּה', 'מאוד': 'מְאֹד', 'תודה': 'תּוֹדָה', 'בבקשה': 'בְּבַקָּשָׁה', 'היום': 'הַיּוֹם', 'מחר': 'מָחָר',
 'אתמול': 'אֶתְמוֹל', 'עולם': 'עוֹלָם', 'בוקר': 'בֹּקֶר', 'טוב': 'טוֹב', 'ערב': 'עֶרֶב', 'לילה': 'לַיְלָה',
 'שלי': 'שֶׁלִּי', 'שלך': 'שֶׁלְּךָ', 'בסדר': 'בְּסֵדֶר', 'שלומך': 'שְׁלוֹמְךָ', 'מצוין': 'מְצֻיָּן', 'בית': 'בַּיִת',
 'ילד': 'יֶלֶד', 'ספר': 'סֵפֶר', 'כל': 'כֹּל', 'עוד': 'עוֹד', 'רק': 'רַק', 'כבר': 'כְּבָר', 'פה': 'פֹּה', 'שם': 'שָׁם',
 'עכשיו': 'עַכְשָׁיו', 'אפשר': 'אֶפְשָׁר', 'צריך': 'צָרִיךְ', 'רוצה': 'רוֹצֶה', 'יודע': 'יוֹדֵעַ', 'הכל': 'הַכֹּל',
 'שקלים': 'שְׁקָלִים', 'שקל': 'שֶׁקֶל', 'לי': 'לִי', 'לך': 'לְךָ', 'לו': 'לוֹ', 'לה': 'לָהּ', 'מים': 'מַיִם',
}
CLITICS = {'של', 'את', 'על', 'אל', 'עם', 'כי', 'אם', 'או', 'גם', 'מן', 'לי', 'לך', 'לו', 'לה'}
WH = {'מה', 'מי', 'איפה', 'למה', 'מתי', 'איך', 'כמה', 'איזה', 'איזו', 'מדוע', 'לאן', 'מאיפה', 'כיצד', 'היכן'}

MARKS = set(range(0x5B0, 0x5BD)) | {0x5BF, 0x5C1, 0x5C2, 0x5C7}
def strip_marks(w): return ''.join(c for c in w if ord(c) not in MARKS and c not in "'’׳")

# ======================================================================
# 2. G2P
# ======================================================================
VOW = {'a': (720, 1300, 2600), 'e': (480, 1900, 2600), 'i': (300, 2250, 3000),
       'o': (470, 900, 2500), 'u': (330, 850, 2400)}
MARK_V = {0x5B1: 'e', 0x5B2: 'a', 0x5B3: 'o', 0x5B4: 'i', 0x5B5: 'e', 0x5B6: 'e',
          0x5B7: 'a', 0x5B8: 'a', 0x5B9: 'o', 0x5BA: 'o', 0x5BB: 'u'}
HATAF = {0x5B1, 0x5B2, 0x5B3}
SHVA, DAGESH, SIN, GERESH = 0x5B0, 0x5BC, 0x5C2, 0x5F3
BASE = {'ב': 'v', 'ג': 'g', 'ד': 'd', 'ה': 'h', 'ז': 'z', 'ח': 'x', 'ט': 't', 'כ': 'x', 'ך': 'x', 'ל': 'l',
        'מ': 'm', 'ם': 'm', 'נ': 'n', 'ן': 'n', 'ס': 's', 'ע': '', 'א': '', 'פ': 'f', 'ף': 'f', 'צ': 'c',
        'ץ': 'c', 'ק': 'k', 'ר': 'r', 'ש': 'S', 'ת': 't', 'ו': 'v', 'י': 'j'}
STOP_OF = {'ב': 'b', 'כ': 'k', 'ך': 'k', 'פ': 'p', 'ף': 'p'}
GER_OF = {'ג': 'J', 'ז': 'Z', 'צ': 'C', 'ץ': 'C'}
DEVOICE = {'b': 'p', 'd': 't', 'g': 'k', 'z': 's', 'Z': 'S', 'v': 'f', 'J': 'C'}
VOICE = {'p': 'b', 't': 'd', 'k': 'g', 's': 'z', 'S': 'Z', 'C': 'J'}
VL = set('ptksScCxf'); VD = set('bdgzZJ')

def parse(w):
    L = []
    for ch in w:
        o = ord(ch)
        if 0x5D0 <= o <= 0x5EA: L.append([ch, set()])
        elif ch in "'’׳" and L: L[-1][1].add(GERESH)
        elif L and 0x5B0 <= o <= 0x5C7: L[-1][1].add(o)
    return L

def g2p_word(w):
    """returns list of (symbol, stressed) for one word"""
    L = parse(w); n = len(L)
    if not n: return []
    voc = any((m in MARK_V or m == SHVA) for _, mk in L for m in mk)
    out = []                       # [sym, origin]
    prev_silent_shva = False
    default_v = 'e'
    def vmark_of(mk): return next((m for m in sorted(mk) if m in MARK_V), None)

    for i, (ch, mk) in enumerate(L):
        vm = vmark_of(mk); vv = MARK_V.get(vm)
        shva = SHVA in mk; dag = DAGESH in mk
        last = i == n - 1
        nxt = L[i + 1][0] if not last else ''
        pmk = L[i - 1][1] if i else set()
        pvm = vmark_of(pmk)
        cur_silent_shva = False

        # ---------- ו
        if ch == 'ו':
            if vm == 0x5B9 and i > 0: out.append(['o', vm]); prev_silent_shva = False; continue
            if dag and vm is None and i > 0: out.append(['u', None]); prev_silent_shva = False; continue
            if vm is None and not shva:
                if i > 0 and pvm in (0x5B9, 0x5BA): continue          # holam on previous letter
                if i > 0 and not voc and not (L[i - 1][0] == 'ו'): out.append(['o', None]); continue  # mater (guess)
        # ---------- י
        if ch == 'י' and vm is None and not shva:
            if i > 0 and voc:
                if pvm == 0x5B4: continue                              # long i
                if pvm is not None: out.append(['j', None]); continue  # diphthong glide (ei, ai)
            if i > 0 and not voc: out.append(['i', None]); continue
        # ---------- consonant symbol
        sym = BASE[ch]
        if ch == 'ש': sym = 's' if SIN in mk else 'S'
        elif ch in STOP_OF and (dag or i == 0) and ch not in 'ךף': sym = STOP_OF[ch]
        elif ch in GER_OF and GERESH in mk: sym = GER_OF[ch]
        elif ch == 'ה':
            if last and i > 0 and not dag: sym = ''                  # silent final he (mappiq keeps h)
        elif ch in 'אע': sym = ''
        # patah gnuva: vowel before final ח/ע
        if last and ch in 'חע' and vm == 0x5B7:
            out.append(['a', 'gnuva'])
            if sym: out.append([sym, None])
            continue
        # glottal hiatus marker
        if ch in 'אע' and (vv or (not voc and i == 0 and nxt not in ('ו', 'י'))) and out and out[-1][0] in VOW:
            out.append(['q', None])
        if sym: out.append([sym, None])
        # ---------- vowel
        if vv:
            out.append([vv, vm])
        elif shva:
            if last: pass
            elif i == 0:
                if ch in 'ובכלמ': out.append(['e', SHVA])
            elif prev_silent_shva: out.append(['e', SHVA])
            else: cur_silent_shva = True
        elif not voc:                                              # unvocalised guess
            if ch in 'אע':
                if i == 0 and nxt not in ('ו', 'י'): out.append(['a', None])
            elif ch == 'ה' and i == 0 and n >= 3: out.append(['a', None])
            elif ch in 'וי' or last: pass
            elif nxt in ('ו', 'י') and i + 1 < n - 0 and (nxt == 'ו' or i + 1 == n - 1 or L[i + 2][0] not in 'אע'):
                if nxt == 'י' and i + 1 < n - 1: out.append(['e', None])
            elif nxt == 'ה' and i + 1 == n - 1: out.append(['a', None])
            else: out.append([default_v, None])
        prev_silent_shva = cur_silent_shva

    # --- voicing assimilation inside the word
    for k in range(len(out) - 2, -1, -1):
        a, b = out[k][0], out[k + 1][0]
        if a in VOW or b in VOW: continue
        if b in VL and a in DEVOICE: out[k][0] = DEVOICE[a]
        elif b in VD and a in VOICE: out[k][0] = VOICE[a]

    # --- stress
    nuc = [k for k, (s, o) in enumerate(out) if s in VOW and o not in HATAF]
    if not nuc: nuc = [k for k, (s, o) in enumerate(out) if s in VOW]
    st = None
    if nuc:
        st = nuc[-1]
        if len(nuc) >= 2:
            lv = out[nuc[-1]]
            closed = nuc[-1] != len(out) - 1
            if (lv[1] == 0x5B6 and closed) or lv[1] == 'gnuva': st = nuc[-2]
            elif out[nuc[-1]][1] == 'gnuva': st = nuc[-2]
        if len(nuc) >= 2 and out[nuc[-1]][1] == 0x5B6 and nuc[-1] != len(out) - 1: st = nuc[-2]
    # patah gnuva sits before the consonant -> treat 'a' at that spot as final vowel with penult stress
    return [(s, k == st) for k, (s, o) in enumerate(out)]

def word_phones(w):
    bare = strip_marks(w)
    voc = any(0x5B0 <= ord(c) <= 0x5BB for c in w)
    src = w if voc else LEX.get(bare, w)
    ph = g2p_word(src)
    clit = bare in CLITICS
    return [(s, st and not clit, clit) for s, st in ph], bare

# ======================================================================
# 3. PHRASES
# ======================================================================
HEWORD = re.compile(r"[\u05D0-\u05EA\u05B0-\u05BC\u05BF\u05C1\u05C2\u05C7\u05F3'’]*[\u05D0-\u05EA][\u05D0-\u05EA\u05B0-\u05BC\u05BF\u05C1\u05C2\u05C7\u05F3'’]*")
TOK = re.compile(HEWORD.pattern + r"|\.\.\.|…|[?!]+|[.,;:]|\n")

def split_phrases(text):
    text = expand_numbers(text.replace('־', ' '))
    phrases, words = [], []
    def close(p):
        nonlocal words
        if not words: return
        first = strip_marks(words[0])
        if '?' in p: kind = 'wh' if first in WH and first != 'האם' else 'yn'
        elif p in ('...', '…'): kind = 'D'
        elif '!' in p: kind = 'E'
        elif p in (',', ';'): kind = 'C'
        elif p == ':': kind = 'K'
        else: kind = 'S'
        phrases.append((words, kind)); words = []
    for t in TOK.findall(text):
        if HEWORD.fullmatch(t): words.append(t)
        elif t == '\n': close('.')
        else: close(t)
    close('.')
    return phrases

# ======================================================================
# 4. ACOUSTIC SEGMENTS
# ======================================================================
def nfr(ms): return max(1, int(round(ms / FMS)))
def seg(ms, av=0., af=0., ah=0., fc=1500., bw=1000., F=None): return (nfr(ms), av, af, ah, fc, bw, F)

STOPS = {  # sym: (voiced, locus F, burst fc, burst bw, aspiration ms)
 'b': (1, (250, 850, 2200), 900, 1500, 0), 'p': (0, (250, 850, 2200), 900, 1500, 18),
 'd': (1, (250, 1700, 2600), 3500, 2500, 0), 't': (0, (250, 1700, 2600), 4000, 2500, 22),
 'g': (1, (250, 1500, 2200), 1800, 1200, 0), 'k': (0, (250, 1500, 2200), 2000, 1200, 28)}
FRIC = {  # sym: (voiced, fc, bw, af, ms)
 'S': (0, 3200, 1800, .55, 105), 's': (0, 6000, 2500, .45, 95), 'z': (1, 6000, 2500, .28, 80),
 'Z': (1, 3200, 1800, .32, 85), 'x': (0, 1700, 1300, .65, 90), 'f': (0, 4500, 5000, .22, 80)}
SONOR = {  # sym: (F, av, ms)
 'm': ((250, 1000, 2200), .55, 70), 'n': ((250, 1500, 2500), .55, 62), 'l': ((350, 1300, 2700), .8, 62),
 'v': ((300, 1000, 2200), .7, 55), 'j': ((270, 2200, 2950), .8, 50)}

def cons_segs(s, k):
    """k = duration multiplier"""
    if s in STOPS:
        v, F, fc, bw, asp = STOPS[s]
        if v: return [seg(42 * k, av=.14, F=(200,) + F[1:]), seg(8, af=.35, fc=fc, bw=bw, F=F), seg(10, av=.5, F=F)]
        sg = [seg(50 * k, F=F), seg(11, af=.55, fc=fc, bw=bw, F=F)]
        if asp: sg.append(seg(asp * k, ah=.3))
        return sg
    if s in ('c', 'C', 'J'):
        fc, bw, af, ms = (5500, 2500, .45, 85) if s == 'c' else (3500, 1800, .5, 90)
        return [seg(38 * k, av=.12 if s == 'J' else 0), seg(ms * k, av=.3 if s == 'J' else 0, af=af, fc=fc, bw=bw)]
    if s in FRIC:
        v, fc, bw, af, ms = FRIC[s]
        return [seg(ms * k, av=.35 if v else 0, af=af, fc=fc, bw=bw)]
    if s in SONOR:
        F, av, ms = SONOR[s]
        return [seg(ms * k, av=av, F=F)]
    if s == 'r':   # uvular approximant/fricative
        return [seg(66 * k, av=.8, af=.14, fc=1500, bw=900, F=(420, 1250, 1900))]
    if s == 'h': return [seg(55 * k, ah=.32)]
    if s == 'q': return [seg(12)]
    return []

def build_phrase(words_ph, kind, rate):
    phones = []
    for wi, ph in enumerate(words_ph):
        if wi: phones.append(('|', False, False))
        phones += ph
    vidx = [i for i, p in enumerate(phones) if p[0] in VOW]
    last_v = vidx[-1] if vidx else -1
    segs, events, cur = [], [], 0
    def add(sg):
        nonlocal cur
        segs.append(sg); cur += sg[0]
    k_rate = rate if kind != 'E' else rate * 0.93
    for i, (s, stt, clit) in enumerate(phones):
        if s == '|': add(seg(10)); continue
        if s in VOW:
            ms = 82 * k_rate * (1.4 if stt else .86)                 # duration = main stress cue
            fin = i == last_v
            if fin: ms *= 2.0 if kind == 'D' else 1.55               # final lengthening
            F = VOW[s]
            if not stt and not fin:                                  # centralise unstressed vowels
                F = tuple(f + .2 * (c - f) for f, c in zip(F, (500, 1500, 2500)))
            av = 1.0 if stt else (.8 if fin else .78)                # lower intensity at the end
            if stt and kind == 'E': av *= 1.15
            a = cur; add(seg(ms, av=av, F=F)); events.append((a, cur, stt))
        else:
            k = k_rate * (1.2 if (last_v >= 0 and i > last_v) else 1.0)
            for sg in cons_segs(s, k): add(sg)
    return segs, events, cur

def contour(n, events, kind, base):
    reg = {'S': 1.0, 'C': 1.0, 'K': 1.0, 'D': .97, 'yn': 1.03, 'wh': 1.1, 'E': 1.15}[kind]
    acc = {'E': .16, 'yn': .10, 'wh': .12}.get(kind, .08)
    tt, ff = [0], [base * reg * 1.05]                                # pitch reset at phrase start
    for (a, e, stt) in events:
        c = (a + e) / 2; pos = c / max(n, 1)
        v = base * reg * (1 - .12 * pos) * (1 + acc if stt else 1.0)
        tt.append(c); ff.append(v)
    if events:
        e_end = events[-1][1]
        if kind == 'S':   ff[-1] *= .80; tt.append(e_end); ff.append(ff[-1] * .93)
        elif kind == 'D': ff[-1] *= .88; tt.append(e_end); ff.append(ff[-1] * .94)
        elif kind == 'E': ff[-1] *= .85; tt.append(e_end); ff.append(ff[-1] * .9)
        elif kind == 'C': ff[-1] *= 1.08; tt.append(e_end); ff.append(ff[-1] * 1.07)
        elif kind == 'wh':
            ff[-1] *= .88; tt.append(e_end); ff.append(ff[-1] * .92)
            for j, ev in enumerate(events):
                if ev[2]: ff[j + 1] *= 1.12; break                    # accent on the question word
        elif kind == 'yn':
            ls = max([j for j, ev in enumerate(events) if ev[2]] or [len(events) - 1])
            for j in range(ls, len(events)):
                ff[j + 1] *= 1.10 + .07 * (j - ls)
            tt.append(e_end); ff.append(ff[-1] * 1.40)                # boundary rise
    t = np.arange(max(n, 1))
    f = np.interp(t, tt, ff)
    f = np.convolve(np.pad(f, 3, mode='edge'), np.ones(7) / 7, 'valid')
    return f

PAUSE = {'S': 450, 'C': 220, 'K': 300, 'D': 650, 'yn': 450, 'wh': 450, 'E': 400}

# ======================================================================
# 5. SYNTHESIS (frame-based formant synthesizer)
# ======================================================================
def res(f, bw):
    r = np.exp(-np.pi * bw / SR); th = 2 * np.pi * f / SR
    return np.array([1 - r]), np.array([1, -2 * r * np.cos(th), r * r])

def render(P):
    f0, av, af, ah, fc, fbw, F = P
    nF = len(f0); N = nF * FR
    # formants: back-fill missing targets from next defined frame, then smooth (articulatory inertia)
    F = F.copy()
    for k in range(nF - 2, -1, -1):
        if np.isnan(F[k, 0]): F[k] = F[k + 1]
    for k in range(1, nF):
        if np.isnan(F[k, 0]): F[k] = F[k - 1]
    F[np.isnan(F)] = np.array([500, 1500, 2500])[np.where(np.isnan(F))[1]]
    for k in range(1, nF): F[k] = F[k - 1] + .38 * (F[k] - F[k - 1])
    sm = lambda x: np.convolve(np.repeat(x, FR), np.ones(40) / 40, 'same')
    AV, AF, AH = sm(av), sm(af), sm(ah)
    f0s = np.repeat(f0, FR)
    ph = np.cumsum(f0s / SR) % 1.0
    flow = np.where(ph < .6, .5 * (1 - np.cos(np.pi * ph / .6)), np.cos(np.pi * (ph - .6) / .8))
    src = np.diff(flow, prepend=flow[0]) * SR / f0s / 9
    rng = np.random.default_rng(1)
    noise = rng.standard_normal(N)
    exc = src * AV + noise * (AH * .5 + AV * .015)
    out = np.zeros(N)
    zi = [np.zeros(2) for _ in range(3)]; zn = np.zeros(2)
    for k in range(nF):
        sl = slice(k * FR, (k + 1) * FR)
        y = exc[sl]
        for j in range(3):
            b, a = res(F[k, j], (70, 100, 150)[j])
            y, zi[j] = lfilter(b, a, y, zi=zi[j])
        b, a = res(fc[k], fbw[k])
        fn, zn = lfilter(b, a, noise[sl] * AF[sl], zi=zn)
        out[sl] = y * 6 + fn * 2.2
    out = np.append(out[0], out[1:] - .94 * out[:-1])                 # lip radiation / pre-emphasis
    out /= np.max(np.abs(out)) + 1e-9
    return (out * .9 * 32767).astype(np.int16)

def synthesize(text, rate=1.0, base=120., debug=False):
    allseg, f0_all = [], []
    for words, kind in split_phrases(text):
        wp = []
        for w in words:
            ph, bare = word_phones(w); wp.append(ph)
        segs, events, n = build_phrase(wp, kind, rate)
        f0 = contour(n, events, kind, base)
        if debug:
            print(f'[{kind}]', ' '.join(('^' if st else '') + s for ph in wp for s, st, _ in ph),
                  '| f0 start/mid/end: %d %d %d' % (f0[0], f0[len(f0) // 2], f0[-1]))
        pz = nfr(PAUSE[kind] / rate)
        allseg += segs + [seg(PAUSE[kind] / rate)]
        f0_all += list(f0) + [f0[-1]] * pz
    allseg.append(seg(120))
    f0_all += [f0_all[-1] if f0_all else base] * nfr(120)
    cols = {k: [] for k in ('av', 'af', 'ah', 'fc', 'bw')}; F = []
    for (nf, av, af, ah, fc, bw, Fv) in allseg:
        for key, val in zip(cols, (av, af, ah, fc, bw)): cols[key] += [val] * nf
        F += [list(Fv) if Fv else [np.nan] * 3] * nf
    f0_arr = np.array(f0_all[:len(F)])
    f0_arr = f0_arr * (1 + .004 * np.convolve(np.random.default_rng(2).standard_normal(len(F)), np.ones(5) / 5, 'same'))
    P = (f0_arr, np.array(cols['av']), np.array(cols['af']), np.array(cols['ah']),
         np.array(cols['fc']), np.array(cols['bw']), np.array(F, dtype=float))
    return render(P)

def save(path, pcm):
    with wave.open(path, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())

if __name__ == '__main__':
    a = sys.argv[1:]
    def opt(name, default):
        if name in a:
            i = a.index(name); v = float(a[i + 1]); del a[i:i + 2]; return v
        return default
    rate = opt('--rate', 1.0); pitch = opt('--pitch', 120.)
    dbg = '--debug' in a
    a = [x for x in a if x != '--debug']
    text = a[0] if a else 'שָׁלוֹם, מַה שְׁלוֹמְךָ? אֲנִי בְּסֵדֶר.'
    out = a[1] if len(a) > 1 else 'out.wav'
    pcm = synthesize(text, rate, pitch, dbg)
    save(out, pcm)
    print(f'saved {out}  ({len(pcm) / SR:.1f}s)')
