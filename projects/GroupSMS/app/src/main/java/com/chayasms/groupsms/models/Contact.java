package com.chayasms.groupsms.models;

public class Contact {
    private String name, phone, imagePath;
    private boolean selected;

    public Contact(String name, String phone) { this.name = name; this.phone = phone; }
    public String getName() { return name; } public void setName(String n) { this.name = n; }
    public String getPhone() { return phone; } public void setPhone(String p) { this.phone = p; }
    public String getImagePath() { return imagePath; } public void setImagePath(String p) { this.imagePath = p; }
    public boolean isSelected() { return selected; } public void setSelected(boolean s) { this.selected = s; }
    public String getInitial() {
        if (name != null && !name.isEmpty()) return String.valueOf(name.charAt(0)).toUpperCase();
        return "?";
    }
}