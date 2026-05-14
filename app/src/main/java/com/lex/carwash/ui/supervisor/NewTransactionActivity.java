package com.lex.carwash.ui.supervisor;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.*;
import com.google.gson.Gson;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.db.LexDatabase;
import com.lex.carwash.data.db.entity.*;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import java.util.*;
import java.util.concurrent.Executors;

/**
 * New Vehicle Transaction — Each service line has its own attendant(s).
 * Commission per service is split equally among that service's attendants.
 * If a service is shared by 2+ attendants, each gets price×25% / count.
 */
public class NewTransactionActivity extends AppCompatActivity {

    // ── Data model: one service line = service + its own attendant list ──
    static class ServiceEntry {
        int serviceId;
        String serviceName;
        CachedVehicleModel model;
        double price;
        List<Integer> attendantIds  = new ArrayList<>();
        List<String>  attendantNames = new ArrayList<>();
        View cardView;
    }

    private EditText etRegNumber, etNotes;
    private Spinner spinnerModel;
    private LinearLayout layoutServiceLines;
    private Button btnAddService, btnSave;
    private ProgressBar pbSave;
    private TextView tvTotalAmount, tvCommissionSummary, tvOfflineBadge, tvLoyaltyMsg;
    private CheckBox cbFreeWash;
    private LinearLayout layoutLoyalty;

    private final List<ServiceEntry>       entries        = new ArrayList<>();
    private final List<CachedVehicleModel> vehicleModels  = new ArrayList<>();
    private final List<CachedService>      cachedServices = new ArrayList<>();
    private       List<CachedUser>         allAttendants  = new ArrayList<>();

    private int    lookedUpVehicleId = -1;
    private double vehicleCredit     = 0; // prepaid credit on the vehicle's account

    private SessionManager session;
    private LexDatabase    db;
    private final Gson     gson = new Gson();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_new_transaction);
        session = LexApplication.get().getSession();
        db      = LexApplication.get().getDatabase();

        bindViews();
        loadCachedData();

        etRegNumber.setOnFocusChangeListener((v, f) -> { if (!f) lookupVehicle(); });
        btnAddService.setOnClickListener(v -> showPickServiceDialog());
        btnSave.setOnClickListener(v -> saveTransaction());
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        if (!NetworkUtil.isConnected(this) && tvOfflineBadge != null)
            tvOfflineBadge.setVisibility(View.VISIBLE);
    }

    private void bindViews() {
        etRegNumber        = findViewById(R.id.etRegNumber);
        etNotes            = findViewById(R.id.etNotes);
        spinnerModel       = findViewById(R.id.spinnerModel);
        layoutServiceLines = findViewById(R.id.layoutServiceLines);
        btnAddService      = findViewById(R.id.btnAddService);
        btnSave            = findViewById(R.id.btnSave);
        pbSave             = findViewById(R.id.pbSave);
        tvTotalAmount      = findViewById(R.id.tvTotalAmount);
        tvCommissionSummary= findViewById(R.id.tvCommissionPreview);
        tvOfflineBadge     = findViewById(R.id.tvOfflineBadge);
        tvLoyaltyMsg       = findViewById(R.id.tvLoyaltyMsg);
        cbFreeWash         = findViewById(R.id.cbFreeWash);
        layoutLoyalty      = findViewById(R.id.layoutLoyalty);
    }

    private void loadCachedData() {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<CachedVehicleModel> models = db.cacheDao().getVehicleModels();
            allAttendants = db.cacheDao().getAttendants(session.getBranchId());
            List<CachedService> svcs = db.cacheDao().getServices("CARWASH");
            runOnUiThread(() -> {
                vehicleModels.clear(); vehicleModels.addAll(models);
                cachedServices.clear(); cachedServices.addAll(svcs);
                ArrayAdapter<CachedVehicleModel> sa = new ArrayAdapter<>(this,
                        android.R.layout.simple_spinner_item, vehicleModels);
                sa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spinnerModel.setAdapter(sa);
            });
        });
    }

    /* ───── Vehicle lookup ───── */
    private void lookupVehicle() {
        String reg = etRegNumber.getText().toString().trim();
        if (reg.isEmpty() || !NetworkUtil.isConnected(this)) return;
        CachedVehicleModel m = (CachedVehicleModel) spinnerModel.getSelectedItem();
        if (m == null) return;

        SyncModels.VehicleLookupRequest req = new SyncModels.VehicleLookupRequest();
        req.registrationNumber = FormatUtil.formatReg(reg);
        req.vehicleModelId     = m.id;

        ApiClient.getService(session).lookupVehicleTyped(req)
                .enqueue(new Callback<ApiResponse<VehicleTransaction.VehicleData>>() {
                    @Override public void onResponse(Call<ApiResponse<VehicleTransaction.VehicleData>> c,
                                                     Response<ApiResponse<VehicleTransaction.VehicleData>> r) {
                        if (r.isSuccessful() && r.body() != null && r.body().success) {
                            VehicleTransaction.VehicleData v = r.body().data;
                            if (v != null) {
                                lookedUpVehicleId = v.id;
                                if (v.loyaltyFreePending) {
                                    layoutLoyalty.setVisibility(View.VISIBLE);
                                    tvLoyaltyMsg.setText("🌟 FREE WASH AVAILABLE! (" + v.loyaltyWashes + " washes)");
                                }
                            }
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<VehicleTransaction.VehicleData>> c, Throwable t) {}
                });

        // Also check outstanding balance via transaction history
        ApiClient.getService(session).getTransactions(null, "PARTIAL", null, 1, 50)
                .enqueue(new Callback<ApiResponse<List<VehicleTransaction>>>() {
                    @Override public void onResponse(Call<ApiResponse<List<VehicleTransaction>>> c,
                                                     Response<ApiResponse<List<VehicleTransaction>>> r) {
                        if (r.isSuccessful() && r.body() != null) {
                            for (VehicleTransaction vt : r.body().data) {
                                if (vt.vehicle != null &&
                                    FormatUtil.formatReg(reg).equals(vt.vehicle.registrationNumber)) {
                                    double balance = vt.balance;
                                    vehicleCredit = balance < 0 ? Math.abs(balance) : 0;
                                    runOnUiThread(() -> showVehicleBalanceHint(vt));
                                    break;
                                }
                            }
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<List<VehicleTransaction>>> c, Throwable t) {}
                });
    }

    private void showVehicleBalanceHint(VehicleTransaction vt) {
        if (vt.balance > 0) {
            Toast.makeText(this,
                    "⚠ Vehicle has PENDING balance: " + FormatUtil.currency(vt.balance),
                    Toast.LENGTH_LONG).show();
        } else if (vt.balance < 0) {
            Toast.makeText(this,
                    "✅ Vehicle has CREDIT of: " + FormatUtil.currency(Math.abs(vt.balance)),
                    Toast.LENGTH_LONG).show();
        }
    }

    /* ───── Step 1: pick service ───── */
    private void showPickServiceDialog() {
        if (cachedServices.isEmpty()) {
            Toast.makeText(this, "No services cached — sync first", Toast.LENGTH_SHORT).show();
            return;
        }
        CachedVehicleModel model = (CachedVehicleModel) spinnerModel.getSelectedItem();
        if (model == null) { Toast.makeText(this, "Select vehicle model first", Toast.LENGTH_SHORT).show(); return; }

        String[] names = new String[cachedServices.size()];
        for (int i = 0; i < cachedServices.size(); i++) names[i] = cachedServices.get(i).name;

        new android.app.AlertDialog.Builder(this)
                .setTitle("Select Service")
                .setItems(names, (d, which) -> {
                    CachedService svc = cachedServices.get(which);
                    double price = getPriceForModel(svc, model.id);
                    showPickAttendantsForService(svc, model, price, new ArrayList<>(), new ArrayList<>());
                }).show();
    }

    /* ───── Step 2: pick attendants for that service ───── */
    private void showPickAttendantsForService(CachedService svc, CachedVehicleModel model,
                                               double price,
                                               List<Integer> existingIds, List<String> existingNames) {
        if (allAttendants.isEmpty()) {
            addServiceEntry(svc, model, price, new ArrayList<>(), new ArrayList<>());
            return;
        }
        String[] names  = new String[allAttendants.size()];
        boolean[] checked = new boolean[allAttendants.size()];
        for (int i = 0; i < allAttendants.size(); i++) {
            names[i]   = allAttendants.get(i).getFullName();
            checked[i] = existingIds.contains(allAttendants.get(i).id);
        }
        List<Integer> selIds   = new ArrayList<>(existingIds);
        List<String>  selNames = new ArrayList<>(existingNames);

        new android.app.AlertDialog.Builder(this)
                .setTitle("Attendant(s) for: " + svc.name)
                .setMultiChoiceItems(names, checked, (d, idx, isChecked) -> {
                    CachedUser u = allAttendants.get(idx);
                    if (isChecked) { selIds.add(u.id); selNames.add(u.getFullName()); }
                    else           { selIds.remove(Integer.valueOf(u.id)); selNames.remove(u.getFullName()); }
                })
                .setPositiveButton("Add Service", (d, w) ->
                        addServiceEntry(svc, model, price, selIds, selNames))
                .setNegativeButton("Cancel", null)
                .show();
    }

    /* ───── Inflate a service-line card ───── */
    private void addServiceEntry(CachedService svc, CachedVehicleModel model, double price,
                                  List<Integer> attIds, List<String> attNames) {
        ServiceEntry se = new ServiceEntry();
        se.serviceId = svc.id; se.serviceName = svc.name;
        se.model = model; se.price = price;
        se.attendantIds.addAll(attIds); se.attendantNames.addAll(attNames);

        View card = LayoutInflater.from(this).inflate(R.layout.item_service_line_v2, layoutServiceLines, false);

        TextView tvName  = card.findViewById(R.id.tvServiceName);
        TextView tvMod   = card.findViewById(R.id.tvServiceModel);
        TextView tvPrice = card.findViewById(R.id.tvServicePrice);
        TextView tvAtt   = card.findViewById(R.id.tvServiceAttendants);
        TextView tvComm  = card.findViewById(R.id.tvServiceCommission);

        tvName.setText(svc.name);
        tvMod.setText(model.name);
        tvPrice.setText(FormatUtil.currency(price));
        refreshAttendantLine(tvAtt, tvComm, se);

        // Tap on attendant area → re-pick
        card.findViewById(R.id.layoutAttendantPick).setOnClickListener(v ->
                recheckAttendantsForEntry(se, tvAtt, tvComm));

        // Remove button
        card.findViewById(R.id.btnRemoveService).setOnClickListener(v -> {
            entries.remove(se);
            layoutServiceLines.removeView(card);
            updateTotalAndSummary();
        });

        se.cardView = card;
        entries.add(se);
        layoutServiceLines.addView(card);
        updateTotalAndSummary();
    }

    private void recheckAttendantsForEntry(ServiceEntry se, TextView tvAtt, TextView tvComm) {
        if (allAttendants.isEmpty()) return;
        String[] names  = new String[allAttendants.size()];
        boolean[] checked = new boolean[allAttendants.size()];
        for (int i = 0; i < allAttendants.size(); i++) {
            names[i]   = allAttendants.get(i).getFullName();
            checked[i] = se.attendantIds.contains(allAttendants.get(i).id);
        }
        List<Integer> selIds   = new ArrayList<>(se.attendantIds);
        List<String>  selNames = new ArrayList<>(se.attendantNames);

        new android.app.AlertDialog.Builder(this)
                .setTitle("Change attendants for: " + se.serviceName)
                .setMultiChoiceItems(names, checked, (d, idx, isChecked) -> {
                    CachedUser u = allAttendants.get(idx);
                    if (isChecked) { selIds.add(u.id); selNames.add(u.getFullName()); }
                    else           { selIds.remove(Integer.valueOf(u.id)); selNames.remove(u.getFullName()); }
                })
                .setPositiveButton("Update", (d, w) -> {
                    se.attendantIds.clear();   se.attendantIds.addAll(selIds);
                    se.attendantNames.clear(); se.attendantNames.addAll(selNames);
                    refreshAttendantLine(tvAtt, tvComm, se);
                    updateTotalAndSummary();
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void refreshAttendantLine(TextView tvAtt, TextView tvComm, ServiceEntry se) {
        tvAtt.setText(se.attendantNames.isEmpty()
                ? "⚠ No attendant — tap to assign"
                : "👤 " + String.join(", ", se.attendantNames));
        double comm = se.price * 0.25;
        double each = se.attendantIds.isEmpty() ? comm : comm / se.attendantIds.size();
        tvComm.setText(String.format("Commission: KES %.0f × 25%% = KES %.0f%s",
                se.price, comm,
                se.attendantIds.size() > 1
                        ? String.format(" ÷ %d = KES %.0f each", se.attendantIds.size(), each)
                        : ""));
    }

    /* ───── Totals ───── */
    private void updateTotalAndSummary() {
        double total = 0;
        for (ServiceEntry se : entries) total += se.price;
        if (cbFreeWash != null && cbFreeWash.isChecked()) total = 0;
        tvTotalAmount.setText(FormatUtil.currency(total));

        if (vehicleCredit > 0 && total > 0) {
            double net = total - vehicleCredit;
            tvTotalAmount.setText(FormatUtil.currency(Math.max(0, net)) +
                    (net <= 0 ? " (CREDIT COVERS)" : " (after credit)"));
        }

        // Build commission summary
        StringBuilder sb = new StringBuilder("Commission Breakdown:\n");
        for (ServiceEntry se : entries) {
            double comm = se.price * 0.25;
            double each = se.attendantIds.isEmpty() ? comm : comm / se.attendantIds.size();
            sb.append(String.format("• %s: KES %.0f → ", se.serviceName, comm));
            if (se.attendantIds.isEmpty()) sb.append("unassigned\n");
            else sb.append(String.format("KES %.0f × %d\n", each, se.attendantIds.size()));
        }
        if (tvCommissionSummary != null) tvCommissionSummary.setText(sb.toString().trim());
    }

    /* ───── Save ───── */
    private void saveTransaction() {
        String reg = etRegNumber.getText().toString().trim();
        if (TextUtils.isEmpty(reg)) { etRegNumber.setError("Required"); return; }
        if (entries.isEmpty()) { Toast.makeText(this, "Add at least one service", Toast.LENGTH_SHORT).show(); return; }

        CachedVehicleModel model = (CachedVehicleModel) spinnerModel.getSelectedItem();
        if (model == null) { Toast.makeText(this, "Select vehicle model", Toast.LENGTH_SHORT).show(); return; }

        double total = 0;
        for (ServiceEntry se : entries) total += se.price;

        btnSave.setVisibility(View.GONE); pbSave.setVisibility(View.VISIBLE);

        // Build sync services list — per-service attendant IDs
        List<SyncModels.SyncService> syncServices = new ArrayList<>();
        for (ServiceEntry se : entries) {
            SyncModels.SyncService ss = new SyncModels.SyncService();
            ss.serviceId     = se.serviceId;
            ss.vehicleModelId = model.id;
            ss.unitPrice     = se.price;
            ss.attendantIds  = new ArrayList<>(se.attendantIds);
            double comm      = se.price * 0.25;
            ss.commissionPerAttendant = se.attendantIds.isEmpty() ? comm : comm / se.attendantIds.size();
            syncServices.add(ss);
        }

        final double  finalTotal      = total;
        final String  finalReg        = FormatUtil.formatReg(reg);
        final String  servicesJson    = gson.toJson(syncServices);
        final int     finalModelId    = model.id;
        final String  finalModelName  = model.name;

        if (NetworkUtil.isConnected(this) && lookedUpVehicleId > 0) {
            postToServer(finalReg, model, finalTotal, servicesJson, syncServices);
        } else {
            saveOffline(finalReg, finalModelId, finalModelName, finalTotal, servicesJson);
        }
    }

    private void postToServer(String reg, CachedVehicleModel model, double total,
                               String servicesJson, List<SyncModels.SyncService> syncServices) {
        SyncModels.CreateTransactionRequest req = new SyncModels.CreateTransactionRequest();
        req.vehicleId       = lookedUpVehicleId;
        req.branchId        = session.getBranchId();
        req.transactionDate = DateUtil.toISO(System.currentTimeMillis());
        req.notes           = etNotes != null ? etNotes.getText().toString().trim() : "";
        req.services        = new ArrayList<>();
        for (SyncModels.SyncService ss : syncServices) {
            SyncModels.CreateTransactionRequest.ServiceRequest sr =
                    new SyncModels.CreateTransactionRequest.ServiceRequest();
            sr.serviceId       = ss.serviceId;
            sr.vehicleModelId  = ss.vehicleModelId;
            sr.unitPrice       = ss.unitPrice;
            sr.attendantIds    = ss.attendantIds;
            req.services.add(sr);
        }

        ApiClient.getService(session).createTransactionTyped(req)
                .enqueue(new Callback<ApiResponse<VehicleTransaction>>() {
                    @Override public void onResponse(Call<ApiResponse<VehicleTransaction>> c,
                                                     Response<ApiResponse<VehicleTransaction>> r) {
                        if (r.isSuccessful() && r.body() != null && r.body().success) {
                            VehicleTransaction vt = r.body().data;
                            persistLocal(reg, model.id, model.name, total, servicesJson, "SYNCED",
                                         vt != null ? vt.id : null);
                            navigateToPayment(vt);
                        } else {
                            saveOffline(reg, model.id, model.name, total, servicesJson);
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<VehicleTransaction>> c, Throwable t) {
                        saveOffline(reg, model.id, model.name, total, servicesJson);
                    }
                });
    }

    private void saveOffline(String reg, int modelId, String modelName,
                              double total, String servicesJson) {
        persistLocal(reg, modelId, modelName, total, servicesJson, "PENDING", null);
        runOnUiThread(() -> {
            btnSave.setVisibility(View.VISIBLE); pbSave.setVisibility(View.GONE);
            Toast.makeText(this, "Saved offline — will sync when online", Toast.LENGTH_LONG).show();
            finish();
        });
    }

    private void persistLocal(String reg, int modelId, String modelName, double total,
                               String servicesJson, String syncStatus, Integer serverId) {
        Executors.newSingleThreadExecutor().execute(() -> {
            LocalTransaction lt = new LocalTransaction();
            lt.uuid                = UUIDHelper.generate();
            lt.branchId            = session.getBranchId();
            lt.vehicleId           = lookedUpVehicleId > 0 ? lookedUpVehicleId : null;
            lt.vehicleRegistration = reg;
            lt.vehicleModelId      = modelId;
            lt.vehicleModelName    = modelName;
            lt.supervisorId        = session.getUserId();
            lt.transactionDate     = System.currentTimeMillis();
            lt.totalAmount         = total;
            lt.amountPaid          = 0;
            lt.paymentStatus       = "PENDING";
            lt.servicesJson        = servicesJson;
            lt.notes               = etNotes != null ? etNotes.getText().toString().trim() : "";
            lt.syncStatus          = syncStatus;
            lt.serverId            = serverId;
            lt.createdAt           = System.currentTimeMillis();
            db.transactionDao().insert(lt);
        });
    }

    private void navigateToPayment(VehicleTransaction vt) {
        runOnUiThread(() -> {
            btnSave.setVisibility(View.VISIBLE); pbSave.setVisibility(View.GONE);
            if (vt != null) {
                Intent i = new Intent(this, PaymentActivity.class);
                i.putExtra("server_id", vt.id);
                i.putExtra("total", vt.totalAmount);
                i.putExtra("reg", vt.vehicle != null ? vt.vehicle.registrationNumber : "");
                startActivity(i);
            }
            finish();
        });
    }

    private double getPriceForModel(CachedService svc, int modelId) {
        try {
            ServiceModel.Pricing[] p = gson.fromJson(svc.pricingsJson, ServiceModel.Pricing[].class);
            if (p != null) for (ServiceModel.Pricing pr : p) if (pr.vehicleModelId == modelId) return pr.price;
        } catch (Exception ignored) {}
        return 0;
    }
}
