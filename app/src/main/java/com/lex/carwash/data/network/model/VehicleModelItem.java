package com.lex.carwash.data.network.model;
import androidx.annotation.NonNull;

import com.google.gson.annotations.SerializedName;
public class VehicleModelItem {
    @SerializedName("id") public int id;
    @SerializedName("name") public String name;
    @NonNull
    @Override public String toString() { return name; }
}
