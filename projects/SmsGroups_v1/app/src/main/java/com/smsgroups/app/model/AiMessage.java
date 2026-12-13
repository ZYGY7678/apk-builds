package com.smsgroups.app.model;

/** A single turn in the AI chat (user prompt or model reply). */
public class AiMessage {
    public static final int ST_SENT = 0;      // request was sent to Gemini
    public static final int ST_DELIVERED = 1; // a reply for it has arrived

    public long id;
    public String text;
    public boolean out;   // true = sent by the user, false = reply from Gemini
    public long ts;
    public boolean pending; // true while waiting for the API response
    public int status = ST_SENT; // relevant for "out" messages only

    public AiMessage(String text, boolean out, long ts) {
        this.text = text;
        this.out = out;
        this.ts = ts;
    }
}
