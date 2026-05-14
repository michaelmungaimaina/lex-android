package com.lex.carwash.data.network.model;

import com.google.gson.annotations.SerializedName;

public class MpesaCallback {
    public int id;
    @SerializedName("mpesa_receipt_number") public String receiptNumber;
    @SerializedName("phone_number")         public String phoneNumber;
    public double amount;
    @SerializedName("account_reference")    public String accountReference;
    @SerializedName("transaction_type")     public String transactionType;
    @SerializedName("is_matched")           public boolean isMatched;
    @SerializedName("createdAt")            public String createdAt;
    @SerializedName("branch_id")            public Integer branchId;
}
