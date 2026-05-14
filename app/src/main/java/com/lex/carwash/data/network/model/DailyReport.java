package com.lex.carwash.data.network.model;
import com.google.gson.annotations.SerializedName;
import java.util.List;
public class DailyReport {
    @SerializedName("date") public String date;
    @SerializedName("carwash") public CarwashStats carwash;
    @SerializedName("carpet") public CarpetStats carpet;
    @SerializedName("payment_breakdown") public List<PaymentBreakdown> paymentBreakdown;
    public static class CarwashStats {
        @SerializedName("total_transactions") public int totalTransactions;
        @SerializedName("total_revenue") public double totalRevenue;
        @SerializedName("total_collected") public double totalCollected;
        @SerializedName("total_outstanding") public double totalOutstanding;
    }
    public static class CarpetStats {
        @SerializedName("total_jobs") public int totalJobs;
        @SerializedName("total_revenue") public double totalRevenue;
        @SerializedName("total_collected") public double totalCollected;
    }
    public static class PaymentBreakdown {
        @SerializedName("payment_method") public String paymentMethod;
        @SerializedName("total") public double total;
    }
}
