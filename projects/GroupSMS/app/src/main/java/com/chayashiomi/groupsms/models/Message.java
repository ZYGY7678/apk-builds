package com.chayashiomi.groupsms.models;

import java.io.Serializable;

public class Message implements Serializable {
    public static final int TYPE_SENT = 0;
    public static final int TYPE_RECEIVED = 1;

    private String id;
    private String groupId;
    private String senderName;
    private String senderPhone;
    private String content;
    private long timestamp;
    private int type; // TYPE_SENT or TYPE_RECEIVED

    public Message() {}

    public Message(String groupId, String senderName, String senderPhone,
                   String content, int type) {
        this.id = String.valueOf(System.currentTimeMillis());
        this.groupId = groupId;
        this.senderName = senderName;
        this.senderPhone = senderPhone;
        this.content = content;
        this.timestamp = System.currentTimeMillis();
        this.type = type;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getGroupId() { return groupId; }
    public void setGroupId(String groupId) { this.groupId = groupId; }

    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }

    public String getSenderPhone() { return senderPhone; }
    public void setSenderPhone(String senderPhone) { this.senderPhone = senderPhone; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public int getType() { return type; }
    public void setType(int type) { this.type = type; }
}
