package com.chiya.groupsms.models;

public class Message {
    private String id;
    private String groupId;
    private String senderName;
    private String senderPhone;
    private String content;
    private long timestamp;
    private boolean isOutgoing;

    public Message() {}

    public Message(String groupId, String senderName, String senderPhone, String content, long timestamp, boolean isOutgoing) {
        this.id = String.valueOf(timestamp);
        this.groupId = groupId;
        this.senderName = senderName;
        this.senderPhone = senderPhone;
        this.content = content;
        this.timestamp = timestamp;
        this.isOutgoing = isOutgoing;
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

    public boolean isOutgoing() { return isOutgoing; }
    public void setOutgoing(boolean outgoing) { isOutgoing = outgoing; }
}
