package com.simple.contacts;

import android.content.ContentProvider;
import android.content.ContentProviderOperation;
import android.content.ContentProviderResult;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.OperationApplicationException;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteQueryBuilder;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Private contacts store that lives inside this app (SQLite database in the app's own
 * data directory). It mimics the small part of ContactsContract that the app uses, so the
 * app no longer reads from / writes to the device's system contacts.
 *
 * One contact == one raw contact (contact _id == raw contact _id).
 */
public class LocalContactsProvider extends ContentProvider {
    private static final String MIME_PHONE = "vnd.android.cursor.item/phone_v2";
    private static final String MIME_NAME = "vnd.android.cursor.item/name";
    private static final String MIME_ORG = "vnd.android.cursor.item/organization";

    private static final int CONTACTS = 1;
    private static final int CONTACT_ID = 2;
    private static final int CONTACT_FILTER = 3;
    private static final int RAW = 4;
    private static final int RAW_ID = 5;
    private static final int RAW_PHOTO = 6;
    private static final int DATA = 7;
    private static final int DATA_ID = 8;
    private static final int PHONES = 9;
    private static final int PHONE_LOOKUP = 10;
    private static final int PHOTO = 11;

    private static final UriMatcher MATCHER = new UriMatcher(UriMatcher.NO_MATCH);

    static {
        String a = LocalContacts.AUTHORITY;
        MATCHER.addURI(a, "contacts", CONTACTS);
        MATCHER.addURI(a, "contacts/#", CONTACT_ID);
        MATCHER.addURI(a, "contacts/filter/*", CONTACT_FILTER);
        MATCHER.addURI(a, "raw_contacts", RAW);
        MATCHER.addURI(a, "raw_contacts/#", RAW_ID);
        MATCHER.addURI(a, "raw_contacts/#/display_photo", RAW_PHOTO);
        MATCHER.addURI(a, "data", DATA);
        MATCHER.addURI(a, "data/phones", PHONES);
        MATCHER.addURI(a, "data/#", DATA_ID);
        MATCHER.addURI(a, "phone_lookup/*", PHONE_LOOKUP);
        MATCHER.addURI(a, "photos/#", PHOTO);
    }

    private static final String[] DATA_COLS = {
        "data1", "data2", "data3", "data4", "data5", "data6", "data7", "data8",
        "data9", "data10", "data11", "data12", "data13", "data14", "data15"
    };

    private DbHelper helper;
    private final ThreadLocal<Boolean> inBatch = new ThreadLocal<Boolean>();

    private static final class DbHelper extends SQLiteOpenHelper {
        DbHelper(Context c) {
            super(c, "local_contacts.db", null, 1);
        }

        @Override
        public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE raw_t (_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " account_type TEXT, account_name TEXT, deleted INTEGER NOT NULL DEFAULT 0,"
                + " display_name TEXT, photo_uri TEXT, photo_thumb_uri TEXT)");
            StringBuilder cols = new StringBuilder();
            for (int i = 0; i < DATA_COLS.length; i++) {
                String n = DATA_COLS[i];
                String type = "data2".equals(n) ? " INTEGER" : (i == 14 ? " BLOB" : " TEXT");
                cols.append(", ").append(n).append(type);
            }
            db.execSQL("CREATE TABLE data_t (_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " raw_contact_id INTEGER NOT NULL, mimetype TEXT,"
                + " is_primary INTEGER NOT NULL DEFAULT 0, is_super_primary INTEGER NOT NULL DEFAULT 0,"
                + " norm TEXT" + cols + ")");
            db.execSQL("CREATE INDEX data_raw_idx ON data_t (raw_contact_id)");
            db.execSQL("CREATE INDEX data_norm_idx ON data_t (norm)");
            db.execSQL("CREATE VIEW v_raw AS SELECT _id, _id AS contact_id, account_type,"
                + " account_name, deleted, display_name, photo_uri, photo_thumb_uri FROM raw_t");
            db.execSQL("CREATE VIEW v_contacts AS SELECT _id, display_name, photo_uri,"
                + " photo_thumb_uri, 0 AS starred, 0 AS times_contacted,"
                + " (SELECT COUNT(*) FROM data_t d WHERE d.raw_contact_id = raw_t._id AND d.mimetype = '"
                + MIME_PHONE + "') AS has_phone_number FROM raw_t WHERE deleted = 0");
            StringBuilder dc = new StringBuilder();
            for (int i = 0; i < DATA_COLS.length; i++) {
                dc.append(", d.").append(DATA_COLS[i]).append(" AS ").append(DATA_COLS[i]);
            }
            db.execSQL("CREATE VIEW v_data AS SELECT d._id AS _id, d.raw_contact_id AS raw_contact_id,"
                + " d.raw_contact_id AS contact_id, d.mimetype AS mimetype,"
                + " d.is_primary AS is_primary, d.is_super_primary AS is_super_primary, d.norm AS norm"
                + dc + ", r.display_name AS display_name, r.photo_uri AS photo_uri,"
                + " r.photo_thumb_uri AS photo_thumb_uri, r.deleted AS deleted"
                + " FROM data_t d JOIN raw_t r ON r._id = d.raw_contact_id WHERE r.deleted = 0");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        }
    }

    @Override
    public boolean onCreate() {
        helper = new DbHelper(getContext());
        return true;
    }

    @Override
    public String getType(Uri uri) {
        switch (MATCHER.match(uri)) {
            case CONTACT_ID:
                return "vnd.android.cursor.item/contact";
            case CONTACTS:
            case CONTACT_FILTER:
                return "vnd.android.cursor.dir/contact";
            default:
                return null;
        }
    }

    // ---------------------------------------------------------------- helpers

    private void changed() {
        if (Boolean.TRUE.equals(inBatch.get())) {
            return;
        }
        getContext().getContentResolver().notifyChange(LocalContacts.BASE, null);
    }

    static String digits(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                b.append(c);
            }
        }
        return b.toString();
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static boolean nonEmpty(String s) {
        return s != null && s.trim().length() > 0;
    }

    private static String and(String sel, String extra) {
        if (sel == null || sel.length() == 0) {
            return extra;
        }
        return "(" + sel + ") AND (" + extra + ")";
    }

    private static String[] args(String[] base, String... more) {
        int n = (base == null ? 0 : base.length);
        String[] out = new String[n + more.length];
        if (n > 0) {
            System.arraycopy(base, 0, out, 0, n);
        }
        System.arraycopy(more, 0, out, n, more.length);
        return out;
    }

    private ContentValues filter(ContentValues in, String[] allowed) {
        ContentValues out = new ContentValues();
        if (in == null) {
            return out;
        }
        for (int i = 0; i < allowed.length; i++) {
            String k = allowed[i];
            if (in.containsKey(k)) {
                Object v = in.get(k);
                if (v == null) {
                    out.putNull(k);
                } else if (v instanceof Integer || v instanceof Long || v instanceof Short || v instanceof Byte) {
                    out.put(k, ((Number) v).longValue());
                } else if (v instanceof byte[]) {
                    out.put(k, (byte[]) v);
                } else {
                    out.put(k, String.valueOf(v));
                }
            }
        }
        return out;
    }

    private static final String[] DATA_ALLOWED = {
        "raw_contact_id", "mimetype", "is_primary", "is_super_primary",
        "data1", "data2", "data3", "data4", "data5", "data6", "data7", "data8",
        "data9", "data10", "data11", "data12", "data13", "data14", "data15"
    };

    private File photoFile(long rawId) {
        File dir = new File(getContext().getFilesDir(), "photos");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return new File(dir, rawId + ".jpg");
    }

    /** Recomputes the display name of a contact from its data rows. */
    private void refreshDisplayName(SQLiteDatabase db, long rawId) {
        String name = null;
        Cursor c = db.query("data_t", new String[] {"mimetype", "data1", "data2", "data3", "data5"},
            "raw_contact_id=?", new String[] {String.valueOf(rawId)}, null, null, "_id ASC");
        String org = null;
        String phone = null;
        try {
            while (c.moveToNext()) {
                String mime = c.getString(0);
                if (MIME_NAME.equals(mime) && name == null) {
                    String full = c.getString(1);
                    if (nonEmpty(full)) {
                        name = full.trim();
                    } else {
                        StringBuilder b = new StringBuilder();
                        String[] parts = {c.getString(2), c.getString(4), c.getString(3)};
                        for (int i = 0; i < parts.length; i++) {
                            if (nonEmpty(parts[i])) {
                                if (b.length() > 0) {
                                    b.append(' ');
                                }
                                b.append(parts[i].trim());
                            }
                        }
                        if (b.length() > 0) {
                            name = b.toString();
                        }
                    }
                } else if (MIME_ORG.equals(mime) && org == null && nonEmpty(c.getString(1))) {
                    org = c.getString(1).trim();
                } else if (MIME_PHONE.equals(mime) && phone == null && nonEmpty(c.getString(1))) {
                    phone = c.getString(1).trim();
                }
            }
        } finally {
            c.close();
        }
        if (name == null) {
            name = org != null ? org : phone;
        }
        ContentValues v = new ContentValues();
        if (name == null) {
            v.putNull("display_name");
        } else {
            v.put("display_name", name);
        }
        db.update("raw_t", v, "_id=?", new String[] {String.valueOf(rawId)});
    }

    private void deleteRaw(SQLiteDatabase db, long rawId) {
        db.delete("data_t", "raw_contact_id=?", new String[] {String.valueOf(rawId)});
        db.delete("raw_t", "_id=?", new String[] {String.valueOf(rawId)});
        File f = photoFile(rawId);
        if (f.exists()) {
            f.delete();
        }
    }

    // ------------------------------------------------------------------ query

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs,
                        String sortOrder) {
        SQLiteDatabase db = helper.getReadableDatabase();
        SQLiteQueryBuilder qb = new SQLiteQueryBuilder();
        String sel = selection;
        String[] a = selectionArgs;
        String group = null;
        switch (MATCHER.match(uri)) {
            case CONTACTS:
                qb.setTables("v_contacts");
                break;
            case CONTACT_ID:
                qb.setTables("v_contacts");
                sel = and(sel, "_id=?");
                a = args(a, uri.getLastPathSegment());
                break;
            case CONTACT_FILTER: {
                qb.setTables("v_contacts");
                String text = uri.getLastPathSegment();
                if (text == null) {
                    text = "";
                }
                String d = digits(text);
                if (d.length() > 0) {
                    sel = and(sel, "display_name LIKE ? OR _id IN (SELECT raw_contact_id FROM data_t"
                        + " WHERE mimetype=? AND norm LIKE ?)");
                    a = args(a, "%" + text + "%", MIME_PHONE, "%" + d + "%");
                } else {
                    sel = and(sel, "display_name LIKE ?");
                    a = args(a, "%" + text + "%");
                }
                break;
            }
            case RAW:
                qb.setTables("v_raw");
                break;
            case RAW_ID:
                qb.setTables("v_raw");
                sel = and(sel, "_id=?");
                a = args(a, uri.getLastPathSegment());
                break;
            case DATA:
                qb.setTables("v_data");
                break;
            case DATA_ID:
                qb.setTables("v_data");
                sel = and(sel, "_id=?");
                a = args(a, uri.getLastPathSegment());
                break;
            case PHONES:
                qb.setTables("v_data");
                sel = and(sel, "mimetype=?");
                a = args(a, MIME_PHONE);
                break;
            case PHONE_LOOKUP: {
                qb.setTables("v_data");
                String n = digits(uri.getLastPathSegment());
                if (n.length() == 0) {
                    sel = "0=1";
                    a = null;
                } else {
                    sel = and(sel, "mimetype=? AND norm IS NOT NULL AND norm<>'' AND (norm=? OR"
                        + " (length(norm)>=9 AND length(?)>=9 AND substr(norm,-9)=substr(?,-9)))");
                    a = args(a, MIME_PHONE, n, n, n);
                }
                HashMap<String, String> map = new HashMap<String, String>();
                map.put("_id", "raw_contact_id");
                map.put("contact_id", "raw_contact_id");
                map.put("display_name", "display_name");
                map.put("photo_uri", "photo_uri");
                map.put("photo_thumb_uri", "photo_thumb_uri");
                map.put("number", "data1");
                if (projection == null) {
                    projection = new String[] {"_id", "display_name", "photo_uri", "photo_thumb_uri", "number"};
                }
                qb.setProjectionMap(map);
                group = "raw_contact_id";
                break;
            }
            default:
                throw new IllegalArgumentException("Unknown URI " + uri);
        }
        Cursor c = qb.query(db, projection, sel, a, group, null, sortOrder);
        if (c != null) {
            c.setNotificationUri(getContext().getContentResolver(), LocalContacts.BASE);
        }
        return c;
    }

    // ----------------------------------------------------------------- insert

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        SQLiteDatabase db = helper.getWritableDatabase();
        switch (MATCHER.match(uri)) {
            case RAW: {
                ContentValues v = filter(values, new String[] {"account_type", "account_name"});
                v.put("deleted", 0);
                long id = db.insert("raw_t", "account_type", v);
                if (id < 0) {
                    return null;
                }
                changed();
                return ContentUris.withAppendedId(LocalContacts.RAW_CONTACTS_URI, id);
            }
            case DATA: {
                ContentValues v = filter(values, DATA_ALLOWED);
                Long raw = v.getAsLong("raw_contact_id");
                if (raw == null) {
                    throw new IllegalArgumentException("raw_contact_id is required");
                }
                if (MIME_PHONE.equals(v.getAsString("mimetype"))) {
                    v.put("norm", digits(v.getAsString("data1")));
                }
                long id = db.insert("data_t", "mimetype", v);
                if (id < 0) {
                    return null;
                }
                refreshDisplayName(db, raw.longValue());
                changed();
                return ContentUris.withAppendedId(LocalContacts.DATA_URI, id);
            }
            default:
                throw new IllegalArgumentException("Insert not supported for " + uri);
        }
    }

    // ----------------------------------------------------------------- delete

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        SQLiteDatabase db = helper.getWritableDatabase();
        int count = 0;
        switch (MATCHER.match(uri)) {
            case CONTACT_ID:
            case RAW_ID:
                deleteRaw(db, ContentUris.parseId(uri));
                count = 1;
                break;
            case RAW: {
                Cursor c = db.query("raw_t", new String[] {"_id"}, selection, selectionArgs, null, null, null);
                ArrayList<Long> ids = new ArrayList<Long>();
                try {
                    while (c.moveToNext()) {
                        ids.add(Long.valueOf(c.getLong(0)));
                    }
                } finally {
                    c.close();
                }
                for (int i = 0; i < ids.size(); i++) {
                    deleteRaw(db, ids.get(i).longValue());
                }
                count = ids.size();
                break;
            }
            case DATA:
            case DATA_ID: {
                String sel = selection;
                String[] a = selectionArgs;
                if (MATCHER.match(uri) == DATA_ID) {
                    sel = and(sel, "_id=?");
                    a = args(a, uri.getLastPathSegment());
                }
                ArrayList<Long> raws = new ArrayList<Long>();
                Cursor c = db.query("data_t", new String[] {"raw_contact_id"}, sel, a, "raw_contact_id", null, null);
                try {
                    while (c.moveToNext()) {
                        raws.add(Long.valueOf(c.getLong(0)));
                    }
                } finally {
                    c.close();
                }
                count = db.delete("data_t", sel, a);
                for (int i = 0; i < raws.size(); i++) {
                    refreshDisplayName(db, raws.get(i).longValue());
                }
                break;
            }
            default:
                throw new IllegalArgumentException("Delete not supported for " + uri);
        }
        if (count > 0) {
            changed();
        }
        return count;
    }

    // ----------------------------------------------------------------- update

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        SQLiteDatabase db = helper.getWritableDatabase();
        int count;
        switch (MATCHER.match(uri)) {
            case RAW:
            case RAW_ID:
            case CONTACT_ID: {
                String sel = selection;
                String[] a = selectionArgs;
                int m = MATCHER.match(uri);
                if (m != RAW) {
                    sel = and(sel, "_id=?");
                    a = args(a, uri.getLastPathSegment());
                }
                ContentValues v = filter(values, new String[] {"account_type", "account_name", "photo_uri", "photo_thumb_uri"});
                count = v.size() == 0 ? 0 : db.update("raw_t", v, sel, a);
                break;
            }
            case DATA:
            case DATA_ID: {
                String sel = selection;
                String[] a = selectionArgs;
                if (MATCHER.match(uri) == DATA_ID) {
                    sel = and(sel, "_id=?");
                    a = args(a, uri.getLastPathSegment());
                }
                ArrayList<Long> ids = new ArrayList<Long>();
                Cursor c = db.query("data_t", new String[] {"_id"}, sel, a, null, null, null);
                try {
                    while (c.moveToNext()) {
                        ids.add(Long.valueOf(c.getLong(0)));
                    }
                } finally {
                    c.close();
                }
                ContentValues v = filter(values, DATA_ALLOWED);
                v.remove("raw_contact_id");
                count = 0;
                for (int i = 0; i < ids.size(); i++) {
                    String id = String.valueOf(ids.get(i));
                    if (v.size() > 0) {
                        count += db.update("data_t", v, "_id=?", new String[] {id});
                    }
                    Cursor r = db.query("data_t", new String[] {"raw_contact_id", "mimetype", "data1"},
                        "_id=?", new String[] {id}, null, null, null);
                    try {
                        if (r.moveToFirst()) {
                            if (MIME_PHONE.equals(r.getString(1))) {
                                ContentValues nv = new ContentValues();
                                nv.put("norm", digits(r.getString(2)));
                                db.update("data_t", nv, "_id=?", new String[] {id});
                            }
                            refreshDisplayName(db, r.getLong(0));
                        }
                    } finally {
                        r.close();
                    }
                }
                break;
            }
            default:
                throw new IllegalArgumentException("Update not supported for " + uri);
        }
        if (count > 0) {
            changed();
        }
        return count;
    }

    // ------------------------------------------------------------------ batch

    @Override
    public ContentProviderResult[] applyBatch(ArrayList<ContentProviderOperation> operations)
            throws OperationApplicationException {
        SQLiteDatabase db = helper.getWritableDatabase();
        inBatch.set(Boolean.TRUE);
        db.beginTransaction();
        try {
            ContentProviderResult[] results = super.applyBatch(operations);
            db.setTransactionSuccessful();
            return results;
        } finally {
            db.endTransaction();
            inBatch.set(Boolean.FALSE);
            changed();
        }
    }

    // ------------------------------------------------------------------ files

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        switch (MATCHER.match(uri)) {
            case PHOTO: {
                File f = photoFile(ContentUris.parseId(uri));
                if (!f.exists()) {
                    throw new FileNotFoundException("No photo");
                }
                return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
            }
            case RAW_PHOTO: {
                long rawId = Long.parseLong(uri.getPathSegments().get(1));
                if (mode != null && mode.indexOf('w') < 0) {
                    File f = photoFile(rawId);
                    if (!f.exists()) {
                        throw new FileNotFoundException("No photo");
                    }
                    return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
                }
                File f = photoFile(rawId);
                ParcelFileDescriptor pfd = ParcelFileDescriptor.open(f,
                    ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE
                        | ParcelFileDescriptor.MODE_TRUNCATE);
                String photo = ContentUris.withAppendedId(Uri.parse("content://" + LocalContacts.AUTHORITY + "/photos"), rawId)
                    .buildUpon().appendQueryParameter("v", String.valueOf(System.currentTimeMillis())).build().toString();
                ContentValues v = new ContentValues();
                v.put("photo_uri", photo);
                v.put("photo_thumb_uri", photo);
                helper.getWritableDatabase().update("raw_t", v, "_id=?", new String[] {String.valueOf(rawId)});
                changed();
                return pfd;
            }
            default:
                throw new FileNotFoundException("Unsupported " + uri);
        }
    }
}