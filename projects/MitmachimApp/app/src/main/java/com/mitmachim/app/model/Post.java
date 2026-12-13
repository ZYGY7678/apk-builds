package com.mitmachim.app.model;

import com.google.gson.annotations.SerializedName;

public class Post {
    @SerializedName("pid") public int pid;
    @SerializedName("tid") public int tid;
    @SerializedName("content") public String content;
    @SerializedName("timestampISO") public String timestampISO;
    @SerializedName("user") public User user;
}
