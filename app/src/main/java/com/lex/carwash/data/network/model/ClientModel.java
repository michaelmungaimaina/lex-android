package com.lex.carwash.data.network.model;
import com.google.gson.annotations.SerializedName;
public class ClientModel {
    @SerializedName("id") public int id;
    @SerializedName("name") public String name;
    @SerializedName("phone") public String phone;
    @SerializedName("is_loyalty_member") public boolean isLoyaltyMember;
    @Override public String toString() { return name + " (" + phone + ")"; }
}
