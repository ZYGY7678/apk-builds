package com.smsgroups.app;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class DataManager {
    private static DataManager instance;
    private List<Chat> chats = new ArrayList<>();
    private static final String PREFS_NAME = "smsgroups_prefs";
    private static final String KEY_CHATS = "chats";

    public static DataManager getInstance() {
        if (instance == null) instance = new DataManager();
        return instance;
    }

    private DataManager() {}

    public List<Chat> getAllChats() { return chats; }

    public List<Chat> getChatsByType(String type) {
        List<Chat> result = new ArrayList<>();
        for (Chat c : chats) {
            if (c.getType().equals(type)) result.add(c);
        }
        return result;
    }

    public Chat getChatById(long id) {
        for (Chat c : chats) {
            if (c.getId() == id) return c;
        }
        return null;
    }

    public void addChat(Chat chat) {
        chats.add(0, chat);
    }

    // ✅ חדש: מחיקת צ'אט לפי ID
    public boolean deleteChat(long id) {
        for (int i = 0; i < chats.size(); i++) {
            if (chats.get(i).getId() == id) {
                chats.remove(i);
                return true;
            }
        }
        return false;
    }

    public void loadSampleData() {
        if (!chats.isEmpty()) return;

        Chat c1 = new Chat(1, Chat.TYPE_PRIVATE, "דוד כהן");
        c1.setPhone("0521234567");
        c1.addMessage(new Message(1, "שלום! מה נשמע?", Message.TYPE_RECEIVED, "10:00"));
        c1.addMessage(new Message(2, "הכל טוב, תודה", Message.TYPE_SENT, "10:01"));
        chats.add(c1);

        Chat c2 = new Chat(2, Chat.TYPE_GROUP, "קבוצת הצוות");
        c2.addMember("0521234567");
        c2.addMember("0537654321");
        c2.addMember("0549876543");
        Message gm1 = new Message(1, "@שלום לכולם!", Message.TYPE_RECEIVED, "09:30");
        gm1.setSenderName("יוסי");
        c2.addMessage(gm1);
        c2.addMessage(new Message(2, "בוקר טוב לכולם", Message.TYPE_SENT, "09:31"));
        chats.add(c2);

        Chat c3 = new Chat(3, Chat.TYPE_PRIVATE, "אמא");
        c3.setPhone("0501112233");
        c3.addMessage(new Message(1, "מתי תגיע?", Message.TYPE_RECEIVED, "08:15"));
        chats.add(c3);

        Chat c4 = new Chat(4, Chat.TYPE_GROUP, "משפחה");
        c4.addMember("0501112233");
        c4.addMember("0521234567");
        Message gm2 = new Message(1, "@שבת שלום לכולם!", Message.TYPE_RECEIVED, "אתמול");
        gm2.setSenderName("אחי");
        c4.addMessage(gm2);
        chats.add(c4);
    }

    public void saveToPrefs(Context ctx) {
        try {
            SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            JSONArray arr = new JSONArray();
            for (Chat c : chats) {
                JSONObject obj = new JSONObject();
                obj.put("id", c.getId());
                obj.put("type", c.getType());
                obj.put("name", c.getName());
                if (c.getPhone() != null) obj.put("phone", c.getPhone());
                JSONArray members = new JSONArray();
                for (String m : c.getMembers()) members.put(m);
                obj.put("members", members);
                JSONArray msgs = new JSONArray();
                for (Message msg : c.getMessages()) {
                    JSONObject mo = new JSONObject();
                    mo.put("id", msg.getId());
                    mo.put("text", msg.getText());
                    mo.put("msgType", msg.getType());
                    mo.put("time", msg.getTime());
                    if (msg.getSenderName() != null) mo.put("sender", msg.getSenderName());
                    msgs.put(mo);
                }
                obj.put("messages", msgs);
                arr.put(obj);
            }
            prefs.edit().putString(KEY_CHATS, arr.toString()).apply();
        } catch (Exception e) { e.printStackTrace(); }
    }

    public void loadFromPrefs(Context ctx) {
        try {
            SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            String json = prefs.getString(KEY_CHATS, null);
            if (json == null) { loadSampleData(); return; }
            chats.clear();
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                Chat c = new Chat(obj.getLong("id"), obj.getString("type"), obj.getString("name"));
                if (obj.has("phone")) c.setPhone(obj.getString("phone"));
                JSONArray members = obj.getJSONArray("members");
                for (int j = 0; j < members.length(); j++) c.addMember(members.getString(j));
                JSONArray msgs = obj.getJSONArray("messages");
                for (int j = 0; j < msgs.length(); j++) {
                    JSONObject mo = msgs.getJSONObject(j);
                    Message msg = new Message(mo.getLong("id"), mo.getString("text"), mo.getInt("msgType"), mo.getString("time"));
                    if (mo.has("sender")) msg.setSenderName(mo.getString("sender"));
                    c.addMessage(msg);
                }
                chats.add(c);
            }
        } catch (Exception e) { e.printStackTrace(); loadSampleData(); }
    }
}