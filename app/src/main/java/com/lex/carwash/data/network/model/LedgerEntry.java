package com.lex.carwash.data.network.model;
import com.google.gson.annotations.SerializedName;
public class LedgerEntry {
    @SerializedName("id") public int id;
    @SerializedName("entry_date") public String entryDate;
    @SerializedName("description") public String description;
    @SerializedName("debit") public double debit;
    @SerializedName("credit") public double credit;
    @SerializedName("balance") public double balance;
    @SerializedName("reference_type") public String referenceType;
}
