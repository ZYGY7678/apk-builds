package com.user.smsgroups;

public class Member {
    public long id;
    public String name;
    public String phone;

    @Override
    public String toString() {
        return name + " (" + phone + ")";
    }
}
