package com.chaim.groupsms.models;

import java.util.ArrayList;
import java.util.List;

public class Group {
    private String id;
    private String name;
    private String symbol;
    private List<Contact> members;
    private String imagePath;
    private long createdAt;
    private String lastMessage;
    private long lastMessageTime;

    public Group() {
        this.members = new ArrayList<>();
        this.createdAt = System.currentTimeMillis();
    }

    public Group(String id, String name, String symbol) {
        this();
        this.id = id;
        this.name = name;
        this.symbol = symbol;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public List<Contact> getMembers() { return members; }
    public void setMembers(List<Contact> members) { this.members = members; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public String getLastMessage() { return lastMessage; }
    public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }

    public long getLastMessageTime() { return lastMessageTime; }
    public void setLastMessageTime(long lastMessageTime) { this.lastMessageTime = lastMessageTime; }

    public void addMember(Contact contact) {
        if (members == null) members = new ArrayList<>();
        members.add(contact);
    }

    public int getMemberCount() {
        return members == null ? 0 : members.size();
    }
}
