package com.lex.carwash.data.network.model;
import com.google.gson.annotations.SerializedName;
import java.util.List;
public class SyncModels {
    public static class SyncPushRequest {
        @SerializedName("transactions") public List<SyncTransaction> transactions;
        @SerializedName("carpet_jobs") public List<SyncCarpetJob> carpetJobs;
    }
    public static class SyncTransaction {
        @SerializedName("uuid") public String uuid;
        @SerializedName("branch_id") public int branchId;
        @SerializedName("vehicle_id") public Integer vehicleId;
        @SerializedName("vehicle_registration") public String vehicleRegistration;
        @SerializedName("vehicle_model_id") public int vehicleModelId;
        @SerializedName("supervisor_id") public int supervisorId;
        @SerializedName("transaction_date") public String transactionDate;
        @SerializedName("total_amount") public double totalAmount;
        @SerializedName("payment_status") public String paymentStatus;
        @SerializedName("services") public List<SyncService> services;
    }
    public static class SyncService {
        @SerializedName("service_id") public int serviceId;
        @SerializedName("vehicle_model_id") public int vehicleModelId;
        @SerializedName("unit_price") public double unitPrice;
        @SerializedName("commission_per_attendant") public double commissionPerAttendant;
        @SerializedName("attendant_ids") public List<Integer> attendantIds;
    }
    public static class SyncCarpetJob {
        @SerializedName("uuid") public String uuid;
        @SerializedName("branch_id") public int branchId;
        @SerializedName("supervisor_id") public int supervisorId;
        @SerializedName("client_id")    public Integer clientId;    // ← Integer, sends null not 0
        @SerializedName("client_name")  public String  clientName;  // ← NEW
        @SerializedName("client_phone") public String  clientPhone; // ← NEW
        @SerializedName("job_date") public String jobDate;
        @SerializedName("carpet_type") public String carpetType;
        @SerializedName("square_footage") public double squareFootage;
        @SerializedName("price_per_sqft") public double pricePerSqft;
        @SerializedName("total_amount") public double totalAmount;
        @SerializedName("attendant_ids") public List<Integer> attendantIds;
        @SerializedName("commission_per_attendant") public double commissionPerAttendant;
        @SerializedName("notes")        public String  notes;        // ← NEW
    }
    public static class SyncPushResponse {
        @SerializedName("success") public boolean success;
        @SerializedName("results") public SyncResults results;
        public static class SyncResults {
            @SerializedName("transactions") public List<SyncResult> transactions;
            @SerializedName("carpet_jobs") public List<SyncResult> carpetJobs;
            @SerializedName("errors") public List<SyncError> errors;
        }
        public static class SyncResult {
            @SerializedName("uuid") public String uuid;
            @SerializedName("status") public String status;
            @SerializedName("id") public Integer id;
        }
        public static class SyncError {
            @SerializedName("uuid") public String uuid;
            @SerializedName("error") public String error;
        }
    }
    public static class SyncPullResponse {
        @SerializedName("success") public boolean success;
        @SerializedName("data") public SyncPullData data;
        public static class SyncPullData {
            @SerializedName("services") public List<ServiceModel> services;
            @SerializedName("vehicle_models") public List<VehicleModelItem> vehicleModels;
            @SerializedName("users") public List<UserModel> users;
            @SerializedName("sync_timestamp") public String syncTimestamp;
        }
    }
    public static class PaymentRequest {
        @SerializedName("payment_method") public String paymentMethod;
        @SerializedName("amount") public double amount;
        @SerializedName("mpesa_reference") public String mpesaReference;
        @SerializedName("mpesa_phone") public String mpesaPhone;
        @SerializedName("card_reference") public String cardReference;
        @SerializedName("notes") public String notes;
        @SerializedName("payment_status") public String paymentStatus;
    }
    public static class VehicleLookupRequest {
        @SerializedName("registration_number") public String registrationNumber;
        @SerializedName("vehicle_model_id") public int vehicleModelId;
        @SerializedName("client_id") public Integer clientId;
    }
    public static class CreateTransactionRequest {
        @SerializedName("vehicle_id") public int vehicleId;
        @SerializedName("branch_id") public int branchId;
        @SerializedName("transaction_date") public String transactionDate;
        @SerializedName("services") public List<ServiceRequest> services;
        @SerializedName("notes") public String notes;
        public static class ServiceRequest {
            @SerializedName("service_id") public int serviceId;
            @SerializedName("vehicle_model_id") public int vehicleModelId;
            @SerializedName("unit_price") public double unitPrice;
            @SerializedName("attendant_ids") public List<Integer> attendantIds;
        }
    }
}
