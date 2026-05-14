package com.lex.carwash.data.network.model;

import com.google.gson.annotations.SerializedName;

public class SavingsTransaction {
    public int id;
    @SerializedName("savings_account_id") public int savingsAccountId;
    @SerializedName("attendant_id")       public int attendantId;
    @SerializedName("branch_id")          public int branchId;
    public String type;          // DEDUCTION | DEPOSIT | WITHDRAWAL | ADJUSTMENT
    public double amount;
    @SerializedName("balance_after")      public double balanceAfter;
    public String description;
    @SerializedName("reference_type")     public String referenceType;
    @SerializedName("reference_id")       public Integer referenceId;
    @SerializedName("recorded_at")        public String recordedAt;
    @SerializedName("SavingsAccount")     public SavingsAccount account;
    @SerializedName("recorder")           public UserModel recorder;

    /** True for credit entries (adding money) */
    public boolean isCredit() {
        return "DEDUCTION".equals(type) || "DEPOSIT".equals(type);
    }
}
