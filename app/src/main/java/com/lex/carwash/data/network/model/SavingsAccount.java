package com.lex.carwash.data.network.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class SavingsAccount {
    public int id;
    @SerializedName("attendant_id")      public int attendantId;
    @SerializedName("branch_id")         public int branchId;
    public String name;
    public String description;
    public String status;   // ACTIVE, PAUSED, CLOSED

    // Auto-deduction settings
    @SerializedName("auto_deduct_enabled") public boolean autoDeductEnabled;
    @SerializedName("auto_deduct_type")    public String  autoDeductType;   // FIXED | PERCENTAGE
    @SerializedName("auto_deduct_value")   public double  autoDeductValue;

    // Running totals
    public double balance;
    @SerializedName("total_saved")       public double totalSaved;
    @SerializedName("total_withdrawn")   public double totalWithdrawn;

    // Goal
    @SerializedName("goal_amount")  public Double goalAmount;
    @SerializedName("goal_name")    public String goalName;

    @SerializedName("createdAt")    public String createdAt;

    // Relations
    @SerializedName("attendant")    public UserModel attendant;
    @SerializedName("SavingsTransactions") public List<SavingsTransaction> transactions;

    /** Progress towards goal, 0–1 */
    public float goalProgress() {
        if (goalAmount == null || goalAmount <= 0) return 0f;
        return (float)(balance / goalAmount);
    }

    /** Human-readable auto-deduction label */
    public String autoDeductLabel() {
        if (!autoDeductEnabled) return "No auto-deduction";
        if ("PERCENTAGE".equals(autoDeductType)) return String.format("%.0f%% of net pay", autoDeductValue);
        return String.format("KES %.0f per payroll", autoDeductValue);
    }
}
