package com.mitmachim.app.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class TopicResponse {
    @SerializedName("title") public String title;
    @SerializedName("posts") public List<Post> posts;
}
