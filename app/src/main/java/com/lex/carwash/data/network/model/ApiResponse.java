package com.lex.carwash.data.network.model;
import com.google.gson.annotations.SerializedName;
public class ApiResponse<T> {
    @SerializedName("success") public boolean success;
    @SerializedName("message") public String message;
    @SerializedName("data") public T data;
    @SerializedName("pagination") public Pagination pagination;
    public static class Pagination {
        @SerializedName("total") public int total;
        @SerializedName("page") public int page;
        @SerializedName("pages") public int pages;
    }
}
