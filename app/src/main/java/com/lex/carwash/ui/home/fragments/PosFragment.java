package com.lex.carwash.ui.home.fragments;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.db.LexDatabase;
import com.lex.carwash.data.db.entity.CachedService;
import com.lex.carwash.data.db.entity.CachedUser;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.ApiService;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.ui.receipts.ReceiptGenerator;
import com.lex.carwash.ui.supervisor.NewTransactionActivity;
import com.lex.carwash.ui.supervisor.TransactionAdapter;
import com.lex.carwash.ui.supervisor.TransactionDetailActivity;
import com.lex.carwash.ui.supervisor.VehicleStatementActivity;
import com.lex.carwash.util.*;
import java.util.*;
import java.util.concurrent.Executors;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PosFragment extends Fragment {

    // ── Views ────────────────────────────────────────────────────────────────
    private RecyclerView rvTransactions;
    private SwipeRefreshLayout swipeRefresh;
    private Button btnVehicles, btnCarpets, btnPending, btnCollected;
    private LinearLayout layoutSubTabs, layoutSyncBar;
    private TextView tvCount, tvSumLabel, tvPaid, tvUnpaid, tvSyncCount;

    // ── State ─────────────────────────────────────────────────────────────────
    private TransactionAdapter adapter;
    private boolean showVehicles = true;
    private boolean showPending  = true;
    private SessionManager session;
    private LexDatabase db;
    private List<CachedUser>    cachedAttendants = new ArrayList<>();
    private List<CachedService> cachedServices   = new ArrayList<>();

    public static PosFragment newInstance() { return new PosFragment(); }

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_pos, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = LexApplication.get().getSession();
        db      = LexApplication.get().getDatabase();

        rvTransactions = view.findViewById(R.id.rvTransactions);
        swipeRefresh   = view.findViewById(R.id.swipeRefresh);
        btnVehicles    = view.findViewById(R.id.btnVehicles);
        btnCarpets     = view.findViewById(R.id.btnCarpets);
        btnPending     = view.findViewById(R.id.btnPending);
        btnCollected   = view.findViewById(R.id.btnCollected);
        layoutSubTabs  = view.findViewById(R.id.layoutSubTabs);
        layoutSyncBar  = view.findViewById(R.id.layoutSyncBar);
        tvCount        = view.findViewById(R.id.tvCount);
        tvSumLabel     = view.findViewById(R.id.tvSumLabel);
        tvPaid         = view.findViewById(R.id.tvPaid);
        tvUnpaid       = view.findViewById(R.id.tvUnpaid);
        tvSyncCount    = view.findViewById(R.id.tvSyncCount);

        adapter = new TransactionAdapter();
        rvTransactions.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvTransactions.setAdapter(adapter);
        rvTransactions.addItemDecoration(new DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL));

        // Single tap → open detail
        adapter.setClickListener((localId, serverId) -> {
            Intent i = new Intent(getActivity(), TransactionDetailActivity.class);
            if (serverId != null) i.putExtra("server_id", serverId);
            startActivity(i);
        });

        adapter.setLongListener(this::showLongPressMenu);

        btnVehicles.setOnClickListener(v -> selectVehicles());
        btnCarpets.setOnClickListener(v -> selectCarpets());
        btnPending.setOnClickListener(v -> selectPending());
        btnCollected.setOnClickListener(v -> selectCollected());

        swipeRefresh.setColorSchemeResources(R.color.red_primary);
        swipeRefresh.setOnRefreshListener(this::loadData);

        preloadCache();
        observeLocalData();
        loadData();
    }

    // ── Cache preload ─────────────────────────────────────────────────────────
    private void preloadCache() {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<CachedUser>    atts = db.cacheDao().getAttendants(session.getBranchId());
            List<CachedService> svcs = db.cacheDao().getServices(null);
            if (isAdded()) {
                requireActivity().runOnUiThread(() -> {
                    cachedAttendants.clear(); if (atts != null) cachedAttendants.addAll(atts);
                    cachedServices.clear();   if (svcs != null) cachedServices.addAll(svcs);
                });
            }
        });
    }

    // ────────────────────────────────────────────────────────────────────────
    // ── LONG-PRESS MENU ──────────────────────────────────────────────────────
    // ────────────────────────────────────────────────────────────────────────
    private void showLongPressMenu(int localId, Integer serverId, VehicleTransaction serverTxn, TransactionAdapter.Row row) {
        if (!isAdded()) return;

        boolean hasPendingBalance = row.getBalance() > 0.5;
        boolean isOffline         = row.isOffline();
        boolean isPaid            = "PAID".equals(row.getStatus());

        String title = row.getReg() + "  •  " + FormatUtil.currency(row.getTotal());

        // Build option list dynamically
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();

        // 1. View Details → Vehicle Statement (debit/credit ledger)
        labels.add("📋  View Details / Statement");
        actions.add(() -> {
            String reg = row.getReg();
            if (reg == null || reg.isEmpty() || "—".equals(reg)) {
                Toast.makeText(requireContext(), "Registration not available", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent i = new Intent(getActivity(), VehicleStatementActivity.class);
            i.putExtra(VehicleStatementActivity.EXTRA_REG, reg);
            if (serverId != null) i.putExtra(VehicleStatementActivity.EXTRA_SERVER_ID, serverId);
            startActivity(i);
        });

        // 2. Share E-Receipt
        labels.add("📄  Share E-Receipt");
        actions.add(() -> {
            if (serverTxn != null) {
                ReceiptGenerator.generateAndShare(requireContext(), serverTxn);
            } else if (serverId != null) {
                fetchThenReceipt(serverId);
            } else {
                Toast.makeText(requireContext(), "Sync required for receipt", Toast.LENGTH_SHORT).show();
            }
        });

        // 3. Request Payment — always shown, smart by method
        labels.add(hasPendingBalance ? "💳  Request Payment  (" + FormatUtil.currency(row.getBalance()) + " due)" : "💳  Request Payment");
        actions.add(() -> showQuickPaymentSheet(serverId, serverTxn, row));

        // 4. Assign / Reassign Attendant (requires server record)
        if (serverId != null && !isOffline) {
            labels.add("👤  Assign / Reassign Attendant");
            actions.add(() -> showAssignAttendantSheet(serverId, serverTxn));
        }

        // 5. Edit Transaction (requires server record, not paid)
        if (serverId != null && !isOffline && !isPaid) {
            labels.add("✏️  Edit Transaction");
            actions.add(() -> showEditTransactionSheet(serverId, serverTxn));
        } else if (isOffline) {
            labels.add("✏️  Edit  (sync first)");
            actions.add(() -> Toast.makeText(requireContext(), "Sync this transaction first to edit", Toast.LENGTH_SHORT).show());
        }

        // 6. Cancel Transaction (supervisor+ and not paid)
        if (!isPaid && session.getRoleLevel() >= 2) {
            labels.add("🗑  Cancel / Delete");
            actions.add(() -> confirmDelete(serverId, localId, serverTxn));
        }

        String[] opts = labels.toArray(new String[0]);
        new AlertDialog.Builder(requireContext())
                .setTitle(title)
                .setItems(opts, (d, w) -> actions.get(w).run())
                .setNegativeButton("Dismiss", null)
                .show();
    }

    // ────────────────────────────────────────────────────────────────────────
    // ── QUICK PAYMENT SHEET ───────────────────────────────────────────────────
    // ────────────────────────────────────────────────────────────────────────
    private void showQuickPaymentSheet(Integer serverId, VehicleTransaction serverTxn, TransactionAdapter.Row row) {
        if (!isAdded()) return;
        if (serverId == null || serverId <= 0) {
            Toast.makeText(requireContext(), "Sync transaction first to record payment", Toast.LENGTH_SHORT).show();
            return;
        }

        BottomSheetDialog bsd = new BottomSheetDialog(requireContext());
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_quick_payment, null);
        bsd.setContentView(v);

        // ── Header
        TextView tvReg      = v.findViewById(R.id.tvQpReg);
        TextView tvModel    = v.findViewById(R.id.tvQpModel);
        TextView tvBalance  = v.findViewById(R.id.tvQpBalance);
        TextView tvServices = v.findViewById(R.id.tvQpServices);
        TextView tvError    = v.findViewById(R.id.tvQpError);
        Button   btnConfirm = v.findViewById(R.id.btnQpConfirm);

        // Payment method buttons
        Button btnCash  = v.findViewById(R.id.btnQpCash);
        Button btnMpesa = v.findViewById(R.id.btnQpMpesa);
        Button btnMixed = v.findViewById(R.id.btnQpMixed);

        // Panels
        LinearLayout panelCash  = v.findViewById(R.id.panelCash);
        LinearLayout panelMpesa = v.findViewById(R.id.panelMpesa);
        LinearLayout panelMixed = v.findViewById(R.id.panelMixed);

        // Cash panel views
        EditText etCashAmount = v.findViewById(R.id.etQpCashAmount);

        // M-Pesa panel views
        EditText etPhone = v.findViewById(R.id.etQpPhone);
        EditText etRef   = v.findViewById(R.id.etQpRef);
        Button   btnSTK  = v.findViewById(R.id.btnQpSTK);

        // Mixed panel views
        EditText etMixedCash  = v.findViewById(R.id.etQpMixedCash);
        EditText etMixedPhone = v.findViewById(R.id.etQpMixedPhone);
        TextView tvMpesaBal   = v.findViewById(R.id.tvQpMpesaBalance);
        Button   btnMixedSTK  = v.findViewById(R.id.btnQpMixedSTK);

        // ── Populate header
        double due = row.getBalance();
        if (tvReg     != null) tvReg.setText(row.getReg());
        if (tvModel   != null) tvModel.setText(row.getModel());
        if (tvBalance != null) tvBalance.setText(FormatUtil.currency(due));

        if (tvServices != null && serverTxn != null && serverTxn.serviceLines != null) {
            StringBuilder sb = new StringBuilder();
            for (VehicleTransaction.ServiceLine sl : serverTxn.serviceLines) {
                if (sb.length() > 0) sb.append("  ·  ");
                sb.append(sl.service != null ? sl.service.name : "Service");
                sb.append("  ").append(FormatUtil.currency(sl.unitPrice));
            }
            tvServices.setText(sb);
        }

        // ── Method state
        final int[] selectedMethod = {0}; // 0=CASH, 1=MPESA, 2=MIXED
        Runnable selectCashFn  = () -> selectQpMethod(0, btnCash, btnMpesa, btnMixed, panelCash, panelMpesa, panelMixed, selectedMethod);
        Runnable selectMpesaFn = () -> selectQpMethod(1, btnCash, btnMpesa, btnMixed, panelCash, panelMpesa, panelMixed, selectedMethod);
        Runnable selectMixedFn = () -> selectQpMethod(2, btnCash, btnMpesa, btnMixed, panelCash, panelMpesa, panelMixed, selectedMethod);

        if (btnCash  != null) btnCash.setOnClickListener(x  -> selectCashFn.run());
        if (btnMpesa != null) btnMpesa.setOnClickListener(x -> selectMpesaFn.run());
        if (btnMixed != null) btnMixed.setOnClickListener(x -> selectMixedFn.run());

        // Default to CASH
        selectCashFn.run();
        if (etCashAmount != null) etCashAmount.setText(String.format("%.0f", due));

        // ── Mixed: auto-calculate M-Pesa balance
        if (etMixedCash != null && tvMpesaBal != null) {
            etMixedCash.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void afterTextChanged(Editable s) {
                    try {
                        double cashPart   = s.length() > 0 ? Double.parseDouble(s.toString()) : 0;
                        double mpesaPart  = Math.max(0, due - cashPart);
                        tvMpesaBal.setText(FormatUtil.currency(mpesaPart));
                    } catch (NumberFormatException e) { tvMpesaBal.setText(FormatUtil.currency(due)); }
                }
            });
            etMixedCash.setText("0");
        }

        // ── STK Push helpers
        final String serverReg = row.getReg();
        if (btnSTK != null) btnSTK.setOnClickListener(x -> {
            String phone = etPhone != null ? etPhone.getText().toString().trim() : "";
            if (phone.isEmpty()) { showQpError(tvError, "Enter phone number"); return; }
            sendSTK(phone, due, serverReg, serverId, tvError, btnSTK);
        });

        if (btnMixedSTK != null) btnMixedSTK.setOnClickListener(x -> {
            String phone = etMixedPhone != null ? etMixedPhone.getText().toString().trim() : "";
            if (phone.isEmpty()) { showQpError(tvError, "Enter M-Pesa phone"); return; }
            double cashPart = 0;
            try { cashPart = etMixedCash != null ? Double.parseDouble(etMixedCash.getText().toString()) : 0; } catch (Exception ignored) {}
            double mpesaPart = Math.max(0, due - cashPart);
            if (mpesaPart <= 0) { showQpError(tvError, "Cash covers full amount — no M-Pesa needed"); return; }
            sendSTK(phone, mpesaPart, serverReg, serverId, tvError, btnMixedSTK);
        });

        // ── Confirm
        if (btnConfirm != null) btnConfirm.setOnClickListener(x -> {
            if (tvError != null) tvError.setVisibility(View.GONE);

            SyncModels.PaymentRequest req = new SyncModels.PaymentRequest();
            switch (selectedMethod[0]) {
                case 0: // CASH
                    req.paymentMethod = "CASH";
                    try { req.amount = etCashAmount != null ? Double.parseDouble(etCashAmount.getText().toString()) : due; }
                    catch (NumberFormatException e) { req.amount = due; }
                    break;
                case 1: // MPESA
                    String ref = etRef != null ? etRef.getText().toString().trim() : "";
                    String phone1 = etPhone != null ? etPhone.getText().toString().trim() : "";
                    if (ref.isEmpty() && phone1.isEmpty()) { showQpError(tvError, "Enter M-Pesa reference or phone"); return; }
                    req.paymentMethod = "MPESA";
                    req.amount = due;
                    req.mpesaReference = ref;
                    req.mpesaPhone = phone1;
                    break;
                case 2: // MIXED
                    double cashPart2 = 0;
                    try { cashPart2 = etMixedCash != null ? Double.parseDouble(etMixedCash.getText().toString()) : 0; } catch (Exception ignored) {}
                    String phone2 = etMixedPhone != null ? etMixedPhone.getText().toString().trim() : "";
                    if (cashPart2 <= 0 && phone2.isEmpty()) { showQpError(tvError, "Enter cash amount or M-Pesa phone"); return; }
                    req.paymentMethod = "MIXED";
                    req.amount = due;
                    req.notes = String.format("Cash: %.0f, MPesa balance: %.0f", cashPart2, Math.max(0, due - cashPart2));
                    req.mpesaPhone = phone2;
                    break;
            }

            btnConfirm.setEnabled(false);
            btnConfirm.setText("Recording…");

            ApiClient.getService(session).recordVehiclePayment(serverId, req)
                    .enqueue(new Callback<ApiResponse<Object>>() {
                        @Override public void onResponse(Call<ApiResponse<Object>> c, Response<ApiResponse<Object>> r) {
                            if (!isAdded()) return;
                            if (r.isSuccessful() && r.body() != null && r.body().success) {
                                bsd.dismiss();
                                Toast.makeText(requireContext(), "✅ Payment recorded!", Toast.LENGTH_SHORT).show();
                                loadData();
                            } else {
                                btnConfirm.setEnabled(true); btnConfirm.setText("CONFIRM PAYMENT");
                                String msg = r.body() != null && r.body().message != null ? r.body().message : "Payment failed";
                                showQpError(tvError, msg);
                            }
                        }
                        @Override public void onFailure(Call<ApiResponse<Object>> c, Throwable t) {
                            if (!isAdded()) return;
                            btnConfirm.setEnabled(true); btnConfirm.setText("CONFIRM PAYMENT");
                            showQpError(tvError, "Network error: " + t.getMessage());
                        }
                    });
        });

        bsd.show();
    }

    /** Switch the visible panel and highlight the active method button */
    private void selectQpMethod(int method, Button bCash, Button bMpesa, Button bMixed,
                                LinearLayout pCash, LinearLayout pMpesa, LinearLayout pMixed,
                                int[] selectedMethod) {
        selectedMethod[0] = method;
        int active = R.drawable.bg_red_btn, inactive = R.drawable.bg_toggle_inactive;
        if (bCash  != null) { bCash.setBackgroundResource(method==0?active:inactive); bCash.setTextColor(method==0?0xFFFFFFFF:0xFF888888); }
        if (bMpesa != null) { bMpesa.setBackgroundResource(method==1?active:inactive); bMpesa.setTextColor(method==1?0xFFFFFFFF:0xFF888888); }
        if (bMixed != null) { bMixed.setBackgroundResource(method==2?active:inactive); bMixed.setTextColor(method==2?0xFFFFFFFF:0xFF888888); }
        if (pCash  != null) pCash.setVisibility(method==0?View.VISIBLE:View.GONE);
        if (pMpesa != null) pMpesa.setVisibility(method==1?View.VISIBLE:View.GONE);
        if (pMixed != null) pMixed.setVisibility(method==2?View.VISIBLE:View.GONE);
    }

    private void sendSTK(String phone, double amount, String ref, int txnId, TextView tvError, Button srcBtn) {
        if (srcBtn != null) { srcBtn.setEnabled(false); srcBtn.setText("Sending…"); }
        ApiService.STKRequest req = new ApiService.STKRequest();
        req.branch_id   = session.getBranchId();
        req.service_type= "CARWASH";
        req.phone       = phone;
        req.account_ref = ref;
        req.description = "Payment for " + ref + " - Lex Carwash";
        req.amount      = amount;
        ApiClient.getService(session).initiateSTKTyped(req).enqueue(new Callback<ApiResponse<Object>>() {
            @Override public void onResponse(Call<ApiResponse<Object>> c, Response<ApiResponse<Object>> r) {
                if (!isAdded()) return;
                if (srcBtn != null) { srcBtn.setEnabled(true); srcBtn.setText("📲 Send STK Push"); }
                boolean ok = r.isSuccessful() && r.body() != null && r.body().success;
                if (ok) Toast.makeText(requireContext(), "✅ STK sent to " + phone, Toast.LENGTH_LONG).show();
                else    showQpError(tvError, "STK failed — enter reference manually when paid");
            }
            @Override public void onFailure(Call<ApiResponse<Object>> c, Throwable t) {
                if (!isAdded()) return;
                if (srcBtn != null) { srcBtn.setEnabled(true); srcBtn.setText("📲 Send STK Push"); }
                showQpError(tvError, "STK error: " + t.getMessage());
            }
        });
    }

    private void showQpError(TextView tv, String msg) {
        if (tv == null) return;
        tv.setText(msg); tv.setVisibility(View.VISIBLE);
    }

    // ── Service edit row helper class
    private static class ServiceEditRow { int serviceId; double price; String name; }

    private void addServiceEditRow(LinearLayout container, String name, double price, int serviceId,
                                   List<ServiceEditRow> editRows, Runnable onUpdate, android.content.Context ctx) {
        ServiceEditRow er = new ServiceEditRow();
        er.serviceId = serviceId; er.price = price; er.name = name;
        editRows.add(er);

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 6, 0, 6);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView tvName = new TextView(ctx);
        tvName.setText(name);
        tvName.setTextSize(13f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tvName.setLayoutParams(lp);

        TextView tvPrice = new TextView(ctx);
        tvPrice.setText(FormatUtil.currency(price));
        tvPrice.setTextSize(13f);
        tvPrice.setTextColor(0xFFE8001D);

        Button btnRemove = new Button(ctx);
        btnRemove.setText("✕");
        btnRemove.setTextSize(11f);
        btnRemove.setBackgroundResource(R.drawable.bg_status_pending);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(72, 72);
        btnLp.setMarginStart(8);
        btnRemove.setLayoutParams(btnLp);
        btnRemove.setOnClickListener(v2 -> {
            editRows.remove(er);
            container.removeView(row);
            onUpdate.run();
        });

        row.addView(tvName); row.addView(tvPrice); row.addView(btnRemove);
        container.addView(row);
    }

    // ────────────────────────────────────────────────────────────────────────
    // ── ASSIGN ATTENDANT SHEET ────────────────────────────────────────────────
    // ────────────────────────────────────────────────────────────────────────
    private void showAssignAttendantSheet(int serverId, VehicleTransaction vt) {
        if (!isAdded()) return;

        // Load fresh data if not cached
        if (cachedAttendants.isEmpty()) {
            preloadCache();
            Toast.makeText(requireContext(), "Loading attendants…", Toast.LENGTH_SHORT).show();
            return;
        }

        BottomSheetDialog bsd = new BottomSheetDialog(requireContext());
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_assign_attendant, null);
        bsd.setContentView(v);

        TextView tvTitle     = v.findViewById(R.id.tvSheetTitle);
        TextView tvSubtitle  = v.findViewById(R.id.tvServiceSubtitle);
        Spinner  spService   = v.findViewById(R.id.spinnerService);
        ListView lvAtts      = v.findViewById(R.id.lvAttendants);
        TextView tvSelCount  = v.findViewById(R.id.tvSelectedCount);
        TextView tvCommEach  = v.findViewById(R.id.tvCommissionEach);
        Button   btnAssign   = v.findViewById(R.id.btnAssign);
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());

        // Populate service spinner from the transaction's service lines
        List<VehicleTransaction.ServiceLine> lines = vt != null && vt.serviceLines != null
                ? vt.serviceLines : new ArrayList<>();
        List<String>  svcLabels = new ArrayList<>();
        List<Integer> svcIds    = new ArrayList<>();

        for (VehicleTransaction.ServiceLine sl : lines) {
            String name = sl.service != null ? sl.service.name : "Service " + sl.serviceId;
            svcLabels.add(name + "  (" + FormatUtil.currency(sl.unitPrice) + ")");
            svcIds.add(sl.id);
        }
        if (svcLabels.isEmpty()) svcLabels.add("All services");

        spService.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, svcLabels));

        // Build current selections per service line
        Map<Integer, Set<Integer>> currentAssignments = new HashMap<>();
        for (VehicleTransaction.ServiceLine sl : lines) {
            Set<Integer> assigned = new HashSet<>();
            if (sl.attendants != null) for (VehicleTransaction.AttendantData a : sl.attendants) assigned.add(a.attendantId);
            currentAssignments.put(sl.id, assigned);
        }

        // Populate attendant listview
        String[] attNames = new String[cachedAttendants.size()];
        for (int i = 0; i < cachedAttendants.size(); i++) attNames[i] = cachedAttendants.get(i).getFullName();
        ArrayAdapter<String> attAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_multiple_choice, attNames);
        lvAtts.setAdapter(attAdapter);
        lvAtts.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);

        // When service changes, update checked state
        final int[] lastServiceLineId = {svcIds.isEmpty() ? -1 : svcIds.get(0)};
        Runnable syncChecked = () -> {
            int selectedPos = spService.getSelectedItemPosition();
            if (selectedPos < 0 || selectedPos >= svcIds.size()) return;
            int lineId = svcIds.get(selectedPos);
            lastServiceLineId[0] = lineId;
            Set<Integer> assigned = currentAssignments.getOrDefault(lineId, new HashSet<>());
            for (int i = 0; i < cachedAttendants.size(); i++) {
                lvAtts.setItemChecked(i, assigned.contains(cachedAttendants.get(i).id));
            }
            updateAssignmentUI(lvAtts, tvSelCount, tvCommEach, lines, selectedPos);
        };
        syncChecked.run();

        spService.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View vv, int pos, long id) { syncChecked.run(); }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });

        lvAtts.setOnItemClickListener((parent, itemView, pos, id2) ->
                updateAssignmentUI(lvAtts, tvSelCount, tvCommEach, lines, spService.getSelectedItemPosition()));

        // Save
        btnAssign.setOnClickListener(x -> {
            int selSvc = spService.getSelectedItemPosition();
            if (selSvc < 0 || selSvc >= svcIds.size()) { bsd.dismiss(); return; }
            int lineId = svcIds.get(selSvc);

            List<Integer> newAttendantIds = new ArrayList<>();
            for (int i = 0; i < cachedAttendants.size(); i++) {
                if (lvAtts.isItemChecked(i)) newAttendantIds.add(cachedAttendants.get(i).id);
            }

            if (newAttendantIds.isEmpty()) {
                Toast.makeText(requireContext(), "Select at least one attendant", Toast.LENGTH_SHORT).show();
                return;
            }

            btnAssign.setEnabled(false); btnAssign.setText("Saving…");

            Map<String, Object> body = new HashMap<>();
            body.put("service_line_id", lineId);
            body.put("attendant_ids",   newAttendantIds);

            // PUT /vehicles/transactions/:id/attendants
            ApiClient.getService(session).updateTransactionAttendants(serverId, body)
                    .enqueue(new Callback<ApiResponse<Object>>() {
                        @Override public void onResponse(Call<ApiResponse<Object>> c, Response<ApiResponse<Object>> r) {
                            bsd.dismiss();
                            if (!isAdded()) return;
                            if (r.isSuccessful() && r.body() != null && r.body().success) {
                                Toast.makeText(requireContext(), "✅ Attendants updated!", Toast.LENGTH_SHORT).show();
                                loadData();
                            } else {
                                Toast.makeText(requireContext(), "Failed to update attendants", Toast.LENGTH_SHORT).show();
                            }
                        }
                        @Override public void onFailure(Call<ApiResponse<Object>> c, Throwable t) {
                            bsd.dismiss();
                            if (isAdded()) Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
        });
        bsd.show();
    }

    private void updateAssignmentUI(ListView lv, TextView tvCount, TextView tvComm,
                                    List<VehicleTransaction.ServiceLine> lines, int svcPos) {
        int selected = 0;
        for (int i = 0; i < (lv.getAdapter() != null ? lv.getAdapter().getCount() : 0); i++) {
            if (lv.isItemChecked(i)) selected++;
        }
        if (tvCount != null) tvCount.setText(selected + " attendant(s) selected");
        double price = 0;
        if (svcPos >= 0 && svcPos < lines.size()) price = lines.get(svcPos).unitPrice;
        double comm = price * 0.25;
        double each = selected > 0 ? comm / selected : comm;
        if (tvComm != null) tvComm.setText(selected > 0
                ? String.format("KES %.0f ÷ %d = KES %.0f each", comm, selected, each)
                : FormatUtil.currency(comm) + " (unassigned)");
    }

    // ────────────────────────────────────────────────────────────────────────
    // ── EDIT TRANSACTION SHEET ────────────────────────────────────────────────
    // ────────────────────────────────────────────────────────────────────────
    private void showEditTransactionSheet(int serverId, VehicleTransaction vt) {
        if (!isAdded()) return;
        if (vt == null) {
            // Fetch first
            ApiClient.getService(session).getTransaction(serverId)
                    .enqueue(new Callback<ApiResponse<VehicleTransaction>>() {
                        @Override public void onResponse(Call<ApiResponse<VehicleTransaction>> c, Response<ApiResponse<VehicleTransaction>> r) {
                            if (isAdded() && r.isSuccessful() && r.body() != null && r.body().data != null)
                                showEditTransactionSheet(serverId, r.body().data);
                        }
                        @Override public void onFailure(Call<ApiResponse<VehicleTransaction>> c, Throwable t) {}
                    });
            return;
        }

        BottomSheetDialog bsd = new BottomSheetDialog(requireContext());
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_edit_transaction, null);
        bsd.setContentView(v);

        TextView tvTitle    = v.findViewById(R.id.tvEditTitle);
        TextView tvSubtitle = v.findViewById(R.id.tvEditSubtitle);
        EditText etReg      = v.findViewById(R.id.etEditReg);
        Spinner  spModel    = v.findViewById(R.id.spinnerEditModel);
        LinearLayout layoutSvcs = v.findViewById(R.id.layoutCurrentServices);
        Button   btnAddSvc  = v.findViewById(R.id.btnAddService);
        EditText etNotes    = v.findViewById(R.id.etEditNotes);
        TextView tvTotal    = v.findViewById(R.id.tvEditTotal);
        TextView tvError    = v.findViewById(R.id.tvEditError);
        Button   btnSave    = v.findViewById(R.id.btnEditSave);
        v.findViewById(R.id.btnEditCancel).setOnClickListener(x -> bsd.dismiss());

        // Pre-fill from existing transaction
        if (tvTitle    != null) tvTitle.setText("Edit — " + (vt.vehicle != null ? vt.vehicle.registrationNumber : "Transaction"));
        if (tvSubtitle != null) tvSubtitle.setText("Original total: " + FormatUtil.currency(vt.totalAmount));
        if (etReg      != null && vt.vehicle != null) etReg.setText(vt.vehicle.registrationNumber);
        if (etNotes    != null && vt.notes != null) etNotes.setText(vt.notes);

        // Vehicle model spinner
        List<VehicleModelItem> models = new ArrayList<>();
        List<String> modelNames = new ArrayList<>();
        modelNames.add("— Same model —");
        models.add(null);

        ApiClient.getService(session).listVehicleModels()
                .enqueue(new Callback<ApiResponse<List<VehicleModelItem>>>() {
                    @Override public void onResponse(Call<ApiResponse<List<VehicleModelItem>>> c, Response<ApiResponse<List<VehicleModelItem>>> r) {
                        if (!isAdded()) return;
                        if (r.isSuccessful() && r.body() != null && r.body().data != null) {
                            for (VehicleModelItem m : r.body().data) { models.add(m); modelNames.add(m.name); }
                            spModel.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, modelNames));
                            // Pre-select current model
                            if (vt.vehicle != null && vt.vehicle.vehicleModel != null) {
                                for (int i = 1; i < models.size(); i++) {
                                    if (models.get(i) != null && models.get(i).id == vt.vehicle.vehicleModel.id) {
                                        spModel.setSelection(i); break;
                                    }
                                }
                            }
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<List<VehicleModelItem>>> c, Throwable t) {}
                });

        // Service lines editor
        final List<ServiceEditRow> editRows = new ArrayList<>();
        final Runnable updateTotal = () -> {
            double t = 0;
            for (ServiceEditRow r2 : editRows) t += r2.price;
            if (tvTotal != null) tvTotal.setText(FormatUtil.currency(t));
        };

        if (vt.serviceLines != null) {
            for (VehicleTransaction.ServiceLine sl : vt.serviceLines) {
                addServiceEditRow(layoutSvcs, sl.service != null ? sl.service.name : "Service",
                        sl.unitPrice, sl.serviceId, editRows, updateTotal, bsd.getContext());
            }
        }
        updateTotal.run();

        // Add service row
        if (btnAddSvc != null) btnAddSvc.setOnClickListener(x -> {
            showAddServicePicker(bsd.getContext(), editRows, layoutSvcs, updateTotal,
                    vt.vehicle != null && vt.vehicle.vehicleModel != null ? vt.vehicle.vehicleModel.id : 0);
        });

        // Save
        if (btnSave != null) btnSave.setOnClickListener(x -> {
            String reg = etReg != null ? etReg.getText().toString().trim() : "";
            if (reg.isEmpty()) { if (tvError != null) { tvError.setText("Registration required"); tvError.setVisibility(View.VISIBLE); } return; }
            if (editRows.isEmpty()) { if (tvError != null) { tvError.setText("At least one service required"); tvError.setVisibility(View.VISIBLE); } return; }

            btnSave.setEnabled(false); btnSave.setText("Saving…");

            Map<String, Object> body = new HashMap<>();
            body.put("vehicle_registration", reg);
            if (spModel.getSelectedItemPosition() > 0) {
                VehicleModelItem m = models.get(spModel.getSelectedItemPosition());
                if (m != null) body.put("vehicle_model_id", m.id);
            }
            List<Map<String,Object>> svcs = new ArrayList<>();
            for (ServiceEditRow r2 : editRows) {
                Map<String,Object> s = new HashMap<>();
                s.put("service_id", r2.serviceId);
                svcs.add(s);
            }
            body.put("services", svcs);
            if (etNotes != null) body.put("notes", etNotes.getText().toString().trim());

            ApiClient.getService(session).updateTransaction(serverId, body)
                    .enqueue(new Callback<ApiResponse<VehicleTransaction>>() {
                        @Override public void onResponse(Call<ApiResponse<VehicleTransaction>> c, Response<ApiResponse<VehicleTransaction>> r) {
                            bsd.dismiss();
                            if (!isAdded()) return;
                            if (r.isSuccessful() && r.body() != null && r.body().success) {
                                Toast.makeText(requireContext(), "✅ Transaction updated!", Toast.LENGTH_SHORT).show();
                                loadData();
                            } else {
                                String msg = r.body() != null ? r.body().message : "Update failed";
                                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                            }
                        }
                        @Override public void onFailure(Call<ApiResponse<VehicleTransaction>> c, Throwable t) {
                            bsd.dismiss();
                            if (isAdded()) Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
                        }
                    });
        });
        bsd.show();
    }

    private void showAddServicePicker(android.content.Context ctx, List<ServiceEditRow> editRows,
                                      LinearLayout container, Runnable onUpdate, int vehicleModelId) {
        if (cachedServices.isEmpty()) { Toast.makeText(ctx, "No services cached", Toast.LENGTH_SHORT).show(); return; }
        String[] names = new String[cachedServices.size()];
        for (int i = 0; i < cachedServices.size(); i++) names[i] = cachedServices.get(i).name + "  (cached)";
        new AlertDialog.Builder(ctx).setTitle("Add Service")
                .setItems(names, (d, w) -> {
                    CachedService cs = cachedServices.get(w);
                    addServiceEditRow(container, cs.name, 0.0, cs.id, editRows, onUpdate, ctx);
                    onUpdate.run();
                }).show();
    }

    // ── Cancel / Delete ───────────────────────────────────────────────────────
    private void confirmDelete(Integer serverId, int localId, VehicleTransaction vt) {
        if (!isAdded()) return;
        new AlertDialog.Builder(requireContext())
                .setTitle("Cancel Transaction?")
                .setMessage("This will void the transaction. Commissions will be reversed.\n\nThis cannot be undone.")
                .setPositiveButton("CANCEL TRANSACTION", (d, w) -> {
                    if (serverId != null && serverId > 0) {
                        ApiClient.getService(session).cancelTransaction(serverId)
                                .enqueue(new Callback<ApiResponse<Object>>() {
                                    @Override public void onResponse(Call<ApiResponse<Object>> c, Response<ApiResponse<Object>> r) {
                                        if (!isAdded()) return;
                                        Toast.makeText(requireContext(), r.isSuccessful() ? "Transaction cancelled" : "Failed", Toast.LENGTH_SHORT).show();
                                        if (r.isSuccessful()) loadData();
                                    }
                                    @Override public void onFailure(Call<ApiResponse<Object>> c, Throwable t) {}
                                });
                    } else if (localId > 0) {
                        Executors.newSingleThreadExecutor().execute(() -> {
                            db.transactionDao().deleteById(localId);
                            if (isAdded()) requireActivity().runOnUiThread(this::loadData);
                        });
                    }
                })
                .setNegativeButton("Keep", null)
                .show();
    }

    // ── Receipt ───────────────────────────────────────────────────────────────
    private void fetchThenReceipt(int serverId) {
        ApiClient.getService(session).getTransaction(serverId)
                .enqueue(new Callback<ApiResponse<VehicleTransaction>>() {
                    @Override public void onResponse(Call<ApiResponse<VehicleTransaction>> c, Response<ApiResponse<VehicleTransaction>> r) {
                        if (isAdded() && r.isSuccessful() && r.body() != null && r.body().data != null)
                            ReceiptGenerator.generateAndShare(requireContext(), r.body().data);
                    }
                    @Override public void onFailure(Call<ApiResponse<VehicleTransaction>> c, Throwable t) {}
                });
    }

    private void selectVehicles() {
        showVehicles = true;
        layoutSubTabs.setVisibility(View.GONE);
        btnVehicles.setBackgroundResource(R.drawable.ic_btn_active);
        btnVehicles.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.red_accent)
        );
        btnCarpets.setBackgroundResource(R.drawable.ic_btn_inactive);
        btnCarpets.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.gray_accent)
        );
        loadData();
    }

    private void selectCarpets() {
        showVehicles = false;
        layoutSubTabs.setVisibility(View.VISIBLE);
        btnCarpets.setBackgroundResource(R.drawable.ic_btn_active);
        btnCarpets.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.red_accent)
        );
        btnVehicles.setBackgroundResource(R.drawable.ic_btn_inactive);
        btnVehicles.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.gray_accent)
        );
        loadData();
    }

    private void selectPending() {
        showPending = true;
        btnPending.setBackgroundResource(R.drawable.ic_btn_active);
        btnPending.setTextColor(0xFFFFFFFF);
        btnCollected.setBackgroundResource(R.drawable.ic_btn_inactive);
        btnCollected.setTextColor(0xFF888888);
        loadData();
    }

    private void setToggle(Button active, Button inactive, boolean first) {
        if (active   != null) { active.setBackgroundResource(first ? R.drawable.bg_toggle_active : R.drawable.bg_red_btn); active.setTextColor(0xFFFFFFFF); }
        if (inactive != null) { inactive.setBackgroundResource(R.drawable.bg_toggle_inactive); inactive.setTextColor(0xFF888888); }
    }

    private void selectCollected() {
        showPending = false;
        btnCollected.setBackgroundResource(R.drawable.ic_btn_active);
        btnCollected.setTextColor(0xFFFFFFFF);
        btnPending.setBackgroundResource(R.drawable.ic_btn_inactive);
        btnPending.setTextColor(0xFF888888);
        loadData();
    }

    private void loadData() {
        if (!NetworkUtil.isConnected(requireContext())) {
            observeLocalData();
            swipeRefresh.setRefreshing(false);
            return;
        }
        swipeRefresh.setRefreshing(true);
        if (showVehicles) {
            String status = showPending ? "UNPAID,PARTIAL" : "PAID";
            ApiClient.getService(session)
                .getTransactions(session.getBranchId(), null, DateUtil.toDateOnly(), 1, 100)
                .enqueue(new Callback<ApiResponse<List<VehicleTransaction>>>() {
                    @Override public void onResponse(Call<ApiResponse<List<VehicleTransaction>>> c,
                                                     Response<ApiResponse<List<VehicleTransaction>>> r) {
                        swipeRefresh.setRefreshing(false);
                        ApiResponse<List<VehicleTransaction>> body = r.body();
                        if (r.isSuccessful() && body != null && body.data != null && !body.data.isEmpty()) {
                            adapter.submitServer(body.data);
                            updateFooter();
                        } else {
                            Log.e("API", "Response invalid or empty");
                            observeLocalData(); // fallback
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<List<VehicleTransaction>>> c, Throwable t) {
                        swipeRefresh.setRefreshing(false);
                    }
                });
        } else {
            swipeRefresh.setRefreshing(false);
            // carpet handled in CarpetAdapter
        }
    }

    private void observeLocalData() {
        db.transactionDao().getAllLive().observe(getViewLifecycleOwner(), list -> {
            /*if (!NetworkUtil.isConnected(requireContext()) && list != null) {
                adapter.submitLocal(list);
                updateFooter();
            }
            int pending = list != null ? (int) list.stream().filter(t -> "PENDING".equals(t.syncStatus)).count() : 0;
            if (layoutSyncBar != null) layoutSyncBar.setVisibility(pending > 0 ? View.VISIBLE : View.GONE);
            if (tvSyncCount != null) tvSyncCount.setText(String.valueOf(pending));*/
            if (list != null) {
                adapter.submitLocal(list);   // ALWAYS show cached data
                updateFooter();
            }

            int pending = list != null
                    ? (int) list.stream().filter(t -> "PENDING".equals(t.syncStatus)).count()
                    : 0;

            layoutSyncBar.setVisibility(pending > 0 ? View.VISIBLE : View.GONE);
            tvSyncCount.setText(String.valueOf(pending));
        });
    }

    private void updateFooter() {
        if (tvCount == null) return;
        int count = adapter.getItemCount();
        double total = adapter.getTotalAmount();
        double paid  = adapter.getTotalPaid();
        tvCount.setText(String.valueOf(count));
        tvSumLabel.setText("SUM TOTAL  " + FormatUtil.currency(total));
        tvPaid.setText("✅ " + FormatUtil.currency(paid));
        tvUnpaid.setText("  ❌ " + FormatUtil.currency(total - paid));
    }

    private void showReceiptOptions(Integer serverId, VehicleTransaction vt) {
        String[] opts = { "📄 Share E-Receipt", "🖨 Print Receipt", "📊 View Details", "Cancel" };
        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Receipt Options")
            .setItems(opts, (d, w) -> {
                if (w == 0 || w == 1) {
                    if (vt != null) ReceiptGenerator.generateAndShare(requireContext(), vt);
                    else if (serverId != null) {
                        ApiClient.getService(session).getTransaction(serverId)
                            .enqueue(new Callback<ApiResponse<VehicleTransaction>>() {
                                @Override public void onResponse(Call<ApiResponse<VehicleTransaction>> c, Response<ApiResponse<VehicleTransaction>> r) {
                                    if (r.isSuccessful() && r.body() != null) ReceiptGenerator.generateAndShare(requireContext(), r.body().data);
                                }
                                @Override public void onFailure(Call<ApiResponse<VehicleTransaction>> c, Throwable t) {}
                            });
                    }
                } else if (w == 2) {
                    Intent i = new Intent(getActivity(), TransactionDetailActivity.class);
                    if (serverId != null) i.putExtra("server_id", serverId);
                    startActivity(i);
                }
            }).show();
    }

    public void refresh() { loadData(); }
}
