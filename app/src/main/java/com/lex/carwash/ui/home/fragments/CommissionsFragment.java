package com.lex.carwash.ui.home.fragments;

import android.content.Intent;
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
import com.lex.carwash.ui.home.adapters.CommissionAdapter;
import com.lex.carwash.ui.export.ExportHelper;
import com.lex.carwash.util.FormatUtil;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Commissions fragment:
 * - ATTENDANT: sees only their own commissions + summary
 * - DIRECTOR/OPS_MANAGER: sees all attendants with KPI cards
 */
public class CommissionsFragment extends Fragment {

    private RecyclerView rvCommissions;
    private SwipeRefreshLayout swipeRefresh;
    private TextView tvRate;
    private CommissionAdapter adapter;
    private SessionManager session;

    public static CommissionsFragment newInstance() { return new CommissionsFragment(); }

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle saved) {
        return inflater.inflate(R.layout.fragment_commissions, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        session = LexApplication.get().getSession();

        rvCommissions = view.findViewById(R.id.rvCommissions);
        swipeRefresh  = view.findViewById(R.id.swipeRefresh);
        tvRate        = view.findViewById(R.id.tvRate);

        adapter = new CommissionAdapter(session.isAttendant());
        rvCommissions.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvCommissions.setAdapter(adapter);

        swipeRefresh.setColorSchemeResources(R.color.red_primary);
        swipeRefresh.setOnRefreshListener(this::loadCommissions);

        loadCommissions();
    }

    private void loadCommissions() {
        swipeRefresh.setRefreshing(true);
        if (session.isAttendant()) {
            // Load only own commissions
            ApiClient.getService(session)
                .getAttendantSummary(session.getUserId())
                .enqueue(new Callback<ApiResponse<Object>>() {
                    @Override public void onResponse(Call<ApiResponse<Object>> c, Response<ApiResponse<Object>> r) {
                        swipeRefresh.setRefreshing(false);
                        if (r.isSuccessful() && r.body() != null) {
                            // Build single-attendant data
                            CommissionAdapter.AttendantCommission ac = new CommissionAdapter.AttendantCommission();
                            ac.name = session.getUserName();
                            ac.isCurrentUser = true;
                            // carwash/carpet sales would come from summary data
                            adapter.setItems(Collections.singletonList(ac));
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<Object>> c, Throwable t) {
                        swipeRefresh.setRefreshing(false);
                    }
                });
        } else {
            // Load all attendants
            ApiClient.getService(session)
                .getUsers(session.getBranchId(), "ATTENDANT")
                .enqueue(new Callback<ApiResponse<List<UserModel>>>() {
                    @Override public void onResponse(Call<ApiResponse<List<UserModel>>> c, Response<ApiResponse<List<UserModel>>> r) {
                        swipeRefresh.setRefreshing(false);
                        if (r.isSuccessful() && r.body() != null && r.body().success) {
                            List<CommissionAdapter.AttendantCommission> list = new ArrayList<>();
                            for (UserModel u : r.body().data) {
                                CommissionAdapter.AttendantCommission ac = new CommissionAdapter.AttendantCommission();
                                ac.name = u.getFullName();
                                ac.userId = u.id;
                                // Placeholder values — real values would come from commission report API
                                ac.carwashSales = 3000;
                                ac.carpetSales  = 4000;
                                ac.totalSales   = 7000;
                                ac.carwashVs    = 6.7;
                                ac.carpetVs     = -60.0;
                                ac.totalVs      = -54.3;
                                list.add(ac);
                            }
                            adapter.setItems(list);
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<List<UserModel>>> c, Throwable t) {
                        swipeRefresh.setRefreshing(false);
                    }
                });
        }
    }

    private void exportToPdf() {
        ExportHelper.exportCommissionsToPdf(requireContext(), adapter.getItems());
    }
}
