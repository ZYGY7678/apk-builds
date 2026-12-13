package com.mitmachim.app.model;

import com.google.gson.annotations.SerializedName;

public class Topic {
    @SerializedName("tid") public int tid;
    @SerializedName("title") public String title;
    @SerializedName("postcount") public int postCount;
    @SerializedName("viewcount") public int viewCount;
    @SerializedName("timestampISO") public String timestampISO;
    @SerializedName("user") public User user;
}
