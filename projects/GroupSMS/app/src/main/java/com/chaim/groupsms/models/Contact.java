package com.chaim.groupsms.models;

public class Contact {
    private String id;
    private String name;
    private String phone;
    private String imagePath;

    public Contact() {}

    public Contact(String id, String name, String phone) {
        this.id = id;
        this.name = name;
        this.phone = phone;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public String getInitial() {
        if (name != null && !name.isEmpty()) {
            return String.valueOf(name.charAt(0)).toUpperCase();
        }
        return "?";
    }

    public String normalizePhone() {
        if (phone == null) return "";
        String normalized = phone.replaceAll("[^0-9+]", "");
        if (normalized.startsWith("0") && normalized.length() == 10) {
            normalized = "+972" + normalized.substring(1);
        }
        return normalized;
    }
}
