package com.smsgroups.app;

public class Message {
    public static final int TYPE_SENT = 0;
    public static final int TYPE_RECEIVED = 1;

    public static final int STATUS_SENDING = 0;
    public static final int STATUS_SENT = 1;
    public static final int STATUS_DELIVERED = 2;

    private long id;
    private String text;
    private int type;
    private String senderName;
    private String time;
    private boolean starred;
    private int deliveryStatus;

    public Message(long id, String text, int type, String time) {
        this.id = id;
        this.text = text;
        this.type = type;
        this.time = time;
        this.starred = false;
        this.deliveryStatus = (type == TYPE_SENT) ? STATUS_SENDING : STATUS_SENT;
    }

    public long getId() { return id; }
    public String getText() { return text; }
    public int getType() { return type; }
    public String getSenderName() { return senderName; }
    public void setSenderName(String name) { this.senderName = name; }
    public String getTime() { return time; }
    public boolean isStarred() { return starred; }
    public void setStarred(boolean starred) { this.starred = starred; }
    public int getDeliveryStatus() { return deliveryStatus; }
    public void setDeliveryStatus(int status) { this.deliveryStatus = status; }
}