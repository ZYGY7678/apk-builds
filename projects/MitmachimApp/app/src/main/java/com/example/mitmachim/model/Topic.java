package com.example.mitmachim.model;

import com.google.gson.annotations.SerializedName;

public class Topic {

    @SerializedName("tid")
    public int tid;

    @SerializedName("title")
    public String title;

    @SerializedName("postcount")
    public int postCount;

    @SerializedName("viewcount")
    public int viewCount;

    @SerializedName("timestampISO")
    public String timestampIso;

    @SerializedName("user")
    public UserRef user;

    public static class UserRef {
        @SerializedName("username")
        public String username;

        @SerializedName("picture")
        public String picture;
    }
}
