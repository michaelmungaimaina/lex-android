package com.lex.carwash.data.network.model;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;

/**
 * Request body for bulk matching carpet jobs with M-PESA payment
 */
public class BulkCarpetMatchRequest {
    @SerializedName("callback_id")
    private int callbackId;

    @SerializedName("carpet_job_ids")
    private List<Integer> carpetJobIds;

    @SerializedName("total_amount")
    private double totalAmount;

    public BulkCarpetMatchRequest() {
        this.carpetJobIds = new ArrayList<>();
    }

    public BulkCarpetMatchRequest(int callbackId, List<Integer> carpetJobIds, double totalAmount) {
        this.callbackId = callbackId;
        this.carpetJobIds = carpetJobIds;
        this.totalAmount = totalAmount;
    }

    // Getters
    public int getCallbackId() {
        return callbackId;
    }

    public List<Integer> getCarpetJobIds() {
        return carpetJobIds;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    // Setters
    public void setCallbackId(int callbackId) {
        this.callbackId = callbackId;
    }

    public void setCarpetJobIds(List<Integer> carpetJobIds) {
        this.carpetJobIds = carpetJobIds;
    }

    public void setTotalAmount(double totalAmount) {
        this.totalAmount = totalAmount;
    }

    // Validation method
    public boolean isValid() {
        return callbackId > 0 &&
                carpetJobIds != null &&
                !carpetJobIds.isEmpty() &&
                totalAmount > 0;
    }

    // Builder pattern
    public static class Builder {
        private int callbackId;
        private List<Integer> carpetJobIds = new ArrayList<>();
        private double totalAmount;

        public Builder callbackId(int callbackId) {
            this.callbackId = callbackId;
            return this;
        }

        public Builder addCarpetJobId(int carpetJobId) {
            this.carpetJobIds.add(carpetJobId);
            return this;
        }

        public Builder addCarpetJobIds(List<Integer> carpetJobIds) {
            this.carpetJobIds.addAll(carpetJobIds);
            return this;
        }

        public Builder totalAmount(double totalAmount) {
            this.totalAmount = totalAmount;
            return this;
        }

        public BulkCarpetMatchRequest build() {
            return new BulkCarpetMatchRequest(callbackId, carpetJobIds, totalAmount);
        }
    }

    @Override
    public String toString() {
        return "BulkCarpetMatchRequest{" +
                "callbackId=" + callbackId +
                ", carpetJobIds=" + carpetJobIds +
                ", totalAmount=" + totalAmount +
                '}';
    }
}