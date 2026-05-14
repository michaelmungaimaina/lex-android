package com.lex.carwash.data.network;

import com.lex.carwash.data.network.model.*;
import java.util.*;
import retrofit2.Call;
import retrofit2.http.*;

public interface ApiService {

    // ── Auth ──
    @POST("auth/login")
    Call<LoginResponse> login(@Body LoginRequest body);

    @POST("auth/refresh")
    Call<LoginResponse> refresh(@Body LoginRequest body);

    @POST("auth/logout")
    Call<ApiResponse<Object>> logout(@Body Map<String,Object> body);

    @GET("auth/me")
    Call<ApiResponse<UserModel>> getMe();

    @POST("auth/change-password")
    Call<ApiResponse<Object>> changePassword(@Body Map<String,Object> body);

    // ── Users ──
    @GET("users")
    Call<ApiResponse<List<UserModel>>> getUsers(@Query("branch_id") Integer branchId,
                                                 @Query("role") String role);

    @GET("users/{id}")
    Call<ApiResponse<UserModel>> getUser(@Path("id") int id);

    @POST("users")
    Call<ApiResponse<UserModel>> createUser(@Body Map<String,Object> body);

    @PUT("users/{id}")
    Call<ApiResponse<UserModel>> updateUser(@Path("id") int id, @Body Map<String,Object> body);

    @POST("users/{id}/reset-password")
    Call<ApiResponse<Object>> resetPassword(@Path("id") int id, @Body Map<String,Object> body);

    @DELETE("users/{id}")
    Call<ApiResponse<Object>> deactivateUser(@Path("id") int id);

    // ── Branches ──
    @GET("branches")
    Call<ApiResponse<List<Object>>> getBranches();

    // ── Services ──
    @GET("services")
    Call<ApiResponse<List<ServiceModel>>> getServices(@Query("service_type") String type);

    @GET("services/{id}")
    Call<ApiResponse<ServiceModel>> getService(@Path("id") int id);

    @POST("services")
    Call<ApiResponse<ServiceModel>> createService(@Body Map<String,Object> body);

    @PUT("services/{id}")
    Call<ApiResponse<ServiceModel>> updateService(@Path("id") int id, @Body Map<String,Object> body);

    @POST("services/{id}/pricing")
    Call<ApiResponse<Object>> upsertPricing(@Path("id") int id, @Body Map<String,Object> body);

    @GET("services/vehicle-models")
    Call<ApiResponse<List<VehicleModelItem>>> listVehicleModels();

    @POST("services/vehicle-models")
    Call<ApiResponse<VehicleModelItem>> createVehicleModel(@Body Map<String,Object> body);

    // ── Clients ──
    @GET("clients")
    Call<ApiResponse<List<ClientModel>>> getClients(@Query("search") String search);

    @GET("clients")
    Call<ApiResponse<List<ClientModel>>> searchClients(@Query("search") String search);

    @POST("clients")
    Call<ApiResponse<ClientModel>> createClient(@Body Map<String,Object> body);

    @POST("clients/{id}/loyalty")
    Call<ApiResponse<Object>> enrollLoyalty(@Path("id") int id);

    // ── Vehicles ──
    @POST("vehicles/lookup")
    Call<ApiResponse<Object>> lookupVehicle(@Body Map<String,Object> body);

    @POST("vehicles/transactions")
    Call<ApiResponse<VehicleTransaction>> createTransaction(@Body Map<String,Object> body);

    @GET("vehicles/transactions")
    Call<ApiResponse<List<VehicleTransaction>>> getTransactions(
            @Query("branch_id") Integer branchId,
            @Query("payment_status") String status,
            @Query("date") String date,
            @Query("page") int page,
            @Query("limit") int limit);

    @GET("vehicles/transactions/{id}")
    Call<ApiResponse<VehicleTransaction>> getTransaction(@Path("id") int id);

    @POST("vehicles/transactions/{id}/payment")
    Call<ApiResponse<Object>> recordVehiclePayment(@Path("id") int id, @Body SyncModels.PaymentRequest body);

    @POST("vehicles/transactions/{id}/discount")
    Call<ApiResponse<Object>> applyDiscount(@Path("id") int id, @Body Map<String,Object> body);

    @GET("vehicles/history/{reg}")
    Call<ApiResponse<Object>> getVehicleHistory(@Path("reg") String reg);

    // ── Carpet ──
    @GET("carpet")
    Call<ApiResponse<List<CarpetJob>>> getCarpetJobs(@Query("branch_id") Integer branchId,
                                                      @Query("payment_status") String status,
                                                      @Query("page") int page);

    @GET("carpet/{id}")
    Call<ApiResponse<CarpetJob>> getCarpetJob(@Path("id") int id);

    @POST("carpet")
    Call<ApiResponse<CarpetJob>> createCarpetJob(@Body Map<String,Object> body);

    @POST("carpet/batch")
    Call<ApiResponse<Object>> createCarpetBatch(@Body Map<String,Object> body);

    @POST("carpet/{id}/payment")
    Call<ApiResponse<Object>> recordCarpetPayment(@Path("id") int id, @Body Map<String,Object> body);

    @POST("carpet/{id}/discount")
    Call<ApiResponse<Object>> approveCarpetDiscount(@Path("id") int id, @Body Map<String,Object> body);

    // ── Payments ──
    @POST("payments/mpesa/stk")
    Call<ApiResponse<Object>> initiateSTK(@Body Map<String,Object> body);

    @GET("payments/mpesa/unmatched")
    Call<ApiResponse<List<MpesaCallback>>> getUnmatched();

    @POST("payments/mpesa/manual-match")
    Call<ApiResponse<Object>> manualMatch(@Body ManualMatchRequest body);

    @POST("payments/deposits")
    Call<ApiResponse<Object>> createDeposit(@Body Map<String,Object> body);

    @GET("payments/deposits")
    Call<ApiResponse<List<Object>>> getDeposits(@Query("branch_id") Integer branchId);

    // ── Payroll ──
    @GET("payroll/runs")
    Call<ApiResponse<List<PayrollPeriod>>> getPayrollRuns(@Query("branch_id") Integer branchId,
                                                           @Query("status") String status);

    @GET("payroll/runs/{id}")
    Call<ApiResponse<PayrollPeriod>> getPayrollRun(@Path("id") int id);

    @POST("payroll/runs")
    Call<ApiResponse<PayrollPeriod>> createPayrollRun(@Body Map<String,Object> body);

    @POST("payroll/runs/{id}/approve")
    Call<ApiResponse<Object>> approvePayroll(@Path("id") int id);

    @POST("payroll/runs/{id}/pay")
    Call<ApiResponse<Object>> markPayrollPaid(@Path("id") int id);

    @GET("payroll/deductions")
    Call<ApiResponse<List<PayrollItem>>> getDeductions(@Query("attendant_id") Integer attId,
                                                        @Query("is_cleared") Boolean cleared);

    @POST("payroll/deductions")
    Call<ApiResponse<Object>> createDeduction(@Body Map<String,Object> body);

    @GET("payroll/ledger/{attendant_id}")
    Call<ApiResponse<List<com.lex.carwash.data.network.model.LedgerEntry>>> getLedger(@Path("attendant_id") int id);

    @GET("payroll/ledger/{attendant_id}")
    Call<ApiResponse<List<Object>>> getAttendantLedger(@Path("attendant_id") int id);

    @GET("payroll/summary/{attendant_id}")
    Call<ApiResponse<Object>> getAttendantSummary(@Path("attendant_id") int id);

    // ── Reports ──
    @GET("reports/daily")
    Call<ApiResponse<com.lex.carwash.data.network.model.DailyReport>> getDailyReport(
            @Query("branch_id") Integer branchId,
            @Query("date") String date);

    @GET("reports/attendants")
    Call<ApiResponse<List<Object>>> getAttendantPerformance(@Query("branch_id") Integer branchId,
                                                             @Query("date_from") String from,
                                                             @Query("date_to") String to);

    @GET("reports/vehicle-balances")
    Call<ApiResponse<List<Object>>> getVehicleBalances(@Query("branch_id") Integer branchId);

    @GET("reports/commissions")
    Call<ApiResponse<List<Object>>> getCommissionReport(@Query("branch_id") Integer branchId,
                                                         @Query("date_from") String from,
                                                         @Query("date_to") String to,
                                                         @Query("attendant_id") Integer attId);

    @GET("reports/petty-cash")
    Call<ApiResponse<Object>> getPettyCashReport(@Query("branch_id") Integer branchId,
                                                  @Query("date_from") String from,
                                                  @Query("date_to") String to);

    // ── Stock ──
    @GET("stock/consumables")
    Call<ApiResponse<List<Object>>> getConsumables(@Query("branch_id") Integer branchId);

    @POST("stock/consumables")
    Call<ApiResponse<Object>> createConsumable(@Body Map<String,Object> body);

    @POST("stock/consumables/{id}/usage")
    Call<ApiResponse<Object>> recordUsage(@Path("id") int id, @Body Map<String,Object> body);

    @GET("stock/equipment")
    Call<ApiResponse<List<Object>>> getEquipment(@Query("branch_id") Integer branchId);

    @POST("stock/equipment/{id}/assign")
    Call<ApiResponse<Object>> assignEquipment(@Path("id") int id, @Body Map<String,Object> body);

    @POST("stock/equipment/{id}/return")
    Call<ApiResponse<Object>> returnEquipment(@Path("id") int id, @Body Map<String,Object> body);

    @GET("stock/petty-cash")
    Call<ApiResponse<Object>> getPettyCash(@Query("branch_id") Integer branchId);

    @POST("stock/petty-cash")
    Call<ApiResponse<Object>> createPettyCash(@Body Map<String,Object> body);

    // ── Sync ──
    @POST("sync/push")
    Call<ApiResponse<Object>> syncPush(@Body Map<String,Object> body);

    @POST("sync/push")
    Call<com.lex.carwash.data.network.model.SyncModels.SyncPushResponse> pushSync(@Body com.lex.carwash.data.network.model.SyncModels.SyncPushRequest body);

    @GET("sync/pull")
    Call<ApiResponse<Object>> syncPull(@Query("branch_id") Integer branchId);

    @GET("sync/pull")
    Call<com.lex.carwash.data.network.model.SyncModels.SyncPullResponse> pullSync(@Query("branch_id") Integer branchId);


    // ── Savings ──────────────────────────────────────────────────────────────
    @GET("savings/accounts")
    Call<ApiResponse<List<SavingsAccount>>> getSavingsAccounts(
            @Query("attendant_id") Integer attendantId,
            @Query("status") String status);

    @GET("savings/accounts/{id}")
    Call<ApiResponse<SavingsAccount>> getSavingsAccount(@Path("id") int id);

    @POST("savings/accounts")
    Call<ApiResponse<SavingsAccount>> createSavingsAccount(@Body Map<String,Object> body);

    @PUT("savings/accounts/{id}")
    Call<ApiResponse<SavingsAccount>> updateSavingsAccount(@Path("id") int id, @Body Map<String,Object> body);

    @DELETE("savings/accounts/{id}")
    Call<ApiResponse<Object>> closeSavingsAccount(@Path("id") int id);

    @GET("savings/accounts/{id}/transactions")
    Call<ApiResponse<com.lex.carwash.ui.savings.SavingsActivity.SavingsStatementResponse>>
        getSavingsTransactions(@Path("id") int id,
                               @Query("date_from") String from,
                               @Query("date_to") String to);

    @POST("savings/accounts/{id}/deposit")
    Call<ApiResponse<com.lex.carwash.ui.savings.SavingsActivity.SavingsTransactionResult>>
        savingsDeposit(@Path("id") int id, @Body Map<String,Object> body);

    @POST("savings/accounts/{id}/withdraw")
    Call<ApiResponse<com.lex.carwash.ui.savings.SavingsActivity.SavingsTransactionResult>>
        savingsWithdraw(@Path("id") int id, @Body Map<String,Object> body);

    @POST("savings/accounts/{id}/adjust")
    Call<ApiResponse<Object>> savingsAdjust(@Path("id") int id, @Body Map<String,Object> body);

    @GET("savings/summary")
    Call<ApiResponse<Object>> getSavingsSummary(@Query("branch_id") Integer branchId);

    @GET("savings/statement/{attendant_id}")
    Call<ApiResponse<Object>> getAttendantSavingsStatement(
            @Path("attendant_id") int id,
            @Query("date_from") String from,
            @Query("date_to") String to);


    @POST("vehicles/lookup")
    Call<ApiResponse<VehicleTransaction.VehicleData>> lookupVehicleTyped(@Body SyncModels.VehicleLookupRequest body);

    @POST("vehicles/transactions")
    Call<ApiResponse<com.lex.carwash.data.network.model.VehicleTransaction>> createTransactionTyped(
            @Body com.lex.carwash.data.network.model.SyncModels.CreateTransactionRequest body);


    /** Request body for M-Pesa STK Push */
    class STKRequest {
        @com.google.gson.annotations.SerializedName("branch_id")   public int    branch_id;
        @com.google.gson.annotations.SerializedName("service_type")public String service_type;
        @com.google.gson.annotations.SerializedName("phone")       public String phone;
        @com.google.gson.annotations.SerializedName("account_ref") public String account_ref;
        @com.google.gson.annotations.SerializedName("description") public String description;
        @com.google.gson.annotations.SerializedName("amount")      public double amount;
    }


    @POST("payments/mpesa/stk")
    Call<ApiResponse<Object>> initiateSTKTyped(@Body STKRequest body);


    // ── Transaction management (new) ─────────────────────────────────────────
    @PUT("vehicles/transactions/{id}")
    Call<ApiResponse<VehicleTransaction>> updateTransaction(
            @Path("id") int id, @Body Map<String,Object> body);

    @PUT("vehicles/transactions/{id}/attendants")
    Call<ApiResponse<Object>> updateTransactionAttendants(
            @Path("id") int id, @Body Map<String,Object> body);

    @DELETE("vehicles/transactions/{id}")
    Call<ApiResponse<Object>> cancelTransaction(@Path("id") int id);

    // For vehicle transactions
    @GET("api/unpaid-vehicle-transactions")
    Call<ApiResponse<List<VehicleTransaction>>> getUnpaidVehicleTransactions();

    @POST("api/bulk-vehicle-match")
    Call<ApiResponse<Object>> bulkVehicleMatch(@Body BulkVehicleMatchRequest request);

    // For carpet jobs
    @GET("api/unpaid-carpet-jobs")
    Call<ApiResponse<List<CarpetJob>>> getUnpaidCarpetJobs();

    @POST("api/bulk-carpet-match")
    Call<ApiResponse<Object>> bulkCarpetMatch(@Body BulkCarpetMatchRequest request);

    // ── Request models ──
    class ManualMatchRequest {
        public int callback_id;
        public Integer transaction_id;
        public Integer carpet_job_id;
    }
}
