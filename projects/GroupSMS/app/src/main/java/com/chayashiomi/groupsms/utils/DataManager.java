package com.chayashiomi.groupsms.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.chayashiomi.groupsms.models.Contact;
import com.chayashiomi.groupsms.models.Group;
import com.chayashiomi.groupsms.models.Message;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class DataManager {

    private static final String PREF_GROUPS   = "groups_data";
    private static final String PREF_MESSAGES = "messages_data";
    private static final String KEY_GROUPS    = "groups";
    private static final String KEY_MESSAGES  = "messages_";

    private static final String[] SYMBOLS = {"\"", "*", "#", "@"};

    private static DataManager instance;
    private Context context;

    private DataManager(Context ctx) {
        this.context = ctx.getApplicationContext();
    }

    public static DataManager getInstance(Context ctx) {
        if (instance == null) instance = new DataManager(ctx);
        return instance;
    }

    // ─── SYMBOLS ────────────────────────────────────────────────
    public String getNextSymbol(int groupIndex) {
        if (groupIndex < SYMBOLS.length) return SYMBOLS[groupIndex];
        return "?";
    }

    public String getSymbolForIndex(int idx) {
        if (idx >= 0 && idx < SYMBOLS.length) return SYMBOLS[idx];
        return null;
    }

    public Group findGroupBySymbol(String symbol) {
        for (Group g : loadGroups()) {
            if (g.getSymbol() != null && g.getSymbol().equals(symbol)) return g;
        }
        return null;
    }

    // ─── GROUPS ─────────────────────────────────────────────────
    public List<Group> loadGroups() {
        List<Group> list = new ArrayList<>();
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_GROUPS, Context.MODE_PRIVATE);
            String json = prefs.getString(KEY_GROUPS, "[]");
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                Group g = new Group();
                g.setId(obj.optString("id"));
                g.setName(obj.optString("name"));
                g.setSymbol(obj.optString("symbol"));
                g.setImagePath(obj.has("imagePath") ? obj.optString("imagePath") : null);
                g.setCreatedAt(obj.optLong("createdAt", System.currentTimeMillis()));
                // load members
                JSONArray members = obj.optJSONArray("members");
                if (members != null) {
                    for (int j = 0; j < members.length(); j++) {
                        JSONObject cm = members.getJSONObject(j);
                        Contact c = new Contact();
                        c.setName(cm.optString("name"));
                        c.setPhoneNumber(cm.optString("phone"));
                        c.setImagePath(cm.has("imagePath") ? cm.optString("imagePath") : null);
                        g.addMember(c);
                    }
                }
                list.add(g);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    public void saveGroups(List<Group> groups) {
        try {
            JSONArray arr = new JSONArray();
            for (Group g : groups) {
                JSONObject obj = new JSONObject();
                obj.put("id", g.getId());
                obj.put("name", g.getName());
                obj.put("symbol", g.getSymbol());
                if (g.getImagePath() != null) obj.put("imagePath", g.getImagePath());
                obj.put("createdAt", g.getCreatedAt());
                JSONArray members = new JSONArray();
                for (Contact c : g.getMembers()) {
                    JSONObject cm = new JSONObject();
                    cm.put("name", c.getName());
                    cm.put("phone", c.getPhoneNumber());
                    if (c.getImagePath() != null) cm.put("imagePath", c.getImagePath());
                    members.put(cm);
                }
                obj.put("members", members);
                arr.put(obj);
            }
            context.getSharedPreferences(PREF_GROUPS, Context.MODE_PRIVATE)
                   .edit().putString(KEY_GROUPS, arr.toString()).apply();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void addGroup(Group g) {
        List<Group> groups = loadGroups();
        groups.add(g);
        saveGroups(groups);
    }

    public void updateGroup(Group updated) {
        List<Group> groups = loadGroups();
        for (int i = 0; i < groups.size(); i++) {
            if (groups.get(i).getId().equals(updated.getId())) {
                groups.set(i, updated);
                break;
            }
        }
        saveGroups(groups);
    }

    public void deleteGroup(String groupId) {
        List<Group> groups = loadGroups();
        for (int i = 0; i < groups.size(); i++) {
            if (groups.get(i).getId().equals(groupId)) {
                groups.remove(i);
                break;
            }
        }
        saveGroups(groups);
        // also delete messages
        context.getSharedPreferences(PREF_MESSAGES, Context.MODE_PRIVATE)
               .edit().remove(KEY_MESSAGES + groupId).apply();
    }

    public Group findGroupById(String id) {
        for (Group g : loadGroups()) {
            if (g.getId().equals(id)) return g;
        }
        return null;
    }

    // ─── MESSAGES ───────────────────────────────────────────────
    public List<Message> loadMessages(String groupId) {
        List<Message> list = new ArrayList<>();
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_MESSAGES, Context.MODE_PRIVATE);
            String json = prefs.getString(KEY_MESSAGES + groupId, "[]");
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                Message m = new Message();
                m.setId(obj.optString("id"));
                m.setGroupId(obj.optString("groupId"));
                m.setSenderName(obj.optString("senderName"));
                m.setSenderPhone(obj.optString("senderPhone"));
                m.setContent(obj.optString("content"));
                m.setTimestamp(obj.optLong("timestamp"));
                m.setType(obj.optInt("type"));
                list.add(m);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    public void saveMessage(Message msg) {
        try {
            List<Message> messages = loadMessages(msg.getGroupId());
            messages.add(msg);
            JSONArray arr = new JSONArray();
            for (Message m : messages) {
                JSONObject obj = new JSONObject();
                obj.put("id", m.getId());
                obj.put("groupId", m.getGroupId());
                obj.put("senderName", m.getSenderName());
                obj.put("senderPhone", m.getSenderPhone());
                obj.put("content", m.getContent());
                obj.put("timestamp", m.getTimestamp());
                obj.put("type", m.getType());
                arr.put(obj);
            }
            context.getSharedPreferences(PREF_MESSAGES, Context.MODE_PRIVATE)
                   .edit().putString(KEY_MESSAGES + msg.getGroupId(), arr.toString()).apply();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
