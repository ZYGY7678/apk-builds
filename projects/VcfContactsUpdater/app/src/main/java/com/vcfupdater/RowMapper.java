package com.vcfupdater;

import android.content.ContentValues;
import android.provider.ContactsContract.CommonDataKinds.Email;
import android.provider.ContactsContract.CommonDataKinds.Event;
import android.provider.ContactsContract.CommonDataKinds.Im;
import android.provider.ContactsContract.CommonDataKinds.Nickname;
import android.provider.ContactsContract.CommonDataKinds.Note;
import android.provider.ContactsContract.CommonDataKinds.Organization;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.CommonDataKinds.Photo;
import android.provider.ContactsContract.CommonDataKinds.StructuredName;
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal;
import android.provider.ContactsContract.CommonDataKinds.Website;
import android.provider.ContactsContract.Data;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Converts a parsed vCard into Data rows. Each mimetype present in the result REPLACES the old rows. */
final class RowMapper {

    private RowMapper() {
    }

    private static final class TL {
        int type;
        String label;
    }

    static List<ContentValues> rows(VCardParser.Card c) {
        List<ContentValues> r = new ArrayList<ContentValues>();
        Set<String> produced = new HashSet<String>();

        // ---- name
        if (c.hasNameParts() || c.fn.length() > 0) {
            ContentValues v = new ContentValues();
            v.put(Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE);
            if (c.hasNameParts()) {
                put(v, StructuredName.GIVEN_NAME, c.given);
                put(v, StructuredName.FAMILY_NAME, c.family);
                put(v, StructuredName.MIDDLE_NAME, c.middle);
                put(v, StructuredName.PREFIX, c.prefix);
                put(v, StructuredName.SUFFIX, c.suffix);
            } else {
                put(v, StructuredName.DISPLAY_NAME, c.fn);
            }
            put(v, StructuredName.PHONETIC_GIVEN_NAME, c.phGiven);
            put(v, StructuredName.PHONETIC_MIDDLE_NAME, c.phMiddle);
            put(v, StructuredName.PHONETIC_FAMILY_NAME, c.phFamily);
            r.add(v);
        }

        // ---- phones
        Set<String> seen = new HashSet<String>();
        boolean prim = false;
        for (VCardParser.Item it : c.phones) {
            String num = it.value.trim();
            if (num.length() == 0 || !seen.add(num.replaceAll("[\\s\\-().]", ""))) continue;
            TL tl = phoneType(it);
            ContentValues v = new ContentValues();
            v.put(Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE);
            v.put(Phone.NUMBER, num);
            v.put(Phone.TYPE, tl.type);
            if (tl.label != null) v.put(Phone.LABEL, tl.label);
            if (it.primary && !prim) {
                v.put(Data.IS_PRIMARY, 1);
                prim = true;
            }
            r.add(v);
        }

        // ---- emails
        seen.clear();
        prim = false;
        for (VCardParser.Item it : c.emails) {
            String a = it.value.trim();
            if (a.length() == 0 || !seen.add(a.toLowerCase(Locale.ROOT))) continue;
            TL tl = simpleType(it, Email.TYPE_HOME, Email.TYPE_WORK, Email.TYPE_MOBILE, Email.TYPE_OTHER, Email.TYPE_CUSTOM);
            ContentValues v = new ContentValues();
            v.put(Data.MIMETYPE, Email.CONTENT_ITEM_TYPE);
            v.put(Email.ADDRESS, a);
            v.put(Email.TYPE, tl.type);
            if (tl.label != null) v.put(Email.LABEL, tl.label);
            if (it.primary && !prim) {
                v.put(Data.IS_PRIMARY, 1);
                prim = true;
            }
            r.add(v);
        }

        // ---- websites
        seen.clear();
        for (VCardParser.Item it : c.urls) {
            String u = it.value.trim();
            if (u.length() == 0 || !seen.add(u.toLowerCase(Locale.ROOT))) continue;
            Set<String> t = tokens(it);
            ContentValues v = new ContentValues();
            v.put(Data.MIMETYPE, Website.CONTENT_ITEM_TYPE);
            v.put(Website.URL, u);
            v.put(Website.TYPE, t.contains("WORK") ? Website.TYPE_WORK
                    : t.contains("HOME") ? Website.TYPE_HOME : Website.TYPE_HOMEPAGE);
            r.add(v);
        }

        // ---- addresses
        for (VCardParser.Addr a : c.addrs) {
            TL tl = simpleType(a, StructuredPostal.TYPE_HOME, StructuredPostal.TYPE_WORK, -1,
                    StructuredPostal.TYPE_OTHER, StructuredPostal.TYPE_CUSTOM);
            ContentValues v = new ContentValues();
            v.put(Data.MIMETYPE, StructuredPostal.CONTENT_ITEM_TYPE);
            put(v, StructuredPostal.POBOX, a.pobox);
            String street = (a.ext.length() > 0 && a.street.length() > 0) ? a.ext + " " + a.street
                    : (a.street.length() > 0 ? a.street : a.ext);
            put(v, StructuredPostal.STREET, street);
            put(v, StructuredPostal.CITY, a.city);
            put(v, StructuredPostal.REGION, a.region);
            put(v, StructuredPostal.POSTCODE, a.postcode);
            put(v, StructuredPostal.COUNTRY, a.country);
            v.put(StructuredPostal.TYPE, tl.type);
            if (tl.label != null) v.put(StructuredPostal.LABEL, tl.label);
            r.add(v);
        }

        // ---- organizations
        for (VCardParser.Org o : c.orgs) {
            ContentValues v = new ContentValues();
            v.put(Data.MIMETYPE, Organization.CONTENT_ITEM_TYPE);
            put(v, Organization.COMPANY, o.company);
            put(v, Organization.DEPARTMENT, o.dept);
            put(v, Organization.TITLE, o.title);
            v.put(Organization.TYPE, Organization.TYPE_WORK);
            r.add(v);
        }

        // ---- note
        if (c.note != null && c.note.trim().length() > 0) {
            ContentValues v = new ContentValues();
            v.put(Data.MIMETYPE, Note.CONTENT_ITEM_TYPE);
            v.put(Note.NOTE, c.note);
            r.add(v);
        }

        // ---- nicknames
        for (String n : c.nicknames) {
            ContentValues v = new ContentValues();
            v.put(Data.MIMETYPE, Nickname.CONTENT_ITEM_TYPE);
            v.put(Nickname.NAME, n);
            v.put(Nickname.TYPE, Nickname.TYPE_DEFAULT);
            r.add(v);
        }

        // ---- events
        if (c.birthday != null) r.add(event(c.birthday, Event.TYPE_BIRTHDAY));
        if (c.anniversary != null) r.add(event(c.anniversary, Event.TYPE_ANNIVERSARY));

        // ---- instant messaging
        for (VCardParser.Item it : c.ims) {
            ContentValues v = new ContentValues();
            v.put(Data.MIMETYPE, Im.CONTENT_ITEM_TYPE);
            v.put(Im.DATA, it.value);
            v.put(Im.TYPE, Im.TYPE_OTHER);
            int proto = imProtocol(it.proto);
            v.put(Im.PROTOCOL, proto);
            if (proto == Im.PROTOCOL_CUSTOM) v.put(Im.CUSTOM_PROTOCOL, it.proto);
            r.add(v);
        }

        // ---- photo
        if (c.photo != null && c.photo.length > 0) {
            ContentValues v = new ContentValues();
            v.put(Data.MIMETYPE, Photo.CONTENT_ITEM_TYPE);
            v.put(Photo.PHOTO, c.photo);
            r.add(v);
        }

        // ---- generic rows exported by Android itself (X-ANDROID-CUSTOM)
        for (ContentValues v : r) produced.add(v.getAsString(Data.MIMETYPE));
        Set<String> customMimes = new HashSet<String>();
        for (String[] cu : c.custom) {
            String mime = cu[0].trim();
            if (!mime.startsWith("vnd.") || produced.contains(mime) || isBlockedMime(mime)) continue;
            ContentValues v = new ContentValues();
            v.put(Data.MIMETYPE, mime);
            boolean any = false;
            for (int i = 1; i < cu.length && i <= 15; i++) {
                if (cu[i].length() > 0) {
                    v.put("data" + i, cu[i]);
                    any = true;
                }
            }
            if (any) {
                r.add(v);
                customMimes.add(mime);
            }
        }
        return r;
    }

    /** Key identifying which existing rows a new row replaces: mimetype, or mimetype|type for events. */
    static Set<String> replaceKeys(List<ContentValues> rows) {
        Set<String> keys = new LinkedHashSet<String>();
        for (ContentValues v : rows) {
            String mime = v.getAsString(Data.MIMETYPE);
            if (Event.CONTENT_ITEM_TYPE.equals(mime)) keys.add(mime + "|" + v.getAsInteger(Event.TYPE));
            else keys.add(mime);
        }
        return keys;
    }

    // ------------------------------------------------------------------ helpers

    private static boolean isBlockedMime(String m) {
        return m.equals("vnd.android.cursor.item/group_membership")
                || m.equals("vnd.android.cursor.item/identity")
                || m.equals("vnd.android.cursor.item/photo")
                || m.equals(StructuredName.CONTENT_ITEM_TYPE)
                || m.equals(Phone.CONTENT_ITEM_TYPE)
                || m.equals(Email.CONTENT_ITEM_TYPE)
                || m.equals(StructuredPostal.CONTENT_ITEM_TYPE)
                || m.equals(Organization.CONTENT_ITEM_TYPE)
                || m.equals(Note.CONTENT_ITEM_TYPE)
                || m.equals(Website.CONTENT_ITEM_TYPE)
                || m.equals(Im.CONTENT_ITEM_TYPE);
    }

    private static ContentValues event(String date, int type) {
        ContentValues v = new ContentValues();
        v.put(Data.MIMETYPE, Event.CONTENT_ITEM_TYPE);
        v.put(Event.START_DATE, date);
        v.put(Event.TYPE, type);
        return v;
    }

    private static void put(ContentValues v, String key, String val) {
        if (val != null && val.length() > 0) v.put(key, val);
    }

    private static Set<String> tokens(VCardParser.Item it) {
        Set<String> t = new HashSet<String>(it.types);
        if (it.label != null) t.add(it.label.toUpperCase(Locale.ROOT).replace(" ", ""));
        return t;
    }

    private static String customLabel(VCardParser.Item it) {
        String l = it.label != null ? it.label : it.customType;
        if (l == null) return null;
        l = l.trim();
        return (l.length() == 0 || l.equalsIgnoreCase("other")) ? null : l;
    }

    private static TL simpleType(VCardParser.Item it, int home, int work, int mobile, int other, int custom) {
        Set<String> t = tokens(it);
        TL r = new TL();
        if (t.contains("WORK")) r.type = work;
        else if (t.contains("HOME")) r.type = home;
        else if (mobile >= 0 && (t.contains("CELL") || t.contains("MOBILE"))) r.type = mobile;
        else {
            String l = customLabel(it);
            if (l != null) {
                r.type = custom;
                r.label = l;
            } else {
                r.type = other;
            }
        }
        return r;
    }

    private static TL phoneType(VCardParser.Item it) {
        Set<String> t = tokens(it);
        TL r = new TL();
        boolean work = t.contains("WORK"), home = t.contains("HOME");
        boolean cell = t.contains("CELL") || t.contains("MOBILE") || t.contains("IPHONE") || t.contains("PCS");
        if (t.contains("FAX") || t.contains("HOMEFAX") || t.contains("WORKFAX")) {
            r.type = (work || t.contains("WORKFAX")) ? Phone.TYPE_FAX_WORK
                    : (home || t.contains("HOMEFAX")) ? Phone.TYPE_FAX_HOME : Phone.TYPE_OTHER_FAX;
        } else if (t.contains("PAGER")) {
            r.type = work ? Phone.TYPE_WORK_PAGER : Phone.TYPE_PAGER;
        } else if (cell) {
            r.type = work ? Phone.TYPE_WORK_MOBILE : Phone.TYPE_MOBILE;
        } else if (t.contains("CAR")) {
            r.type = Phone.TYPE_CAR;
        } else if (t.contains("ISDN")) {
            r.type = Phone.TYPE_ISDN;
        } else if (t.contains("MAIN")) {
            r.type = Phone.TYPE_MAIN;
        } else if (work) {
            r.type = Phone.TYPE_WORK;
        } else if (home) {
            r.type = Phone.TYPE_HOME;
        } else {
            String l = customLabel(it);
            if (l != null) {
                r.type = Phone.TYPE_CUSTOM;
                r.label = l;
            } else {
                r.type = Phone.TYPE_OTHER;
            }
        }
        return r;
    }

    private static int imProtocol(String p) {
        if (p == null) return Im.PROTOCOL_CUSTOM;
        if (p.equals("AIM")) return Im.PROTOCOL_AIM;
        if (p.equals("MSN")) return Im.PROTOCOL_MSN;
        if (p.equals("YAHOO")) return Im.PROTOCOL_YAHOO;
        if (p.equals("SKYPE")) return Im.PROTOCOL_SKYPE;
        if (p.equals("QQ")) return Im.PROTOCOL_QQ;
        if (p.equals("GOOGLE_TALK")) return Im.PROTOCOL_GOOGLE_TALK;
        if (p.equals("ICQ")) return Im.PROTOCOL_ICQ;
        if (p.equals("JABBER")) return Im.PROTOCOL_JABBER;
        return Im.PROTOCOL_CUSTOM;
    }
}
