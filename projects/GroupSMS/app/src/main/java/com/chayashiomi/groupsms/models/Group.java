package com.chayashiomi.groupsms.models;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class Group implements Serializable {
    private String id;
    private String name;
    private String symbol;       // ", *, #, @
    private String imagePath;    // null if none
    private List<Contact> members;
    private long createdAt;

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

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public List<Contact> getMembers() { return members; }
    public void setMembers(List<Contact> members) { this.members = members; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public void addMember(Contact contact) {
        if (!hasMember(contact.getPhoneNumber())) {
            members.add(contact);
        }
    }

    public boolean hasMember(String phone) {
        for (Contact c : members) {
            if (normalizePhone(c.getPhoneNumber()).equals(normalizePhone(phone))) return true;
        }
        return false;
    }

    private String normalizePhone(String phone) {
        if (phone == null) return "";
        return phone.replaceAll("[^0-9+]", "");
    }
}
