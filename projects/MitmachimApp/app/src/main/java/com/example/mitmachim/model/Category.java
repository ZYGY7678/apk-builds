package com.example.mitmachim.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

/**
 * Maps a NodeBB category object as returned by /api/ and /api/category/:cid
 */
public class Category {

    @SerializedName("cid")
    public int cid;

    @SerializedName("name")
    public String name;

    @SerializedName("description")
    public String description;

    @SerializedName("topic_count")
    public int topicCount;

    @SerializedName("post_count")
    public int postCount;

    @SerializedName("children")
    public List<Category> children;

    @SerializedName("icon")
    public String icon;

    @SerializedName("bgColor")
    public String bgColor;
}
