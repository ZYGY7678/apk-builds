package com.example.mitmachim.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class TopicResponse {
    @SerializedName("tid")
    public int tid;

    @SerializedName("title")
    public String title;

    @SerializedName("posts")
    public List<Post> posts;
}
