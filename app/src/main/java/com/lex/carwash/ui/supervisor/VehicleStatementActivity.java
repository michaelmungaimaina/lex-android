package com.lex.carwash.ui.supervisor;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.ui.pdf.PdfBuilder;
import com.lex.carwash.ui.receipts.ReceiptGenerator;
import com.lex.carwash.util.FormatUtil;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Vehicle Statement Screen
 * Opens from PosFragment long-press → "📋 View Details"
 * Shows a debit/credit ledger for the vehicle with running balance,
 * total balance inclusive of today, E-Receipt shortcut,
 * and export to PDF or Excel.
 */
public class VehicleStatementActivity extends AppCompatActivity {

    // ── Intent extras ─────────────────────────────────────────────────────────
    public static final String EXTRA_REG       = "registration";
    public static final String EXTRA_SERVER_ID = "server_id";

    // ── Views ─────────────────────────────────────────────────────────────────
    private TextView tvReg, tvModel, tvBalance;
    private Button   btnDateFrom, btnDateTo;
    private ProgressBar pbLoading;
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvStatement;

    // ── State ─────────────────────────────────────────────────────────────────
    private SessionManager              session;
    private String                      registration;
    private final List<VehicleTransaction> allTxns = new ArrayList<>();
    private StatementAdapter            adapter;
    private String filterFrom, filterTo;
    private VehicleTransaction          latestTxn; // for E-Receipt

    private static final SimpleDateFormat FMT_API     = new SimpleDateFormat("yyyy-MM-dd",   Locale.getDefault());
    private static final SimpleDateFormat FMT_DISPLAY = new SimpleDateFormat("dd MMM yyyy",  Locale.getDefault());

    // ── Lifecycle ─────────────────────────────────────────────────────────────
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vehicle_statement);
        session      = LexApplication.get().getSession();
        registration = getIntent().getStringExtra(EXTRA_REG);

        if (registration == null || registration.isEmpty()) {
            Toast.makeText(this, "No vehicle specified", Toast.LENGTH_SHORT).show();
            finish(); return;
        }

        bindViews();
        tvReg.setText(registration);

        adapter = new StatementAdapter();
        rvStatement.setLayoutManager(new LinearLayoutManager(this));
        rvStatement.setAdapter(adapter);
        swipeRefresh.setColorSchemeResources(R.color.red_primary);
        swipeRefresh.setOnRefreshListener(this::loadData);

        // Set "to" default to today
        filterTo = FMT_API.format(new Date());
        btnDateTo.setText(FMT_DISPLAY.format(new Date()));

        loadData();
    }

    private void bindViews() {
        tvReg       = findViewById(R.id.tvStmtReg);
        tvModel     = findViewById(R.id.tvStmtModel);
        tvBalance   = findViewById(R.id.tvStmtBalance);
        btnDateFrom = findViewById(R.id.btnStmtDateFrom);
        btnDateTo   = findViewById(R.id.btnStmtDateTo);
        pbLoading   = findViewById(R.id.pbStmtLoading);
        swipeRefresh= findViewById(R.id.swipeRefresh);
        rvStatement = findViewById(R.id.rvStatement);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // E-Receipt: open last transaction's receipt
        findViewById(R.id.btnStmtEReceipt).setOnClickListener(v -> {
            if (latestTxn != null) ReceiptGenerator.generateAndShare(this, latestTxn);
            else Toast.makeText(this, "No transactions loaded yet", Toast.LENGTH_SHORT).show();
        });

        // Statement scroll-to-top convenience
        findViewById(R.id.btnStmtDetails).setOnClickListener(v -> {
            if (adapter.getItemCount() > 0)
                rvStatement.smoothScrollToPosition(0);
        });

        // PDF export
        findViewById(R.id.btnStmtExportPdf).setOnClickListener(v -> exportPdf());

        // Excel/CSV export
        findViewById(R.id.btnStmtExportExcel).setOnClickListener(v -> exportExcel());

        // Date pickers
        btnDateFrom.setOnClickListener(v -> pickDate(true));
        btnDateTo.setOnClickListener(v   -> pickDate(false));
    }

    // ── Data loading ──────────────────────────────────────────────────────────
    private void loadData() {
        pbLoading.setVisibility(View.VISIBLE);
        swipeRefresh.setRefreshing(true);

        // Try vehicle history endpoint first; fall back to full list filter
        ApiClient.getService(session).getVehicleHistory(registration)
                .enqueue(new Callback<ApiResponse<Object>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<Object>> c, Response<ApiResponse<Object>> r) {
                        if (r.isSuccessful() && r.body() != null && r.body().success) {
                            parseHistory(r.body().data);
                        } else {
                            fallbackLoad();
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<Object>> c, Throwable t) {
                        fallbackLoad();
                    }
                });
    }

    /** Parse { vehicle:{...}, transactions:[...] } returned by /vehicles/history/:reg */
    private void parseHistory(Object data) {
        try {
            Gson gson = new Gson();
            String json = gson.toJson(data);
            HistoryPayload payload = gson.fromJson(json, HistoryPayload.class);
            if (payload != null && payload.transactions != null) {
                processTransactions(payload.transactions,
                        payload.vehicle != null && payload.vehicle.vehicleModel != null
                                ? payload.vehicle.vehicleModel.name : "");
                return;
            }
        } catch (Exception ignored) {}
        fallbackLoad();
    }

    /** Fetch all today's transactions and filter by registration client-side */
    private void fallbackLoad() {
        ApiClient.getService(session)
                .getTransactions(session.getBranchId(), null, null, 1, 1000)
                .enqueue(new Callback<ApiResponse<List<VehicleTransaction>>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<List<VehicleTransaction>>> c,
                                           Response<ApiResponse<List<VehicleTransaction>>> r) {
                        pbLoading.setVisibility(View.GONE);
                        swipeRefresh.setRefreshing(false);
                        if (r.isSuccessful() && r.body() != null && r.body().success) {
                            List<VehicleTransaction> filtered = new ArrayList<>();
                            String model = "";
                            for (VehicleTransaction vt : r.body().data) {
                                if (vt.vehicle != null &&
                                        registration.equalsIgnoreCase(vt.vehicle.registrationNumber)) {
                                    filtered.add(vt);
                                    if (model.isEmpty() && vt.vehicle.vehicleModel != null)
                                        model = vt.vehicle.vehicleModel.name;
                                }
                            }
                            processTransactions(filtered, model);
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<List<VehicleTransaction>>> c, Throwable t) {
                        pbLoading.setVisibility(View.GONE);
                        swipeRefresh.setRefreshing(false);
                        Toast.makeText(VehicleStatementActivity.this,
                                "Load failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void processTransactions(List<VehicleTransaction> txns, String model) {
        pbLoading.setVisibility(View.GONE);
        swipeRefresh.setRefreshing(false);

        allTxns.clear();
        allTxns.addAll(txns);

        // Newest = latestTxn for E-Receipt
        latestTxn = allTxns.isEmpty() ? null : allTxns.get(allTxns.size() - 1);

        if (!model.isEmpty()) tvModel.setText(model);
        applyDateFilter();
    }

    // ── Filter + bind ─────────────────────────────────────────────────────────
    private void applyDateFilter() {
        // Sort chronologically
        List<VehicleTransaction> sorted = new ArrayList<>(allTxns);
        sorted.sort((a, b) -> {
            String da = a.transactionDate != null ? a.transactionDate : "";
            String db = b.transactionDate != null ? b.transactionDate : "";
            return da.compareTo(db);
        });

        // Apply date range
        List<VehicleTransaction> filtered = new ArrayList<>();
        for (VehicleTransaction vt : sorted) {
            String d = vt.transactionDate != null
                    ? vt.transactionDate.substring(0, Math.min(10, vt.transactionDate.length())) : "";
            if (filterFrom != null && d.compareTo(filterFrom) < 0) continue;
            if (filterTo   != null && d.compareTo(filterTo)   > 0) continue;
            filtered.add(vt);
        }

        // Build statement rows
        double running = 0, totalDebit = 0, totalCredit = 0;
        List<StatementRow> rows = new ArrayList<>();

        for (VehicleTransaction vt : filtered) {
            double charge = vt.totalAmount;
            double paid   = vt.amountPaid;

            running     += charge - paid;   // positive = owes, negative = credit
            totalDebit  += charge;
            totalCredit += paid;

            StatementRow sr  = new StatementRow();
            sr.date          = vt.transactionDate != null && vt.transactionDate.length() >= 10
                    ? vt.transactionDate.substring(0, 10) : "—";
            sr.description   = buildServiceDesc(vt);
            sr.debit         = charge;
            sr.credit        = paid;
            sr.balance       = running;
            sr.status        = vt.paymentStatus;
            sr.txn           = vt;
            rows.add(sr);
        }

        adapter.setData(rows, totalDebit, totalCredit, running);

        // Total balance display (positive = owes, green = in credit)
        tvBalance.setText(FormatUtil.currency(Math.abs(running)));
        int colour = running > 0.5
                ? getResources().getColor(R.color.red_primary, getTheme())
                : getResources().getColor(R.color.green_status, getTheme());
        tvBalance.setTextColor(colour);
    }

    private String buildServiceDesc(VehicleTransaction vt) {
        if (vt.serviceLines == null || vt.serviceLines.isEmpty()) return "Carwash";
        StringBuilder sb = new StringBuilder();
        for (VehicleTransaction.ServiceLine sl : vt.serviceLines) {
            if (sb.length() > 0) sb.append("  ·  ");
            sb.append(sl.service != null ? sl.service.name : "Service");
        }
        return sb.toString();
    }

    // ── Date pickers ──────────────────────────────────────────────────────────
    private void pickDate(boolean isFrom) {
        Calendar cal = Calendar.getInstance();
        new DatePickerDialog(this, (view, y, m, d) -> {
            cal.set(y, m, d);
            String api     = FMT_API.format(cal.getTime());
            String display = FMT_DISPLAY.format(cal.getTime());
            if (isFrom) { filterFrom = api; btnDateFrom.setText(display); }
            else         { filterTo   = api; btnDateTo.setText(display);   }
            applyDateFilter();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    // ── PDF export ────────────────────────────────────────────────────────────
    private void exportPdf() {
        List<StatementRow> rows = adapter.getRows();
        if (rows.isEmpty()) {
            Toast.makeText(this, "No data to export", Toast.LENGTH_SHORT).show();
            return;
        }

        List<String[]> data = new ArrayList<>();
        for (StatementRow r : rows) {
            data.add(new String[]{
                    r.date,
                    r.description,
                    r.debit  > 0 ? FormatUtil.currency(r.debit)  : "—",
                    r.credit > 0 ? FormatUtil.currency(r.credit) : "—",
                    FormatUtil.currency(r.balance)
            });
        }

        double totD = rows.stream().mapToDouble(r -> r.debit).sum();
        double totC = rows.stream().mapToDouble(r -> r.credit).sum();
        double bal  = totD - totC;
        String period = (filterFrom != null ? filterFrom : "All time")
                + " – " + (filterTo != null ? filterTo : "Present");

        new PdfBuilder(this)
                .title("VEHICLE STATEMENT")
                .subtitle(registration
                        + (tvModel.getText().length() > 0 ? "  ·  " + tvModel.getText() : "")
                        + "  ·  " + period)
                .columns(
                        new String[]{"DATE", "SERVICES", "DEBIT (KES)", "CREDIT (KES)", "BALANCE (KES)"},
                        new float[] { 1.6f,   3.2f,       1.4f,          1.4f,           1.4f }
                )
                .rows(data)
                .totals(new String[]{
                        "", "TOTALS",
                        FormatUtil.currency(totD),
                        FormatUtil.currency(totC),
                        FormatUtil.currency(Math.abs(bal))
                })
                .build(
                        "stmt_" + registration.replaceAll("[^A-Za-z0-9]", "_") + ".pdf",
                        file -> PdfBuilder.share(this, file, "Vehicle Statement — " + registration)
                );
    }

    // ── Excel / CSV export ────────────────────────────────────────────────────
    private void exportExcel() {
        List<StatementRow> rows = adapter.getRows();
        if (rows.isEmpty()) {
            Toast.makeText(this, "No data to export", Toast.LENGTH_SHORT).show();
            return;
        }

        StringBuilder csv = new StringBuilder();
        csv.append("Vehicle Statement\n");
        csv.append("Registration:,").append(registration).append("\n");
        csv.append("Model:,").append(tvModel.getText()).append("\n");
        csv.append("Period:,").append(filterFrom != null ? filterFrom : "All").append(" to ")
                .append(filterTo != null ? filterTo : "Present").append("\n\n");
        csv.append("Date,Services,Debit (KES),Credit (KES),Running Balance (KES)\n");

        for (StatementRow r : rows) {
            csv.append(r.date).append(",")
                    .append(esc(r.description)).append(",")
                    .append(String.format("%.2f", r.debit)).append(",")
                    .append(String.format("%.2f", r.credit)).append(",")
                    .append(String.format("%.2f", r.balance)).append("\n");
        }

        double totD = rows.stream().mapToDouble(r -> r.debit).sum();
        double totC = rows.stream().mapToDouble(r -> r.credit).sum();
        csv.append("TOTALS,,")
                .append(String.format("%.2f", totD)).append(",")
                .append(String.format("%.2f", totC)).append(",")
                .append(String.format("%.2f", totD - totC)).append("\n");

        try {
            File dir  = new File(getFilesDir(), "exports");
            dir.mkdirs();
            File file = new File(dir, "stmt_" + registration.replaceAll("[^A-Za-z0-9]","_") + ".csv");
            try (FileWriter fw = new FileWriter(file)) { fw.write(csv.toString()); }
            PdfBuilder.shareCsv(this, file, "Vehicle Statement — " + registration);
        } catch (Exception e) {
            Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return (s.contains(",") || s.contains("\""))
                ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
    }

    // ── Inner models ──────────────────────────────────────────────────────────
    static class StatementRow {
        String date, description, status;
        double debit, credit, balance;
        VehicleTransaction txn;
    }

    /** Gson model for /vehicles/history/:reg response */
    static class HistoryPayload {
        @SerializedName("vehicle")      VehicleTransaction.VehicleData     vehicle;
        @SerializedName("transactions") List<VehicleTransaction>            transactions;
    }

    // ── Adapter ───────────────────────────────────────────────────────────────
    static class StatementAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        private static final int TYPE_ROW    = 0;
        private static final int TYPE_TOTALS = 1;

        private final List<StatementRow> rows = new ArrayList<>();
        private double totDebit, totCredit, totBalance;

        void setData(List<StatementRow> r, double d, double c, double b) {
            rows.clear(); rows.addAll(r);
            totDebit = d; totCredit = c; totBalance = b;
            notifyDataSetChanged();
        }

        List<StatementRow> getRows() { return new ArrayList<>(rows); }

        @Override public int getItemCount()              { return rows.size() + 1; /* +1 totals */ }
        @Override public int getItemViewType(int pos)    { return pos < rows.size() ? TYPE_ROW : TYPE_TOTALS; }

        @androidx.annotation.NonNull @Override
        public RecyclerView.ViewHolder onCreateViewHolder(
                @androidx.annotation.NonNull android.view.ViewGroup parent, int type) {
            android.view.LayoutInflater li = android.view.LayoutInflater.from(parent.getContext());
            if (type == TYPE_TOTALS)
                return new TotalsVH(li.inflate(R.layout.item_statement_totals, parent, false));
            return new RowVH(li.inflate(R.layout.item_statement_row, parent, false));
        }

        @Override
        public void onBindViewHolder(
                @androidx.annotation.NonNull RecyclerView.ViewHolder holder, int pos) {

            if (getItemViewType(pos) == TYPE_TOTALS) {
                TotalsVH h = (TotalsVH) holder;
                set(h.tvDebit,   FormatUtil.currency(totDebit));
                set(h.tvCredit,  FormatUtil.currency(totCredit));
                set(h.tvBalance, FormatUtil.currency(Math.abs(totBalance)));
                h.tvBalance.setTextColor(totBalance > 0.5
                        ? 0xFFE8001D : 0xFF00C851);
                return;
            }

            RowVH h = (RowVH) holder;
            StatementRow r = rows.get(pos);

            set(h.tvDate,    r.date);
            set(h.tvDesc,    r.description);
            set(h.tvDebit,   r.debit  > 0 ? FormatUtil.currency(r.debit)  : "");
            set(h.tvCredit,  r.credit > 0 ? FormatUtil.currency(r.credit) : "");
            set(h.tvBalance, FormatUtil.currency(Math.abs(r.balance)));

            h.tvBalance.setTextColor(r.balance > 0.5 ? 0xFFE8001D : 0xFF00C851);

            if (h.tvStatus != null && r.status != null) {
                h.tvStatus.setText(r.status);
                h.tvStatus.setVisibility(View.VISIBLE);
                h.tvStatus.setBackgroundResource("PAID".equals(r.status)
                        ? R.drawable.bg_status_complete : R.drawable.bg_status_pending);
            } else if (h.tvStatus != null) {
                h.tvStatus.setVisibility(View.GONE);
            }

            // Alternate stripe
            holder.itemView.setBackgroundColor(
                    pos % 2 == 0 ? 0x00000000 : 0x08E8001D);
        }

        private static void set(TextView tv, String v) {
            if (tv != null) tv.setText(v != null ? v : "");
        }

        static class RowVH extends RecyclerView.ViewHolder {
            TextView tvDate, tvDesc, tvDebit, tvCredit, tvBalance, tvStatus;
            RowVH(android.view.View v) {
                super(v);
                tvDate    = v.findViewById(R.id.tvStmtDate);
                tvDesc    = v.findViewById(R.id.tvStmtDesc);
                tvDebit   = v.findViewById(R.id.tvStmtDebit);
                tvCredit  = v.findViewById(R.id.tvStmtCredit);
                tvBalance = v.findViewById(R.id.tvStmtBalance);
                tvStatus  = v.findViewById(R.id.tvStmtStatus);
            }
        }

        static class TotalsVH extends RecyclerView.ViewHolder {
            TextView tvDebit, tvCredit, tvBalance;
            TotalsVH(android.view.View v) {
                super(v);
                tvDebit   = v.findViewById(R.id.tvStmtDebit);
                tvCredit  = v.findViewById(R.id.tvStmtCredit);
                tvBalance = v.findViewById(R.id.tvStmtBalance);
            }
        }
    }
}