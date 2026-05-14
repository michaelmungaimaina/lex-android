package com.lex.carwash.data.network.model;
import com.google.gson.annotations.SerializedName;

/** Alias for VehicleTransaction.ServiceLine — used by ExportHelper */
public class TransactionItem {
    public int id;
    @SerializedName("service_id")   public int serviceId;
    @SerializedName("unit_price")   public double unitPrice;
    public ServiceData service;

    public static class ServiceData {
        public int id;
        public String name;
    }
}
