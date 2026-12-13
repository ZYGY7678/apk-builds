package com.example.mitmachim.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class CategoryResponse {
    @SerializedName("cid")
    public int cid;

    @SerializedName("name")
    public String name;

    @SerializedName("topics")
    public List<Topic> topics;
}
