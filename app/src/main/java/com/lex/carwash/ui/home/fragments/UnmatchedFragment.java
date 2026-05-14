package com.lex.carwash.ui.home.fragments;

import android.content.Context;
import android.os.Bundle;
import android.util.SparseBooleanArray;
import android.view.*;
import android.widget.*;
import androidx.annotation.*;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.ApiService;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.util.*;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class UnmatchedFragment extends Fragment {

    private RecyclerView rvUnmatched;
    private SwipeRefreshLayout swipeRefresh;
    private Button btnVehiclesTab, btnCarpetsTab;
    private TextView tvUnmatchedCount, tvUnmatchedTotal;
    private SessionManager session;
    private boolean showVehicles = true;
    private UnmatchedRowAdapter adapter;

    public static UnmatchedFragment newInstance() {
        return new UnmatchedFragment();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle saved) {
        return inflater.inflate(R.layout.fragment_unmatched, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        session = LexApplication.get().getSession();

        rvUnmatched = view.findViewById(R.id.rvUnmatched);
        swipeRefresh = view.findViewById(R.id.swipeRefresh);
        btnVehiclesTab = view.findViewById(R.id.btnVehiclesTab);
        btnCarpetsTab = view.findViewById(R.id.btnCarpetsTab);
        tvUnmatchedCount = view.findViewById(R.id.tvUnmatchedCount);
        tvUnmatchedTotal = view.findViewById(R.id.tvUnmatchedTotal);

        rvUnmatched.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new UnmatchedRowAdapter(this::onMatch, this::showMatchBottomSheet);
        rvUnmatched.setAdapter(adapter);

        // Setup tab buttons
        btnVehiclesTab.setOnClickListener(v -> {
            showVehicles = true;
            updateTabStyles();
            loadUnmatched();
        });

        btnCarpetsTab.setOnClickListener(v -> {
            showVehicles = false;
            updateTabStyles();
            loadUnmatched();
        });

        swipeRefresh.setColorSchemeResources(R.color.red_primary);
        swipeRefresh.setOnRefreshListener(() -> loadUnmatched());
        loadUnmatched();
    }

    private void updateTabStyles() {
        if (showVehicles) {
            btnVehiclesTab.setBackgroundResource(R.drawable.bg_toggle_active);
            btnVehiclesTab.setTextColor(0xFFE8001D);
            btnCarpetsTab.setBackgroundResource(R.drawable.bg_toggle_inactive);
            btnCarpetsTab.setTextColor(0xFF888888);
        } else {
            btnCarpetsTab.setBackgroundResource(R.drawable.bg_toggle_active);
            btnCarpetsTab.setTextColor(0xFFE8001D);
            btnVehiclesTab.setBackgroundResource(R.drawable.bg_toggle_inactive);
            btnVehiclesTab.setTextColor(0xFF888888);
        }
    }

    private void loadUnmatched() {
        swipeRefresh.setRefreshing(true);
        String filter = showVehicles ? "CARWASH" : "CARPET";

        ApiClient.getService(session).getUnmatched()
                .enqueue(new Callback<ApiResponse<List<MpesaCallback>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<MpesaCallback>>> c,
                                           Response<ApiResponse<List<MpesaCallback>>> r) {
                        swipeRefresh.setRefreshing(false);
                        if (r.isSuccessful() && r.body() != null && r.body().success) {
                            List<MpesaCallback> filtered = new ArrayList<>();
                            double totalAmount = 0;

                            for (MpesaCallback cb : r.body().data) {
                                if (filter.equals(cb.transactionType) && !cb.isMatched) {
                                    filtered.add(cb);
                                    totalAmount += cb.amount;
                                }
                            }
                            adapter.setItems(filtered);
                            tvUnmatchedCount.setText(filtered.size() + " transactions");
                            tvUnmatchedTotal.setText("KES " + FormatUtil.currency(totalAmount));
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<MpesaCallback>>> c, Throwable t) {
                        swipeRefresh.setRefreshing(false);
                        Toast.makeText(requireContext(), "Failed to load: " + t.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // Bottom sheet for manual match (short press)
    private void onMatch(MpesaCallback cb) {
        BottomSheetDialog bsd = new BottomSheetDialog(requireContext());
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_match_payment, null);
        bsd.setContentView(v);

        TextView tvAmount = v.findViewById(R.id.tvAmount);
        EditText etTxnId = v.findViewById(R.id.etTransactionId);
        Button btnMatch = v.findViewById(R.id.btnMatch);
        Button btnCancel = v.findViewById(R.id.btnCancel);

        tvAmount.setText("Match: " + FormatUtil.currency(cb.amount) + " | Ref: " + cb.receiptNumber);

        btnCancel.setOnClickListener(x -> bsd.dismiss());
        btnMatch.setOnClickListener(x -> {
            String txnIdStr = etTxnId.getText().toString().trim();
            if (txnIdStr.isEmpty()) {
                etTxnId.setError("Enter transaction ID");
                return;
            }

            ApiService.ManualMatchRequest req = new ApiService.ManualMatchRequest();
            req.callback_id = cb.id;
            req.transaction_id = Integer.parseInt(txnIdStr);

            ApiClient.getService(session).manualMatch(req)
                    .enqueue(new Callback<ApiResponse<Object>>() {
                        @Override
                        public void onResponse(Call<ApiResponse<Object>> c2,
                                               Response<ApiResponse<Object>> r2) {
                            bsd.dismiss();
                            if (r2.isSuccessful() && r2.body() != null && r2.body().success) {
                                Toast.makeText(requireContext(), "Matched successfully!",
                                        Toast.LENGTH_SHORT).show();
                                loadUnmatched(); // Refresh the list
                            } else {
                                Toast.makeText(requireContext(), "Match failed: " +
                                                (r2.body() != null ? r2.body().message : "Unknown error"),
                                        Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<ApiResponse<Object>> c2, Throwable t) {
                            bsd.dismiss();
                            Toast.makeText(requireContext(), "Network error: " + t.getMessage(),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
        });
        bsd.show();
    }

    // Bottom sheet for long press - shows unpaid transactions based on current tab
    private void showMatchBottomSheet(MpesaCallback callback) {
        if (showVehicles) {
            showUnpaidVehiclesBottomSheet(callback);
        } else {
            showUnpaidCarpetsBottomSheet(callback);
        }
    }

    // Bottom sheet for unpaid vehicle transactions
    private void showUnpaidVehiclesBottomSheet(MpesaCallback callback) {
        BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(requireContext());
        View sheetView = getLayoutInflater().inflate(R.layout.bottomsheet_unpaid_vehicles, null);
        bottomSheetDialog.setContentView(sheetView);
        bottomSheetDialog.setCancelable(true);

        // Initialize views
        TextView tvMpesaRef = sheetView.findViewById(R.id.tvMpesaRef);
        TextView tvMpesaPhone = sheetView.findViewById(R.id.tvMpesaPhone);
        TextView tvMpesaAmount = sheetView.findViewById(R.id.tvMpesaAmount);
        TextView tvSelectedTotal = sheetView.findViewById(R.id.tvSelectedTotal);
        TextView tvMatchStatus = sheetView.findViewById(R.id.tvMatchStatus);
        ProgressBar progressMatch = sheetView.findViewById(R.id.progressMatch);
        ListView lvVehicles = sheetView.findViewById(R.id.lvVehicles);
        TextView tvNoVehicles = sheetView.findViewById(R.id.tvNoVehicles);
        TextView tvMatchError = sheetView.findViewById(R.id.tvMatchError);
        Button btnCancel = sheetView.findViewById(R.id.btnMatchCancel);
        Button btnConfirm = sheetView.findViewById(R.id.btnMatchConfirm);

        // Set M-Pesa payment info
        tvMpesaRef.setText("Ref: " + (callback.receiptNumber != null ? callback.receiptNumber : "N/A"));
        tvMpesaPhone.setText("Phone: " + (callback.phoneNumber != null ? callback.phoneNumber : "N/A"));
        tvMpesaAmount.setText("KES " + FormatUtil.currency(callback.amount));

        // Load unpaid vehicle transactions
        swipeRefresh.setRefreshing(true);

        ApiClient.getService(session).getUnpaidVehicleTransactions()
                .enqueue(new Callback<ApiResponse<List<VehicleTransaction>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<VehicleTransaction>>> call,
                                           Response<ApiResponse<List<VehicleTransaction>>> response) {
                        swipeRefresh.setRefreshing(false);

                        if (response.isSuccessful() && response.body() != null && response.body().success) {
                            List<VehicleTransaction> unpaidTransactions = response.body().data;

                            if (unpaidTransactions == null || unpaidTransactions.isEmpty()) {
                                lvVehicles.setVisibility(View.GONE);
                                tvNoVehicles.setVisibility(View.VISIBLE);
                                tvMatchError.setText("No unpaid vehicle transactions found");
                                tvMatchError.setVisibility(View.VISIBLE);
                                btnConfirm.setEnabled(false);
                                return;
                            }

                            // Setup list view with checkbox for multiple selection
                            UnpaidVehicleAdapter vehicleAdapter = new UnpaidVehicleAdapter(
                                    requireContext(), unpaidTransactions, callback.amount);
                            lvVehicles.setAdapter(vehicleAdapter);
                            lvVehicles.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);

                            // Update total when selection changes
                            lvVehicles.setOnItemClickListener((parent, view, position, id) -> {
                                updateSelectedTotal(vehicleAdapter, tvSelectedTotal, tvMatchStatus,
                                        progressMatch, callback.amount, btnConfirm, tvMatchError);
                            });

                            // Initial update
                            updateSelectedTotal(vehicleAdapter, tvSelectedTotal, tvMatchStatus,
                                    progressMatch, callback.amount, btnConfirm, tvMatchError);

                        } else {
                            showError(tvNoVehicles, lvVehicles, "Failed to load transactions");
                            btnConfirm.setEnabled(false);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<VehicleTransaction>>> call, Throwable t) {
                        swipeRefresh.setRefreshing(false);
                        showError(tvNoVehicles, lvVehicles, "Network error: " + t.getMessage());
                        btnConfirm.setEnabled(false);
                    }
                });

        // Cancel button
        btnCancel.setOnClickListener(v -> bottomSheetDialog.dismiss());

        // Confirm match button
        btnConfirm.setOnClickListener(v -> {
            btnConfirm.setEnabled(false);
            btnConfirm.setText("Matching...");

            // Get selected transactions
            UnpaidVehicleAdapter vehicleAdapter = (UnpaidVehicleAdapter) lvVehicles.getAdapter();
            List<Integer> selectedIds = vehicleAdapter.getSelectedTransactionIds();

            if (selectedIds.isEmpty()) {
                tvMatchError.setText("Please select at least one transaction");
                tvMatchError.setVisibility(View.VISIBLE);
                btnConfirm.setEnabled(true);
                btnConfirm.setText("CONFIRM MATCH");
                return;
            }

            ApiClient.getService(session).bulkVehicleMatch(new BulkVehicleMatchRequest(callback.id, selectedIds, callback.amount))
                    .enqueue(new Callback<ApiResponse<Object>>() {
                        @Override
                        public void onResponse(Call<ApiResponse<Object>> call,
                                               Response<ApiResponse<Object>> response) {
                            bottomSheetDialog.dismiss();
                            if (response.isSuccessful() && response.body() != null && response.body().success) {
                                Toast.makeText(requireContext(),
                                        "Successfully matched " + selectedIds.size() + " vehicle transaction(s)!",
                                        Toast.LENGTH_LONG).show();
                                loadUnmatched(); // Refresh the list
                            } else {
                                String errorMsg = response.body() != null ? response.body().message : "Match failed";
                                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_SHORT).show();
                                btnConfirm.setEnabled(true);
                                btnConfirm.setText("CONFIRM MATCH");
                            }
                        }

                        @Override
                        public void onFailure(Call<ApiResponse<Object>> call, Throwable t) {
                            bottomSheetDialog.dismiss();
                            Toast.makeText(requireContext(), "Network error: " + t.getMessage(),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
        });

        bottomSheetDialog.show();
    }

    // Bottom sheet for unpaid carpet transactions
    private void showUnpaidCarpetsBottomSheet(MpesaCallback callback) {
        BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(requireContext());
        View sheetView = getLayoutInflater().inflate(R.layout.bottomsheet_unpaid_carpets, null);
        bottomSheetDialog.setContentView(sheetView);
        bottomSheetDialog.setCancelable(true);

        // Initialize views
        TextView tvMpesaRef = sheetView.findViewById(R.id.tvMpesaRef);
        TextView tvMpesaPhone = sheetView.findViewById(R.id.tvMpesaPhone);
        TextView tvMpesaAmount = sheetView.findViewById(R.id.tvMpesaAmount);
        TextView tvSelectedTotal = sheetView.findViewById(R.id.tvSelectedTotal);
        TextView tvMatchStatus = sheetView.findViewById(R.id.tvMatchStatus);
        ProgressBar progressMatch = sheetView.findViewById(R.id.progressMatch);
        ListView lvCarpets = sheetView.findViewById(R.id.lvCarpets);
        TextView tvNoCarpets = sheetView.findViewById(R.id.tvNoCarpets);
        TextView tvMatchError = sheetView.findViewById(R.id.tvMatchError);
        Button btnCancel = sheetView.findViewById(R.id.btnMatchCancel);
        Button btnConfirm = sheetView.findViewById(R.id.btnMatchConfirm);

        // Set M-Pesa payment info
        tvMpesaRef.setText("Ref: " + (callback.receiptNumber != null ? callback.receiptNumber : "N/A"));
        tvMpesaPhone.setText("Phone: " + (callback.phoneNumber != null ? callback.phoneNumber : "N/A"));
        tvMpesaAmount.setText("KES " + FormatUtil.currency(callback.amount));

        // Load unpaid carpet jobs
        swipeRefresh.setRefreshing(true);

        ApiClient.getService(session).getUnpaidCarpetJobs()
                .enqueue(new Callback<ApiResponse<List<CarpetJob>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<CarpetJob>>> call,
                                           Response<ApiResponse<List<CarpetJob>>> response) {
                        swipeRefresh.setRefreshing(false);

                        if (response.isSuccessful() && response.body() != null && response.body().success) {
                            List<CarpetJob> unpaidCarpets = response.body().data;

                            if (unpaidCarpets == null || unpaidCarpets.isEmpty()) {
                                lvCarpets.setVisibility(View.GONE);
                                tvNoCarpets.setVisibility(View.VISIBLE);
                                tvMatchError.setText("No unpaid carpet jobs found");
                                tvMatchError.setVisibility(View.VISIBLE);
                                btnConfirm.setEnabled(false);
                                return;
                            }

                            // Setup list view with checkbox for multiple selection
                            UnpaidCarpetAdapter carpetAdapter = new UnpaidCarpetAdapter(
                                    requireContext(), unpaidCarpets, callback.amount);
                            lvCarpets.setAdapter(carpetAdapter);
                            lvCarpets.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);

                            // Update total when selection changes
                            lvCarpets.setOnItemClickListener((parent, view, position, id) -> {
                                updateSelectedTotalForCarpets(carpetAdapter, tvSelectedTotal, tvMatchStatus,
                                        progressMatch, callback.amount, btnConfirm, tvMatchError);
                            });

                            // Initial update
                            updateSelectedTotalForCarpets(carpetAdapter, tvSelectedTotal, tvMatchStatus,
                                    progressMatch, callback.amount, btnConfirm, tvMatchError);

                        } else {
                            showCarpetError(tvNoCarpets, lvCarpets, "Failed to load carpet jobs");
                            btnConfirm.setEnabled(false);
                        }
                    }

                    @Override
                    public void onFailure(Call<ApiResponse<List<CarpetJob>>> call, Throwable t) {
                        swipeRefresh.setRefreshing(false);
                        showCarpetError(tvNoCarpets, lvCarpets, "Network error: " + t.getMessage());
                        btnConfirm.setEnabled(false);
                    }
                });

        // Cancel button
        btnCancel.setOnClickListener(v -> bottomSheetDialog.dismiss());

        // Confirm match button
        btnConfirm.setOnClickListener(v -> {
            btnConfirm.setEnabled(false);
            btnConfirm.setText("Matching...");

            // Get selected carpet jobs
            UnpaidCarpetAdapter carpetAdapter = (UnpaidCarpetAdapter) lvCarpets.getAdapter();
            List<Integer> selectedIds = carpetAdapter.getSelectedCarpetIds();

            if (selectedIds.isEmpty()) {
                tvMatchError.setText("Please select at least one carpet job");
                tvMatchError.setVisibility(View.VISIBLE);
                btnConfirm.setEnabled(true);
                btnConfirm.setText("CONFIRM MATCH");
                return;
            }

            ApiClient.getService(session).bulkCarpetMatch(new BulkCarpetMatchRequest(callback.id, selectedIds, callback.amount))
                    .enqueue(new Callback<ApiResponse<Object>>() {
                        @Override
                        public void onResponse(Call<ApiResponse<Object>> call,
                                               Response<ApiResponse<Object>> response) {
                            bottomSheetDialog.dismiss();
                            if (response.isSuccessful() && response.body() != null && response.body().success) {
                                Toast.makeText(requireContext(),
                                        "Successfully matched " + selectedIds.size() + " carpet job(s)!",
                                        Toast.LENGTH_LONG).show();
                                loadUnmatched(); // Refresh the list
                            } else {
                                String errorMsg = response.body() != null ? response.body().message : "Match failed";
                                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_SHORT).show();
                                btnConfirm.setEnabled(true);
                                btnConfirm.setText("CONFIRM MATCH");
                            }
                        }

                        @Override
                        public void onFailure(Call<ApiResponse<Object>> call, Throwable t) {
                            bottomSheetDialog.dismiss();
                            Toast.makeText(requireContext(), "Network error: " + t.getMessage(),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
        });

        bottomSheetDialog.show();
    }

    private void updateSelectedTotal(UnpaidVehicleAdapter adapter, TextView tvSelectedTotal,
                                     TextView tvMatchStatus, ProgressBar progressMatch,
                                     double mpesaAmount, Button btnConfirm, TextView tvMatchError) {
        double selectedTotal = adapter.getSelectedTotal();
        tvSelectedTotal.setText("KES " + FormatUtil.currency(selectedTotal));

        double difference = mpesaAmount - selectedTotal;
        int progressPercent = (int) ((selectedTotal / mpesaAmount) * 100);
        progressMatch.setProgress(Math.min(progressPercent, 100));

        if (Math.abs(difference) < 0.01) { // Exact match
            tvMatchStatus.setText("✓ Exact match");
            tvMatchStatus.setTextColor(0xFF4CAF50);
            tvMatchError.setVisibility(View.GONE);
            btnConfirm.setEnabled(true);
        } else if (difference > 0) {
            tvMatchStatus.setText(String.format("Need KES %.2f more", difference));
            tvMatchStatus.setTextColor(0xFFFF9800);
            tvMatchError.setVisibility(View.GONE);
            btnConfirm.setEnabled(false);
        } else {
            tvMatchStatus.setText(String.format("Exceeds by KES %.2f", -difference));
            tvMatchStatus.setTextColor(0xFFF44336);
            tvMatchError.setVisibility(View.GONE);
            btnConfirm.setEnabled(false);
        }
    }

    private void updateSelectedTotalForCarpets(UnpaidCarpetAdapter adapter, TextView tvSelectedTotal,
                                               TextView tvMatchStatus, ProgressBar progressMatch,
                                               double mpesaAmount, Button btnConfirm, TextView tvMatchError) {
        double selectedTotal = adapter.getSelectedTotal();
        tvSelectedTotal.setText("KES " + FormatUtil.currency(selectedTotal));

        double difference = mpesaAmount - selectedTotal;
        int progressPercent = (int) ((selectedTotal / mpesaAmount) * 100);
        progressMatch.setProgress(Math.min(progressPercent, 100));

        if (Math.abs(difference) < 0.01) { // Exact match
            tvMatchStatus.setText("✓ Exact match");
            tvMatchStatus.setTextColor(0xFF4CAF50);
            tvMatchError.setVisibility(View.GONE);
            btnConfirm.setEnabled(true);
        } else if (difference > 0) {
            tvMatchStatus.setText(String.format("Need KES %.2f more", difference));
            tvMatchStatus.setTextColor(0xFFFF9800);
            tvMatchError.setVisibility(View.GONE);
            btnConfirm.setEnabled(false);
        } else {
            tvMatchStatus.setText(String.format("Exceeds by KES %.2f", -difference));
            tvMatchStatus.setTextColor(0xFFF44336);
            tvMatchError.setVisibility(View.GONE);
            btnConfirm.setEnabled(false);
        }
    }

    private void showError(TextView tvNoVehicles, ListView lvVehicles, String message) {
        lvVehicles.setVisibility(View.GONE);
        tvNoVehicles.setVisibility(View.VISIBLE);
        tvNoVehicles.setText(message);
    }

    private void showCarpetError(TextView tvNoCarpets, ListView lvCarpets, String message) {
        lvCarpets.setVisibility(View.GONE);
        tvNoCarpets.setVisibility(View.VISIBLE);
        tvNoCarpets.setText(message);
    }

    // Adapter for unmatched list with long press support
    static class UnmatchedRowAdapter extends RecyclerView.Adapter<UnmatchedRowAdapter.VH> {
        interface OnMatch {
            void match(MpesaCallback cb);
        }
        interface OnLongPress {
            void longPress(MpesaCallback cb);
        }

        private final List<MpesaCallback> items = new ArrayList<>();
        private final OnMatch onMatch;
        private final OnLongPress onLongPress;

        UnmatchedRowAdapter(OnMatch m, OnLongPress lp) {
            this.onMatch = m;
            this.onLongPress = lp;
        }

        void setItems(List<MpesaCallback> list) {
            items.clear();
            if(list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_unmatched_row, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            MpesaCallback cb = items.get(pos);
            h.tvName.setText(cb.accountReference != null ? cb.accountReference : "—");
            h.tvTime.setText(cb.createdAt != null && cb.createdAt.length() >= 16 ?
                    cb.createdAt.substring(11,16) : "—");
            h.tvAccNo.setText(cb.accountReference != null ? cb.accountReference : "—");
            h.tvAmount.setText("KES " + String.format("%,.0f", cb.amount));
            h.tvRef.setText(cb.receiptNumber != null ? cb.receiptNumber : "—");

            h.btnMatch.setOnClickListener(v -> onMatch.match(cb));
            h.itemView.setOnLongClickListener(v -> {
                onLongPress.longPress(cb);
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvName, tvTime, tvAccNo, tvAmount, tvRef;
            Button btnMatch;

            VH(View v) {
                super(v);
                tvName = v.findViewById(R.id.tvName);
                tvTime = v.findViewById(R.id.tvTime);
                tvAccNo = v.findViewById(R.id.tvAccNo);
                tvAmount = v.findViewById(R.id.tvAmount);
                tvRef = v.findViewById(R.id.tvRef);
                btnMatch = v.findViewById(R.id.btnMatch);
            }
        }
    }

    // Adapter for unpaid vehicles list with checkboxes
    static class UnpaidVehicleAdapter extends BaseAdapter {
        private Context context;
        private List<VehicleTransaction> transactions;
        private SparseBooleanArray selectedPositions;
        private double mpesaAmount;

        UnpaidVehicleAdapter(Context context, List<VehicleTransaction> transactions, double mpesaAmount) {
            this.context = context;
            this.transactions = transactions;
            this.mpesaAmount = mpesaAmount;
            this.selectedPositions = new SparseBooleanArray();
        }

        @Override
        public int getCount() {
            return transactions.size();
        }

        @Override
        public Object getItem(int position) {
            return transactions.get(position);
        }

        @Override
        public long getItemId(int position) {
            return transactions.get(position).id;
        }

        public double getSelectedTotal() {
            double total = 0;
            for (int i = 0; i < selectedPositions.size(); i++) {
                int key = selectedPositions.keyAt(i);
                if (selectedPositions.valueAt(i)) {
                    total += transactions.get(key).balance;
                }
            }
            return total;
        }

        public List<Integer> getSelectedTransactionIds() {
            List<Integer> ids = new ArrayList<>();
            for (int i = 0; i < selectedPositions.size(); i++) {
                int key = selectedPositions.keyAt(i);
                if (selectedPositions.valueAt(i)) {
                    ids.add(transactions.get(key).id);
                }
            }
            return ids;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(context)
                        .inflate(R.layout.item_unpaid_vehicle, parent, false);
            }

            VehicleTransaction transaction = transactions.get(position);

            CheckBox checkBox = convertView.findViewById(R.id.cbSelect);
            TextView tvVehicleInfo = convertView.findViewById(R.id.tvVehicleInfo);
            TextView tvBalance = convertView.findViewById(R.id.tvBalance);
            TextView tvTotal = convertView.findViewById(R.id.tvTotal);
            TextView tvStatus = convertView.findViewById(R.id.tvStatus);

            // Build vehicle info string
            String vehicleInfo = "";

            // Get registration number from Vehicle object
            if (transaction.vehicle != null) {
                if (transaction.vehicle.registrationNumber != null &&
                        !transaction.vehicle.registrationNumber.isEmpty()) {
                    vehicleInfo = transaction.vehicle.registrationNumber;
                } else {
                    vehicleInfo = "N/A";
                }

                // Note: Customer name is not available in this structure
                // The VehicleData class doesn't have customer name field
                // You might need to add it to the backend response if needed
            } else {
                vehicleInfo = "Vehicle #" + transaction.vehicleId;
            }

            String customerName = "";

            // Try to get customer name from multiple possible locations
            if (transaction.customerName != null && !transaction.customerName.isEmpty()) {
                customerName = transaction.customerName;
            }

            // Append customer name if available
            if (!customerName.isEmpty()) {
                vehicleInfo += " - " + customerName;
            }

            tvVehicleInfo.setText(vehicleInfo);

            // Set balance and total amounts
            tvBalance.setText("KES " + String.format("%,.2f", transaction.balance));
            tvTotal.setText("KES " + String.format("%,.2f", transaction.totalAmount));

            // Payment status with appropriate colors
            String paymentStatus = transaction.paymentStatus;
            if ("PAID".equals(paymentStatus)) {
                tvStatus.setText("PAID");
                tvStatus.setTextColor(0xFF4CAF50); // Green
                checkBox.setEnabled(false);
            } else if ("PARTIAL".equals(paymentStatus)) {
                tvStatus.setText("PARTIAL");
                tvStatus.setTextColor(0xFFFF9800); // Orange
                checkBox.setEnabled(true);
            } else {
                tvStatus.setText("NOT PAID");
                tvStatus.setTextColor(0xFFF44336); // Red
                checkBox.setEnabled(true);
            }

            // Set checkbox state
            checkBox.setChecked(selectedPositions.get(position, false));

            // Handle checkbox changes
            checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    double newTotal = getSelectedTotal() + transaction.balance;
                    if (newTotal <= mpesaAmount + 0.01) {
                        selectedPositions.put(position, true);
                    } else {
                        checkBox.setChecked(false);
                        Toast.makeText(context, "Selection would exceed M-PESA amount",
                                Toast.LENGTH_SHORT).show();
                    }
                } else {
                    selectedPositions.delete(position);
                }
                notifyDataSetChanged();
            });

            return convertView;
        }
    }

    // Adapter for unpaid carpet jobs list with checkboxes
    static class UnpaidCarpetAdapter extends BaseAdapter {
        private Context context;
        private List<CarpetJob> carpetJobs;
        private SparseBooleanArray selectedPositions;
        private double mpesaAmount;

        UnpaidCarpetAdapter(Context context, List<CarpetJob> carpetJobs, double mpesaAmount) {
            this.context = context;
            this.carpetJobs = carpetJobs;
            this.mpesaAmount = mpesaAmount;
            this.selectedPositions = new SparseBooleanArray();
        }

        @Override
        public int getCount() {
            return carpetJobs.size();
        }

        @Override
        public Object getItem(int position) {
            return carpetJobs.get(position);
        }

        @Override
        public long getItemId(int position) {
            return carpetJobs.get(position).id;
        }

        public double getSelectedTotal() {
            double total = 0;
            for (int i = 0; i < selectedPositions.size(); i++) {
                int key = selectedPositions.keyAt(i);
                if (selectedPositions.valueAt(i)) {
                    total += carpetJobs.get(key).totalAmount;
                }
            }
            return total;
        }

        public List<Integer> getSelectedCarpetIds() {
            List<Integer> ids = new ArrayList<>();
            for (int i = 0; i < selectedPositions.size(); i++) {
                int key = selectedPositions.keyAt(i);
                if (selectedPositions.valueAt(i)) {
                    ids.add(carpetJobs.get(key).id);
                }
            }
            return ids;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(context)
                        .inflate(R.layout.item_unpaid_carpet, parent, false);
            }

            CarpetJob carpet = carpetJobs.get(position);

            CheckBox checkBox = convertView.findViewById(R.id.cbSelect);
            TextView tvCarpetInfo = convertView.findViewById(R.id.tvCarpetInfo);
            TextView tvCustomerName = convertView.findViewById(R.id.tvCustomerName);
            TextView tvBalance = convertView.findViewById(R.id.tvBalance);
            TextView tvTotal = convertView.findViewById(R.id.tvTotal);
            TextView tvStatus = convertView.findViewById(R.id.tvStatus);

            String carpetInfo = "Carpet Job #" + carpet.id;
            if (carpet.carpetType != null && !carpet.carpetType.isEmpty()) {
                carpetInfo += " - " + carpet.carpetType;
            }
            tvCarpetInfo.setText(carpetInfo);

            if (carpet.customerName != null && !carpet.customerName.isEmpty()) {
                tvCustomerName.setText(carpet.customerName);
                tvCustomerName.setVisibility(View.VISIBLE);
            } else {
                tvCustomerName.setVisibility(View.GONE);
            }

            tvBalance.setText("KES " + FormatUtil.currency(carpet.balanceDue));
            tvTotal.setText("KES " + FormatUtil.currency(carpet.totalAmount));

            // Payment status
            if ("PAID".equals(carpet.paymentStatus)) {
                tvStatus.setText("PAID");
                tvStatus.setTextColor(0xFF4CAF50);
                checkBox.setEnabled(false);
            } else {
                tvStatus.setText("NOT PAID");
                tvStatus.setTextColor(0xFFF44336);
                checkBox.setEnabled(true);
            }

            checkBox.setChecked(selectedPositions.get(position, false));
            checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    double newTotal = getSelectedTotal() + carpet.totalAmount;
                    if (newTotal <= mpesaAmount + 0.01) {
                        selectedPositions.put(position, true);
                    } else {
                        checkBox.setChecked(false);
                        Toast.makeText(context, "Selection would exceed M-PESA amount",
                                Toast.LENGTH_SHORT).show();
                    }
                } else {
                    selectedPositions.delete(position);
                }
                notifyDataSetChanged();
            });

            return convertView;
        }
    }
}