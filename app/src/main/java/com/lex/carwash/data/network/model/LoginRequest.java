package com.lex.carwash.data.network.model;
import com.google.gson.annotations.SerializedName;
public class LoginRequest {
    @SerializedName("last_name") public String last_name;
    @SerializedName("password") public String password;
    public LoginRequest(String last_name, String password) { this.last_name= last_name; this.password=password; }
}
