package com.user.smsgroups;

public class Group {
    public long id;
    public String name;
    public String marker;   // hidden marker char, never shown to user
    public String myName;   // how I sign my messages in this group
    public int memberCount;
}
