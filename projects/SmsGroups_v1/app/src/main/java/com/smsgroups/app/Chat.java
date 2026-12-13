package com.smsgroups.app;

import java.util.ArrayList;
import java.util.List;

public class Chat {
    public static final String TYPE_PRIVATE = "private";
    public static final String TYPE_GROUP = "group";

    private long id;
    private String type;
    private String name;
    private String phone;
    private List<String> members;
    private List<Message> messages;

    public Chat(long id, String type, String name) {
        this.id = id;
        this.type = type;
        this.name = name;
        this.members = new ArrayList<>();
        this.messages = new ArrayList<>();
    }

    public long getId() { return id; }
    public String getType() { return type; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public List<String> getMembers() { return members; }
    public List<Message> getMessages() { return messages; }

    public void addMember(String phone) { members.add(phone); }
    public void addMessage(Message msg) { messages.add(msg); }
    public void removeMessage(Message msg) { messages.remove(msg); }

    public String getAvatarText() {
        String[] parts = name.split(" ");
        if (parts.length >= 2) {
            return String.valueOf(parts[0].charAt(0)) + parts[1].charAt(0);
        }
        return name.length() >= 2 ? name.substring(0, 2) : name;
    }

    public String getPrefix() {
        return type.equals(TYPE_PRIVATE) ? "." : "@";
    }

    public String getLastMessagePreview() {
        if (messages.isEmpty()) return "";
        Message last = messages.get(messages.size() - 1);
        String text = last.getText();
        return text.length() > 30 ? text.substring(0, 30) + "…" : text;
    }
}
