package com.lex.carwash.ui.reports;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.*;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.ApiService;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.util.FormatUtil;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class UnmatchedActivity extends AppCompatActivity {

    private RecyclerView rvUnmatched;
    private ProgressBar pbUnmatched;
    private TextView tvUnmatchedCount;
    private UnmatchedAdapter adapter;
    private SessionManager session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_unmatched);
        session = LexApplication.get().getSession();

        rvUnmatched     = findViewById(R.id.rvUnmatched);
        pbUnmatched     = findViewById(R.id.pbUnmatched);
        tvUnmatchedCount= findViewById(R.id.tvUnmatchedCount);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        adapter = new UnmatchedAdapter(this::onMatch, this::onDismiss);
        rvUnmatched.setLayoutManager(new LinearLayoutManager(this));
        rvUnmatched.setAdapter(adapter);
        loadUnmatched();
    }

    private void loadUnmatched() {
        pbUnmatched.setVisibility(View.VISIBLE);
        ApiClient.getService(session).getUnmatched().enqueue(new Callback<ApiResponse<List<MpesaCallback>>>() {
            @Override
            public void onResponse(Call<ApiResponse<List<MpesaCallback>>> c, Response<ApiResponse<List<MpesaCallback>>> r) {
                pbUnmatched.setVisibility(View.GONE);
                if (r.isSuccessful() && r.body() != null && r.body().success) {
                    List<MpesaCallback> list = r.body().data;
                    adapter.setItems(list);
                    tvUnmatchedCount.setText(String.valueOf(list != null ? list.size() : 0));
                }
            }
            @Override public void onFailure(Call<ApiResponse<List<MpesaCallback>>> c, Throwable t) {
                pbUnmatched.setVisibility(View.GONE);
            }
        });
    }

    private void onMatch(MpesaCallback callback) {
        // Show dialog to select transaction ID
        EditText input = new EditText(this);
        input.setHint("Enter Transaction ID");
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        new android.app.AlertDialog.Builder(this)
                .setTitle("Match to Transaction")
                .setView(input)
                .setPositiveButton("Match", (d, w) -> {
                    String txnIdStr = input.getText().toString().trim();
                    if (!txnIdStr.isEmpty()) {
                        ApiService.ManualMatchRequest req = new ApiService.ManualMatchRequest();
                        req.callback_id = callback.id;
                        req.transaction_id = Integer.parseInt(txnIdStr);
                        ApiClient.getService(session).manualMatch(req)
                                .enqueue(new Callback<ApiResponse<Object>>() {
                                    @Override public void onResponse(Call<ApiResponse<Object>> c, Response<ApiResponse<Object>> r) {
                                        Toast.makeText(UnmatchedActivity.this,
                                                r.isSuccessful() ? "Matched!" : "Failed", Toast.LENGTH_SHORT).show();
                                        loadUnmatched();
                                    }
                                    @Override public void onFailure(Call<ApiResponse<Object>> c, Throwable t) {}
                                });
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void onDismiss(MpesaCallback callback) {
        Toast.makeText(this, "Dismissed (not yet implemented)", Toast.LENGTH_SHORT).show();
    }

    // ─── Nested Adapter ──────────────────────────────
    static class UnmatchedAdapter extends RecyclerView.Adapter<UnmatchedAdapter.VH> {
        interface MatchAction { void onAction(MpesaCallback cb); }
        private final List<MpesaCallback> items = new ArrayList<>();
        private final MatchAction matchAction, dismissAction;
        UnmatchedAdapter(MatchAction m, MatchAction d) { matchAction=m; dismissAction=d; }

        void setItems(List<MpesaCallback> list) {
            items.clear();
            if (list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        @Override
        public VH onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_unmatched, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(VH h, int pos) {
            MpesaCallback cb = items.get(pos);
            h.tvAmount.setText(FormatUtil.currency(cb.amount));
            h.tvRef.setText("REF: " + (cb.receiptNumber != null ? cb.receiptNumber : "—") + " · M-Pesa");
            h.tvAccount.setText("Account: " + (cb.accountReference != null ? cb.accountReference : "—"));
            h.tvTime.setText(cb.createdAt != null ? cb.createdAt.substring(0, 16) : "");
            h.tvStatus.setText(cb.isMatched ? "MATCHED" : "UNMATCHED");
            h.tvStatus.setTextColor(cb.isMatched ? 0xFF00C851 : 0xFFFFB800);
            h.accentBar.setBackgroundColor(cb.isMatched ? 0xFF00C851 : 0xFFFFB800);
            h.btnMatch.setOnClickListener(v -> matchAction.onAction(cb));
            h.btnDismiss.setOnClickListener(v -> dismissAction.onAction(cb));
        }

        @Override public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvAmount, tvRef, tvAccount, tvTime, tvStatus;
            Button btnMatch, btnDismiss;
            View accentBar;
            VH(View v) {
                super(v);
                tvAmount  = v.findViewById(R.id.tvUnAmount);
                tvRef     = v.findViewById(R.id.tvUnRef);
                tvAccount = v.findViewById(R.id.tvUnAccount);
                tvTime    = v.findViewById(R.id.tvUnTime);
                tvStatus  = v.findViewById(R.id.tvUnStatus);
                btnMatch  = v.findViewById(R.id.btnMatch);
                btnDismiss= v.findViewById(R.id.btnDismiss);
                accentBar = v.findViewById(R.id.accentBar);
            }
        }
    }
}
