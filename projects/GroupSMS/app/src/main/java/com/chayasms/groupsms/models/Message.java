package com.chayasms.groupsms.models;

public class Message {
    public static final int TYPE_SENT = 0;
    public static final int TYPE_RECEIVED = 1;
    private String id, groupId, senderName, senderPhone, content;
    private long timestamp;
    private int type;

    public Message() {}
    public Message(String groupId, String senderName, String senderPhone,
                   String content, long timestamp, int type) {
        this.id = String.valueOf(timestamp) + senderPhone;
        this.groupId = groupId; this.senderName = senderName;
        this.senderPhone = senderPhone; this.content = content;
        this.timestamp = timestamp; this.type = type;
    }
    public String getId() { return id; } public void setId(String id) { this.id = id; }
    public String getGroupId() { return groupId; } public void setGroupId(String g) { this.groupId = g; }
    public String getSenderName() { return senderName; } public void setSenderName(String s) { this.senderName = s; }
    public String getSenderPhone() { return senderPhone; } public void setSenderPhone(String s) { this.senderPhone = s; }
    public String getContent() { return content; } public void setContent(String c) { this.content = c; }
    public long getTimestamp() { return timestamp; } public void setTimestamp(long t) { this.timestamp = t; }
    public int getType() { return type; } public void setType(int t) { this.type = t; }
}