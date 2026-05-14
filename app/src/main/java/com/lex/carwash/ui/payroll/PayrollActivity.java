package com.lex.carwash.ui.payroll;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.*;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.ui.export.ExportHelper;
import com.lex.carwash.util.FormatUtil;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PayrollActivity extends AppCompatActivity {

    private TabLayout tabLayout;
    private ViewPager2 viewPager;
    private TextView tvTotalCommissions, tvTotalDeductions, tvNetPay;
    private SessionManager session;
    // For summary across latest run
    private List<PayrollPeriod> runs = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payroll);
        session = LexApplication.get().getSession();

        tabLayout           = findViewById(R.id.tabLayout);
        viewPager           = findViewById(R.id.viewPager);
        tvTotalCommissions  = findViewById(R.id.tvTotalCommissions);
        tvTotalDeductions   = findViewById(R.id.tvTotalDeductions);
        tvNetPay            = findViewById(R.id.tvNetPay);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnCreateRun).setOnClickListener(v -> showCreateRunSheet());
        findViewById(R.id.btnExport).setOnClickListener(v -> showExportOptions());

        viewPager.setAdapter(new PayrollPagerAdapter(this));
        new TabLayoutMediator(tabLayout, viewPager, (tab, pos) -> {
            tab.setText(pos == 0 ? "PAYROLL RUNS" : "DEDUCTIONS");
        }).attach();

        loadSummary();
    }

    private void loadSummary() {
        ApiClient.getService(session).getPayrollRuns(session.getBranchId(), null)
            .enqueue(new Callback<ApiResponse<List<PayrollPeriod>>>() {
                @Override public void onResponse(Call<ApiResponse<List<PayrollPeriod>>> c,
                                                 Response<ApiResponse<List<PayrollPeriod>>> r) {
                    if (r.isSuccessful() && r.body() != null && r.body().success && !r.body().data.isEmpty()) {
                        runs = r.body().data;
                        PayrollPeriod latest = runs.get(0);
                        tvTotalCommissions.setText(FormatUtil.currency(latest.totalCommissions));
                        tvTotalDeductions.setText(FormatUtil.currency(latest.totalDeductions));
                        tvNetPay.setText(FormatUtil.currency(latest.totalNetPay));
                    }
                }
                @Override public void onFailure(Call<ApiResponse<List<PayrollPeriod>>> c, Throwable t) {}
            });
    }

    void showCreateRunSheet() {
        BottomSheetDialog bsd = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_create_payroll, null);
        bsd.setContentView(v);

        EditText etStart  = v.findViewById(R.id.etPeriodStart);
        EditText etEnd    = v.findViewById(R.id.etPeriodEnd);
        Spinner  spBranch = v.findViewById(R.id.spinnerBranch);
        TextView tvError  = v.findViewById(R.id.tvError);

        String[] branches = {"Lower Kabete (1)", "Kamuti-ini (2)"};
        spBranch.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, branches));

        // Auto-fill: first of current month to today
        java.util.Calendar cal = java.util.Calendar.getInstance();
        String today = String.format("%04d-%02d-%02d", cal.get(java.util.Calendar.YEAR),
                cal.get(java.util.Calendar.MONTH)+1, cal.get(java.util.Calendar.DAY_OF_MONTH));
        String firstOfMonth = String.format("%04d-%02d-01", cal.get(java.util.Calendar.YEAR),
                cal.get(java.util.Calendar.MONTH)+1);
        etStart.setText(firstOfMonth);
        etEnd.setText(today);

        // Date pickers
        etStart.setOnClickListener(x -> showDatePicker(etStart));
        etEnd.setOnClickListener(x   -> showDatePicker(etEnd));
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());

        v.findViewById(R.id.btnCreate).setOnClickListener(x -> {
            String start = etStart.getText().toString().trim();
            String end   = etEnd.getText().toString().trim();
            if (start.isEmpty() || end.isEmpty()) {
                tvError.setText("Select period dates"); tvError.setVisibility(View.VISIBLE); return;
            }
            tvError.setVisibility(View.GONE);
            Map<String,Object> body = new HashMap<>();
            body.put("branch_id", spBranch.getSelectedItemPosition() + 1);
            body.put("period_start", start);
            body.put("period_end", end);

            ApiClient.getService(session).createPayrollRun(body)
                .enqueue(new Callback<ApiResponse<PayrollPeriod>>() {
                    @Override public void onResponse(Call<ApiResponse<PayrollPeriod>> c2,
                                                     Response<ApiResponse<PayrollPeriod>> r2) {
                        bsd.dismiss();
                        Toast.makeText(PayrollActivity.this,
                            r2.isSuccessful() ? "Payroll run created!" : "Failed", Toast.LENGTH_SHORT).show();
                        if (r2.isSuccessful()) {
                            loadSummary();
                            // Notify fragment to reload
                            viewPager.setCurrentItem(0);
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<PayrollPeriod>> c2, Throwable t) {
                        bsd.dismiss();
                    }
                });
        });
        bsd.show();
    }

    private void showDatePicker(EditText target) {
        android.app.DatePickerDialog dp = new android.app.DatePickerDialog(this);
        dp.setOnDateSetListener((view, y, m, d) ->
            target.setText(String.format("%04d-%02d-%02d", y, m+1, d)));
        dp.show();
    }

    private void showExportOptions() {
        String[] opts = {"Export PDF", "Export Excel"};
        new android.app.AlertDialog.Builder(this).setTitle("Export Payroll")
            .setItems(opts, (d, w) -> {
                if (w == 0) ExportHelper.exportPayrollToPdf(this, runs);
                else ExportHelper.exportPayrollToExcel(this, runs);
            }).show();
    }

    // ── Pager adapter ──
    static class PayrollPagerAdapter extends FragmentStateAdapter {
        PayrollPagerAdapter(FragmentActivity fa) { super(fa); }
        @NonNull @Override
        public Fragment createFragment(int position) {
            return position == 0 ? new PayrollRunsFragment() : new DeductionsFragment();
        }
        @Override public int getItemCount() { return 2; }
    }
}
