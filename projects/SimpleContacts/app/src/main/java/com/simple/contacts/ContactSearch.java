package com.simple.contacts;

import android.content.Context;
import android.database.Cursor;
import android.provider.ContactsContract.CommonDataKinds.Phone;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

/** חיפוש חכם לפי ספרות: מתאים גם למספר טלפון וגם לשם (לפי אותיות המקשים). */
final class ContactSearch {

    static final class Entry {
        final long contactId;
        final String name;
        final String photo;
        final String[] numbers;      // המספרים כפי שנשמרו
        final String[] digitsOnly;   // אותם מספרים, ספרות בלבד (ו-+)
        final String[] local;        // בפורמט מקומי (+972 -> 0)
        final String nameDigits;     // כל השם כספרות (בלי רווחים)
        final String[] wordDigits;   // כל מילה בשם כספרות

        Entry(long id, String name, String photo, ArrayList<String> nums) {
            this.contactId = id;
            this.name = name;
            this.photo = photo;
            int n = nums.size();
            numbers = new String[n];
            digitsOnly = new String[n];
            local = new String[n];
            for (int i = 0; i < n; i++) {
                numbers[i] = nums.get(i);
                digitsOnly[i] = clean(numbers[i]);
                local[i] = toLocal(digitsOnly[i]);
            }
            wordDigits = T9.words(name);
            StringBuilder sb = new StringBuilder();
            for (String w : wordDigits) sb.append(w);
            nameDigits = sb.toString();
        }
    }

    static final class Result {
        final Entry entry;
        final String number;
        final int score;

        Result(Entry e, String number, int score) {
            this.entry = e;
            this.number = number;
            this.score = score;
        }
    }

    private List<Entry> entries = new ArrayList<Entry>();

    static String clean(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= '0' && c <= '9') || c == '+' || c == '*' || c == '#') sb.append(c);
        }
        return sb.toString();
    }

    private static String toLocal(String d) {
        if (d.startsWith("+972")) return "0" + d.substring(4);
        if (d.startsWith("00972")) return "0" + d.substring(5);
        return d;
    }

    void load(Context c) {
        HashMap<Long, Entry> byId = new HashMap<Long, Entry>();
        ArrayList<Entry> list = new ArrayList<Entry>();
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(Phone.CONTENT_URI,
                    new String[] { Phone.CONTACT_ID, Phone.DISPLAY_NAME, Phone.NUMBER, Phone.PHOTO_THUMBNAIL_URI },
                    null, null, Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC");
            if (cur == null) { entries = list; return; }
            long lastId = -1;
            String name = null, photo = null;
            ArrayList<String> nums = null;
            while (cur.moveToNext()) {
                long id = cur.getLong(0);
                String num = cur.getString(2);
                if (num == null) continue;
                if (id != lastId) {
                    if (nums != null) list.add(new Entry(lastId, name, photo, nums));
                    lastId = id;
                    name = cur.getString(1);
                    photo = cur.getString(3);
                    nums = new ArrayList<String>();
                }
                if (!nums.contains(num)) nums.add(num);
            }
            if (nums != null) list.add(new Entry(lastId, name, photo, nums));
        } catch (Exception ignored) {
        } finally {
            if (cur != null) cur.close();
        }
        entries = list;
    }

    /** מחזיר תוצאות ממוינות לפי רלוונטיות. ריק אם אין מה להציג. */
    List<Result> search(String typed) {
        ArrayList<Result> out = new ArrayList<Result>();
        if (typed == null || typed.length() == 0) return out;
        String q = clean(typed);
        if (q.length() == 0) return out;
        boolean digitsOnly = q.matches("[0-9]+");

        for (Entry e : entries) {
            int best = 99;
            String bestNum = e.numbers.length > 0 ? e.numbers[0] : null;

            // התאמה לפי שם (ספרות בלבד)
            if (digitsOnly) {
                int s = 99;
                if (e.nameDigits.startsWith(q)) s = 0;
                else {
                    for (String w : e.wordDigits) {
                        if (w.startsWith(q)) { s = 1; break; }
                    }
                    if (s == 99 && e.nameDigits.contains(q)) s = 3;
                }
                if (s < best) best = s;
            }

            // התאמה לפי מספר
            for (int i = 0; i < e.numbers.length; i++) {
                int s = 99;
                if (e.digitsOnly[i].startsWith(q) || e.local[i].startsWith(q)) s = 2;
                else if (e.digitsOnly[i].contains(q) || e.local[i].contains(q)) s = 4;
                if (s < best) {
                    best = s;
                    bestNum = e.numbers[i];
                }
            }
            if (best < 99 && bestNum != null) out.add(new Result(e, bestNum, best));
        }

        Collections.sort(out, new Comparator<Result>() {
            @Override public int compare(Result a, Result b) {
                return a.score - b.score;   // המיון יציב: בתוך אותה רמה נשאר סדר אלפביתי
            }
        });
        return out;
    }
}