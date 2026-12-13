package com.aharoni.kvavat.model;

public class Contact {
    private long id;
    private String name;
    private String phone;
    private String imagePath;

    public Contact() {}

    public Contact(long id, String name, String phone, String imagePath) {
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.imagePath = imagePath;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public String getInitials() {
        if (name == null || name.isEmpty()) return "?";
        String[] parts = name.trim().split("\\s+");
        if (parts.length >= 2) {
            return String.valueOf(parts[0].charAt(0)) + String.valueOf(parts[1].charAt(0));
        }
        return String.valueOf(name.charAt(0));
    }
}
