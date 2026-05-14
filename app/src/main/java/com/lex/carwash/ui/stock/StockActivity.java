package com.lex.carwash.ui.stock;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.*;
import com.google.android.material.tabs.TabLayout;
import com.google.gson.Gson;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.db.LexDatabase;
import com.lex.carwash.data.db.entity.stock.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.lex.carwash.util.DateUtil;
import com.lex.carwash.util.FormatUtil;
import java.util.*;
import java.util.concurrent.Executors;

/**
 * Stock Management:
 *   Tab 0 — CONSUMABLES: soap, detergents, sprays — track usage from open to finish
 *   Tab 1 — EQUIPMENT:   vacuums, polishers, vehicles — status & assignment
 *   Tab 2 — ASSIGNMENTS: item ↔ attendant log (liability)
 *   Tab 3 — PETTY CASH:  small expense ledger
 */
public class StockActivity extends AppCompatActivity {

    private TabLayout   tabLayout;
    private LinearLayout layoutConsumables, layoutEquipment, layoutAssignments, layoutPetty;
    private RecyclerView rvConsumables, rvEquipment, rvAssignments, rvPetty;
    private TextView tvPettyBalance;
    private FloatingActionButton fab;

    private ConsumableAdapter  consumableAdapter;
    private EquipmentAdapter   equipmentAdapter;
    private AssignmentAdapter  assignmentAdapter;
    private PettyCashAdapter   pettyAdapter;

    private SessionManager session;
    private LexDatabase    db;
    private int currentTab = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stock);
        session = LexApplication.get().getSession();
        db      = LexApplication.get().getDatabase();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        tabLayout         = findViewById(R.id.tabLayout);
        layoutConsumables = findViewById(R.id.layoutConsumables);
        layoutEquipment   = findViewById(R.id.layoutEquipment);
        layoutAssignments = findViewById(R.id.layoutAssignments);
        layoutPetty       = findViewById(R.id.layoutPetty);
        rvConsumables     = findViewById(R.id.rvConsumables);
        rvEquipment       = findViewById(R.id.rvEquipment);
        rvAssignments     = findViewById(R.id.rvAssignments);
        rvPetty           = findViewById(R.id.rvPetty);
        tvPettyBalance    = findViewById(R.id.tvPettyBalance);
        fab               = findViewById(R.id.fabAdd);

        tabLayout.addTab(tabLayout.newTab().setText("CONSUMABLES"));
        tabLayout.addTab(tabLayout.newTab().setText("EQUIPMENT"));
        tabLayout.addTab(tabLayout.newTab().setText("ASSIGNMENTS"));
        tabLayout.addTab(tabLayout.newTab().setText("PETTY CASH"));

        setupConsumables();
        setupEquipment();
        setupAssignments();
        setupPettyCash();
        showTab(0);

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab t)   { currentTab = t.getPosition(); showTab(currentTab); }
            @Override public void onTabUnselected(TabLayout.Tab t) {}
            @Override public void onTabReselected(TabLayout.Tab t) {}
        });

        if (fab != null) fab.setOnClickListener(v -> onFabClick());
    }

    private void showTab(int pos) {
        layoutConsumables.setVisibility(pos == 0 ? View.VISIBLE : View.GONE);
        layoutEquipment.setVisibility(pos == 1 ? View.VISIBLE : View.GONE);
        layoutAssignments.setVisibility(pos == 2 ? View.VISIBLE : View.GONE);
        layoutPetty.setVisibility(pos == 3 ? View.VISIBLE : View.GONE);
    }

    /* ───────── CONSUMABLES ───────── */
    private void setupConsumables() {
        consumableAdapter = new ConsumableAdapter(this::onConsumableLongPress);
        rvConsumables.setLayoutManager(new LinearLayoutManager(this));
        rvConsumables.setAdapter(consumableAdapter);
        loadConsumables();
    }

    private void loadConsumables() {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<StockConsumable> list = db.stockDao().getAllConsumables();
            runOnUiThread(() -> consumableAdapter.setItems(list));
        });
    }

    private void onFabClickConsumables() {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_add_consumable, null);
        EditText etName  = v.findViewById(R.id.etConsumableName);
        EditText etUnit  = v.findViewById(R.id.etConsumableUnit);
        EditText etQty   = v.findViewById(R.id.etConsumableQty);
        Spinner  spCat   = v.findViewById(R.id.spConsumableCategory);

        String[] categories = {"SOAP", "DETERGENT", "SPRAY", "POLISH", "WAX", "FUEL", "OTHER"};
        spCat.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, categories));

        new AlertDialog.Builder(this).setTitle("Add Consumable Item")
                .setView(v)
                .setPositiveButton("Add", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    String unit = etUnit.getText().toString().trim();
                    String qtyStr = etQty.getText().toString().trim();
                    if (name.isEmpty()) { Toast.makeText(this, "Enter name", Toast.LENGTH_SHORT).show(); return; }
                    double qty = qtyStr.isEmpty() ? 1 : Double.parseDouble(qtyStr);
                    Executors.newSingleThreadExecutor().execute(() -> {
                        StockConsumable sc = new StockConsumable();
                        sc.name     = name;
                        sc.category = categories[spCat.getSelectedItemPosition()];
                        sc.unit     = unit.isEmpty() ? "unit" : unit;
                        sc.currentQuantity = qty;
                        sc.openingQuantity = qty;
                        sc.openedAt  = System.currentTimeMillis();
                        sc.status    = "OPEN";
                        sc.branchId  = session.getBranchId();
                        sc.addedBy   = session.getUserId();
                        sc.createdAt = System.currentTimeMillis();
                        db.stockDao().insertConsumable(sc);
                        runOnUiThread(this::loadConsumables);
                    });
                }).setNegativeButton("Cancel", null).show();
    }

    private void onConsumableLongPress(StockConsumable sc) {
        String[] opts = {"Record Usage", "Mark Finished (open new)", "View Usage Log", "Delete"};
        new AlertDialog.Builder(this).setTitle(sc.name)
                .setItems(opts, (d, w) -> {
                    switch (w) {
                        case 0: showRecordUsageDialog(sc); break;
                        case 1: markConsumableFinished(sc); break;
                        case 2: showUsageLog(sc); break;
                        case 3: deleteConsumable(sc); break;
                    }
                }).show();
    }

    private void showRecordUsageDialog(StockConsumable sc) {
        EditText etAmt   = new EditText(this); etAmt.setHint("Amount used (e.g. 0.5)"); etAmt.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etNote  = new EditText(this); etNote.setHint("Note (optional)");
        LinearLayout ll  = new LinearLayout(this); ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(32,16,32,0); ll.addView(etAmt); ll.addView(etNote);

        new AlertDialog.Builder(this).setTitle("Record Usage: " + sc.name).setView(ll)
                .setPositiveButton("Record", (d, w) -> {
                    String qs = etAmt.getText().toString().trim();
                    if (qs.isEmpty()) return;
                    double used = Double.parseDouble(qs);
                    Executors.newSingleThreadExecutor().execute(() -> {
                        // Log the usage
                        StockUsageLog log = new StockUsageLog();
                        log.consumableId  = sc.id;
                        log.consumableName = sc.name;
                        log.amountUsed    = used;
                        log.unit          = sc.unit;
                        log.note          = etNote.getText().toString().trim();
                        log.recordedBy    = session.getUserId();
                        log.recordedAt    = System.currentTimeMillis();
                        db.stockDao().insertUsageLog(log);
                        // Deduct from current qty
                        sc.currentQuantity = Math.max(0, sc.currentQuantity - used);
                        if (sc.currentQuantity == 0) sc.status = "FINISHED";
                        db.stockDao().updateConsumable(sc);
                        runOnUiThread(this::loadConsumables);
                    });
                }).setNegativeButton("Cancel", null).show();
    }

    private void markConsumableFinished(StockConsumable sc) {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_restock, null);
        EditText etNewQty = v.findViewById(R.id.etNewQty);

        new AlertDialog.Builder(this).setTitle("Mark \"" + sc.name + "\" Finished & Open New")
                .setView(v)
                .setPositiveButton("Restock", (d, w) -> {
                    String qs = etNewQty.getText().toString().trim();
                    double qty = qs.isEmpty() ? sc.openingQuantity : Double.parseDouble(qs);
                    Executors.newSingleThreadExecutor().execute(() -> {
                        // Close old
                        sc.status       = "FINISHED";
                        sc.finishedAt   = System.currentTimeMillis();
                        db.stockDao().updateConsumable(sc);
                        // Open new
                        StockConsumable newSc = new StockConsumable();
                        newSc.name            = sc.name;
                        newSc.category        = sc.category;
                        newSc.unit            = sc.unit;
                        newSc.currentQuantity = qty;
                        newSc.openingQuantity = qty;
                        newSc.openedAt        = System.currentTimeMillis();
                        newSc.status          = "OPEN";
                        newSc.branchId        = session.getBranchId();
                        newSc.addedBy         = session.getUserId();
                        newSc.createdAt       = System.currentTimeMillis();
                        db.stockDao().insertConsumable(newSc);
                        runOnUiThread(() -> {
                            Toast.makeText(this, "New " + sc.name + " opened", Toast.LENGTH_SHORT).show();
                            loadConsumables();
                        });
                    });
                }).setNegativeButton("Cancel", null).show();
    }

    private void showUsageLog(StockConsumable sc) {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<StockUsageLog> logs = db.stockDao().getUsageLogsForConsumable(sc.id);
            runOnUiThread(() -> {
                StringBuilder sb = new StringBuilder();
                for (StockUsageLog log : logs) {
                    sb.append(DateUtil.toDisplay(log.recordedAt))
                      .append(": ").append(log.amountUsed).append(" ").append(log.unit);
                    if (log.note != null && !log.note.isEmpty()) sb.append(" (").append(log.note).append(")");
                    sb.append("\n");
                }
                new AlertDialog.Builder(this).setTitle("Usage Log: " + sc.name)
                        .setMessage(sb.length() > 0 ? sb.toString() : "No usage recorded yet.")
                        .setPositiveButton("OK", null).show();
            });
        });
    }

    private void deleteConsumable(StockConsumable sc) {
        new AlertDialog.Builder(this).setTitle("Delete?").setMessage("Delete " + sc.name + "?")
                .setPositiveButton("Delete", (d, w) -> Executors.newSingleThreadExecutor().execute(() -> {
                    db.stockDao().deleteConsumable(sc);
                    runOnUiThread(this::loadConsumables);
                })).setNegativeButton("Cancel", null).show();
    }

    /* ───────── EQUIPMENT ───────── */
    private void setupEquipment() {
        equipmentAdapter = new EquipmentAdapter(this::onEquipmentLongPress);
        rvEquipment.setLayoutManager(new LinearLayoutManager(this));
        rvEquipment.setAdapter(equipmentAdapter);
        loadEquipment();
    }

    private void loadEquipment() {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<StockEquipment> list = db.stockDao().getAllEquipment();
            runOnUiThread(() -> equipmentAdapter.setItems(list));
        });
    }

    private void onFabClickEquipment() {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_add_equipment, null);
        EditText etName  = v.findViewById(R.id.etEquipmentName);
        Spinner  spType  = v.findViewById(R.id.spEquipmentType);
        EditText etCount = v.findViewById(R.id.etEquipmentCount);
        EditText etSerial = v.findViewById(R.id.etEquipmentSerial);
        String[] types = {"VACUUM MACHINE", "PRESSURE WASHER", "POLISHER", "MOTORBIKE", "VEHICLE", "HOSE", "OTHER"};
        spType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, types));

        new AlertDialog.Builder(this).setTitle("Add Equipment").setView(v)
                .setPositiveButton("Add", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) { Toast.makeText(this, "Enter name", Toast.LENGTH_SHORT).show(); return; }
                    int count = 1;
                    try { count = Integer.parseInt(etCount.getText().toString()); } catch (Exception ignored) {}
                    String serial = etSerial.getText().toString().trim();
                    final int finalCount = count;
                    Executors.newSingleThreadExecutor().execute(() -> {
                        for (int i = 0; i < finalCount; i++) {
                            StockEquipment eq = new StockEquipment();
                            eq.name        = name + (finalCount > 1 ? " #" + (i+1) : "");
                            eq.type        = types[spType.getSelectedItemPosition()];
                            eq.serialNumber = serial;
                            eq.status      = "AVAILABLE";
                            eq.branchId    = session.getBranchId();
                            eq.createdAt   = System.currentTimeMillis();
                            db.stockDao().insertEquipment(eq);
                        }
                        runOnUiThread(this::loadEquipment);
                    });
                }).setNegativeButton("Cancel", null).show();
    }

    private void onEquipmentLongPress(StockEquipment eq) {
        String[] opts = {"Assign to Attendant", "Mark Returned", "Change Status", "View Assignment History", "Delete"};
        new AlertDialog.Builder(this).setTitle(eq.name + " [" + eq.status + "]")
                .setItems(opts, (d, w) -> {
                    switch (w) {
                        case 0: showAssignEquipmentDialog(eq); break;
                        case 1: markEquipmentReturned(eq); break;
                        case 2: showChangeStatusDialog(eq); break;
                        case 3: showEquipmentHistory(eq); break;
                        case 4: deleteEquipment(eq); break;
                    }
                }).show();
    }

    private void showAssignEquipmentDialog(StockEquipment eq) {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<com.lex.carwash.data.db.entity.CachedUser> attendants =
                    db.cacheDao().getAttendants(session.getBranchId());
            String[] names = new String[attendants.size()];
            for (int i = 0; i < attendants.size(); i++) names[i] = attendants.get(i).getFullName();
            runOnUiThread(() -> new AlertDialog.Builder(this)
                    .setTitle("Assign \"" + eq.name + "\" to:")
                    .setItems(names, (d, w) -> {
                        com.lex.carwash.data.db.entity.CachedUser u = attendants.get(w);
                        Executors.newSingleThreadExecutor().execute(() -> {
                            StockAssignment sa = new StockAssignment();
                            sa.equipmentId    = eq.id;
                            sa.equipmentName  = eq.name;
                            sa.attendantId    = u.id;
                            sa.attendantName  = u.getFullName();
                            sa.assignedAt     = System.currentTimeMillis();
                            sa.status         = "ASSIGNED";
                            sa.branchId       = session.getBranchId();
                            db.stockDao().insertAssignment(sa);
                            eq.status           = "ASSIGNED";
                            eq.assignedToId     = u.id;
                            eq.assignedToName   = u.getFullName();
                            eq.assignedAt       = System.currentTimeMillis();
                            db.stockDao().updateEquipment(eq);
                            runOnUiThread(() -> { loadEquipment(); loadAssignments(); });
                        });
                    }).setNegativeButton("Cancel", null).show());
        });
    }

    private void markEquipmentReturned(StockEquipment eq) {
        if (!"ASSIGNED".equals(eq.status)) {
            Toast.makeText(this, "Equipment is not currently assigned", Toast.LENGTH_SHORT).show(); return;
        }
        Executors.newSingleThreadExecutor().execute(() -> {
            // Update latest open assignment
            List<StockAssignment> assignments = db.stockDao().getOpenAssignmentsForEquipment(eq.id);
            for (StockAssignment sa : assignments) {
                sa.returnedAt = System.currentTimeMillis();
                sa.status     = "RETURNED";
                db.stockDao().updateAssignment(sa);
            }
            eq.status        = "AVAILABLE";
            eq.assignedToId  = 0;
            eq.assignedToName = null;
            db.stockDao().updateEquipment(eq);
            runOnUiThread(() -> {
                Toast.makeText(this, eq.name + " marked as returned", Toast.LENGTH_SHORT).show();
                loadEquipment(); loadAssignments();
            });
        });
    }

    private void showChangeStatusDialog(StockEquipment eq) {
        String[] statuses = {"AVAILABLE", "ASSIGNED", "MAINTENANCE", "OUT OF SERVICE"};
        new AlertDialog.Builder(this).setTitle("Set Status: " + eq.name)
                .setItems(statuses, (d, w) -> Executors.newSingleThreadExecutor().execute(() -> {
                    eq.status = statuses[w]; db.stockDao().updateEquipment(eq);
                    runOnUiThread(this::loadEquipment);
                })).show();
    }

    private void showEquipmentHistory(StockEquipment eq) {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<StockAssignment> history = db.stockDao().getAllAssignmentsForEquipment(eq.id);
            runOnUiThread(() -> {
                StringBuilder sb = new StringBuilder();
                for (StockAssignment sa : history) {
                    sb.append(DateUtil.toDisplay(sa.assignedAt)).append(": ").append(sa.attendantName)
                      .append(" [").append(sa.status).append("]");
                    if (sa.returnedAt > 0)
                        sb.append(" → returned ").append(DateUtil.toDisplay(sa.returnedAt));
                    sb.append("\n");
                }
                new AlertDialog.Builder(this).setTitle("History: " + eq.name)
                        .setMessage(sb.length() > 0 ? sb : "No assignments yet.")
                        .setPositiveButton("OK", null).show();
            });
        });
    }

    private void deleteEquipment(StockEquipment eq) {
        new AlertDialog.Builder(this).setTitle("Delete?").setMessage("Delete " + eq.name + "?")
                .setPositiveButton("Delete", (d, w) -> Executors.newSingleThreadExecutor().execute(() -> {
                    db.stockDao().deleteEquipment(eq);
                    runOnUiThread(this::loadEquipment);
                })).setNegativeButton("Cancel", null).show();
    }

    /* ───────── ASSIGNMENTS TAB ───────── */
    private void setupAssignments() {
        assignmentAdapter = new AssignmentAdapter();
        rvAssignments.setLayoutManager(new LinearLayoutManager(this));
        rvAssignments.setAdapter(assignmentAdapter);
        loadAssignments();
    }

    private void loadAssignments() {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<StockAssignment> list = db.stockDao().getAllAssignments();
            runOnUiThread(() -> assignmentAdapter.setItems(list));
        });
    }

    /* ───────── PETTY CASH TAB ───────── */
    private void setupPettyCash() {
        pettyAdapter = new PettyCashAdapter();
        rvPetty.setLayoutManager(new LinearLayoutManager(this));
        rvPetty.setAdapter(pettyAdapter);
        loadPettyCash();
    }

    private void loadPettyCash() {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<PettyCashEntry> list = db.stockDao().getAllPettyCash();
            double balance = 0;
            for (PettyCashEntry e : list) {
                if ("CREDIT".equals(e.type)) balance += e.amount;
                else balance -= e.amount;
            }
            final double finalBalance = balance;
            runOnUiThread(() -> {
                pettyAdapter.setItems(list);
                if (tvPettyBalance != null)
                    tvPettyBalance.setText("Balance: " + FormatUtil.currency(finalBalance));
            });
        });
    }

    private void showAddPettyCashDialog(boolean isExpense) {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_petty_cash, null);
        EditText etAmt   = v.findViewById(R.id.etPettyAmount);
        EditText etDesc  = v.findViewById(R.id.etPettyDescription);
        Spinner  spCat   = v.findViewById(R.id.spPettyCategory);
        String[] cats = {"FUEL", "SUPPLIES", "MAINTENANCE", "FOOD", "TRANSPORT", "UTILITIES", "OTHER"};
        spCat.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, cats));

        new AlertDialog.Builder(this)
                .setTitle(isExpense ? "Add Expense" : "Add Float / Credit")
                .setView(v)
                .setPositiveButton("Save", (d, w) -> {
                    String ams = etAmt.getText().toString().trim();
                    String desc = etDesc.getText().toString().trim();
                    if (ams.isEmpty() || desc.isEmpty()) {
                        Toast.makeText(this, "Fill all fields", Toast.LENGTH_SHORT).show(); return;
                    }
                    Executors.newSingleThreadExecutor().execute(() -> {
                        PettyCashEntry pe = new PettyCashEntry();
                        pe.amount      = Double.parseDouble(ams);
                        pe.description = desc;
                        pe.category    = cats[spCat.getSelectedItemPosition()];
                        pe.type        = isExpense ? "EXPENSE" : "CREDIT";
                        pe.recordedBy  = session.getUserId();
                        pe.recordedAt  = System.currentTimeMillis();
                        pe.branchId    = session.getBranchId();
                        db.stockDao().insertPettyCash(pe);
                        runOnUiThread(this::loadPettyCash);
                    });
                }).setNegativeButton("Cancel", null).show();
    }

    /* ── FAB context action ── */
    private void onFabClick() {
        switch (currentTab) {
            case 0: onFabClickConsumables(); break;
            case 1: onFabClickEquipment(); break;
            case 2: showAssignments(); break;
            case 3: showPettyOptions(); break;
        }
    }

    private void showAssignments() {
        // Shortcut to trigger assignment via equipment list
        Toast.makeText(this, "Long-press an equipment item to assign it", Toast.LENGTH_SHORT).show();
    }

    private void showPettyOptions() {
        String[] opts = {"Add Expense", "Add Float/Credit"};
        new AlertDialog.Builder(this).setTitle("Petty Cash")
                .setItems(opts, (d, w) -> showAddPettyCashDialog(w == 0)).show();
    }
}
