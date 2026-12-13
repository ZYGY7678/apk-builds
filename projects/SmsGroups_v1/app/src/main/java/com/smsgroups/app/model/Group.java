package com.smsgroups.app.model;

/** A messaging group. {@code code} is the short shared id embedded in every SMS
 *  so other devices can sort the message into the matching group. */
public class Group {
    public long id = -1;
    public String code;
    public String name = "";
    public String description = "";
    public int color;
    public String imageUri;         // optional group photo (content:// or file path)
    public boolean pinned;
    public boolean favorite;
    public boolean muted;
    public boolean archived;
    public boolean hidden;
    public String notifSound;
    public int notifColor;
    public long createdAt;
    public long lastMessageAt;

    // Derived values filled in for the group list (not stored as columns).
    public int participantCount;
    public int unreadCount;
    public String lastMessagePreview;
    public String lastSenderName;
}
