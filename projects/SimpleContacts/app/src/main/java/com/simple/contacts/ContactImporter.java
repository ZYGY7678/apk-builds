package com.simple.contacts;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ContentProviderOperation;
import android.database.Cursor;
import android.net.Uri;
import android.os.AsyncTask;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Email;
import android.provider.ContactsContract.CommonDataKinds.Note;
import android.provider.ContactsContract.CommonDataKinds.Organization;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.CommonDataKinds.StructuredName;
import android.widget.Toast;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;

/** ייבוא אנשי קשר מקובץ VCF או CSV. */
final class ContactImporter {

    static final class Entry {
        String name = "";
        String company = "", title = "", note = "";
        final ArrayList<String> phones = new ArrayList<String>();
        final ArrayList<String> emails = new ArrayList<String>();
    }

    /** תוצאת הייבוא (כולל פירוט השגיאה, כדי שיהיה אפשר לדעת מה נכשל). */
    static final class Result {
        int added = 0;
        int failed = 0;
        String error = null;     // השגיאה האחרונה (אם הייתה)
        boolean fatal = false;   // true = כלום לא יובא בגלל השגיאה

        void note(String stage, Throwable t) {
            error = describe(stage, t);
        }
    }

    private static final int BATCH = 20;

    private ContactImporter() {}

    static void run(final Activity a, final Uri uri, final Runnable done) {
        final ProgressDialog pd = new ProgressDialog(a);
        pd.setMessage(a.getString(R.string.import_working));
        pd.setCancelable(false);
        pd.show();
        new AsyncTask<Void, Void, Result>() {
            @Override protected Result doInBackground(Void... p) {
                Result r = new Result();
                ArrayList<Entry> list;
                try {
                    list = readEntries(a, uri);
                } catch (Throwable t) {
                    r.note("קריאת הקובץ", t);
                    r.fatal = true;
                    return r;
                }
                try {
                    insert(a, list, r);
                } catch (Throwable t) {
                    r.note("שמירה באנשי הקשר", t);
                    if (r.added == 0) r.fatal = true;
                }
                return r;
            }
            @Override protected void onPostExecute(Result r) {
                try { pd.dismiss(); } catch (Exception ignored) {}
                if (r.added > 0) {
                    String msg = a.getString(R.string.import_done, r.added);
                    if (r.failed > 0) msg += " (" + r.failed + " נכשלו)";
                    Toast.makeText(a, msg, Toast.LENGTH_LONG).show();
                    if (done != null) done.run();
                } else if (r.error != null) {
                    showError(a, r.error);
                } else {
                    Toast.makeText(a, R.string.import_none, Toast.LENGTH_LONG).show();
                }
            }
        }.execute();
    }

    private static void showError(Activity a, String detail) {
        try {
            if (a.isFinishing()) {
                Toast.makeText(a, R.string.import_failed, Toast.LENGTH_LONG).show();
                return;
            }
            new AlertDialog.Builder(a)
                    .setTitle(R.string.import_failed)
                    .setMessage(detail)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        } catch (Throwable t) {
            Toast.makeText(a, a.getString(R.string.import_failed) + ": " + detail, Toast.LENGTH_LONG).show();
        }
    }

    private static String describe(String stage, Throwable t) {
        String msg = t.getMessage();
        StringBuilder sb = new StringBuilder();
        sb.append(stage).append(":\n").append(t.getClass().getSimpleName());
        if (msg != null && msg.length() > 0) {
            if (msg.length() > 200) msg = msg.substring(0, 200);
            sb.append(": ").append(msg);
        }
        if (t instanceof SecurityException) {
            sb.append("\n\nאין הרשאה. ב-MIUI: אבטחה > הרשאות > הרשאות אפליקציה,")
              .append(" ולאשר לאפליקציה \"כתיבת אנשי קשר\" ו\"קריאת אנשי קשר\".");
        } else if (t instanceof OutOfMemoryError) {
            sb.append("\n\nהקובץ גדול מדי לזיכרון של המכשיר. נסו לייצא בלי תמונות.");
        }
        return sb.toString();
    }

    // ---------- קריאה ----------

    /** קורא את הקובץ ומחזיר רשימת אנשי קשר. VCF נקרא בזרימה (בלי לטעון הכול לזיכרון). */
    private static ArrayList<Entry> readEntries(Activity a, Uri uri) throws Exception {
        BufferedReader br = new BufferedReader(openReader(a, uri), 64 * 1024);
        try {
            br.mark(8192);
            char[] head = new char[4096];
            int n = br.read(head, 0, head.length);
            br.reset();
            boolean vcf = n > 0 && new String(head, 0, n).toUpperCase(Locale.US).contains("BEGIN:VCARD");
            if (vcf) return parseVcf(br);

            StringBuilder sb = new StringBuilder();
            char[] buf = new char[8192];
            int r;
            while ((r = br.read(buf, 0, buf.length)) > 0) sb.append(buf, 0, r);
            String text = sb.toString();
            if (text.indexOf('\u0000') >= 0) text = text.replace("\u0000", "");
            if (text.length() > 0 && text.charAt(0) == '\uFEFF') text = text.substring(1);
            return parseCsv(text);
        } finally {
            try { br.close(); } catch (Exception ignored) {}
        }
    }

    /** פותח את הקובץ: קודם דרך ContentResolver, ואם לא הולך - ישירות לפי נתיב. */
    private static InputStream open(Activity a, Uri uri) throws Exception {
        Exception first = null;
        InputStream in = null;
        try {
            in = a.getContentResolver().openInputStream(uri);
        } catch (Exception e) {
            first = e;
        }
        if (in == null) {
            String path = pathOf(a, uri);
            if (path != null) {
                try { in = new FileInputStream(path); }
                catch (Exception e) { if (first == null) first = e; }
            }
        }
        if (in == null) {
            if (first != null) throw first;
            throw new FileNotFoundException("לא ניתן לפתוח את הקובץ: " + uri);
        }
        return in;
    }

    private static String pathOf(Activity a, Uri uri) {
        try {
            String s = uri.getScheme();
            if (s == null || "file".equals(s)) return uri.getPath();
            Cursor c = a.getContentResolver().query(uri, new String[] { "_data" }, null, null, null);
            if (c != null) {
                try { if (c.moveToFirst()) return c.getString(0); }
                finally { c.close(); }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** פותח Reader עם קידוד נכון (BOM / UTF-8 / windows-1255). */
    private static Reader openReader(Activity a, Uri uri) throws Exception {
        BufferedInputStream bin = new BufferedInputStream(open(a, uri), 16 * 1024);
        String cs;
        try {
            bin.mark(8);
            int b0 = bin.read(), b1 = bin.read(), b2 = bin.read();
            if (b0 == 0xEF && b1 == 0xBB && b2 == 0xBF) {
                cs = "UTF-8";                         // ה-BOM כבר נצרך
            } else if (b0 == 0xFF && b1 == 0xFE) {
                bin.reset(); bin.read(); bin.read(); cs = "UTF-16LE";
            } else if (b0 == 0xFE && b1 == 0xFF) {
                bin.reset(); bin.read(); bin.read(); cs = "UTF-16BE";
            } else {
                bin.reset();
                cs = isUtf8(a, uri) ? "UTF-8" : "windows-1255";
            }
        } catch (Exception e) {
            try { bin.close(); } catch (Exception ignored) {}
            throw e;
        }
        try {
            return new InputStreamReader(bin, cs);
        } catch (Exception e) {
            return new InputStreamReader(bin, Charset.forName("ISO-8859-1"));
        }
    }

    /** בדיקה בזרימה אם כל הקובץ הוא UTF-8 תקין. */
    private static boolean isUtf8(Activity a, Uri uri) {
        InputStream in = null;
        try {
            in = open(a, uri);
            byte[] buf = new byte[16 * 1024];
            int need = 0, n;
            while ((n = in.read(buf)) > 0) {
                for (int i = 0; i < n; i++) {
                    int b = buf[i] & 0xFF;
                    if (need > 0) {
                        if ((b & 0xC0) != 0x80) return false;
                        need--;
                    } else if (b < 0x80) {
                        // ASCII
                    } else if (b >= 0xC2 && b <= 0xDF) need = 1;
                    else if (b >= 0xE0 && b <= 0xEF) need = 2;
                    else if (b >= 0xF0 && b <= 0xF4) need = 3;
                    else return false;
                }
            }
            return need == 0;
        } catch (Exception e) {
            return true;
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
    }

    // ---------- VCF ----------

    /** קורא שורות לוגיות מ-VCF: מאחד שורות מקופלות, ומדלג על תמונות (base64 ענק). */
    private static final class VcfLines {
        private final BufferedReader r;
        private String pending;

        VcfLines(BufferedReader r) { this.r = r; }

        String next() throws IOException {
            while (true) {
                String line;
                if (pending != null) { line = pending; pending = null; }
                else line = r.readLine();
                if (line == null) return null;

                boolean skip = isBinaryProp(line);
                StringBuilder sb = skip ? null : new StringBuilder(line);
                while (true) {
                    String nx = r.readLine();
                    if (nx == null) break;
                    // קיפול שורות (המשך מתחיל ברווח/טאב)
                    if (nx.length() > 0 && (nx.charAt(0) == ' ' || nx.charAt(0) == '\t')) {
                        if (!skip) sb.append(nx, 1, nx.length());
                        continue;
                    }
                    // quoted-printable עם שורה מקופלת בסוף "="
                    if (!skip && qpContinues(sb)) { sb.append(nx); sb.setLength(sb.length()); continue; }
                    pending = nx;
                    break;
                }
                if (skip) continue;
                return sb.toString();
            }
        }

        private static boolean qpContinues(StringBuilder sb) {
            int len = sb.length();
            if (len == 0 || sb.charAt(len - 1) != '=') return false;
            if (!sb.toString().toUpperCase(Locale.US).contains("QUOTED-PRINTABLE")) return false;
            sb.setLength(len - 1);   // מסירים את ה-"=" של סוף השורה
            return true;
        }

        private static boolean isBinaryProp(String line) {
            int colon = line.indexOf(':');
            int semi = line.indexOf(';');
            int end = (semi >= 0 && (colon < 0 || semi < colon)) ? semi : colon;
            if (end <= 0 || end > 40) return false;
            String p = line.substring(0, end).toUpperCase(Locale.US);
            int dot = p.lastIndexOf('.');
            if (dot >= 0) p = p.substring(dot + 1);
            return p.equals("PHOTO") || p.equals("LOGO") || p.equals("SOUND") || p.equals("KEY");
        }
    }

    private static ArrayList<Entry> parseVcf(BufferedReader br) throws IOException {
        VcfLines src = new VcfLines(br);
        ArrayList<Entry> res = new ArrayList<Entry>();
        Entry e = null;
        String fn = "", n = "";
        String line;
        while ((line = src.next()) != null) {
            try {
                String t = line.trim();
                if (t.equalsIgnoreCase("BEGIN:VCARD")) { e = new Entry(); fn = ""; n = ""; continue; }
                if (t.equalsIgnoreCase("END:VCARD")) {
                    if (e != null) {
                        e.name = fn.length() > 0 ? fn : n;
                        res.add(e);
                    }
                    e = null;
                    continue;
                }
                if (e == null) continue;
                int colon = line.indexOf(':');
                if (colon < 0) continue;
                String head = line.substring(0, colon);
                String val = line.substring(colon + 1);
                String[] parts = head.split(";");
                String prop = parts[0].toUpperCase(Locale.US).trim();
                int dot = prop.lastIndexOf('.');
                if (dot >= 0) prop = prop.substring(dot + 1);
                boolean qp = false;
                String cs = "UTF-8";
                for (int i = 1; i < parts.length; i++) {
                    String p = parts[i].toUpperCase(Locale.US);
                    if (p.contains("QUOTED-PRINTABLE")) qp = true;
                    if (p.startsWith("CHARSET=")) cs = parts[i].substring(8).trim();
                }
                if (qp) val = decodeQp(val, cs);
                if (prop.equals("FN")) fn = unesc(val).trim();
                else if (prop.equals("N")) {
                    String[] f = val.split(";", -1);
                    String last = f.length > 0 ? unesc(f[0]) : "";
                    String first = f.length > 1 ? unesc(f[1]) : "";
                    String mid = f.length > 2 ? unesc(f[2]) : "";
                    n = (first + " " + mid + " " + last).replaceAll("\\s+", " ").trim();
                }
                else if (prop.equals("TEL")) {
                    String v = val.trim();
                    if (v.toLowerCase(Locale.US).startsWith("tel:")) v = v.substring(4).trim();
                    if (v.length() > 0) e.phones.add(v);
                }
                else if (prop.equals("EMAIL")) {
                    String v = val.trim();
                    if (v.toLowerCase(Locale.US).startsWith("mailto:")) v = v.substring(7).trim();
                    if (v.length() > 0) e.emails.add(v);
                }
                else if (prop.equals("ORG")) e.company = unesc(val.replace(";", " ")).trim();
                else if (prop.equals("TITLE")) e.title = unesc(val).trim();
                else if (prop.equals("NOTE")) e.note = unesc(val).trim();
            } catch (RuntimeException bad) {
                // שורה פגומה - ממשיכים הלאה
            }
        }
        return res;
    }

    private static String unesc(String s) {
        return s.replace("\\n", "\n").replace("\\N", "\n").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\");
    }

    private static String decodeQp(String s, String cs) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '=' && i + 2 < s.length() && isHex(s.charAt(i + 1)) && isHex(s.charAt(i + 2))) {
                o.write(Integer.parseInt(s.substring(i + 1, i + 3), 16));
                i += 2;
            } else if (c < 128) {
                o.write(c);
            } else {
                byte[] bb = String.valueOf(c).getBytes(Charset.forName("UTF-8"));
                o.write(bb, 0, bb.length);
            }
        }
        try { return new String(o.toByteArray(), cs); }
        catch (Exception e) { return new String(o.toByteArray(), Charset.forName("UTF-8")); }
    }

    private static boolean isHex(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    // ---------- CSV ----------
    private static ArrayList<Entry> parseCsv(String text) {
        text = text.replace("\r\n", "\n").replace('\r', '\n');
        int nl = text.indexOf('\n');
        String first = nl < 0 ? text : text.substring(0, nl);
        char delim = ',';
        int bestCount = count(first, ',');
        if (count(first, ';') > bestCount) { delim = ';'; bestCount = count(first, ';'); }
        if (count(first, '\t') > bestCount) { delim = '\t'; }

        ArrayList<ArrayList<String>> rows = splitCsv(text, delim);
        ArrayList<Entry> res = new ArrayList<Entry>();
        if (rows.size() == 0) return res;

        ArrayList<String> head = rows.get(0);
        int cName = -1, cFirst = -1, cLast = -1, cCompany = -1, cTitle = -1, cNote = -1;
        ArrayList<Integer> cPhone = new ArrayList<Integer>();
        ArrayList<Integer> cEmail = new ArrayList<Integer>();
        boolean hasHeader = false;
        for (int i = 0; i < head.size(); i++) {
            String h = head.get(i).trim().toLowerCase(Locale.US);
            if (h.length() == 0) continue;
            // עמודות "סוג" / "תווית" / שם פונטי - לא מכילות נתונים שרוצים לייבא
            boolean meta = h.endsWith("type") || h.endsWith("label") || h.contains("yomi") || h.contains("phonetic");
            if (h.equals("name") || h.equals("display name") || h.equals("full name") || h.equals("שם") || h.equals("שם מלא")) { cName = i; hasHeader = true; }
            else if (h.equals("first name") || h.equals("given name") || h.equals("firstname") || h.equals("שם פרטי")) { cFirst = i; hasHeader = true; }
            else if (h.equals("last name") || h.equals("family name") || h.equals("surname") || h.equals("lastname") || h.equals("שם משפחה")) { cLast = i; hasHeader = true; }
            else if (meta) { if (h.contains("phone") || h.contains("mail")) hasHeader = true; }
            else if (h.contains("phone") || h.contains("mobile") || h.contains("tel") || h.contains("טלפון") || h.contains("נייד") || h.contains("פלאפון") || h.contains("מספר")) { cPhone.add(i); hasHeader = true; }
            else if (h.contains("mail") || h.contains("מייל") || h.contains("דוא")) { cEmail.add(i); hasHeader = true; }
            else if (h.contains("title") || h.contains("תפקיד")) { cTitle = i; hasHeader = true; }
            else if (h.contains("company") || h.contains("organization") || h.contains("חברה") || h.contains("ארגון")) { cCompany = i; hasHeader = true; }
            else if (h.contains("note") || h.contains("הערות") || h.contains("הערה")) { cNote = i; hasHeader = true; }
        }
        int start = 1;
        if (!hasHeader) {
            // בלי כותרת: עמודה 1 = שם, 2 = טלפון, 3 = אימייל
            start = 0; cName = 0; cPhone.add(1); cEmail.add(2);
        }
        for (int r = start; r < rows.size(); r++) {
            ArrayList<String> row = rows.get(r);
            Entry e = new Entry();
            String nm = cName >= 0 ? get(row, cName) : "";
            if (nm.length() == 0) nm = (get(row, cFirst) + " " + get(row, cLast)).trim();
            e.name = nm;
            for (int c : cPhone) { String v = get(row, c); if (v.length() > 0) e.phones.add(v); }
            for (int c : cEmail) { String v = get(row, c); if (v.length() > 0) e.emails.add(v); }
            e.company = get(row, cCompany);
            e.title = get(row, cTitle);
            e.note = get(row, cNote);
            res.add(e);
        }
        return res;
    }

    private static String get(ArrayList<String> row, int i) {
        return (i >= 0 && i < row.size()) ? row.get(i).trim() : "";
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static ArrayList<ArrayList<String>> splitCsv(String text, char d) {
        ArrayList<ArrayList<String>> rows = new ArrayList<ArrayList<String>>();
        ArrayList<String> row = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (q) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') { cur.append('"'); i++; }
                    else q = false;
                } else cur.append(c);
            } else if (c == '"') q = true;
            else if (c == d) { row.add(cur.toString()); cur.setLength(0); }
            else if (c == '\n') {
                row.add(cur.toString()); cur.setLength(0);
                if (!(row.size() == 1 && row.get(0).trim().length() == 0)) rows.add(row);
                row = new ArrayList<String>();
            } else cur.append(c);
        }
        if (cur.length() > 0 || row.size() > 0) {
            row.add(cur.toString());
            if (!(row.size() == 1 && row.get(0).trim().length() == 0)) rows.add(row);
        }
        return rows;
    }

    // ---------- הוספה ל-Contacts Provider ----------

    private static void insert(Activity a, ArrayList<Entry> list, Result res) {
        HashSet<String> seen = new HashSet<String>();
        ArrayList<Entry> batch = new ArrayList<Entry>();
        for (Entry e : list) {
            if (e.name.length() == 0 && e.phones.size() == 0 && e.emails.size() == 0) continue;
            String key = e.name + "|" + (e.phones.size() > 0 ? e.phones.get(0).replaceAll("[^0-9+]", "") : "");
            if (!seen.add(key)) continue;
            batch.add(e);
            if (batch.size() >= BATCH) {
                flush(a, batch, res);
                batch = new ArrayList<Entry>();
            }
        }
        if (batch.size() > 0) flush(a, batch, res);
    }

    /** מנסה לשמור קבוצה בבת אחת; אם נכשל - שומר איש קשר אחד אחד, כדי שפריט פגום לא יפיל הכול. */
    private static void flush(Activity a, ArrayList<Entry> batch, Result res) {
        ArrayList<ContentProviderOperation> ops = new ArrayList<ContentProviderOperation>();
        for (Entry e : batch) addOps(ops, e);
        try {
            a.getContentResolver().applyBatch(ContactsContract.AUTHORITY, ops);
            res.added += batch.size();
            return;
        } catch (SecurityException se) {
            throw se;                       // אין הרשאה - אין טעם לנסות שוב
        } catch (Throwable t) {
            res.note("שמירה באנשי הקשר (קבוצה)", t);
        }
        for (Entry e : batch) {
            ArrayList<ContentProviderOperation> one = new ArrayList<ContentProviderOperation>();
            addOps(one, e);
            try {
                a.getContentResolver().applyBatch(ContactsContract.AUTHORITY, one);
                res.added++;
            } catch (SecurityException se) {
                throw se;
            } catch (Throwable t) {
                res.failed++;
                res.note("שמירת איש קשר \"" + e.name + "\"", t);
            }
        }
    }

    private static void addOps(ArrayList<ContentProviderOperation> ops, Entry e) {
        int idx = ops.size();
        ops.add(ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null).build());
        if (e.name.length() > 0) {
            ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, idx)
                    .withValue(ContactsContract.Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE)
                    .withValue(StructuredName.DISPLAY_NAME, e.name).build());
        }
        for (String p : e.phones) {
            ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, idx)
                    .withValue(ContactsContract.Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE)
                    .withValue(Phone.NUMBER, p).withValue(Phone.TYPE, Phone.TYPE_MOBILE).build());
        }
        for (String m : e.emails) {
            ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, idx)
                    .withValue(ContactsContract.Data.MIMETYPE, Email.CONTENT_ITEM_TYPE)
                    .withValue(Email.ADDRESS, m).withValue(Email.TYPE, Email.TYPE_HOME).build());
        }
        if (e.company.length() > 0 || e.title.length() > 0) {
            ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, idx)
                    .withValue(ContactsContract.Data.MIMETYPE, Organization.CONTENT_ITEM_TYPE)
                    .withValue(Organization.COMPANY, e.company)
                    .withValue(Organization.TITLE, e.title).build());
        }
        if (e.note.length() > 0) {
            ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, idx)
                    .withValue(ContactsContract.Data.MIMETYPE, Note.CONTENT_ITEM_TYPE)
                    .withValue(Note.NOTE, e.note).build());
        }
    }
}