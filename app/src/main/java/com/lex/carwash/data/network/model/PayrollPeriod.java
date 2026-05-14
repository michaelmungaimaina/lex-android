package com.lex.carwash.data.network.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class PayrollPeriod {
    public int id;
    @SerializedName("branch_id")       public int branchId;
    @SerializedName("period_start")    public String periodStart;
    @SerializedName("period_end")      public String periodEnd;
    public String status;
    @SerializedName("total_commissions") public double totalCommissions;
    @SerializedName("total_deductions") public double totalDeductions;
    @SerializedName("total_net_pay")    public double totalNetPay;
    @SerializedName("PayrollLines")     public List<PayrollLine> lines;

    public static class PayrollLine {
        public int id;
        @SerializedName("attendant_id") public int attendantId;
        @SerializedName("gross_commissions") public double grossCommissions;
        @SerializedName("total_deductions")  public double totalDeductions;
        @SerializedName("net_pay")           public double netPay;
        @SerializedName("User")              public UserModel attendant;
    }
}
