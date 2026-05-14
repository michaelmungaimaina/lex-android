package com.lex.carwash.ui.supervisor;

import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.db.LexDatabase;
import com.lex.carwash.data.db.dao.CacheDao;
import com.lex.carwash.data.db.entity.CachedService;
import com.lex.carwash.data.db.entity.LocalTransaction;
import com.lex.carwash.data.db.entity.OfflinePayment;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.ApiService;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.util.FormatUtil;
import com.lex.carwash.util.NetworkUtil;

import java.lang.reflect.Type;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PaymentActivity extends AppCompatActivity {

    private static final int METHOD_MPESA = 0, METHOD_CASH = 1, METHOD_CARD = 2, METHOD_MIXED = 3;

    private int serverId;
    private double totalAmount;
    private int localTransactionId;
    private String transactionUuid;
    private int selectedMethod = METHOD_MPESA;

    private Button btnCash, btnMpesa, btnCard, btnMixed, btnConfirm, btnSTK;
    private View cardMpesa, cardCash;
    private EditText etAmount, etMpesaRef, etMpesaPhone, etCashAmount;
    private TextView tvSummaryTitle, tvSummarySubtitle, tvSummaryTotal, tvError;
    private ProgressBar pbConfirm;
    private LexDatabase db;
    private SessionManager session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payment);
        session = LexApplication.get().getSession();
        db      = LexApplication.get().getDatabase();

        serverId    = getIntent().getIntExtra("server_id", 0);
        totalAmount = getIntent().getDoubleExtra("total", 0);
        String reg  = getIntent().getStringExtra("reg");

        localTransactionId = getIntent().getIntExtra("transaction_id", 0);
        transactionUuid = getIntent().getStringExtra("transaction_uuid");

        bindViews();
        setupMethodButtons();
        populateSummary(reg);

        if (etAmount != null) etAmount.setText(String.format("%.0f", totalAmount));
        if (etCashAmount != null) etCashAmount.setText(String.format("%.0f", totalAmount));

        if (btnSTK != null) btnSTK.setOnClickListener(v -> initiateSTK());
        if (btnConfirm != null) btnConfirm.setOnClickListener(v -> confirmPayment());
        if (serverId > 0) loadTransaction();

        // OFFLINE-FIRST: Load from local database, not server
        loadTransactionFromLocal();
    }

    private void bindViews() {
        btnCash      = findViewById(R.id.btnCash);
        btnMpesa     = findViewById(R.id.btnMpesa);
        btnCard      = findViewById(R.id.btnCard);
        btnMixed     = findViewById(R.id.btnMixed);
        btnConfirm   = findViewById(R.id.btnConfirm);
        btnSTK       = findViewById(R.id.btnSTK);
        cardMpesa    = findViewById(R.id.cardMpesa);
        cardCash     = findViewById(R.id.cardCash);
        etAmount     = findViewById(R.id.etAmount);
        etMpesaRef   = findViewById(R.id.etMpesaRef);
        etMpesaPhone = findViewById(R.id.etMpesaPhone);
        etCashAmount = findViewById(R.id.etCashAmount);
        tvSummaryTitle    = findViewById(R.id.tvSummaryTitle);
        tvSummarySubtitle = findViewById(R.id.tvSummarySubtitle);
        tvSummaryTotal    = findViewById(R.id.tvSummaryTotal);
        tvError      = findViewById(R.id.tvError);
        pbConfirm    = findViewById(R.id.pbConfirm);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
    }

    private void processPayment(double amount, String paymentMethod) {
        // ALWAYS update local database first (offline-first)
        updateLocalPayment(amount);

        // Store payment in offline queue
        storeOfflinePayment(amount, paymentMethod);

        // Try to sync with server if network is available
        if (NetworkUtil.isConnected(this)) {
            syncPaymentToServer();
        } else {
            Toast.makeText(this,
                    "Payment recorded offline. Will sync when network available.",
                    Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void updateLocalPayment(double amount) {
        new Thread(() -> {
            try {
                // Get current transaction
                LocalTransaction transaction = db.transactionDao().getById(localTransactionId);

                if (transaction != null) {
                    double newAmountPaid = transaction.amountPaid + amount;
                    String newStatus = newAmountPaid >= transaction.totalAmount ? "PAID" : "PARTIAL";

                    // Update local transaction
                    db.transactionDao().updatePayment(localTransactionId, newAmountPaid, newStatus);

                    runOnUiThread(() -> {
                        Log.d("Payment", "Local transaction updated: " + newStatus);
                    });
                }
            } catch (Exception e) {
                Log.e("Payment", "Error updating local payment", e);
            }
        }).start();
    }

    private void storeOfflinePayment(double amount, String paymentMethod) {
        new Thread(() -> {
            OfflinePayment payment = new OfflinePayment();
            payment.transactionId = localTransactionId;
            payment.transactionUuid = transactionUuid;
            payment.serverId = serverId;
            payment.amount = amount;
            payment.paymentMethod = paymentMethod;
            payment.paymentDate = new Date().getTime();
            payment.synced = false;

            db.paymentDao().insertOfflinePayment(payment);
            Log.d("Payment", "Offline payment stored");
        }).start();
    }

    private void syncPaymentToServer() {
        new Thread(() -> {
            try {
                // Get payment details
                LocalTransaction transaction = db.transactionDao().getById(localTransactionId);

                if (transaction != null && transaction.serverId > 0) {
                    SyncModels.PaymentRequest req = new SyncModels.PaymentRequest();
                    req.amount = transaction.amountPaid;
                    req.paymentMethod = "CASH";
                    req.paymentStatus = transaction.paymentStatus;

                    // Call server
                    ApiClient.getService(session)
                            .recordVehiclePayment(transaction.serverId, req)
                            .enqueue(new Callback<ApiResponse<Object>>() {
                                @Override
                                public void onResponse(Call<ApiResponse<Object>> call, Response<ApiResponse<Object>> response) {
                                    if (response.isSuccessful() && response.body() != null && response.body().success) {
                                        // Mark offline payments as synced
                                        markOfflinePaymentsSynced(transaction.serverId);
                                        Log.d("Payment", "Payment synced to server");
                                    }
                                }

                                @Override
                                public void onFailure(Call<ApiResponse<Object>> call, Throwable t) {
                                    Log.e("Payment", "Failed to sync payment", t);
                                }
                            });
                }
            } catch (Exception e) {
                Log.e("Payment", "Error syncing payment", e);
            }
        }).start();
    }

    private void markOfflinePaymentsSynced(int serverId) {
        new Thread(() -> {
            List<OfflinePayment> payments = db.paymentDao().getPendingPayments();
            for (OfflinePayment payment : payments) {
                if (payment.serverId == serverId) {
                    payment.synced = true;
                    db.paymentDao().updatePayment(payment);
                }
            }
        }).start();
    }

    private void populateSummary(String reg) {
        if (tvSummaryTitle != null && reg != null) tvSummaryTitle.setText(reg.toUpperCase());
        if (tvSummarySubtitle != null) tvSummarySubtitle.setText(session.getBranchName());
        if (tvSummaryTotal != null) tvSummaryTotal.setText(FormatUtil.currency(totalAmount));
    }

    private void setupMethodButtons() {
        View.OnClickListener methodClick = v -> {
            if (v == btnCash)  selectMethod(METHOD_CASH);
            else if (v == btnMpesa) selectMethod(METHOD_MPESA);
            else if (v == btnCard)  selectMethod(METHOD_CARD);
            else if (v == btnMixed) selectMethod(METHOD_MIXED);
        };
        if (btnCash  != null) btnCash.setOnClickListener(methodClick);
        if (btnMpesa != null) btnMpesa.setOnClickListener(methodClick);
        if (btnCard  != null) btnCard.setOnClickListener(methodClick);
        if (btnMixed != null) btnMixed.setOnClickListener(methodClick);
        selectMethod(METHOD_MPESA);
    }

    private void selectMethod(int method) {
        selectedMethod = method;
        // Reset all buttons
        int inactive = R.drawable.bg_input_white;
        int active   = R.drawable.bg_red_btn;
        if (btnCash  != null) { btnCash.setBackgroundResource(method==METHOD_CASH?active:inactive); btnCash.setTextColor(method==METHOD_CASH?0xFFFFFFFF:0xFF888888); }
        if (btnMpesa != null) { btnMpesa.setBackgroundResource(method==METHOD_MPESA?active:inactive); btnMpesa.setTextColor(method==METHOD_MPESA?0xFFFFFFFF:0xFF888888); }
        if (btnCard  != null) { btnCard.setBackgroundResource(method==METHOD_CARD?active:inactive); btnCard.setTextColor(method==METHOD_CARD?0xFFFFFFFF:0xFF888888); }
        if (btnMixed != null) { btnMixed.setBackgroundResource(method==METHOD_MIXED?active:inactive); btnMixed.setTextColor(method==METHOD_MIXED?0xFFFFFFFF:0xFF888888); }
        if (cardMpesa != null) cardMpesa.setVisibility(method==METHOD_MPESA||method==METHOD_MIXED?View.VISIBLE:View.GONE);
        if (cardCash  != null) cardCash.setVisibility(method==METHOD_CASH||method==METHOD_MIXED?View.VISIBLE:View.GONE);
    }

    private void initiateSTK() {
        String phone = etMpesaPhone != null ? etMpesaPhone.getText().toString().trim() : "";
        if (phone.isEmpty()) { if (tvError!=null) { tvError.setText("Enter phone number"); tvError.setVisibility(View.VISIBLE); } return; }
        String reg = tvSummaryTitle != null ? tvSummaryTitle.getText().toString() : "";
        ApiService.STKRequest req = new ApiService.STKRequest();
        req.branch_id = session.getBranchId();
        req.service_type = "CARWASH";
        req.phone = phone;
        req.account_ref = reg;
        req.description = "Carwash payment for " + reg;
        req.amount = totalAmount;
        ApiClient.getService(session).initiateSTKTyped(req).enqueue(new Callback<ApiResponse<Object>>() {
            @Override public void onResponse(Call<ApiResponse<Object>> c, Response<ApiResponse<Object>> r) {
                Toast.makeText(PaymentActivity.this,
                        r.isSuccessful() && r.body() != null && r.body().success
                                ? "STK Push sent to " + phone : "STK failed. Enter reference manually.",
                        Toast.LENGTH_LONG).show();
            }
            @Override public void onFailure(Call<ApiResponse<Object>> c, Throwable t) {
                Toast.makeText(PaymentActivity.this, "STK failed: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmPayment() {
        if (serverId <= 0) { Toast.makeText(this, "Transaction not synced yet", Toast.LENGTH_SHORT).show(); return; }
        if (tvError != null) tvError.setVisibility(View.GONE);
        setLoading(true);

        SyncModels.PaymentRequest req = new SyncModels.PaymentRequest();
        switch (selectedMethod) {
            case METHOD_CASH:
                req.paymentMethod = "CASH";
                req.amount = getDoubleFromEditText(etCashAmount, totalAmount);
                break;
            case METHOD_MPESA:
                req.paymentMethod = "MPESA";
                req.amount = getDoubleFromEditText(etAmount, totalAmount);
                req.mpesaReference = etMpesaRef != null ? etMpesaRef.getText().toString().trim() : "";
                req.mpesaPhone = etMpesaPhone != null ? etMpesaPhone.getText().toString().trim() : "";
                break;
            case METHOD_CARD:
                req.paymentMethod = "CARD";
                req.amount = totalAmount;
                break;
            default:
                req.paymentMethod = "MIXED";
                req.amount = totalAmount;
                break;
        }
        processPayment(req.amount, req.paymentMethod);
        /*ApiClient.getService(session).recordVehiclePayment(serverId, req)
                .enqueue(new Callback<ApiResponse<Object>>() {
                    @Override public void onResponse(Call<ApiResponse<Object>> c, Response<ApiResponse<Object>> r) {
                        setLoading(false);
                        if (r.isSuccessful() && r.body() != null && r.body().success) {
                            // Update local database using the server_id
                            updateLocalPayment(serverId, totalAmount);
                            Toast.makeText(PaymentActivity.this, "Payment recorded!", Toast.LENGTH_SHORT).show();
                            finish();
                        } else {
                            showError("Payment failed. Check details.");
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<Object>> c, Throwable t) {
                        setLoading(false);
                        showError("Network error: " + t.getMessage());
                    }
                });*/
    }

    private void updateLocalPayment(int serverId, double amountPaid) {
        new Thread(() -> {
            try {
                LexDatabase db = LexDatabase.getInstance(this);

                // Direct update using server_id
                db.transactionDao().updatePaymentByServerId(serverId, amountPaid, "PAID");

                // If you need to get the local ID first
                // LocalTransaction transaction = db.transactionDao().getByServerId(serverId);
                // if (transaction != null) {
                //     db.transactionDao().updatePayment(transaction.id, amountPaid, "PAID");
                // }

                runOnUiThread(() -> {
                    Log.d("PaymentActivity", "Local payment updated for server_id: " + serverId);
                });

            } catch (Exception e) {
                Log.e("PaymentActivity", "Error updating local payment: " + e.getMessage());
            }
        }).start();
    }

    /**
     * Load transaction details from server
     */
    private void loadTransaction() {
        ApiClient.getService(session).getTransaction(serverId).enqueue(new Callback<ApiResponse<VehicleTransaction>>() {
            @Override public void onResponse(Call<ApiResponse<VehicleTransaction>> c, Response<ApiResponse<VehicleTransaction>> r) {
                if (r.isSuccessful() && r.body() != null && r.body().success) {
                    VehicleTransaction vt = r.body().data;
                    LinearLayout layout = findViewById(R.id.layoutSummaryLines);
                    if (layout != null && vt.serviceLines != null) {
                        for (VehicleTransaction.ServiceLine sl : vt.serviceLines) {
                            LinearLayout row = new LinearLayout(PaymentActivity.this);
                            row.setOrientation(LinearLayout.HORIZONTAL);
                            TextView name = new TextView(PaymentActivity.this);
                            name.setText(sl.service != null ? sl.service.name : "—");
                            name.setTextColor(0xCCFFFFFF);
                            name.setTextSize(12);
                            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                            name.setLayoutParams(lp);
                            TextView price = new TextView(PaymentActivity.this);
                            price.setText(FormatUtil.currency(sl.unitPrice));
                            price.setTextColor(0xCCFFFFFF);
                            price.setTextSize(12);
                            row.addView(name); row.addView(price);
                            layout.addView(row);
                        }
                    }
                }
            }
            @Override public void onFailure(Call<ApiResponse<VehicleTransaction>> c, Throwable t) {}
        });
    }

    /**
     * Load transaction details from LOCAL database (offline-first)
     */
    private void loadTransactionFromLocal() {
        new Thread(() -> {
            try {
                LocalTransaction transaction = null;

                // Try to get by local ID first
                if (localTransactionId > 0) {
                    transaction = db.transactionDao().getById(localTransactionId);
                }
                // Or by UUID
                else if (transactionUuid != null) {
                    transaction = db.transactionDao().getByUuid(transactionUuid);
                }
                // Or by server ID as fallback
                else if (serverId > 0) {
                    transaction = db.transactionDao().getByServerId(serverId);
                }

                if (transaction != null) {
                    final LocalTransaction finalTransaction = transaction;
                    runOnUiThread(() -> {
                        displayTransactionDetails(finalTransaction);

                        // If transaction is already paid, show appropriate UI
                        if ("PAID".equals(finalTransaction.paymentStatus)) {
                            disablePaymentControls();
                            showAlreadyPaidMessage();
                        }
                    });
                } else {
                    // Transaction not found locally - might not be synced yet
                    runOnUiThread(() -> {
                        showError("Transaction not found locally");
                        // Optionally try to load from server as fallback
                        if (NetworkUtil.isConnected(PaymentActivity.this) && serverId > 0) {
                            //loadTransactionFromServer();
                        }
                    });
                }
            } catch (Exception e) {
                Log.e("Payment", "Error loading local transaction", e);
                runOnUiThread(() -> showError("Error loading transaction"));
            }
        }).start();
    }

    private void disablePaymentControls() {
        // Disable amount input
        if (etAmount != null) {
            etAmount.setEnabled(false);
            etAmount.setAlpha(0.5f);
        }

        // Disable cash amount input
        if (etCashAmount != null) {
            etCashAmount.setEnabled(false);
            etCashAmount.setAlpha(0.5f);
        }

        // Disable payment method buttons
        if (btnCash != null) {
            btnCash.setEnabled(false);
            btnCash.setAlpha(0.5f);
        }

        if (btnMpesa != null) {
            btnMpesa.setEnabled(false);
            btnMpesa.setAlpha(0.5f);
        }

        // Disable confirm button
        if (btnConfirm != null) {
            btnConfirm.setEnabled(false);
            btnConfirm.setAlpha(0.5f);
        }

        // Disable STK push button if exists
        if (btnSTK != null) {
            btnSTK.setEnabled(false);
            btnSTK.setAlpha(0.5f);
        }
    }

    private void showAlreadyPaidMessage() {
        // Show a message that transaction is already paid
        /*TextView tvMessage = findViewById(R.id.tvPaymentMessage);
        if (tvMessage != null) {
            tvMessage.setText("This transaction has already been paid in full.");
            tvMessage.setTextColor(Color.GREEN);
            tvMessage.setVisibility(View.VISIBLE);
        }*/

        // Or show a toast
        Toast.makeText(this, "Transaction already paid", Toast.LENGTH_LONG).show();

        // Optional: Add a button to go back
        /*Button btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setVisibility(View.VISIBLE);
            btnBack.setOnClickListener(v -> finish());
        }*/
    }

    /**
     * Display transaction details from local data
     */
    private void displayTransactionDetails(LocalTransaction transaction) {
        // Display services from stored JSON
        LinearLayout layout = findViewById(R.id.layoutSummaryLines);
        if (layout != null && transaction.servicesJson != null) {
            try {
                Gson gson = new Gson();
                Type type = new TypeToken<List<SyncModels.SyncService>>() {}.getType();
                List<SyncModels.SyncService> services = gson.fromJson(transaction.servicesJson, type);

                layout.removeAllViews(); // Clear existing
                for (SyncModels.SyncService service : services) {
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);

                    TextView name = new TextView(this);
                    name.setText(db.cacheDao().getServiceName(service.serviceId) != null ? db.cacheDao().getServiceName(service.serviceId) : "Service");
                    name.setTextColor(0xCCFFFFFF);
                    name.setTextSize(12);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                    name.setLayoutParams(lp);

                    TextView price = new TextView(this);
                    price.setText(FormatUtil.currency(service.unitPrice));
                    price.setTextColor(0xCCFFFFFF);
                    price.setTextSize(12);

                    row.addView(name);
                    row.addView(price);
                    layout.addView(row);
                }
            } catch (Exception e) {
                Log.e("Payment", "Error parsing services JSON", e);
            }
        }

        // Show current payment status
        TextView tvPaymentStatus = findViewById(R.id.tvPaymentStatus);
        if (tvPaymentStatus != null) {
            String status = transaction.paymentStatus;
            tvPaymentStatus.setText("Status: " + status);
            if ("PAID".equals(status)) {
                tvPaymentStatus.setTextColor(Color.GREEN);
            } else if ("PARTIAL".equals(status)) {
                tvPaymentStatus.setTextColor(Color.YELLOW);
            }
        }

        // Show amount already paid
        if (transaction.amountPaid > 0) {
            TextView tvAmountPaid = findViewById(R.id.tvAmountPaid);
            if (tvAmountPaid != null) {
                tvAmountPaid.setText(new StringBuilder().append("Already Paid: ").append(FormatUtil.currency(transaction.amountPaid)).toString());
            }

            // Update remaining amount
            double remaining = transaction.totalAmount - transaction.amountPaid;
            if (etAmount != null) {
                etAmount.setText(String.format("%.0f", remaining));
            }
        }
    }

    /**
     * Load from server ONLY as fallback when offline data is missing
     *
    private void loadTransactionFromServer() {
        if (!NetworkUtil.isConnected(this)) {
            showError("Cannot load transaction: No network and transaction not found locally");
            return;
        }

        ApiClient.getService(session).getTransaction(serverId).enqueue(new Callback<ApiResponse<VehicleTransaction>>() {
            @Override
            public void onResponse(Call<ApiResponse<VehicleTransaction>> c, Response<ApiResponse<VehicleTransaction>> r) {
                if (r.isSuccessful() && r.body() != null && r.body().success) {
                    VehicleTransaction vt = r.body().data;
                    runOnUiThread(() -> {
                        displayServerTransaction(vt);
                        // Save to local database for future offline use
                        saveTransactionToLocal(vt);
                    });
                } else {
                    showError("Failed to load transaction");
                }
            }

            @Override
            public void onFailure(Call<ApiResponse<VehicleTransaction>> c, Throwable t) {
                showError("Network error: " + t.getMessage());
            }
        });
    }*/

    private double getDoubleFromEditText(EditText et, double fallback) {
        try { return et != null ? Double.parseDouble(et.getText().toString()) : fallback; }
        catch (Exception e) { return fallback; }
    }
    private void setLoading(boolean l) {
        if (btnConfirm != null) btnConfirm.setVisibility(l ? View.GONE : View.VISIBLE);
        if (pbConfirm  != null) pbConfirm.setVisibility(l ? View.VISIBLE : View.GONE);
    }
    private void showError(String msg) {
        if (tvError != null) { tvError.setText(msg); tvError.setVisibility(View.VISIBLE); }
    }
}
