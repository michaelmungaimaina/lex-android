package com.lex.carwash.data.network.model;
import com.google.gson.annotations.SerializedName;
public class LoginResponse {
    @SerializedName("success") public boolean success;
    @SerializedName("token") public String token;
    @SerializedName("refresh_token") public String refreshToken;
    @SerializedName("user") public UserData user;
    public static class UserData {
        @SerializedName("id") public int id;
        @SerializedName("name") public String name;
        @SerializedName("role") public String role;
        @SerializedName("branch_id") public int branchId;
        @SerializedName("branch_name") public String branchName;
        @SerializedName("phone") public String phone;
    }
}
