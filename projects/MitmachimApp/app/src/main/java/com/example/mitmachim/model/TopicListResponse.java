package com.example.mitmachim.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class TopicListResponse {
    @SerializedName("topics")
    public List<Topic> topics;
}
