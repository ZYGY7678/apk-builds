package com.example.mitmachim.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class HomeResponse {
    @SerializedName("categories")
    public List<Category> categories;
}
