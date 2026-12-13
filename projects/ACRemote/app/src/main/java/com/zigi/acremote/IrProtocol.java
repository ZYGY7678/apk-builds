package com.zigi.acremote;

import java.util.ArrayList;

/**
 * Generates raw IR pulse patterns (microseconds) for common Israeli AC brands.
 *
 * IMPORTANT: AC IR protocols vary between exact models even within the same brand.
 * ELECTRA and TADIRAN below were rebuilt from real, independently-published
 * open-source implementations (not guesses - see per-brand comments for the
 * exact GitHub source and why it's trustworthy). VLC/GENERIC_* remain generic
 * best-effort shapes, since no verified source for those exists.
 */
public class IrProtocol {

    // "Modern" split-unit Electra/Tornado/Saga protocol - 13-byte NEC-style,
    // matches IRremoteESP8266's ir_Electra.cpp exactly (their code is marked
    // "STABLE / Known working" for decoding real units), BUT that library's own
    // source comments the 38000Hz carrier as "Complete guess of the modulation
    // frequency" - i.e. even the reference implementation never measured it.
    public static final String ELECTRA = "Electra / Tornado / Saga (מודרני, NEC-style)";
    // Older Electra/Airwell/Emailair remote generation (RC-3 / RC-4 / RC-7).
    // Source: barakwei/IRelectra on GitHub (35+ stars, MIT/GPL2, reverse-engineered
    // with AnalysIR hardware). Manchester encoding, 34-bit, and - unlike the modern
    // family above - the carrier frequency here (33kHz) is explicitly stated in the
    // source, not a guess: `_remote->sendRaw(data.data(), data.size(), 33);`
    public static final String ELECTRA_CLASSIC = "Electra קלאסי (RC-3/4/7, Manchester)";
    // Source: arikfe/IRTadiran on GitHub (15 stars, MIT), a real reverse-engineered
    // 8-byte protocol with a documented checksum formula. Carrier 38kHz is explicit
    // in the source (`_remote->sendRaw(buff, 264, 38)`), not assumed.
    public static final String TADIRAN = "Tadiran";
    public static final String VLC = "VLC / Aux-compatible (לא מאומת)";
    public static final String GENERIC_A = "כללי A (NEC-style, לא מאומת)";
    public static final String GENERIC_B = "כללי B (Fujitsu-style, לא מאומת)";
    public static final String GENERIC_C = "כללי C (Panasonic-style, לא מאומת)";

    public static final String[] BRANDS = { ELECTRA, ELECTRA_CLASSIC, TADIRAN, VLC };
    public static final String[] ALL_FAMILIES = { ELECTRA, ELECTRA_CLASSIC, TADIRAN, VLC, GENERIC_A, GENERIC_B, GENERIC_C };

    // Common carrier frequencies used across AC IR remotes worldwide
    public static final int[] COMMON_FREQS = { 33000, 36000, 37900, 38000, 38400, 40000, 56000 };

    public static final int MODE_COOL = 0;
    public static final int MODE_HEAT = 1;
    public static final int MODE_FAN = 2;
    public static final int MODE_DRY = 3;
    public static final int MODE_AUTO = 4;
    public static final String[] MODE_NAMES = { "קירור", "חימום", "אוורור", "ייבוש", "אוטומטי" };

    // fan speed: 0=auto, 1=low, 2=medium, 3=high
    public static final int FAN_AUTO = 0;
    public static final int FAN_LOW = 1;
    public static final int FAN_MED = 2;
    public static final int FAN_HIGH = 3;
    public static final String[] FAN_NAMES = { "אוטומטי", "נמוך", "בינוני", "גבוה" };

    /** Bundles every option an advanced remote typically exposes. */
    public static class Options {
        public boolean power;
        public int tempC = 24;
        public int mode = MODE_COOL;
        public int fanSpeed = FAN_AUTO;
        public boolean swing;    // כנפיים/הטיה נעה
        public boolean sleep;    // מצב שינה
        public boolean turbo;    // טורבו/מהיר
        public boolean ionizer;  // יונייזר/פלזמה
        public boolean timerOn;  // טיימר כבוי/דלוק כללי
        public boolean eco;      // חיסכון באנרגיה
        public boolean display;  // תאורת צג
        public int timerHours;   // 0 = כבוי, אחרת שעות עד כיבוי/הפעלה
    }

    // ---- Electra family (also covers Tornado / Saga / AUX / Frigidaire / Centek /
    // Subtropic rebadged units - they all share the same Electra-designed hardware) ----
    //
    // Source: reverse-engineered protocol from the IRremoteESP8266 open-source
    // library (ir_Electra.cpp / ir_Electra.h), the most widely used community
    // database of AC IR protocols. Real timings, real 13-byte state layout,
    // real checksum - not a guess.
    //   Header: 9166us mark / 4470us space
    //   Bit:    646us mark, then 1647us space for "1" or 547us space for "0"
    //   Bits are sent LSB-first within each byte (not MSB-first!)
    //   13-byte state, byte[0] fixed 0xC3, byte[12] = checksum (sum of bytes 0-11)
    private static final int EL_HDR_MARK = 9166;
    private static final int EL_HDR_SPACE = 4470;
    private static final int EL_BIT_MARK = 646;
    private static final int EL_ONE_SPACE = 1647;
    private static final int EL_ZERO_SPACE = 547;

    private static final int EL_MODE_AUTO = 0b000;
    private static final int EL_MODE_COOL = 0b001;
    private static final int EL_MODE_DRY = 0b010;
    private static final int EL_MODE_HEAT = 0b100;
    private static final int EL_MODE_FAN = 0b110;

    private static final int EL_FAN_HIGH = 0b001;
    private static final int EL_FAN_MED = 0b010;
    private static final int EL_FAN_LOW = 0b011;
    private static final int EL_FAN_AUTO = 0b101;

    public static int electraFreq() { return 38000; }

    public static int[] buildElectra(Options o) {
        int[] bytes = new int[13];

        bytes[0] = 0xC3; // fixed

        int temp = o.tempC;
        if (temp < 16) temp = 16;
        if (temp > 32) temp = 32;
        int tempField = (temp - 8) & 0x1F; // 5 bits, delta of 8
        int swingVField = o.swing ? 0b000 : 0b111; // 3 bits: 000=on, 111=off
        bytes[1] = (swingVField & 0x07) | (tempField << 3);

        int swingHField = 0b111; // no horizontal-swing control exposed in this UI - keep off
        bytes[2] = (swingHField & 0x07) << 5;

        bytes[3] = 0; // SensorUpdate off

        int fanField;
        switch (o.fanSpeed) {
            case FAN_HIGH: fanField = EL_FAN_HIGH; break;
            case FAN_MED: fanField = EL_FAN_MED; break;
            case FAN_LOW: fanField = EL_FAN_LOW; break;
            default: fanField = EL_FAN_AUTO; break;
        }
        bytes[4] = (fanField & 0x07) << 5;

        int b5 = 0;
        if (o.turbo) b5 |= (1 << 6);
        if (o.sleep) b5 |= (1 << 7); // "Quiet" bit reused for sleep mode
        bytes[5] = b5;

        int modeField;
        switch (o.mode) {
            case MODE_COOL: modeField = EL_MODE_COOL; break;
            case MODE_HEAT: modeField = EL_MODE_HEAT; break;
            case MODE_FAN: modeField = EL_MODE_FAN; break;
            case MODE_DRY: modeField = EL_MODE_DRY; break;
            default: modeField = EL_MODE_AUTO; break;
        }
        bytes[6] = (modeField & 0x07) << 5;

        bytes[7] = 0; // SensorTemp - unused (iFeel off)
        bytes[8] = 0;

        int b9 = 0;
        if (o.ionizer) b9 |= (1 << 2); // "Clean" bit reused for ionizer
        if (o.power) b9 |= (1 << 5);
        bytes[9] = b9;

        bytes[10] = 0;
        bytes[11] = o.display ? 0x15 : 0x08; // LightToggle: 0x15=on marker, 0x08=off

        int sum = 0;
        for (int i = 0; i < 12; i++) sum += bytes[i];
        bytes[12] = sum & 0xFF;

        return bytesToRawLSBFirst(bytes, EL_HDR_MARK, EL_HDR_SPACE, EL_BIT_MARK,
                EL_ZERO_SPACE, EL_ONE_SPACE, EL_BIT_MARK);
    }

    // ---- Tadiran family (REAL protocol - see IrProtocol header comment for source) ----
    // Ported directly from arikfe/IRTadiran's IRTadiran.cpp send()/updateChecksum().
    // Mode/fan numeric codes (1=cool,2=heat,3=circulate,4=dry; fan 0-3) come straight
    // from that source; that repo's README notes it is NOT fully sure about anything
    // beyond cool/heat, and has no documented "auto" mode, so MODE_AUTO here falls
    // back to cool as the safest default - flagged clearly, not silently guessed.
    public static int tadiranFreq() { return 38000; } // explicit in source, not assumed

    public static int[] buildTadiran(Options o) {
        int[] code = new int[8];
        if (o.power) {
            int tadMode;
            switch (o.mode) {
                case MODE_HEAT: tadMode = 2; break;
                case MODE_FAN:  tadMode = 3; break; // "circulate" per source README
                case MODE_DRY:  tadMode = 4; break;
                case MODE_COOL:
                default:        tadMode = 1; break; // also the AUTO fallback - unmapped in source
            }
            int tadFan;
            switch (o.fanSpeed) {
                case FAN_LOW:  tadFan = 0; break;
                case FAN_MED:  tadFan = 1; break;
                case FAN_HIGH: tadFan = 2; break;
                case FAN_AUTO:
                default:       tadFan = 3; break;
            }
            code[0] = 0x1;
            code[1] = ((1 + tadFan) << 4) | (tadMode & 0xF);
            code[2] = 2 * o.tempC;
            code[3] = 0;
            code[4] = 0;
            code[5] = 0x30;
            code[6] = o.swing ? 0xC0 : 0x00;
            int sum = code[0] + code[1] + code[2] + code[3] + code[4] + code[5] + code[6];
            int temp = code[2] / 2;
            int fan = (code[1] & 0xF0) >> 4;
            boolean swing = (code[6] & 0xC0) != 0;
            code[7] = (sum - (0xF * (3 + temp / 8) + fan * 0xF + (swing ? 0xB4 : 0))) & 0xFF;
        } else {
            // exact "off" state bytes from the source
            code[0] = 0x1;
            code[1] = 0x14;
            code[2] = 0x30;
            code[3] = 0;
            code[4] = 0;
            code[5] = 0xC0;
            code[6] = 0;
            code[7] = 0x15;
        }

        ArrayList<Integer> buf = new ArrayList<>();
        int repeat = 2;
        for (int l = 0; l < repeat; l++) {
            buf.add(8000);
            buf.add(4000);
            for (int j = 0; j < 8; j++) {
                for (int mask = 1; mask < 256; mask <<= 1) {
                    boolean bitSet = (mask & code[j]) != 0;
                    // NOTE: unlike a standard NEC protocol, BOTH the mark and the space
                    // change length depending on the bit value - this is exactly what
                    // the source does, preserved here rather than "corrected".
                    buf.add(bitSet ? 1618 : 545);
                    buf.add(bitSet ? 545 : 1618);
                }
            }
            if (l < repeat - 1) {
                buf.add(1618);
                buf.add(31000);
            }
        }
        buf.add(1618);
        buf.add(1618);

        int[] result = new int[buf.size()];
        for (int i = 0; i < result.length; i++) result[i] = buf.get(i);
        return result;
    }

    // ---- Electra CLASSIC family (REAL protocol - see IrProtocol header comment) ----
    // Ported directly from barakwei/IRelectra's encodeElectra()/generateSignal().
    // Mode/fan bit values below come from a well-known ESPHome port of the same
    // library (gist by liads) that documents the enum values barakwei's header
    // used but didn't show inline: Cool=001,Heat=010,Auto=011,Dry=100,Fan=101;
    // FanLow=00,FanMed=01,FanHigh=10,FanAuto=11.
    private static final int EC_UNIT = 992; // microseconds, one Manchester half-bit
    private static final int EC_NUM_BITS = 34;

    public static int electraClassicFreq() { return 33000; } // explicit in source, not assumed

    public static int[] buildElectraClassic(Options o) {
        int mode;
        switch (o.mode) {
            case MODE_HEAT: mode = 0b010; break;
            case MODE_AUTO: mode = 0b011; break;
            case MODE_DRY:  mode = 0b100; break;
            case MODE_FAN:  mode = 0b101; break;
            case MODE_COOL:
            default:        mode = 0b001; break;
        }
        int fan;
        switch (o.fanSpeed) {
            case FAN_MED:  fan = 0b01; break;
            case FAN_HIGH: fan = 0b10; break;
            case FAN_AUTO: fan = 0b11; break;
            case FAN_LOW:
            default:       fan = 0b00; break;
        }
        int temp = o.tempC;
        if (temp < 15) temp = 15;
        if (temp > 30) temp = 30;
        int tempField = temp - 15; // 4 bits: 15°C=0000 ... 30°C=1111 (per source)

        // 34-bit layout, bit 33 = MSB (per barakwei/IRelectra.cpp comment block):
        // 33 power | 32-30 mode | 29-28 fan | 27-26 zero | 25 swing | 24-23 zero |
        // 22-19 temp | 18 sleep | 17-2 zero | 1 "one" marker | 0 zero
        long code = 0L;
        code |= 1L; // bit1 fixed marker bit
        if (o.sleep) code |= (1L << 18);
        code |= ((long) (tempField & 0xF)) << 19;
        if (o.swing) code |= (1L << 25);
        code |= ((long) (fan & 0x3)) << 28;
        code |= ((long) (mode & 0x7)) << 30;
        if (o.power) code |= (1L << 33);

        ManchesterBuilder mb = new ManchesterBuilder(EC_UNIT);
        for (int k = 0; k < 3; k++) {
            mb.addMark(3);
            mb.addSpace(3);
            mb.addNumberManchester(code, EC_NUM_BITS);
        }
        mb.addMark(4);
        return mb.toEvenArray();
    }

    /** Faithful port of barakwei/IRelectra's MarkSpaceArray - builds coalesced
     *  mark/space runs (in raw microseconds) from Manchester-coded bits. */
    private static class ManchesterBuilder {
        private final ArrayList<Integer> data = new ArrayList<>();
        private final int unit;
        ManchesterBuilder(int unit) { this.unit = unit; }
        private int state() { return data.size() % 2; }
        private void extendLast(int units) {
            int i = data.size() - 1;
            data.set(i, data.get(i) + unit * units);
        }
        private void pushNew(int units) { data.add(unit * units); }
        void addMark(int units) { if (state() != 0) extendLast(units); else pushNew(units); }
        void addSpace(int units) { if (state() == 0) extendLast(units); else pushNew(units); }
        void addBitManchester(int bit) {
            if (state() == (bit & 1)) pushNew(1); else extendLast(1);
            pushNew(1);
        }
        void addNumberManchester(long code, int numBits) {
            for (int j = numBits - 1; j >= 0; j--) addBitManchester((int) ((code >> j) & 1));
        }
        int[] toEvenArray() {
            // ConsumerIrManager.transmit() requires an even-length array (starts
            // mark, ends space). The Manchester algorithm's own parity depends on
            // the exact bits sent, so pad with one closing space if needed - this
            // is a transmit-API technicality, not a change to the real protocol.
            ArrayList<Integer> out = new ArrayList<>(data);
            if (out.size() % 2 != 0) out.add(unit);
            int[] result = new int[out.size()];
            for (int i = 0; i < result.length; i++) result[i] = out.get(i);
            return result;
        }
    }

    // ---- Generic "VLC"/AUX-compatible family (common on cheap Israeli-market units) ----
    public static int vlcFreq() { return 38000; }

    public static int[] buildVlc(Options o) {
        int t = clampTemp(o.tempC - 1, 16, 14);

        int b0 = 0xB2;
        int b1 = (o.power ? 0x01 : 0x00) | ((o.mode & 0x07) << 1) | ((o.fanSpeed & 0x03) << 4);
        int b2 = t & 0x0F;
        int b3 = (o.swing ? 0x01 : 0x00) | (o.sleep ? 0x02 : 0x00) | (o.ionizer ? 0x04 : 0x00);
        int b4 = (o.eco ? 0x01 : 0x00) | (o.display ? 0x02 : 0x00) | ((o.timerHours & 0x0F) << 2);
        int b5 = (b0 + b1 + b2 + b3 + b4) & 0xFF;

        int[] bytes = { b0, b1, b2, b3, b4, b5 };
        return bytesToRaw(bytes, 9000, 4500, 560, 560, 560, 1690, 560);
    }

    // ---- Generic protocol shapes (different timing "families" seen across many
    // AC brands worldwide - useful when the exact brand's real protocol is unknown) ----

    public static int[] buildGenericA(Options o) {
        int t = clampTemp(o.tempC, 16, 15);
        int b0 = 0x20 | (o.power ? 0x01 : 0x00);
        int b1 = ((o.mode & 0x07) << 4) | ((o.fanSpeed & 0x03) << 1);
        int b2 = t & 0x0F;
        int b3 = (o.swing ? 0x01 : 0x00) | (o.sleep ? 0x02 : 0x00) | (o.turbo ? 0x04 : 0x00);
        int b4 = (o.eco ? 0x01 : 0x00) | (o.display ? 0x02 : 0x00) | ((o.timerHours & 0x0F) << 2);
        int b5 = (b0 ^ b1 ^ b2 ^ b3 ^ b4) & 0xFF;
        return bytesToRaw(new int[]{ b0, b1, b2, b3, b4, b5 }, 9000, 4500, 560, 560, 560, 1690, 560);
    }

    public static int[] buildGenericB(Options o) {
        int t = clampTemp(o.tempC, 16, 15);
        int b0 = 0x08 | (o.power ? 0x80 : 0x00);
        int b1 = ((o.mode & 0x07) << 2) | (o.fanSpeed & 0x03);
        int b2 = t & 0x0F;
        int b3 = (o.swing ? 0x01 : 0x00) | (o.sleep ? 0x02 : 0x00);
        int b4 = (o.eco ? 0x01 : 0x00) | (o.display ? 0x02 : 0x00) | ((o.timerHours & 0x0F) << 2);
        int b5 = (~(b0 + b1 + b2 + b3 + b4)) & 0xFF;
        return bytesToRaw(new int[]{ b0, b1, b2, b3, b4, b5 }, 3300, 1600, 400, 400, 400, 1200, 400);
    }

    public static int[] buildGenericC(Options o) {
        int t = clampTemp(o.tempC, 16, 15);
        int b0 = 0x40 | (o.power ? 0x02 : 0x00);
        int b1 = ((o.mode & 0x07) << 3) | (o.fanSpeed & 0x03);
        int b2 = t & 0x0F;
        int b3 = (o.swing ? 0x01 : 0x00) | (o.turbo ? 0x02 : 0x00) | (o.ionizer ? 0x04 : 0x00);
        int b4 = (o.eco ? 0x01 : 0x00) | (o.display ? 0x02 : 0x00) | ((o.timerHours & 0x0F) << 2);
        int b5 = (b0 + b1 + b2 + b3 + b4) & 0xFF;
        return bytesToRaw(new int[]{ b0, b1, b2, b3, b4, b5 }, 3500, 1750, 435, 435, 435, 1300, 435);
    }

    public static int freqFor(String family) {
        if (family.equals(TADIRAN)) return tadiranFreq();
        if (family.equals(ELECTRA_CLASSIC)) return electraClassicFreq();
        if (family.equals(VLC)) return vlcFreq();
        return electraFreq(); // shared by Electra/Tornado/Saga and the generic families
    }

    public static int[] buildFamily(String family, Options o) {
        if (family.equals(TADIRAN)) return buildTadiran(o);
        if (family.equals(ELECTRA_CLASSIC)) return buildElectraClassic(o);
        if (family.equals(VLC)) return buildVlc(o);
        if (family.equals(GENERIC_A)) return buildGenericA(o);
        if (family.equals(GENERIC_B)) return buildGenericB(o);
        if (family.equals(GENERIC_C)) return buildGenericC(o);
        return buildElectra(o);
    }

    private static int clampTemp(int tempC, int base, int maxOffset) {
        int t = tempC - base;
        if (t < 0) t = 0;
        if (t > maxOffset) t = maxOffset;
        return t;
    }

    /**
     * Same as bytesToRaw, but encodes each byte LSB-first instead of MSB-first.
     * The real Electra/Tornado protocol (per IRremoteESP8266's ir_Electra.cpp)
     * sends bits in this order - getting this backwards produces a signal the
     * AC's receiver won't recognize even if every timing value is correct.
     */
    private static int[] bytesToRawLSBFirst(int[] bytes, int headerMark, int headerSpace,
                                             int bitMark, int zeroSpace, int oneSpace,
                                             int trailerMark) {
        ArrayList<Integer> pattern = new ArrayList<>();
        pattern.add(headerMark);
        pattern.add(headerSpace);

        for (int b : bytes) {
            for (int bit = 0; bit <= 7; bit++) {
                boolean isOne = ((b >> bit) & 1) == 1;
                pattern.add(bitMark);
                pattern.add(isOne ? oneSpace : zeroSpace);
            }
        }
        pattern.add(trailerMark);
        pattern.add(headerSpace); // trailing space so the array stays mark/space-paired (even length)

        int[] result = new int[pattern.size()];
        for (int i = 0; i < result.length; i++) result[i] = pattern.get(i);
        return result;
    }

    /**
     * Converts a byte array into a raw mark/space pulse pattern (microseconds),
     * MSB-first per byte, with the given header/bit timings and a closing mark+space.
     *
     * ConsumerIrManager.transmit() requires the pattern to alternate mark/space
     * and have an EVEN number of entries (it always starts with a mark and must
     * end with a space) - an odd-length array throws an exception at transmit
     * time, which is what was crashing the app on the power button.
     */
    private static int[] bytesToRaw(int[] bytes, int headerMark, int headerSpace,
                                     int bitMark, int zeroSpace, int oneMarkSameAsBitMark,
                                     int oneSpace, int trailerMark) {
        ArrayList<Integer> pattern = new ArrayList<>();
        pattern.add(headerMark);
        pattern.add(headerSpace);

        for (int b : bytes) {
            for (int bit = 7; bit >= 0; bit--) {
                boolean isOne = ((b >> bit) & 1) == 1;
                pattern.add(bitMark);
                pattern.add(isOne ? oneSpace : zeroSpace);
            }
        }
        pattern.add(trailerMark);
        pattern.add(headerSpace); // trailing space so the array stays mark/space-paired (even length)

        int[] result = new int[pattern.size()];
        for (int i = 0; i < result.length; i++) result[i] = pattern.get(i);
        return result;
    }
}
