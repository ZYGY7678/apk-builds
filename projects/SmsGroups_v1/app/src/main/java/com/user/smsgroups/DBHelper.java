package com.user.smsgroups;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class DBHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "sms_groups.db";
    private static final int DB_VERSION = 1;

    // Pool of hidden marker characters assigned to groups, one per group.
    // These are prepended to every outgoing message and used to recognize
    // incoming group messages. The user never sees them (stripped on display).
    private static final char[] MARKER_POOL = {'$', '#', '%', '&', '*', '^', '~', '+', '=', '@'};

    public DBHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE groups (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT NOT NULL," +
                "marker TEXT NOT NULL," +
                "my_name TEXT NOT NULL)");

        db.execSQL("CREATE TABLE members (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "group_id INTEGER NOT NULL," +
                "name TEXT NOT NULL," +
                "phone TEXT NOT NULL)");

        db.execSQL("CREATE TABLE messages (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "group_id INTEGER NOT NULL," +
                "sender_name TEXT NOT NULL," +
                "body TEXT NOT NULL," +
                "is_mine INTEGER NOT NULL," +
                "timestamp INTEGER NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS groups");
        db.execSQL("DROP TABLE IF EXISTS members");
        db.execSQL("DROP TABLE IF EXISTS messages");
        onCreate(db);
    }

    /** Picks a marker character not already used by an existing group. */
    public String allocateMarker() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT marker FROM groups", null);
        List<String> used = new ArrayList<>();
        while (c.moveToNext()) used.add(c.getString(0));
        c.close();
        for (char candidate : MARKER_POOL) {
            if (!used.contains(String.valueOf(candidate))) return String.valueOf(candidate);
        }
        // Pool exhausted (10+ groups) - fall back to a two-char combo.
        int extra = used.size();
        return "" + MARKER_POOL[extra % MARKER_POOL.length] + MARKER_POOL[(extra + 1) % MARKER_POOL.length];
    }

    public long createGroup(String name, String marker, String myName) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("name", name);
        cv.put("marker", marker);
        cv.put("my_name", myName);
        return db.insert("groups", null, cv);
    }

    public void addMember(long groupId, String name, String phone) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("group_id", groupId);
        cv.put("name", name);
        cv.put("phone", phone);
        db.insert("members", null, cv);
    }

    public void deleteGroup(long groupId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("members", "group_id=?", new String[]{String.valueOf(groupId)});
        db.delete("messages", "group_id=?", new String[]{String.valueOf(groupId)});
        db.delete("groups", "id=?", new String[]{String.valueOf(groupId)});
    }

    public List<Group> getAllGroups() {
        List<Group> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, name, marker, my_name FROM groups ORDER BY name", null);
        while (c.moveToNext()) {
            Group g = new Group();
            g.id = c.getLong(0);
            g.name = c.getString(1);
            g.marker = c.getString(2);
            g.myName = c.getString(3);
            g.memberCount = getMembers(g.id).size();
            list.add(g);
        }
        c.close();
        return list;
    }

    public Group getGroupByMarker(String marker) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, name, marker, my_name FROM groups WHERE marker=?",
                new String[]{marker});
        Group g = null;
        if (c.moveToFirst()) {
            g = new Group();
            g.id = c.getLong(0);
            g.name = c.getString(1);
            g.marker = c.getString(2);
            g.myName = c.getString(3);
        }
        c.close();
        return g;
    }

    public Group getGroupById(long id) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, name, marker, my_name FROM groups WHERE id=?",
                new String[]{String.valueOf(id)});
        Group g = null;
        if (c.moveToFirst()) {
            g = new Group();
            g.id = c.getLong(0);
            g.name = c.getString(1);
            g.marker = c.getString(2);
            g.myName = c.getString(3);
        }
        c.close();
        return g;
    }

    public List<Member> getMembers(long groupId) {
        List<Member> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT id, name, phone FROM members WHERE group_id=?",
                new String[]{String.valueOf(groupId)});
        while (c.moveToNext()) {
            Member m = new Member();
            m.id = c.getLong(0);
            m.name = c.getString(1);
            m.phone = c.getString(2);
            list.add(m);
        }
        c.close();
        return list;
    }

    /** Finds which group a given phone number belongs to (for incoming SMS matching). */
    public Member getMemberByPhone(long groupId, String phone) {
        SQLiteDatabase db = getReadableDatabase();
        String normalized = normalizePhone(phone);
        Cursor c = db.rawQuery("SELECT id, name, phone FROM members WHERE group_id=?",
                new String[]{String.valueOf(groupId)});
        Member found = null;
        while (c.moveToNext()) {
            Member m = new Member();
            m.id = c.getLong(0);
            m.name = c.getString(1);
            m.phone = c.getString(2);
            if (normalizePhone(m.phone).equals(normalized)) {
                found = m;
                break;
            }
        }
        c.close();
        return found;
    }

    public static String normalizePhone(String phone) {
        if (phone == null) return "";
        String digits = phone.replaceAll("[^0-9]", "");
        // Keep last 9 digits to match numbers regardless of country code / leading 0.
        if (digits.length() > 9) digits = digits.substring(digits.length() - 9);
        return digits;
    }

    public long addMessage(long groupId, String senderName, String body, boolean isMine) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("group_id", groupId);
        cv.put("sender_name", senderName);
        cv.put("body", body);
        cv.put("is_mine", isMine ? 1 : 0);
        cv.put("timestamp", System.currentTimeMillis());
        return db.insert("messages", null, cv);
    }

    public List<Message> getMessages(long groupId) {
        List<Message> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT id, sender_name, body, is_mine, timestamp FROM messages WHERE group_id=? ORDER BY timestamp ASC",
                new String[]{String.valueOf(groupId)});
        while (c.moveToNext()) {
            Message m = new Message();
            m.id = c.getLong(0);
            m.senderName = c.getString(1);
            m.body = c.getString(2);
            m.isMine = c.getInt(3) == 1;
            m.timestamp = c.getLong(4);
            list.add(m);
        }
        c.close();
        return list;
    }
}
