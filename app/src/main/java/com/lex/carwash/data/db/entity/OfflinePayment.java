package com.lex.carwash.data.db.entity;

import androidx.room.*;

import java.util.Date;

@Entity(tableName = "offline_payments")
public class OfflinePayment {
    @PrimaryKey(autoGenerate = true)
    public int id;

    @ColumnInfo(name = "transaction_id")
    public int transactionId;  // Local transaction ID

    @ColumnInfo(name = "transaction_uuid")
    public String transactionUuid;

    @ColumnInfo(name = "server_id")
    public int serverId;

    @ColumnInfo(name = "amount")
    public double amount;

    @ColumnInfo(name = "payment_method")
    public String paymentMethod;

    @ColumnInfo(name = "payment_date")
    public long paymentDate;

    @ColumnInfo(name = "synced")
    public boolean synced;
}
