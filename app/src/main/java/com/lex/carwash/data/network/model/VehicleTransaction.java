package com.lex.carwash.data.network.model;
import com.google.gson.annotations.SerializedName;
import java.util.List;
public class VehicleTransaction {
    @SerializedName("id") public int id;
    @SerializedName("uuid") public String uuid;
    @SerializedName("branch_id") public int branchId;
    @SerializedName("vehicle_id") public int vehicleId;
    @SerializedName("supervisor_id") public int supervisorId;
    @SerializedName("transaction_date") public String transactionDate;
    @SerializedName("total_amount") public double totalAmount;
    @SerializedName("amount_paid") public double amountPaid;
    @SerializedName("balance") public double balance;
    @SerializedName("payment_status") public String paymentStatus;
    @SerializedName("is_free_wash") public boolean isFreeWash;
    @SerializedName("notes") public String notes;
    @SerializedName("sync_status") public String syncStatus;
    @SerializedName("Vehicle") public VehicleData vehicle;
    @SerializedName("Branch") public BranchData branch;
    @SerializedName("supervisor") public UserData supervisor;
    @SerializedName("TransactionServiceLines") public List<ServiceLine> serviceLines;
    @SerializedName("customerName") public String customerName;

    public static class VehicleData {
        @SerializedName("id") public int id;
        @SerializedName("registration_number") public String registrationNumber;
        @SerializedName("VehicleModel") public VehicleModelData vehicleModel;
        @SerializedName("loyalty_washes") public int loyaltyWashes;
        @SerializedName("loyalty_free_pending") public boolean loyaltyFreePending;
    }
    public static class VehicleModelData {
        @SerializedName("id") public int id;
        @SerializedName("name") public String name;
    }
    public static class BranchData {
        @SerializedName("id") public int id;
        @SerializedName("name") public String name;
    }
    public static class UserData {
        @SerializedName("id") public int id;
        @SerializedName("first_name") public String firstName;
        @SerializedName("last_name") public String lastName;
    }
    public static class ServiceLine {
        @SerializedName("id") public int id;
        @SerializedName("service_id") public int serviceId;
        @SerializedName("unit_price") public double unitPrice;
        @SerializedName("total_commission") public double totalCommission;
        @SerializedName("Service") public ServiceData service;
        @SerializedName("TransactionAttendants") public List<AttendantData> attendants;
    }
    public static class ServiceData {
        @SerializedName("id") public int id;
        @SerializedName("name") public String name;
    }
    public static class AttendantData {
        @SerializedName("id") public int id;
        @SerializedName("attendant_id") public int attendantId;
        @SerializedName("commission_amount") public double commissionAmount;
        @SerializedName("commission_status") public String commissionStatus;
        @SerializedName("attendant") public UserData attendant;
    }
}
