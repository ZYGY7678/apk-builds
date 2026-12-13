package com.chayasms.groupsms.models;
import java.util.ArrayList;
import java.util.List;

public class Group {
    private String id, name, symbol, imagePath, lastMessagePreview;
    private List<String> memberPhones;
    private long lastMessageTime;

    public Group() { memberPhones = new ArrayList<>(); }
    public Group(String id, String name, String symbol) {
        this.id = id; this.name = name; this.symbol = symbol;
        this.memberPhones = new ArrayList<>();
    }
    public String getId() { return id; } public void setId(String id) { this.id = id; }
    public String getName() { return name; } public void setName(String name) { this.name = name; }
    public String getSymbol() { return symbol; } public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getImagePath() { return imagePath; } public void setImagePath(String p) { this.imagePath = p; }
    public List<String> getMemberPhones() { return memberPhones; }
    public void setMemberPhones(List<String> m) { this.memberPhones = m; }
    public long getLastMessageTime() { return lastMessageTime; }
    public void setLastMessageTime(long t) { this.lastMessageTime = t; }
    public String getLastMessagePreview() { return lastMessagePreview; }
    public void setLastMessagePreview(String p) { this.lastMessagePreview = p; }
}