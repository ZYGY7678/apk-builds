package com.aharoni.kvavat.model;

import java.util.ArrayList;
import java.util.List;

public class Group {
    private long id;
    private String name;
    private String symbol;
    private String imagePath;
    private List<Contact> members;

    public Group() {
        members = new ArrayList<>();
    }

    public Group(long id, String name, String symbol, String imagePath) {
        this.id = id;
        this.name = name;
        this.symbol = symbol;
        this.imagePath = imagePath;
        this.members = new ArrayList<>();
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public List<Contact> getMembers() { return members; }
    public void setMembers(List<Contact> members) { this.members = members; }

    public void addMember(Contact contact) { members.add(contact); }
}
