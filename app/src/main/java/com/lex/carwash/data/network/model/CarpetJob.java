package com.lex.carwash.data.network.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class CarpetJob {
    public int id;
    public String uuid;
    @SerializedName("branch_id")    public int branchId;
    @SerializedName("client_id")    public int clientId;
    @SerializedName("job_date")     public String jobDate;
    @SerializedName("carpet_type")  public String carpetType;
    @SerializedName("square_footage") public double squareFootage;
    @SerializedName("price_per_sqft") public double pricePerSqft;
    @SerializedName("total_amount") public double totalAmount;
    @SerializedName("amount_paid")  public double amountPaid;
    public double balance;
    @SerializedName("payment_status") public String paymentStatus;
    @SerializedName("photo_url")    public String photoUrl;
    public String notes;
    @SerializedName("discount_amount") public double discountAmount;
    @SerializedName("discount_reason") public String discountReason;
    // Relations
    @SerializedName("Client")   public ClientModel client;
    @SerializedName("Payments") public List<Payment> Payments;
    @SerializedName("CarpetJobAttendants") public List<CarpetAttendant> attendants;

    public static class CarpetAttendant {
        @com.google.gson.annotations.SerializedName("attendant_id") public int attendantId;
        @com.google.gson.annotations.SerializedName("commission_amount") public double commissionAmount;
        @com.google.gson.annotations.SerializedName("commission_status") public String commissionStatus;
        @com.google.gson.annotations.SerializedName("attendant") public AttendantInfo attendant;
        public static class AttendantInfo {
            @com.google.gson.annotations.SerializedName("first_name") public String firstName;
            @com.google.gson.annotations.SerializedName("last_name")  public String lastName;
            public String getFullName() { return (firstName != null ? firstName : "") + " " + (lastName != null ? lastName : ""); }
        }
    }

}