package com.lex.carwash.data.network.model;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

/**
 * Request body for bulk matching vehicle transactions with M-PESA payment
 */
public class BulkVehicleMatchRequest {
    @SerializedName("callback_id")
    private int callbackId;

    @SerializedName("transaction_ids")
    private List<Integer> transactionIds;

    @SerializedName("total_amount")
    private double totalAmount;

    public BulkVehicleMatchRequest() {
        this.transactionIds = new ArrayList<>();
    }

    public BulkVehicleMatchRequest(int callbackId, List<Integer> transactionIds, double totalAmount) {
        this.callbackId = callbackId;
        this.transactionIds = transactionIds;
        this.totalAmount = totalAmount;
    }

    // Getters
    public int getCallbackId() {
        return callbackId;
    }

    public List<Integer> getTransactionIds() {
        return transactionIds;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    // Setters
    public void setCallbackId(int callbackId) {
        this.callbackId = callbackId;
    }

    public void setTransactionIds(List<Integer> transactionIds) {
        this.transactionIds = transactionIds;
    }

    public void setTotalAmount(double totalAmount) {
        this.totalAmount = totalAmount;
    }

    // Validation method
    public boolean isValid() {
        return callbackId > 0 &&
                transactionIds != null &&
                !transactionIds.isEmpty() &&
                totalAmount > 0;
    }

    // Builder pattern
    public static class Builder {
        private int callbackId;
        private List<Integer> transactionIds = new ArrayList<>();
        private double totalAmount;

        public Builder callbackId(int callbackId) {
            this.callbackId = callbackId;
            return this;
        }

        public Builder addTransactionId(int transactionId) {
            this.transactionIds.add(transactionId);
            return this;
        }

        public Builder addTransactionIds(List<Integer> transactionIds) {
            this.transactionIds.addAll(transactionIds);
            return this;
        }

        public Builder totalAmount(double totalAmount) {
            this.totalAmount = totalAmount;
            return this;
        }

        public BulkVehicleMatchRequest build() {
            return new BulkVehicleMatchRequest(callbackId, transactionIds, totalAmount);
        }
    }

    @Override
    public String toString() {
        return "BulkVehicleMatchRequest{" +
                "callbackId=" + callbackId +
                ", transactionIds=" + transactionIds +
                ", totalAmount=" + totalAmount +
                '}';
    }
}