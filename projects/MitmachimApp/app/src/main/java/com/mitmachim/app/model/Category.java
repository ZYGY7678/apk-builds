package com.mitmachim.app.model;

import com.google.gson.annotations.SerializedName;

public class Category {
    @SerializedName("cid") public int cid;
    @SerializedName("name") public String name;
    @SerializedName("description") public String description;
    @SerializedName("icon") public String icon;
    @SerializedName("bgColor") public String bgColor;
    @SerializedName("topic_count") public int topicCount;
    @SerializedName("post_count") public int postCount;
}
