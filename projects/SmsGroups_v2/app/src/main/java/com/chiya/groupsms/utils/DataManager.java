package com.chiya.groupsms.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.chiya.groupsms.models.Group;
import com.chiya.groupsms.models.Message;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class DataManager {

    private static final String PREF_GROUPS = "groups_pref";
    private static final String PREF_MESSAGES = "messages_pref";
    private static final String PREF_SETTINGS = "settings_pref";
    private static final String PREF_CONTACT_IMAGES = "contact_images_pref";

    // Symbols assigned by group order
    public static final String[] GROUP_SYMBOLS = {"\"", "*", "#", "@"};

    // ========== SETTINGS ==========

    public static String getMyName(Context ctx) {
        return getSettings(ctx).getString("my_name", "");
    }

    public static void setMyName(Context ctx, String name) {
        getSettings(ctx).edit().putString("my_name", name).apply();
    }

    public static String getFontFamily(Context ctx) {
        return getSettings(ctx).getString("font_family", "default");
    }

    public static void setFontFamily(Context ctx, String font) {
        getSettings(ctx).edit().putString("font_family", font).apply();
    }

    public static int getFontSize(Context ctx) {
        return getSettings(ctx).getInt("font_size", 16);
    }

    public static void setFontSize(Context ctx, int size) {
        getSettings(ctx).edit().putInt("font_size", size).apply();
    }

    public static int getTextColor(Context ctx) {
        return getSettings(ctx).getInt("text_color", 0xFF212121);
    }

    public static void setTextColor(Context ctx, int color) {
        getSettings(ctx).edit().putInt("text_color", color).apply();
    }

    public static boolean isDarkMode(Context ctx) {
        return getSettings(ctx).getBoolean("dark_mode", false);
    }

    public static void setDarkMode(Context ctx, boolean dark) {
        getSettings(ctx).edit().putBoolean("dark_mode", dark).apply();
    }

    public static String getSendSoundUri(Context ctx) {
        return getSettings(ctx).getString("send_sound", "default_send");
    }

    public static void setSendSoundUri(Context ctx, String uri) {
        getSettings(ctx).edit().putString("send_sound", uri).apply();
    }

    public static String getReceiveSoundUri(Context ctx) {
        return getSettings(ctx).getString("receive_sound", "default_receive");
    }

    public static void setReceiveSoundUri(Context ctx, String uri) {
        getSettings(ctx).edit().putString("receive_sound", uri).apply();
    }

    // ========== GROUPS ==========

    public static List<Group> getGroups(Context ctx) {
        List<Group> groups = new ArrayList<>();
        String json = ctx.getSharedPreferences(PREF_GROUPS, Context.MODE_PRIVATE)
                .getString("groups", "[]");
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                groups.add(groupFromJson(arr.getJSONObject(i)));
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return groups;
    }

    public static void saveGroups(Context ctx, List<Group> groups) {
        JSONArray arr = new JSONArray();
        for (Group g : groups) {
            arr.put(groupToJson(g));
        }
        ctx.getSharedPreferences(PREF_GROUPS, Context.MODE_PRIVATE)
                .edit().putString("groups", arr.toString()).apply();
    }

    public static Group getGroupById(Context ctx, String id) {
        for (Group g : getGroups(ctx)) {
            if (g.getId().equals(id)) return g;
        }
        return null;
    }

    public static Group getGroupBySymbol(Context ctx, String symbol) {
        for (Group g : getGroups(ctx)) {
            if (g.getSymbol().equals(symbol)) return g;
        }
        return null;
    }

    public static Group getGroupByPhone(Context ctx, String phone) {
        String normalizedPhone = normalizePhone(phone);
        for (Group g : getGroups(ctx)) {
            for (String memberPhone : g.getMemberPhones()) {
                if (normalizePhone(memberPhone).equals(normalizedPhone)) {
                    return g;
                }
            }
        }
        return null;
    }

    public static void addGroup(Context ctx, Group group) {
        List<Group> groups = getGroups(ctx);
        int index = groups.size();
        if (index < GROUP_SYMBOLS.length) {
            group.setSymbol(GROUP_SYMBOLS[index]);
        } else {
            group.setSymbol(GROUP_SYMBOLS[index % GROUP_SYMBOLS.length]);
        }
        group.setId(String.valueOf(System.currentTimeMillis()));
        groups.add(group);
        saveGroups(ctx, groups);
    }

    public static void updateGroup(Context ctx, Group updated) {
        List<Group> groups = getGroups(ctx);
        for (int i = 0; i < groups.size(); i++) {
            if (groups.get(i).getId().equals(updated.getId())) {
                groups.set(i, updated);
                break;
            }
        }
        saveGroups(ctx, groups);
    }

    public static void deleteGroup(Context ctx, String groupId) {
        List<Group> groups = getGroups(ctx);
        groups.removeIf(g -> g.getId().equals(groupId));
        // Re-assign symbols
        for (int i = 0; i < groups.size(); i++) {
            groups.get(i).setSymbol(GROUP_SYMBOLS[i % GROUP_SYMBOLS.length]);
        }
        saveGroups(ctx, groups);
    }

    // ========== MESSAGES ==========

    public static List<Message> getMessages(Context ctx, String groupId) {
        List<Message> messages = new ArrayList<>();
        String json = ctx.getSharedPreferences(PREF_MESSAGES, Context.MODE_PRIVATE)
                .getString("msgs_" + groupId, "[]");
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                messages.add(messageFromJson(arr.getJSONObject(i)));
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return messages;
    }

    public static void addMessage(Context ctx, Message message) {
        List<Message> messages = getMessages(ctx, message.getGroupId());
        messages.add(message);
        JSONArray arr = new JSONArray();
        for (Message m : messages) {
            arr.put(messageToJson(m));
        }
        ctx.getSharedPreferences(PREF_MESSAGES, Context.MODE_PRIVATE)
                .edit().putString("msgs_" + message.getGroupId(), arr.toString()).apply();

        // Update group last message
        Group group = getGroupById(ctx, message.getGroupId());
        if (group != null) {
            group.setLastMessage(message.getSenderName() + ": " + message.getContent());
            group.setLastMessageTime(message.getTimestamp());
            updateGroup(ctx, group);
        }
    }

    // ========== CONTACT IMAGES ==========

    public static String getContactImage(Context ctx, String phone) {
        return ctx.getSharedPreferences(PREF_CONTACT_IMAGES, Context.MODE_PRIVATE)
                .getString(normalizePhone(phone), null);
    }

    public static void setContactImage(Context ctx, String phone, String imagePath) {
        ctx.getSharedPreferences(PREF_CONTACT_IMAGES, Context.MODE_PRIVATE)
                .edit().putString(normalizePhone(phone), imagePath).apply();
    }

    // ========== HELPERS ==========

    public static String normalizePhone(String phone) {
        if (phone == null) return "";
        return phone.replaceAll("[^0-9+]", "");
    }

    private static SharedPreferences getSettings(Context ctx) {
        return ctx.getSharedPreferences(PREF_SETTINGS, Context.MODE_PRIVATE);
    }

    private static JSONObject groupToJson(Group g) {
        JSONObject obj = new JSONObject();
        try {
            obj.put("id", g.getId());
            obj.put("name", g.getName());
            obj.put("symbol", g.getSymbol());
            obj.put("imagePath", g.getImagePath() != null ? g.getImagePath() : "");
            obj.put("lastMessage", g.getLastMessage() != null ? g.getLastMessage() : "");
            obj.put("lastMessageTime", g.getLastMessageTime());
            JSONArray phones = new JSONArray();
            for (String p : g.getMemberPhones()) phones.put(p);
            obj.put("members", phones);
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return obj;
    }

    private static Group groupFromJson(JSONObject obj) {
        Group g = new Group();
        try {
            g.setId(obj.getString("id"));
            g.setName(obj.getString("name"));
            g.setSymbol(obj.getString("symbol"));
            g.setImagePath(obj.optString("imagePath", null));
            g.setLastMessage(obj.optString("lastMessage", ""));
            g.setLastMessageTime(obj.optLong("lastMessageTime", 0));
            JSONArray phones = obj.getJSONArray("members");
            for (int i = 0; i < phones.length(); i++) {
                g.addMember(phones.getString(i));
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return g;
    }

    private static JSONObject messageToJson(Message m) {
        JSONObject obj = new JSONObject();
        try {
            obj.put("id", m.getId());
            obj.put("groupId", m.getGroupId());
            obj.put("senderName", m.getSenderName());
            obj.put("senderPhone", m.getSenderPhone() != null ? m.getSenderPhone() : "");
            obj.put("content", m.getContent());
            obj.put("timestamp", m.getTimestamp());
            obj.put("isOutgoing", m.isOutgoing());
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return obj;
    }

    private static Message messageFromJson(JSONObject obj) {
        Message m = new Message();
        try {
            m.setId(obj.getString("id"));
            m.setGroupId(obj.getString("groupId"));
            m.setSenderName(obj.getString("senderName"));
            m.setSenderPhone(obj.optString("senderPhone", ""));
            m.setContent(obj.getString("content"));
            m.setTimestamp(obj.getLong("timestamp"));
            m.setOutgoing(obj.getBoolean("isOutgoing"));
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return m;
    }
}
