package com.lex.carwash.data.db.entity;
import androidx.room.*;

@Entity(tableName = "local_carpet_jobs",
        indices = {@Index(value = "uuid", unique = true)})
public class LocalCarpetJob {
    @PrimaryKey(autoGenerate = true) public int id;
    @ColumnInfo(name = "uuid") public String uuid;
    @ColumnInfo(name = "branch_id") public int branchId;
    @ColumnInfo(name = "supervisor_id") public int supervisorId;
    @ColumnInfo(name = "client_id") public int clientId;
    @ColumnInfo(name = "client_name") public String clientName;
    @ColumnInfo(name = "client_phone") public String clientPhone;
    @ColumnInfo(name = "job_date") public long jobDate;
    @ColumnInfo(name = "carpet_type") public String carpetType;
    @ColumnInfo(name = "square_footage") public double squareFootage;
    @ColumnInfo(name = "price_per_sqft") public double pricePerSqft;
    @ColumnInfo(name = "total_amount") public double totalAmount;
    @ColumnInfo(name = "amount_paid") public double amountPaid;
    @ColumnInfo(name = "payment_status") public String paymentStatus;
    @ColumnInfo(name = "photo_local_path") public String photoLocalPath;
    @ColumnInfo(name = "attendant_ids_json") public String attendantIdsJson;
    @ColumnInfo(name = "commission_per_attendant") public double commissionPerAttendant;
    @ColumnInfo(name = "notes") public String notes;
    @ColumnInfo(name = "sync_status") public String syncStatus;
    @ColumnInfo(name = "server_id") public Integer serverId;
    @ColumnInfo(name = "created_at") public long createdAt;
}
