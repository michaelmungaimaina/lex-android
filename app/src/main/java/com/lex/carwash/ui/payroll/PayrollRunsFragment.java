package com.lex.carwash.ui.payroll;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.annotation.*;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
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

public class PayrollRunsFragment extends Fragment {

    private RecyclerView rvRuns;
    private SwipeRefreshLayout swipeRefresh;
    private PayrollRunAdapter adapter;
    private SessionManager session;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater i, @Nullable ViewGroup c, @Nullable Bundle s) {
        return i.inflate(R.layout.fragment_payroll_runs, c, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        session      = LexApplication.get().getSession();
        rvRuns       = view.findViewById(R.id.rvRuns);
        swipeRefresh = view.findViewById(R.id.swipeRefresh);

        adapter = new PayrollRunAdapter(session,
            run -> approveRun(run),
            run -> markPaid(run),
            run -> ExportHelper.exportPayrollRunToPdf(requireContext(), run)
        );
        rvRuns.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvRuns.setAdapter(adapter);

        swipeRefresh.setColorSchemeResources(R.color.red_primary);
        swipeRefresh.setOnRefreshListener(this::loadRuns);
        loadRuns();
    }

    private void loadRuns() {
        swipeRefresh.setRefreshing(true);
        ApiClient.getService(session).getPayrollRuns(session.getBranchId(), null)
            .enqueue(new Callback<ApiResponse<List<PayrollPeriod>>>() {
                @Override public void onResponse(Call<ApiResponse<List<PayrollPeriod>>> c,
                                                 Response<ApiResponse<List<PayrollPeriod>>> r) {
                    swipeRefresh.setRefreshing(false);
                    if (r.isSuccessful() && r.body() != null) {
                        adapter.setItems(r.body().data);
                    }
                }
                @Override public void onFailure(Call<ApiResponse<List<PayrollPeriod>>> c, Throwable t) {
                    swipeRefresh.setRefreshing(false);
                }
            });
    }

    private void approveRun(PayrollPeriod run) {
        if (!"DRAFT".equals(run.status)) {
            Toast.makeText(requireContext(), "Only DRAFT runs can be approved", Toast.LENGTH_SHORT).show();
            return;
        }
        new android.app.AlertDialog.Builder(requireContext())
            .setTitle("Approve Payroll?")
            .setMessage("Approve payroll run for " + run.periodStart + " – " + run.periodEnd + "?\nNet Pay: " + FormatUtil.currency(run.totalNetPay))
            .setPositiveButton("APPROVE", (d, w) -> {
                ApiClient.getService(session).approvePayroll(run.id)
                    .enqueue(new Callback<ApiResponse<Object>>() {
                        @Override public void onResponse(Call<ApiResponse<Object>> c, Response<ApiResponse<Object>> r) {
                            Toast.makeText(requireContext(), r.isSuccessful() ? "Approved!" : "Failed", Toast.LENGTH_SHORT).show();
                            if (r.isSuccessful()) loadRuns();
                        }
                        @Override public void onFailure(Call<ApiResponse<Object>> c, Throwable t) {}
                    });
            }).setNegativeButton("Cancel", null).show();
    }

    private void markPaid(PayrollPeriod run) {
        if (!"APPROVED".equals(run.status)) {
            Toast.makeText(requireContext(), "Run must be APPROVED first", Toast.LENGTH_SHORT).show();
            return;
        }
        new android.app.AlertDialog.Builder(requireContext())
            .setTitle("Mark as Paid?")
            .setMessage("This will create ledger payout entries for all attendants.\nNet Pay: " + FormatUtil.currency(run.totalNetPay))
            .setPositiveButton("MARK PAID", (d, w) -> {
                ApiClient.getService(session).markPayrollPaid(run.id)
                    .enqueue(new Callback<ApiResponse<Object>>() {
                        @Override public void onResponse(Call<ApiResponse<Object>> c, Response<ApiResponse<Object>> r) {
                            Toast.makeText(requireContext(), r.isSuccessful() ? "Marked Paid!" : "Failed", Toast.LENGTH_SHORT).show();
                            if (r.isSuccessful()) loadRuns();
                        }
                        @Override public void onFailure(Call<ApiResponse<Object>> c, Throwable t) {}
                    });
            }).setNegativeButton("Cancel", null).show();
    }
}
