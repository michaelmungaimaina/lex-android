package com.lex.carwash.data.db.entity;
import androidx.room.*;

@Entity(tableName = "local_transactions",
        indices = {@Index(value = "uuid", unique = true)})
public class LocalTransaction {
    @PrimaryKey(autoGenerate = true) public int id;
    @ColumnInfo(name = "uuid") public String uuid;
    @ColumnInfo(name = "branch_id") public int branchId;
    @ColumnInfo(name = "vehicle_id") public Integer vehicleId;
    @ColumnInfo(name = "vehicle_registration") public String vehicleRegistration;
    @ColumnInfo(name = "vehicle_model_id") public int vehicleModelId;
    @ColumnInfo(name = "vehicle_model_name") public String vehicleModelName;
    @ColumnInfo(name = "supervisor_id") public int supervisorId;
    @ColumnInfo(name = "transaction_date") public long transactionDate;
    @ColumnInfo(name = "total_amount") public double totalAmount;
    @ColumnInfo(name = "amount_paid") public double amountPaid;
    @ColumnInfo(name = "payment_status") public String paymentStatus;
    @ColumnInfo(name = "payment_method") public String paymentMethod;
    @ColumnInfo(name = "mpesa_reference") public String mpesaReference;
    @ColumnInfo(name = "services_json") public String servicesJson;
    @ColumnInfo(name = "notes") public String notes;
    @ColumnInfo(name = "sync_status") public String syncStatus;  // PENDING, SYNCED, CONFLICT
    @ColumnInfo(name = "server_id") public Integer serverId;
    @ColumnInfo(name = "created_at") public long createdAt;
}
