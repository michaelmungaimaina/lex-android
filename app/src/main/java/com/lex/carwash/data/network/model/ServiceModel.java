package com.lex.carwash.data.network.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class ServiceModel {
    public int id;
    public String name, description;
    @SerializedName("service_type") public String serviceType;
    @SerializedName("is_active") public boolean isActive = true;
    @SerializedName("ServicePricings") public List<Pricing> pricings;

    public static class Pricing {
        public int id;
        @SerializedName("service_id") public int serviceId;
        @SerializedName("vehicle_model_id") public int vehicleModelId;
        public double price;
        @SerializedName("VehicleModel") public VehicleModelItem vehicleModel;
    }
}
