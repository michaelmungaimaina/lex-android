package com.lex.carwash.ui.payroll;

import android.os.Bundle;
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
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.util.FormatUtil;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DeductionsFragment extends Fragment {
    private RecyclerView rvDed;
    private SwipeRefreshLayout swipe;
    private DeductionAdapter adapter;
    private SessionManager session;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater i, @Nullable ViewGroup c, @Nullable Bundle s) {
        return i.inflate(R.layout.fragment_deductions, c, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        super.onViewCreated(view, saved);
        session = LexApplication.get().getSession();
        rvDed   = view.findViewById(R.id.rvDeductions);
        swipe   = view.findViewById(R.id.swipeRefresh);
        view.findViewById(R.id.btnAddDeduction).setOnClickListener(v -> showAddSheet());
        adapter = new DeductionAdapter();
        rvDed.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvDed.setAdapter(adapter);
        swipe.setColorSchemeResources(R.color.red_primary);
        swipe.setOnRefreshListener(this::load);
        load();
    }

    private void load() {
        swipe.setRefreshing(true);
        ApiClient.getService(session).getDeductions(null, null)
            .enqueue(new Callback<ApiResponse<List<PayrollItem>>>() {
                @Override public void onResponse(Call<ApiResponse<List<PayrollItem>>> c, Response<ApiResponse<List<PayrollItem>>> r) {
                    swipe.setRefreshing(false);
                    if (r.isSuccessful() && r.body() != null) adapter.setItems(r.body().data);
                }
                @Override public void onFailure(Call<ApiResponse<List<PayrollItem>>> c, Throwable t) {
                    swipe.setRefreshing(false);
                }
            });
    }

    private void showAddSheet() {
        BottomSheetDialog bsd = new BottomSheetDialog(requireContext());
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_add_deduction, null);
        bsd.setContentView(v);

        EditText etAmt  = v.findViewById(R.id.etAmount);
        EditText etDesc = v.findViewById(R.id.etDescription);
        EditText etVal  = v.findViewById(R.id.etDeductionValue);
        Spinner  spType = v.findViewById(R.id.spinnerType);
        Spinner  spMeth = v.findViewById(R.id.spinnerMethod);
        Spinner  spAtt  = v.findViewById(R.id.spinnerAttendant);

        String[] types = {"ADVANCE","DAMAGE","LOAN","OTHER"};
        String[] methods = {"LUMP_SUM","FIXED_DAILY","PERCENTAGE"};
        spType.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, types));
        spMeth.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, methods));

        // Load attendants
        ApiClient.getService(session).getUsers(null, "ATTENDANT")
            .enqueue(new Callback<ApiResponse<List<UserModel>>>() {
                @Override public void onResponse(Call<ApiResponse<List<UserModel>>> c2, Response<ApiResponse<List<UserModel>>> r2) {
                    if (r2.isSuccessful() && r2.body() != null) {
                        List<String> names = new ArrayList<>();
                        List<Integer> ids = new ArrayList<>();
                        for (UserModel u : r2.body().data) { names.add(u.getFullName()); ids.add(u.id); }
                        spAtt.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, names));
                        v.setTag(ids); // store ids
                    }
                }
                @Override public void onFailure(Call<ApiResponse<List<UserModel>>> c2, Throwable t) {}
            });

        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());
        v.findViewById(R.id.btnSave).setOnClickListener(x -> {
            @SuppressWarnings("unchecked")
            List<Integer> ids = (List<Integer>) v.getTag();
            if (ids == null || ids.isEmpty()) { Toast.makeText(requireContext(),"No attendants",Toast.LENGTH_SHORT).show(); return; }
            String amt  = etAmt.getText().toString().trim();
            String desc = etDesc.getText().toString().trim();
            String val  = etVal.getText().toString().trim();
            if (amt.isEmpty() || desc.isEmpty()) { Toast.makeText(requireContext(),"Fill required fields",Toast.LENGTH_SHORT).show(); return; }

            Map<String,Object> body = new HashMap<>();
            body.put("attendant_id", ids.get(spAtt.getSelectedItemPosition()));
            body.put("deduction_type", types[spType.getSelectedItemPosition()]);
            body.put("description", desc);
            body.put("total_amount", Double.parseDouble(amt));
            body.put("deduction_method", methods[spMeth.getSelectedItemPosition()]);
            body.put("deduction_value", val.isEmpty() ? Double.parseDouble(amt) : Double.parseDouble(val));

            ApiClient.getService(session).createDeduction(body)
                .enqueue(new Callback<ApiResponse<Object>>() {
                    @Override public void onResponse(Call<ApiResponse<Object>> c2, Response<ApiResponse<Object>> r2) {
                        bsd.dismiss();
                        Toast.makeText(requireContext(), r2.isSuccessful() ? "Deduction added!" : "Failed", Toast.LENGTH_SHORT).show();
                        if (r2.isSuccessful()) load();
                    }
                    @Override public void onFailure(Call<ApiResponse<Object>> c2, Throwable t) { bsd.dismiss(); }
                });
        });
        bsd.show();
    }

    // Inline DeductionAdapter
    static class DeductionAdapter extends RecyclerView.Adapter<DeductionAdapter.VH> {
        private final List<PayrollItem> items = new ArrayList<>();
        void setItems(List<PayrollItem> list) { items.clear(); if(list!=null)items.addAll(list); notifyDataSetChanged(); }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_deduction, p, false));
        }
        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            PayrollItem d = items.get(pos);
            h.tvName.setText(d.attendantName != null ? d.attendantName.toUpperCase() : "—");
            h.tvType.setText(d.deductionType);
            h.tvDesc.setText(d.description);
            h.tvMethod.setText(d.deductionMethod + " — Value: " + FormatUtil.currency(d.deductionValue));
            h.tvRemaining.setText(FormatUtil.currency(d.remainingAmount));
            h.tvTotal.setText("of " + FormatUtil.currency(d.totalAmount));
            h.tvCleared.setText(Boolean.TRUE.equals(d.isCleared) ? "✅ CLEARED" : "");
        }
        @Override public int getItemCount() { return items.size(); }
        static class VH extends RecyclerView.ViewHolder {
            TextView tvName, tvType, tvDesc, tvMethod, tvRemaining, tvTotal, tvCleared;
            VH(View v) { super(v);
                tvName=v.findViewById(R.id.tvAttendantName); tvType=v.findViewById(R.id.tvType);
                tvDesc=v.findViewById(R.id.tvDescription); tvMethod=v.findViewById(R.id.tvMethod);
                tvRemaining=v.findViewById(R.id.tvRemaining); tvTotal=v.findViewById(R.id.tvTotal);
                tvCleared=v.findViewById(R.id.tvCleared); }
        }
    }
}
