package com.lex.carwash.ui.home.fragments;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.annotation.*;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.lex.carwash.LexApplication;
import com.lex.carwash.ui.carpet.CarpetDetailActivity;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.util.*;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CashFragment extends Fragment {

    private RecyclerView rvCash;
    private SwipeRefreshLayout swipeRefresh;
    private Button btnVehiclesTab, btnCarpetsTab, btnPending, btnCollected;
    private LinearLayout layoutSubTabs, layoutVehicleHeader;
    private TextView tvCashTotal, tvMpesaTotal;
    private LinearLayout layoutFooterTotals;
    private boolean showCarpets = true;
    private boolean showPending = true;
    private SessionManager session;

    public static CashFragment newInstance() { return new CashFragment(); }

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle saved) {
        return inflater.inflate(R.layout.fragment_cash, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        session = LexApplication.get().getSession();

        rvCash             = view.findViewById(R.id.rvCash);
        swipeRefresh       = view.findViewById(R.id.swipeRefresh);
        btnVehiclesTab     = view.findViewById(R.id.btnVehiclesTab);
        btnCarpetsTab      = view.findViewById(R.id.btnCarpetsTab);
        btnPending         = view.findViewById(R.id.btnPending);
        btnCollected       = view.findViewById(R.id.btnCollected);
        layoutSubTabs      = view.findViewById(R.id.layoutSubTabs);
        layoutVehicleHeader= view.findViewById(R.id.layoutVehicleHeader);
        tvCashTotal        = view.findViewById(R.id.tvCashTotal);
        tvMpesaTotal       = view.findViewById(R.id.tvMpesaTotal);
        layoutFooterTotals = view.findViewById(R.id.layoutFooterTotals);

        rvCash.setLayoutManager(new LinearLayoutManager(requireContext()));

        btnVehiclesTab.setOnClickListener(v -> switchToVehicles());
        btnCarpetsTab.setOnClickListener(v  -> switchToCarpets());
        btnPending.setOnClickListener(v    -> { showPending = true; refreshSubTab(); });
        btnCollected.setOnClickListener(v  -> { showPending = false; refreshSubTab(); });

        swipeRefresh.setColorSchemeResources(R.color.red_primary);
        swipeRefresh.setOnRefreshListener(this::loadData);

        // Default: carpets view as in design
        switchToCarpets();
    }

    private void switchToVehicles() {
        showCarpets = false;
        layoutSubTabs.setVisibility(View.GONE);
        layoutVehicleHeader.setVisibility(View.VISIBLE);
        layoutFooterTotals.setVisibility(View.GONE);
        btnCarpetsTab.setBackgroundResource(R.drawable.bg_toggle_inactive); btnCarpetsTab.setTextColor(0xFF888888);
        btnVehiclesTab.setBackgroundResource(R.drawable.bg_toggle_active); btnVehiclesTab.setTextColor(0xFF888888);
        loadData();
    }

    private void switchToCarpets() {
        showCarpets = true;
        layoutSubTabs.setVisibility(View.VISIBLE);
        layoutVehicleHeader.setVisibility(View.GONE);
        layoutFooterTotals.setVisibility(View.VISIBLE);
        btnVehiclesTab.setBackgroundResource(R.drawable.bg_toggle_inactive); btnVehiclesTab.setTextColor(0xFF888888);
        btnCarpetsTab.setBackgroundResource(R.drawable.bg_toggle_active); btnCarpetsTab.setTextColor(0xFFFFFFFF);
        loadData();
    }

    private void refreshSubTab() {
        if (showPending) {
            btnPending.setBackgroundResource(R.drawable.bg_red_btn); btnPending.setTextColor(0xFFFFFFFF);
            btnCollected.setBackgroundResource(R.drawable.bg_toggle_inactive); btnCollected.setTextColor(0xFF888888);
        } else {
            btnCollected.setBackgroundResource(R.drawable.bg_red_btn); btnCollected.setTextColor(0xFFFFFFFF);
            btnPending.setBackgroundResource(R.drawable.bg_toggle_inactive); btnPending.setTextColor(0xFF888888);
        }
        loadData();
    }

    private void loadData() {
        swipeRefresh.setRefreshing(true);
        if (showCarpets) {
            String status = showPending ? "UNPAID" : "PAID";
            ApiClient.getService(session).getCarpetJobs(session.getBranchId(), status, 1)
                .enqueue(new Callback<ApiResponse<List<CarpetJob>>>() {
                    @Override public void onResponse(Call<ApiResponse<List<CarpetJob>>> c, Response<ApiResponse<List<CarpetJob>>> r) {
                        swipeRefresh.setRefreshing(false);
                        if (r.isSuccessful() && r.body() != null && r.body().success) {
                            bindCarpetData(r.body().data);
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<List<CarpetJob>>> c, Throwable t) {
                        swipeRefresh.setRefreshing(false);
                    }
                });
        } else {
            // Vehicles with cash payment method
            ApiClient.getService(session).getTransactions(session.getBranchId(), null, DateUtil.toDateOnly(), 1, 100)
                .enqueue(new Callback<ApiResponse<List<VehicleTransaction>>>() {
                    @Override public void onResponse(Call<ApiResponse<List<VehicleTransaction>>> c, Response<ApiResponse<List<VehicleTransaction>>> r) {
                        swipeRefresh.setRefreshing(false);
                        if (r.isSuccessful() && r.body() != null && r.body().success) {
                            // Filter only cash payments
                            // Show all transactions — payment method filtering done server-side ideally
                            bindVehicleData(r.body().data);
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<List<VehicleTransaction>>> c, Throwable t) {
                        swipeRefresh.setRefreshing(false);
                    }
                });
        }
    }

    private void bindCarpetData(List<CarpetJob> jobs) {
        if (jobs == null) return;
        // Group by client
        Map<String, List<CarpetJob>> grouped = new LinkedHashMap<>();
        for (CarpetJob j : jobs) {
            String key = j.client != null ? j.client.name : "Unknown";
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(j);
        }
        CarpetCashGroupAdapter adapter = new CarpetCashGroupAdapter(grouped);
        rvCash.setAdapter(adapter);

        // Compute totals
        double cashTotal = 0, mpesaTotal = 0;
        for (CarpetJob j : jobs) {
            if (j.Payments != null) {
                for (com.lex.carwash.data.network.model.Payment p : j.Payments) {
                    if ("CASH".equals(p.paymentMethod)) cashTotal += p.amount;
                    else if ("MPESA".equals(p.paymentMethod)) mpesaTotal += p.amount;
                }
            }
        }
        tvCashTotal.setText(FormatUtil.currency(cashTotal));
        tvMpesaTotal.setText(FormatUtil.currency(mpesaTotal));
    }

    private void bindVehicleData(List<VehicleTransaction> txns) {
        if (txns == null) return;
        com.lex.carwash.ui.supervisor.TransactionAdapter adapter = new com.lex.carwash.ui.supervisor.TransactionAdapter();
        adapter.submitServer(txns);
        rvCash.setAdapter(adapter);
    }

    // ── Carpet grouped adapter ──
    static class CarpetCashGroupAdapter extends RecyclerView.Adapter<CarpetCashGroupAdapter.VH> {
        private final List<Map.Entry<String, List<CarpetJob>>> entries;
        CarpetCashGroupAdapter(Map<String, List<CarpetJob>> map) {
            entries = new ArrayList<>(map.entrySet());
        }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_carpet_cash, parent, false);
            return new VH(v);
        }
        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            Map.Entry<String, List<CarpetJob>> entry = entries.get(pos);
            h.tvClientName.setText(entry.getKey());
            double total = entry.getValue().stream().mapToDouble(j -> j.totalAmount).sum();
            h.tvClientTotal.setText("KSH. " + String.format("%,.0f", total));
            h.layoutCarpets.removeAllViews();
            for (CarpetJob j : entry.getValue()) {
                View detail = LayoutInflater.from(h.itemView.getContext()).inflate(R.layout.item_carpet_detail, h.layoutCarpets, false);

                // Fix for tvCarpetId
                TextView tvCarpetId = detail.findViewById(R.id.tvCarpetId);
                if (tvCarpetId != null) {
                    tvCarpetId.setText("CARPET" + j.id);
                }

                TextView tvPhone = detail.findViewById(R.id.tvPhone);
                if (tvPhone != null && j.client != null) tvPhone.setText(j.client.phone);
                TextView tvMeas = detail.findViewById(R.id.tvMeasurement);
                if (tvMeas != null) tvMeas.setText(String.format("%.1f × %.1f", j.squareFootage / 10, 7.8));
                TextView tvAmt = detail.findViewById(R.id.tvAmount);
                if (tvAmt != null) tvAmt.setText("KSH. " + String.format("%,.0f", j.totalAmount));
                TextView tvType = detail.findViewById(R.id.tvType);
                if (tvType != null) tvType.setText(j.carpetType != null ? j.carpetType : "NORMAL");
                // Status
                TextView tvStatus = detail.findViewById(R.id.tvCarpetStatus);
                if (tvStatus != null) {
                    tvStatus.setText(j.paymentStatus != null ? j.paymentStatus : "PENDING");
                    if ("PAID".equals(j.paymentStatus)) tvStatus.setBackgroundResource(R.drawable.bg_status_complete);
                    else tvStatus.setBackgroundResource(R.drawable.bg_status_pending);
                }
                detail.setOnClickListener(v2 -> {
                    android.content.Intent i = new android.content.Intent(
                        h.itemView.getContext(), CarpetDetailActivity.class);
                    i.putExtra("job_id", j.id);
                    h.itemView.getContext().startActivity(i);
                });
                detail.setOnLongClickListener(v2 -> {
                    // Long press - show options including discount approval
                    boolean hasDiscount = j.notes != null && j.notes.contains("DISCOUNT_PENDING");
                    com.lex.carwash.data.prefs.SessionManager sess =
                        com.lex.carwash.LexApplication.get().getSession();
                    if (hasDiscount && sess.canAuthorizeDiscount()) {
                        new android.app.AlertDialog.Builder(h.itemView.getContext())
                            .setTitle("Carpet Job #" + j.id)
                            .setItems(new String[]{"View Details", "Approve Discount"},
                                (d, w) -> {
                                    android.content.Intent i2 = new android.content.Intent(
                                        h.itemView.getContext(), CarpetDetailActivity.class);
                                    i2.putExtra("job_id", j.id);
                                    h.itemView.getContext().startActivity(i2);
                                }).show();
                    } else {
                        android.content.Intent i2 = new android.content.Intent(
                            h.itemView.getContext(), CarpetDetailActivity.class);
                        i2.putExtra("job_id", j.id);
                        h.itemView.getContext().startActivity(i2);
                    }
                    return true;
                });
                h.layoutCarpets.addView(detail);
            }
        }
        @Override public int getItemCount() { return entries.size(); }
        static class VH extends RecyclerView.ViewHolder {
            TextView tvClientName, tvClientTotal; LinearLayout layoutCarpets;
            VH(View v) { super(v);
                tvClientName = v.findViewById(R.id.tvClientName);
                tvClientTotal = v.findViewById(R.id.tvClientTotal);
                layoutCarpets = v.findViewById(R.id.layoutCarpets); }
        }
    }
}
