package com.chiya.groupsms.models;

import java.util.ArrayList;
import java.util.List;

public class Group {
    private String id;
    private String name;
    private String symbol; // ", *, #, @
    private List<String> memberPhones;
    private String imagePath;
    private long lastMessageTime;
    private String lastMessage;

    public Group() {
        this.memberPhones = new ArrayList<>();
    }

    public Group(String id, String name, String symbol) {
        this.id = id;
        this.name = name;
        this.symbol = symbol;
        this.memberPhones = new ArrayList<>();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public List<String> getMemberPhones() { return memberPhones; }
    public void setMemberPhones(List<String> memberPhones) { this.memberPhones = memberPhones; }
    public void addMember(String phone) { this.memberPhones.add(phone); }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public long getLastMessageTime() { return lastMessageTime; }
    public void setLastMessageTime(long lastMessageTime) { this.lastMessageTime = lastMessageTime; }

    public String getLastMessage() { return lastMessage; }
    public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }
}
