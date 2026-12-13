package com.aharoni.kvavat.model;

public class Message {
    public static final int TYPE_SENT = 0;
    public static final int TYPE_RECEIVED = 1;

    private long id;
    private long groupId;
    private String senderName;
    private String senderPhone;
    private String content;
    private long timestamp;
    private int type; // TYPE_SENT or TYPE_RECEIVED

    public Message() {}

    public Message(long id, long groupId, String senderName, String senderPhone,
                   String content, long timestamp, int type) {
        this.id = id;
        this.groupId = groupId;
        this.senderName = senderName;
        this.senderPhone = senderPhone;
        this.content = content;
        this.timestamp = timestamp;
        this.type = type;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getGroupId() { return groupId; }
    public void setGroupId(long groupId) { this.groupId = groupId; }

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
