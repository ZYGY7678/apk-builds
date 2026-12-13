package com.example.mitmachim.model;

import com.google.gson.annotations.SerializedName;

public class Post {

    @SerializedName("pid")
    public int pid;

    @SerializedName("content")
    public String content;

    @SerializedName("timestampISO")
    public String timestampIso;

    @SerializedName("user")
    public Topic.UserRef user;
}
