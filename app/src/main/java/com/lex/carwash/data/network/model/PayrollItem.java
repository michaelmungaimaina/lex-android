package com.lex.carwash.data.network.model;

import com.google.gson.annotations.SerializedName;

public class PayrollItem {
    public int id;
    @SerializedName("attendant_id")   public int attendantId;
    @SerializedName("deduction_type") public String deductionType;
    public String description;
    @SerializedName("total_amount")     public double totalAmount;
    @SerializedName("remaining_amount") public double remainingAmount;
    @SerializedName("deduction_method") public String deductionMethod;
    @SerializedName("deduction_value")  public double deductionValue;
    @SerializedName("is_cleared")       public Boolean isCleared;
    // From join
    @SerializedName("attendant_name")   public String attendantName;
    // Payroll line fields
    @SerializedName("gross_commissions") public double grossCommissions;
    @SerializedName("net_pay")           public double netPay;
}
