package com.mitmachim.app.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class CategoryResponse {
    @SerializedName("topics") public List<Topic> topics;
    @SerializedName("children") public List<Category> children;
    @SerializedName("name") public String name;
}
