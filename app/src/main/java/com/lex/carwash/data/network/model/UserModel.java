package com.lex.carwash.data.network.model;

import com.google.gson.annotations.SerializedName;

public class UserModel {
    public int id;
    @SerializedName("first_name") public String firstName;
    @SerializedName("last_name")  public String lastName;
    public String phone, email, role;
    @SerializedName("branch_id") public int branchId;
    @SerializedName("is_active") public boolean isActive;
    @SerializedName("commission_rate") public double commissionRate;
    @SerializedName("national_id") public String nationalId;
    @SerializedName("bank_account") public String bankAccount;
    @SerializedName("Branch") public Object branch;

    public String getFullName() {
        String fn = firstName != null ? firstName : "";
        String ln = lastName  != null ? lastName  : "";
        return (fn + " " + ln).trim();
    }
}
