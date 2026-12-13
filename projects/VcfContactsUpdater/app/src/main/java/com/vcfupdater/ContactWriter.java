package com.vcfupdater;

import android.content.ContentProviderOperation;
import android.content.ContentProviderResult;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.OperationApplicationException;
import android.database.Cursor;
import android.os.RemoteException;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Email;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.CommonDataKinds.StructuredName;
import android.provider.ContactsContract.Data;
import android.provider.ContactsContract.RawContacts;
import android.telephony.PhoneNumberUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Matches each vCard against the contacts already on the device (phone number, then e-mail,
 * then exact name) and updates the match in place; contacts with no match are created.
 * "Update" = for every kind of data the vCard contains, the old rows of that kind are replaced.
 * Kinds the vCard does not contain are left untouched.
 */
final class ContactWriter {

    static final class Stats {
        int added, updated, skipped, failed, deleted;
        final List<String> errors = new ArrayList<String>();
    }

    private static final class PhoneEntry {
        final long raw;
        final String num;

        PhoneEntry(long raw, String num) {
            this.raw = raw;
            this.num = num;
        }
    }

    /** Raw contacts owned by messaging apps / SIM are not ours to edit. */
    private static final Set<String> READ_ONLY_ACCOUNTS = new HashSet<String>();
    static {
        String[] a = {"com.whatsapp", "org.telegram.messenger", "com.viber.voip", "com.facebook.auth.login",
                "com.facebook.messenger", "com.skype.raider", "com.skype.contacts.sync", "org.thoughtcrime.securesms",
                "com.google.android.apps.tachyon", "com.imo.android.imoim", "jp.naver.line.android",
                "com.tencent.mm.account", "com.twitter.android.auth.login", "com.linkedin.android",
                "com.snapchat.android", "com.instagram.android"};
        for (String s : a) READ_ONLY_ACCOUNTS.add(s);
    }

    private final ContentResolver cr;
    private final Map<Long, Long> rawToContact = new HashMap<Long, Long>();
    private final Map<String, List<PhoneEntry>> phones = new HashMap<String, List<PhoneEntry>>();
    private final Map<String, Long> emails = new HashMap<String, Long>();
    private final Map<String, Long> names = new HashMap<String, Long>();
    private final Set<Long> touchedContacts = new HashSet<Long>();

    ContactWriter(ContentResolver cr) {
        this.cr = cr;
    }

    // ------------------------------------------------------------------ index

    private static boolean isWritable(String accountType) {
        if (accountType == null) return true;
        String t = accountType.toLowerCase(Locale.ROOT);
        if (READ_ONLY_ACCOUNTS.contains(t)) return false;
        return !(t.contains("sim") && t.contains("contact"));
    }

    void loadIndex() {
        Cursor c = cr.query(RawContacts.CONTENT_URI,
                new String[]{RawContacts._ID, RawContacts.CONTACT_ID, RawContacts.ACCOUNT_TYPE},
                RawContacts.DELETED + "=0", null, null);
        if (c == null) throw new IllegalStateException("Contacts provider unavailable");
        try {
            while (c.moveToNext()) {
                if (isWritable(c.getString(2))) rawToContact.put(c.getLong(0), c.getLong(1));
            }
        } finally {
            c.close();
        }

        c = cr.query(Data.CONTENT_URI,
                new String[]{Data.RAW_CONTACT_ID, Data.MIMETYPE, Data.DATA1},
                Data.MIMETYPE + " IN (?,?,?)",
                new String[]{Phone.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE, StructuredName.CONTENT_ITEM_TYPE},
                null);
        if (c == null) throw new IllegalStateException("Contacts provider unavailable");
        try {
            while (c.moveToNext()) {
                long raw = c.getLong(0);
                if (!rawToContact.containsKey(raw)) continue;
                String mime = c.getString(1), d = c.getString(2);
                if (d == null || d.length() == 0) continue;
                if (Phone.CONTENT_ITEM_TYPE.equals(mime)) addPhone(raw, d);
                else if (Email.CONTENT_ITEM_TYPE.equals(mime)) addEmail(raw, d);
                else addName(raw, d);
            }
        } finally {
            c.close();
        }
    }

    int indexedRawContacts() {
        return rawToContact.size();
    }

    private static String digits(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') sb.append(ch);
        }
        return sb.toString();
    }

    private static String phoneKey(String num) {
        String d = digits(num);
        if (d.length() < 5) return null;
        return d.length() > 7 ? d.substring(d.length() - 7) : d;
    }

    /** Canonical form that equates +972501234567 / 0501234567 / 972-50-123-4567. */
    private static String canon(String num) {
        String d = digits(num);
        if (d.startsWith("00")) d = d.substring(2);
        if (d.startsWith("972") && d.length() > 9) {
            String rest = d.substring(3);
            while (rest.startsWith("0")) rest = rest.substring(1);
            d = "0" + rest;
        }
        return d;
    }

    private static boolean samePhone(String a, String b) {
        if (canon(a).equals(canon(b))) return true;
        try {
            return PhoneNumberUtils.compare(a, b);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String normName(String s) {
        return s.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private void addPhone(long raw, String num) {
        String k = phoneKey(num);
        if (k == null) return;
        List<PhoneEntry> l = phones.get(k);
        if (l == null) {
            l = new ArrayList<PhoneEntry>(2);
            phones.put(k, l);
        }
        l.add(new PhoneEntry(raw, num));
    }

    private void addEmail(long raw, String a) {
        String k = a.trim().toLowerCase(Locale.ROOT);
        if (k.length() > 0 && !emails.containsKey(k)) emails.put(k, raw);
    }

    private void addName(long raw, String n) {
        String k = normName(n);
        if (k.length() > 0 && !names.containsKey(k)) names.put(k, raw);
    }

    private void indexCard(long raw, VCardParser.Card c) {
        for (VCardParser.Item p : c.phones) addPhone(raw, p.value);
        for (VCardParser.Item e : c.emails) addEmail(raw, e.value);
        for (String n : nameCandidates(c)) addName(raw, n);
    }

    private static List<String> nameCandidates(VCardParser.Card c) {
        Set<String> s = new LinkedHashSet<String>();
        if (c.fn.length() > 0) s.add(normName(c.fn));
        if (c.given.length() > 0 || c.family.length() > 0) {
            s.add(normName(c.given + " " + c.family));
            s.add(normName(c.family + " " + c.given));
            if (c.middle.length() > 0) s.add(normName(c.given + " " + c.middle + " " + c.family));
        }
        s.remove("");
        return new ArrayList<String>(s);
    }

    private long find(VCardParser.Card c) {
        for (VCardParser.Item p : c.phones) {
            String k = phoneKey(p.value);
            if (k == null) continue;
            List<PhoneEntry> l = phones.get(k);
            if (l == null) continue;
            for (PhoneEntry e : l) {
                if (samePhone(e.num, p.value)) return e.raw;
            }
        }
        for (VCardParser.Item e : c.emails) {
            Long r = emails.get(e.value.trim().toLowerCase(Locale.ROOT));
            if (r != null) return r;
        }
        for (String n : nameCandidates(c)) {
            Long r = names.get(n);
            if (r != null) return r;
        }
        return -1;
    }

    // ------------------------------------------------------------------ write

    /** Applies one card. Returns true if it was an update, false if a new contact was created. */
    void apply(VCardParser.Card card, Stats st) throws RemoteException, OperationApplicationException {
        List<ContentValues> rows = RowMapper.rows(card);
        if (rows.isEmpty()) {
            st.skipped++;
            return;
        }
        long raw = find(card);
        ArrayList<ContentProviderOperation> ops = new ArrayList<ContentProviderOperation>();
        if (raw < 0) {
            ops.add(ContentProviderOperation.newInsert(RawContacts.CONTENT_URI)
                    .withValue(RawContacts.ACCOUNT_TYPE, null)
                    .withValue(RawContacts.ACCOUNT_NAME, null)
                    .build());
            for (ContentValues v : rows) {
                ops.add(ContentProviderOperation.newInsert(Data.CONTENT_URI)
                        .withValueBackReference(Data.RAW_CONTACT_ID, 0)
                        .withValues(v)
                        .build());
            }
        } else {
            for (String key : RowMapper.replaceKeys(rows)) {
                int bar = key.indexOf('|');
                ContentProviderOperation.Builder b = ContentProviderOperation.newDelete(Data.CONTENT_URI);
                if (bar < 0) {
                    b.withSelection(Data.RAW_CONTACT_ID + "=? AND " + Data.MIMETYPE + "=?",
                            new String[]{String.valueOf(raw), key});
                } else {
                    b.withSelection(Data.RAW_CONTACT_ID + "=? AND " + Data.MIMETYPE + "=? AND " + Data.DATA2 + "=?",
                            new String[]{String.valueOf(raw), key.substring(0, bar), key.substring(bar + 1)});
                }
                ops.add(b.build());
            }
            for (ContentValues v : rows) {
                ops.add(ContentProviderOperation.newInsert(Data.CONTENT_URI)
                        .withValue(Data.RAW_CONTACT_ID, raw)
                        .withValues(v)
                        .build());
            }
        }
        ContentProviderResult[] res = cr.applyBatch(ContactsContract.AUTHORITY, ops);
        if (raw < 0) {
            long newRaw = ContentUris.parseId(res[0].uri);
            indexCard(newRaw, card);
            st.added++;
        } else {
            Long contact = rawToContact.get(raw);
            if (contact != null) touchedContacts.add(contact);
            indexCard(raw, card);
            st.updated++;
        }
    }

    // ------------------------------------------------------------------ mirror mode

    /** Raw contacts whose person was not matched by any card in the file. */
    List<Long> mirrorCandidates() {
        List<Long> out = new ArrayList<Long>();
        for (Map.Entry<Long, Long> e : rawToContact.entrySet()) {
            if (!touchedContacts.contains(e.getValue())) out.add(e.getKey());
        }
        return out;
    }

    int deleteRaws(List<Long> ids, Stats st) {
        int done = 0;
        for (int i = 0; i < ids.size(); i += 100) {
            ArrayList<ContentProviderOperation> ops = new ArrayList<ContentProviderOperation>();
            int end = Math.min(ids.size(), i + 100);
            for (int j = i; j < end; j++) {
                ops.add(ContentProviderOperation.newDelete(
                        ContentUris.withAppendedId(RawContacts.CONTENT_URI, ids.get(j))).build());
            }
            try {
                cr.applyBatch(ContactsContract.AUTHORITY, ops);
                done += ops.size();
            } catch (Exception e) {
                st.errors.add("מחיקה: " + e.getMessage());
            }
        }
        st.deleted += done;
        return done;
    }
}
