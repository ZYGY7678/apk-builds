package com.chaim.groupsms.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.chaim.groupsms.models.Contact;
import com.chaim.groupsms.models.Group;
import com.chaim.groupsms.models.Message;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class DataManager {

    private static final String PREF_NAME = "GroupSMSData";
    private static final String KEY_GROUPS = "groups";
    private static final String KEY_MESSAGES_PREFIX = "messages_";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_FONT_SIZE = "font_size";
    private static final String KEY_FONT_COLOR = "font_color";
    private static final String KEY_FONT_FAMILY = "font_family";
    private static final String KEY_BG_COLOR = "bg_color";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_SEND_SOUND = "send_sound";
    private static final String KEY_RECEIVE_SOUND = "receive_sound";
    private static final String KEY_GROUP_COUNT = "group_count";

    private static final String[] SYMBOLS = {"\"", "*", "#", "@"};

    private static DataManager instance;
    private SharedPreferences prefs;
    private Gson gson;

    private DataManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        gson = new Gson();
    }

    public static DataManager getInstance(Context context) {
        if (instance == null) {
            instance = new DataManager(context);
        }
        return instance;
    }

    // ========== GROUPS ==========

    public List<Group> getGroups() {
        String json = prefs.getString(KEY_GROUPS, null);
        if (json == null) return new ArrayList<>();
        Type type = new TypeToken<List<Group>>(){}.getType();
        List<Group> groups = gson.fromJson(json, type);
        return groups != null ? groups : new ArrayList<Group>();
    }

    public void saveGroups(List<Group> groups) {
        prefs.edit().putString(KEY_GROUPS, gson.toJson(groups)).apply();
    }

    public Group createGroup(String name) {
        List<Group> groups = getGroups();
        int index = prefs.getInt(KEY_GROUP_COUNT, 0);
        String symbol = SYMBOLS[index % SYMBOLS.length];
        String id = UUID.randomUUID().toString();
        Group group = new Group(id, name, symbol);
        groups.add(group);
        saveGroups(groups);
        prefs.edit().putInt(KEY_GROUP_COUNT, index + 1).apply();
        return group;
    }

    public void updateGroup(Group updated) {
        List<Group> groups = getGroups();
        for (int i = 0; i < groups.size(); i++) {
            if (groups.get(i).getId().equals(updated.getId())) {
                groups.set(i, updated);
                break;
            }
        }
        saveGroups(groups);
    }

    public void deleteGroup(String groupId) {
        List<Group> groups = getGroups();
        for (int i = 0; i < groups.size(); i++) {
            if (groups.get(i).getId().equals(groupId)) {
                groups.remove(i);
                break;
            }
        }
        saveGroups(groups);
        prefs.edit().remove(KEY_MESSAGES_PREFIX + groupId).apply();
    }

    public Group getGroupBySymbol(String symbol) {
        for (Group g : getGroups()) {
            if (symbol.equals(g.getSymbol())) return g;
        }
        return null;
    }

    public Group getGroupByPhone(String phone) {
        for (Group g : getGroups()) {
            if (g.getMembers() != null) {
                for (Contact c : g.getMembers()) {
                    if (phonesMatch(c.getPhone(), phone)) return g;
                }
            }
        }
        return null;
    }

    // ========== MESSAGES ==========

    public List<Message> getMessages(String groupId) {
        String json = prefs.getString(KEY_MESSAGES_PREFIX + groupId, null);
        if (json == null) return new ArrayList<>();
        Type type = new TypeToken<List<Message>>(){}.getType();
        List<Message> messages = gson.fromJson(json, type);
        return messages != null ? messages : new ArrayList<Message>();
    }

    public void addMessage(Message message) {
        List<Message> messages = getMessages(message.getGroupId());
        messages.add(message);
        prefs.edit().putString(KEY_MESSAGES_PREFIX + message.getGroupId(), gson.toJson(messages)).apply();

        // update group last message
        List<Group> groups = getGroups();
        for (Group g : groups) {
            if (g.getId().equals(message.getGroupId())) {
                g.setLastMessage(message.getContent());
                g.setLastMessageTime(message.getTimestamp());
                break;
            }
        }
        saveGroups(groups);
    }

    // ========== SETTINGS ==========

    public String getUsername() {
        return prefs.getString(KEY_USERNAME, "");
    }

    public void setUsername(String username) {
        prefs.edit().putString(KEY_USERNAME, username).apply();
    }

    public int getFontSize() {
        return prefs.getInt(KEY_FONT_SIZE, 16);
    }

    public void setFontSize(int size) {
        prefs.edit().putInt(KEY_FONT_SIZE, size).apply();
    }

    public int getFontColor() {
        return prefs.getInt(KEY_FONT_COLOR, 0xFF212121);
    }

    public void setFontColor(int color) {
        prefs.edit().putInt(KEY_FONT_COLOR, color).apply();
    }

    public String getFontFamily() {
        return prefs.getString(KEY_FONT_FAMILY, "DEFAULT");
    }

    public void setFontFamily(String family) {
        prefs.edit().putString(KEY_FONT_FAMILY, family).apply();
    }

    public int getBgColor() {
        return prefs.getInt(KEY_BG_COLOR, 0xFFECEFF1);
    }

    public void setBgColor(int color) {
        prefs.edit().putInt(KEY_BG_COLOR, color).apply();
    }

    public boolean isDarkMode() {
        return prefs.getBoolean(KEY_DARK_MODE, false);
    }

    public void setDarkMode(boolean dark) {
        prefs.edit().putBoolean(KEY_DARK_MODE, dark).apply();
    }

    public String getSendSound() {
        return prefs.getString(KEY_SEND_SOUND, "default");
    }

    public void setSendSound(String sound) {
        prefs.edit().putString(KEY_SEND_SOUND, sound).apply();
    }

    public String getReceiveSound() {
        return prefs.getString(KEY_RECEIVE_SOUND, "default");
    }

    public void setReceiveSound(String sound) {
        prefs.edit().putString(KEY_RECEIVE_SOUND, sound).apply();
    }

    // ========== HELPERS ==========

    private boolean phonesMatch(String a, String b) {
        if (a == null || b == null) return false;
        String na = a.replaceAll("[^0-9]", "");
        String nb = b.replaceAll("[^0-9]", "");
        if (na.equals(nb)) return true;
        // compare last 9 digits
        if (na.length() >= 9 && nb.length() >= 9) {
            return na.substring(na.length() - 9).equals(nb.substring(nb.length() - 9));
        }
        return false;
    }

    public boolean isFirstRun() {
        return prefs.getString(KEY_USERNAME, null) == null;
    }
}
