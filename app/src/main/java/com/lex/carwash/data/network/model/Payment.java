package com.lex.carwash.data.network.model;

import com.google.gson.annotations.SerializedName;

public class Payment {
    public int id;
    @SerializedName("payment_method") public String paymentMethod;
    public double amount;
    @SerializedName("mpesa_reference") public String mpesaReference;
    @SerializedName("mpesa_phone") public String mpesaPhone;
    @SerializedName("payment_date") public String paymentDate;
    @SerializedName("is_reconciled") public boolean isReconciled;
}
