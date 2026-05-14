package com.lex.carwash.ui.attendant;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.*;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.ui.auth.LoginActivity;
import com.lex.carwash.util.DateUtil;
import com.lex.carwash.util.FormatUtil;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AttendantDashboardActivity extends AppCompatActivity {

    private TextView tvDate, tvAttName, tvRoleBadge;
    private TextView tvTotalComm, tvCleared, tvPending, tvServicesCount;
    private RecyclerView rvLedger;
    private LedgerAdapter ledgerAdapter;
    private SessionManager session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_attendant_dashboard);
        session = LexApplication.get().getSession();

        bindViews();
        populateHeader();
        loadLedger();

        // Logout on long press of profile
        View navProfile = findViewById(R.id.navProfile);
        if (navProfile != null) navProfile.setOnLongClickListener(v -> {
            session.clearSession();
            startActivity(new Intent(this, LoginActivity.class)
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            return true;
        });
    }

    private void bindViews() {
        tvDate          = findViewById(R.id.tvDate);
        tvAttName       = findViewById(R.id.tvAttName);
        tvRoleBadge     = findViewById(R.id.tvRoleBadge);
        tvTotalComm     = findViewById(R.id.tvTotalComm);
        tvCleared       = findViewById(R.id.tvCleared);
        tvPending       = findViewById(R.id.tvPending);
        tvServicesCount = findViewById(R.id.tvServicesCount);
        rvLedger        = findViewById(R.id.rvLedger);

        ledgerAdapter = new LedgerAdapter();
        rvLedger.setLayoutManager(new LinearLayoutManager(this));
        rvLedger.setAdapter(ledgerAdapter);
    }

    private void populateHeader() {
        if (tvDate    != null) tvDate.setText(DateUtil.toDateOnly().toUpperCase());
        if (tvAttName != null) tvAttName.setText(session.getUserName().toUpperCase());
        if (tvRoleBadge != null) tvRoleBadge.setText(session.getRole());
    }

    private void loadLedger() {
        int userId = session.getUserId();
        ApiClient.getService(session).getLedger(userId).enqueue(new Callback<ApiResponse<List<LedgerEntry>>>() {
            @Override
            public void onResponse(Call<ApiResponse<List<LedgerEntry>>> c,
                                   Response<ApiResponse<List<LedgerEntry>>> r) {
                if (r.isSuccessful() && r.body() != null && r.body().success) {
                    List<LedgerEntry> entries = r.body().data;
                    ledgerAdapter.setEntries(entries);
                    updateStats(entries);
                }
            }
            @Override public void onFailure(Call<ApiResponse<List<LedgerEntry>>> c, Throwable t) {}
        });
    }

    private void updateStats(List<LedgerEntry> entries) {
        double totalCredit = 0, balance = 0;
        int services = 0;
        for (LedgerEntry e : entries) {
            totalCredit += e.credit;
            balance = e.balance;
            if ("COMMISSION".equalsIgnoreCase(e.referenceType)) services++;
        }
        double pending = 0; // would come from separate API
        final double finalTotal = totalCredit, finalBalance = balance, finalPending = pending;
        final int finalSvc = services;
        runOnUiThread(() -> {
            if (tvTotalComm != null) tvTotalComm.setText(FormatUtil.currency(finalTotal));
            if (tvCleared   != null) tvCleared.setText(FormatUtil.currency(finalBalance));
            if (tvPending   != null) tvPending.setText(FormatUtil.currency(finalPending));
            if (tvServicesCount != null) tvServicesCount.setText(String.valueOf(finalSvc));
        });
    }

    // ─── Nested Adapter ──────────────────────────────
    static class LedgerAdapter extends RecyclerView.Adapter<LedgerAdapter.VH> {
        private final List<LedgerEntry> entries = new ArrayList<>();

        void setEntries(List<LedgerEntry> list) {
            entries.clear();
            if (list != null) entries.addAll(list);
            notifyDataSetChanged();
        }

        @Override
        public VH onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            android.view.View v = android.view.LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_ledger_entry, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(VH h, int pos) {
            LedgerEntry e = entries.get(pos);
            h.tvDesc.setText(e.description != null ? e.description : "—");
            h.tvTime.setText(e.entryDate != null ? e.entryDate.substring(0, 10) : "");
            boolean isCredit = e.credit > 0;
            h.tvAmount.setText((isCredit ? "+" : "-") +
                    FormatUtil.currency(isCredit ? e.credit : e.debit));
            h.tvAmount.setTextColor(isCredit ? Color.parseColor("#00C851") : Color.parseColor("#E8001D"));
            h.dotStatus.setBackgroundResource(isCredit
                    ? R.drawable.bg_status_complete : R.drawable.bg_status_pending);
        }

        @Override public int getItemCount() { return entries.size(); }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvDesc, tvTime, tvAmount;
            android.view.View dotStatus;
            VH(android.view.View v) {
                super(v);
                tvDesc     = v.findViewById(R.id.tvLedgerDesc);
                tvTime     = v.findViewById(R.id.tvLedgerTime);
                tvAmount   = v.findViewById(R.id.tvLedgerAmount);
                dotStatus  = v.findViewById(R.id.dotStatus);
            }
        }
    }
}
