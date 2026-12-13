package com.aharoni.kvavat.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.aharoni.kvavat.model.Contact;
import com.aharoni.kvavat.model.Group;
import com.aharoni.kvavat.model.Message;

import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "kvavat_aharoni.db";
    private static final int DB_VERSION = 1;

    // Tables
    private static final String TABLE_GROUPS = "groups";
    private static final String TABLE_CONTACTS = "contacts";
    private static final String TABLE_GROUP_MEMBERS = "group_members";
    private static final String TABLE_MESSAGES = "messages";

    // Groups columns
    private static final String COL_GROUP_ID = "id";
    private static final String COL_GROUP_NAME = "name";
    private static final String COL_GROUP_SYMBOL = "symbol";
    private static final String COL_GROUP_IMAGE = "image_path";

    // Contacts columns
    private static final String COL_CONTACT_ID = "id";
    private static final String COL_CONTACT_NAME = "name";
    private static final String COL_CONTACT_PHONE = "phone";
    private static final String COL_CONTACT_IMAGE = "image_path";

    // Group members columns
    private static final String COL_GM_GROUP_ID = "group_id";
    private static final String COL_GM_CONTACT_ID = "contact_id";

    // Messages columns
    private static final String COL_MSG_ID = "id";
    private static final String COL_MSG_GROUP_ID = "group_id";
    private static final String COL_MSG_SENDER_NAME = "sender_name";
    private static final String COL_MSG_SENDER_PHONE = "sender_phone";
    private static final String COL_MSG_CONTENT = "content";
    private static final String COL_MSG_TIMESTAMP = "timestamp";
    private static final String COL_MSG_TYPE = "type";

    private static DatabaseHelper instance;

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_GROUPS + " (" +
                COL_GROUP_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_GROUP_NAME + " TEXT, " +
                COL_GROUP_SYMBOL + " TEXT, " +
                COL_GROUP_IMAGE + " TEXT)");

        db.execSQL("CREATE TABLE " + TABLE_CONTACTS + " (" +
                COL_CONTACT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_CONTACT_NAME + " TEXT, " +
                COL_CONTACT_PHONE + " TEXT UNIQUE, " +
                COL_CONTACT_IMAGE + " TEXT)");

        db.execSQL("CREATE TABLE " + TABLE_GROUP_MEMBERS + " (" +
                COL_GM_GROUP_ID + " INTEGER, " +
                COL_GM_CONTACT_ID + " INTEGER, " +
                "PRIMARY KEY (" + COL_GM_GROUP_ID + ", " + COL_GM_CONTACT_ID + "))");

        db.execSQL("CREATE TABLE " + TABLE_MESSAGES + " (" +
                COL_MSG_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_MSG_GROUP_ID + " INTEGER, " +
                COL_MSG_SENDER_NAME + " TEXT, " +
                COL_MSG_SENDER_PHONE + " TEXT, " +
                COL_MSG_CONTENT + " TEXT, " +
                COL_MSG_TIMESTAMP + " INTEGER, " +
                COL_MSG_TYPE + " INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_MESSAGES);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_GROUP_MEMBERS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_CONTACTS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_GROUPS);
        onCreate(db);
    }

    // ========== SYMBOLS ==========
    private static final String[] SYMBOLS = {"\"", "*", "#", "@"};

    public String getNextSymbol() {
        int count = getGroupCount();
        if (count < SYMBOLS.length) {
            return SYMBOLS[count];
        }
        return SYMBOLS[count % SYMBOLS.length];
    }

    private int getGroupCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_GROUPS, null);
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        return count;
    }

    // ========== GROUPS ==========

    public long insertGroup(String name, String imagePath) {
        String symbol = getNextSymbol();
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_GROUP_NAME, name);
        cv.put(COL_GROUP_SYMBOL, symbol);
        cv.put(COL_GROUP_IMAGE, imagePath);
        return db.insert(TABLE_GROUPS, null, cv);
    }

    public List<Group> getAllGroups() {
        List<Group> groups = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TABLE_GROUPS, null, null, null, null, null, COL_GROUP_ID + " ASC");
        while (c.moveToNext()) {
            Group g = new Group(
                    c.getLong(c.getColumnIndex(COL_GROUP_ID)),
                    c.getString(c.getColumnIndex(COL_GROUP_NAME)),
                    c.getString(c.getColumnIndex(COL_GROUP_SYMBOL)),
                    c.getString(c.getColumnIndex(COL_GROUP_IMAGE))
            );
            g.setMembers(getMembersOfGroup(g.getId()));
            groups.add(g);
        }
        c.close();
        return groups;
    }

    public Group getGroupById(long id) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TABLE_GROUPS, null, COL_GROUP_ID + "=?",
                new String[]{String.valueOf(id)}, null, null, null);
        Group g = null;
        if (c.moveToFirst()) {
            g = new Group(
                    c.getLong(c.getColumnIndex(COL_GROUP_ID)),
                    c.getString(c.getColumnIndex(COL_GROUP_NAME)),
                    c.getString(c.getColumnIndex(COL_GROUP_SYMBOL)),
                    c.getString(c.getColumnIndex(COL_GROUP_IMAGE))
            );
            g.setMembers(getMembersOfGroup(g.getId()));
        }
        c.close();
        return g;
    }

    public Group getGroupBySymbolAndPhone(String symbol, String phone) {
        List<Group> all = getAllGroups();
        for (Group g : all) {
            if (g.getSymbol().equals(symbol)) {
                for (Contact m : g.getMembers()) {
                    if (phonesMatch(m.getPhone(), phone)) return g;
                }
            }
        }
        return null;
    }

    public void updateGroupImage(long groupId, String imagePath) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_GROUP_IMAGE, imagePath);
        db.update(TABLE_GROUPS, cv, COL_GROUP_ID + "=?", new String[]{String.valueOf(groupId)});
    }

    public void deleteGroup(long groupId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_MESSAGES, COL_MSG_GROUP_ID + "=?", new String[]{String.valueOf(groupId)});
        db.delete(TABLE_GROUP_MEMBERS, COL_GM_GROUP_ID + "=?", new String[]{String.valueOf(groupId)});
        db.delete(TABLE_GROUPS, COL_GROUP_ID + "=?", new String[]{String.valueOf(groupId)});
    }

    // ========== CONTACTS ==========

    public long insertOrGetContact(String name, String phone, String imagePath) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.query(TABLE_CONTACTS, new String[]{COL_CONTACT_ID},
                COL_CONTACT_PHONE + "=?", new String[]{phone}, null, null, null);
        if (c.moveToFirst()) {
            long id = c.getLong(0);
            c.close();
            return id;
        }
        c.close();
        ContentValues cv = new ContentValues();
        cv.put(COL_CONTACT_NAME, name);
        cv.put(COL_CONTACT_PHONE, phone);
        cv.put(COL_CONTACT_IMAGE, imagePath);
        return db.insert(TABLE_CONTACTS, null, cv);
    }

    public void updateContactImage(long contactId, String imagePath) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_CONTACT_IMAGE, imagePath);
        db.update(TABLE_CONTACTS, cv, COL_CONTACT_ID + "=?", new String[]{String.valueOf(contactId)});
    }

    public Contact getContactByPhone(String phone) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TABLE_CONTACTS, null, COL_CONTACT_PHONE + "=?",
                new String[]{phone}, null, null, null);
        Contact contact = null;
        if (c.moveToFirst()) {
            contact = new Contact(
                    c.getLong(c.getColumnIndex(COL_CONTACT_ID)),
                    c.getString(c.getColumnIndex(COL_CONTACT_NAME)),
                    c.getString(c.getColumnIndex(COL_CONTACT_PHONE)),
                    c.getString(c.getColumnIndex(COL_CONTACT_IMAGE))
            );
        }
        c.close();
        return contact;
    }

    // ========== GROUP MEMBERS ==========

    public void addMemberToGroup(long groupId, long contactId) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_GM_GROUP_ID, groupId);
        cv.put(COL_GM_CONTACT_ID, contactId);
        db.insertWithOnConflict(TABLE_GROUP_MEMBERS, null, cv, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public List<Contact> getMembersOfGroup(long groupId) {
        List<Contact> members = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String query = "SELECT c.* FROM " + TABLE_CONTACTS + " c " +
                "JOIN " + TABLE_GROUP_MEMBERS + " gm ON c." + COL_CONTACT_ID + " = gm." + COL_GM_CONTACT_ID +
                " WHERE gm." + COL_GM_GROUP_ID + " = ?";
        Cursor c = db.rawQuery(query, new String[]{String.valueOf(groupId)});
        while (c.moveToNext()) {
            members.add(new Contact(
                    c.getLong(c.getColumnIndex(COL_CONTACT_ID)),
                    c.getString(c.getColumnIndex(COL_CONTACT_NAME)),
                    c.getString(c.getColumnIndex(COL_CONTACT_PHONE)),
                    c.getString(c.getColumnIndex(COL_CONTACT_IMAGE))
            ));
        }
        c.close();
        return members;
    }

    // ========== MESSAGES ==========

    public long insertMessage(long groupId, String senderName, String senderPhone,
                              String content, long timestamp, int type) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_MSG_GROUP_ID, groupId);
        cv.put(COL_MSG_SENDER_NAME, senderName);
        cv.put(COL_MSG_SENDER_PHONE, senderPhone);
        cv.put(COL_MSG_CONTENT, content);
        cv.put(COL_MSG_TIMESTAMP, timestamp);
        cv.put(COL_MSG_TYPE, type);
        return db.insert(TABLE_MESSAGES, null, cv);
    }

    public List<Message> getMessagesForGroup(long groupId) {
        List<Message> messages = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TABLE_MESSAGES, null, COL_MSG_GROUP_ID + "=?",
                new String[]{String.valueOf(groupId)}, null, null, COL_MSG_TIMESTAMP + " ASC");
        while (c.moveToNext()) {
            messages.add(new Message(
                    c.getLong(c.getColumnIndex(COL_MSG_ID)),
                    c.getLong(c.getColumnIndex(COL_MSG_GROUP_ID)),
                    c.getString(c.getColumnIndex(COL_MSG_SENDER_NAME)),
                    c.getString(c.getColumnIndex(COL_MSG_SENDER_PHONE)),
                    c.getString(c.getColumnIndex(COL_MSG_CONTENT)),
                    c.getLong(c.getColumnIndex(COL_MSG_TIMESTAMP)),
                    c.getInt(c.getColumnIndex(COL_MSG_TYPE))
            ));
        }
        c.close();
        return messages;
    }

    public Message getLastMessageForGroup(long groupId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TABLE_MESSAGES, null, COL_MSG_GROUP_ID + "=?",
                new String[]{String.valueOf(groupId)}, null, null,
                COL_MSG_TIMESTAMP + " DESC", "1");
        Message msg = null;
        if (c.moveToFirst()) {
            msg = new Message(
                    c.getLong(c.getColumnIndex(COL_MSG_ID)),
                    c.getLong(c.getColumnIndex(COL_MSG_GROUP_ID)),
                    c.getString(c.getColumnIndex(COL_MSG_SENDER_NAME)),
                    c.getString(c.getColumnIndex(COL_MSG_SENDER_PHONE)),
                    c.getString(c.getColumnIndex(COL_MSG_CONTENT)),
                    c.getLong(c.getColumnIndex(COL_MSG_TIMESTAMP)),
                    c.getInt(c.getColumnIndex(COL_MSG_TYPE))
            );
        }
        c.close();
        return msg;
    }

    // ========== UTILS ==========

    public boolean phonesMatch(String p1, String p2) {
        if (p1 == null || p2 == null) return false;
        String n1 = p1.replaceAll("[^0-9]", "");
        String n2 = p2.replaceAll("[^0-9]", "");
        if (n1.length() > 7 && n2.length() > 7) {
            return n1.endsWith(n2.substring(Math.max(0, n2.length() - 9))) ||
                   n2.endsWith(n1.substring(Math.max(0, n1.length() - 9)));
        }
        return n1.equals(n2);
    }
}
