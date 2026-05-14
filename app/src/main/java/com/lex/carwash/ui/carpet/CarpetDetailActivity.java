package com.lex.carwash.ui.carpet;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.ui.receipts.ReceiptGenerator;
import com.lex.carwash.util.DateUtil;
import com.lex.carwash.util.FormatUtil;
import java.util.Map;
import java.util.HashMap;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CarpetDetailActivity extends AppCompatActivity {

    private SessionManager session;
    private CarpetJob currentJob;

    // Views
    private ProgressBar pbLoading;
    private TextView tvClientName, tvClientPhone, tvJobDate, tvJobStatus;
    private TextView tvTotal, tvPaid, tvBalance;
    private TextView tvCarpetType, tvMeasurement, tvRate, tvBranch;
    private TextView tvAttendants, tvCommission;
    private TextView tvNotes;
    private androidx.cardview.widget.CardView cardNotes;
    private Button btnPay, btnApproveDiscount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_carpet_detail);
        session = LexApplication.get().getSession();

        bindViews();
        int jobId = getIntent().getIntExtra("job_id", 0);
        if (jobId > 0) loadJob(jobId);
        else finish();
    }

    private void bindViews() {
        pbLoading         = findViewById(R.id.pbLoading);
        tvClientName      = findViewById(R.id.tvClientName);
        tvClientPhone     = findViewById(R.id.tvClientPhone);
        tvJobDate         = findViewById(R.id.tvJobDate);
        tvJobStatus       = findViewById(R.id.tvJobStatus);
        tvTotal           = findViewById(R.id.tvTotal);
        tvPaid            = findViewById(R.id.tvPaid);
        tvBalance         = findViewById(R.id.tvBalance);
        tvCarpetType      = findViewById(R.id.tvCarpetType);
        tvMeasurement     = findViewById(R.id.tvMeasurement);
        tvRate            = findViewById(R.id.tvRate);
        tvBranch          = findViewById(R.id.tvBranch);
        tvAttendants      = findViewById(R.id.tvAttendants);
        tvCommission      = findViewById(R.id.tvCommission);
        tvNotes           = findViewById(R.id.tvNotes);
        cardNotes         = findViewById(R.id.cardNotes);
        btnPay            = findViewById(R.id.btnPay);
        btnApproveDiscount= findViewById(R.id.btnApproveDiscount);

        ImageButton btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());
        ImageButton btnShare = findViewById(R.id.btnShare);
        if (btnShare != null) btnShare.setOnClickListener(v -> shareReceipt());

        if (btnPay != null) btnPay.setOnClickListener(v -> showPaymentSheet());
        if (btnApproveDiscount != null) btnApproveDiscount.setOnClickListener(v -> approveDiscount());
    }

    private void loadJob(int jobId) {
        if (pbLoading != null) pbLoading.setVisibility(View.VISIBLE);
        ApiClient.getService(session).getCarpetJob(jobId)
            .enqueue(new Callback<ApiResponse<CarpetJob>>() {
                @Override
                public void onResponse(Call<ApiResponse<CarpetJob>> c, Response<ApiResponse<CarpetJob>> r) {
                    if (pbLoading != null) pbLoading.setVisibility(View.GONE);
                    if (r.isSuccessful() && r.body() != null && r.body().success && r.body().data != null) {
                        currentJob = r.body().data;
                        bindJob(currentJob);
                    } else {
                        Toast.makeText(CarpetDetailActivity.this, "Failed to load job", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                }
                @Override
                public void onFailure(Call<ApiResponse<CarpetJob>> c, Throwable t) {
                    if (pbLoading != null) pbLoading.setVisibility(View.GONE);
                    Toast.makeText(CarpetDetailActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    finish();
                }
            });
    }

    private void bindJob(CarpetJob job) {
        // Client
        if (job.client != null) {
            set(tvClientName, job.client.name);
            set(tvClientPhone, job.client.phone);
        }

        // Date
        set(tvJobDate, job.jobDate != null && job.jobDate.length() >= 10
                ? "Date: " + job.jobDate.substring(0, 10) : "");

        // Status badge
        set(tvJobStatus, job.paymentStatus != null ? job.paymentStatus : "UNPAID");
        if (tvJobStatus != null) {
            int bgRes = "PAID".equals(job.paymentStatus)
                    ? R.drawable.bg_status_complete : R.drawable.bg_status_pending;
            tvJobStatus.setBackgroundResource(bgRes);
        }

        // Financials
        set(tvTotal,   FormatUtil.currency(job.totalAmount));
        set(tvPaid,    FormatUtil.currency(job.amountPaid));
        set(tvBalance, FormatUtil.currency(job.balance));

        // Carpet specs
        set(tvCarpetType, job.carpetType);
        set(tvMeasurement, String.format("%.2f sqm @ KES %.0f/sqm", job.squareFootage, job.pricePerSqft));
        set(tvRate, "KES " + String.format("%.0f", job.pricePerSqft) + " per sqm");
        set(tvBranch, "Branch " + job.branchId);

        // Attendants
        if (job.attendants != null && !job.attendants.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            double totalComm = 0;
            for (CarpetJob.CarpetAttendant a : job.attendants) {
                if (a.attendant != null) {
                    if (sb.length() > 0) sb.append(", ");
                    sb.append(a.attendant.getFullName());
                }
                totalComm += a.commissionAmount;
            }
            set(tvAttendants, sb.toString());
            set(tvCommission, "Commission: " + FormatUtil.currency(totalComm)
                    + " ÷ " + job.attendants.size() + " = "
                    + FormatUtil.currency(totalComm / job.attendants.size()) + " each");
        }

        // Notes / discount
        if (job.notes != null && !job.notes.isEmpty()) {
            set(tvNotes, job.notes);
            if (cardNotes != null) cardNotes.setVisibility(View.VISIBLE);
        }

        // Action buttons
        boolean unpaid = !"PAID".equals(job.paymentStatus);
        boolean isDiscountPending = job.notes != null && job.notes.contains("DISCOUNT_PENDING");
        boolean canApprove = session.canAuthorizeDiscount();

        if (btnPay != null) btnPay.setVisibility(unpaid ? View.VISIBLE : View.GONE);
        if (btnApproveDiscount != null) {
            btnApproveDiscount.setVisibility(isDiscountPending && canApprove ? View.VISIBLE : View.GONE);
        }
    }

    // ── Payment Sheet ──────────────────────────────────────────────────────
    private void showPaymentSheet() {
        if (currentJob == null) return;
        BottomSheetDialog bsd = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_savings_deposit, null); // reuse deposit sheet
        bsd.setContentView(v);

        TextView tvTitle  = v.findViewById(R.id.tvTitle);
        TextView tvBal    = v.findViewById(R.id.tvCurrentBalance);
        EditText etAmount = v.findViewById(R.id.etAmount);
        EditText etDesc   = v.findViewById(R.id.etDescription);
        Button   btnSave  = v.findViewById(R.id.btnSave);
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());

        if (tvTitle != null) tvTitle.setText("Record Payment");
        if (tvBal   != null) tvBal.setText("Balance due: " + FormatUtil.currency(currentJob.balance));
        if (btnSave != null) btnSave.setText("RECORD PAYMENT");

        if (btnSave != null) btnSave.setOnClickListener(x -> {
            String amtStr = etAmount != null ? etAmount.getText().toString().trim() : "";
            if (amtStr.isEmpty()) { Toast.makeText(this,"Enter amount",Toast.LENGTH_SHORT).show(); return; }
            btnSave.setEnabled(false);
            btnSave.setText("Recording…");

            Map<String, Object> body = new HashMap<>();
            body.put("amount", Double.parseDouble(amtStr));
            body.put("payment_method", "CASH");
            if (etDesc != null) body.put("description", etDesc.getText().toString().trim());

            ApiClient.getService(session).recordCarpetPayment(currentJob.id, body)
                .enqueue(new Callback<ApiResponse<Object>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Object>> c2, Response<ApiResponse<Object>> r2) {
                        bsd.dismiss();
                        if (r2.isSuccessful()) {
                            Toast.makeText(CarpetDetailActivity.this, "Payment recorded!", Toast.LENGTH_SHORT).show();
                            loadJob(currentJob.id);
                        } else {
                            Toast.makeText(CarpetDetailActivity.this, "Failed to record payment", Toast.LENGTH_SHORT).show();
                        }
                    }
                    @Override
                    public void onFailure(Call<ApiResponse<Object>> c2, Throwable t) {
                        bsd.dismiss();
                        Toast.makeText(CarpetDetailActivity.this, "Network error", Toast.LENGTH_SHORT).show();
                    }
                });
        });
        bsd.show();
    }

    // ── Approve Discount ───────────────────────────────────────────────────
    private void approveDiscount() {
        if (currentJob == null || !session.canAuthorizeDiscount()) return;

        // Parse discount from notes: "DISCOUNT_PENDING: offer=X actual=Y diff=Z"
        double discountAmt = 0;
        if (currentJob.notes != null) {
            try {
                java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("diff=([0-9.]+)").matcher(currentJob.notes);
                if (m.find()) discountAmt = Double.parseDouble(m.group(1));
            } catch (Exception ignored) {}
        }

        final double finalDiscount = discountAmt;
        new android.app.AlertDialog.Builder(this)
            .setTitle("Approve Discount?")
            .setMessage(String.format("Approve discount of %s on this carpet job?\n\nThis will reduce the total from %s to %s.",
                    FormatUtil.currency(finalDiscount),
                    FormatUtil.currency(currentJob.totalAmount),
                    FormatUtil.currency(currentJob.totalAmount - finalDiscount)))
            .setPositiveButton("APPROVE", (d, w) -> {
                Map<String, Object> body = new HashMap<>();
                body.put("amount", finalDiscount);
                body.put("reason", "Client offer approved by " + session.getUserName());

                ApiClient.getService(session).approveCarpetDiscount(currentJob.id, body)
                    .enqueue(new Callback<ApiResponse<Object>>() {
                        @Override
                        public void onResponse(Call<ApiResponse<Object>> c2, Response<ApiResponse<Object>> r2) {
                            if (r2.isSuccessful()) {
                                Toast.makeText(CarpetDetailActivity.this, "Discount approved!", Toast.LENGTH_SHORT).show();
                                loadJob(currentJob.id);
                            } else {
                                Toast.makeText(CarpetDetailActivity.this, "Failed to approve discount", Toast.LENGTH_SHORT).show();
                            }
                        }
                        @Override
                        public void onFailure(Call<ApiResponse<Object>> c2, Throwable t) {
                            Toast.makeText(CarpetDetailActivity.this, "Network error", Toast.LENGTH_SHORT).show();
                        }
                    });
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    // ── Share Receipt ──────────────────────────────────────────────────────
    private void shareReceipt() {
        if (currentJob != null) {
            ReceiptGenerator.generateAndShare(this, currentJob);
        }
    }

    private void set(TextView tv, String text) {
        if (tv != null) tv.setText(text != null ? text : "—");
    }
}
