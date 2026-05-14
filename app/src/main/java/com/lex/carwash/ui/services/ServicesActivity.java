package com.lex.carwash.ui.services;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.ui.export.ExportHelper;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ServicesActivity extends AppCompatActivity {

    private RecyclerView rvServices;
    private SwipeRefreshLayout swipeRefresh;
    private Button btnCarwash, btnCarpet;
    private ServiceAdapter adapter;
    private SessionManager session;
    private List<ServiceModel> allServices = new ArrayList<>();
    private String currentFilter = "CARWASH";
    private List<VehicleModelItem> vehicleModels = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_services);
        session = LexApplication.get().getSession();

        rvServices   = findViewById(R.id.rvServices);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        btnCarwash   = findViewById(R.id.btnCarwash);
        btnCarpet    = findViewById(R.id.btnCarpet);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnAddService).setOnClickListener(v -> showServiceForm(null));
        findViewById(R.id.btnExport).setOnClickListener(v -> showExportOptions());

        btnCarwash.setOnClickListener(v -> selectFilter("CARWASH"));
        btnCarpet.setOnClickListener(v  -> selectFilter("CARPET"));

        adapter = new ServiceAdapter(
            service -> showServiceForm(service),
            service -> showServiceOptions(service)
        );
        rvServices.setLayoutManager(new LinearLayoutManager(this));
        rvServices.setAdapter(adapter);

        swipeRefresh.setColorSchemeResources(R.color.red_primary);
        swipeRefresh.setOnRefreshListener(this::loadAll);
        loadAll();
    }

    private void selectFilter(String type) {
        currentFilter = type;
        boolean isCW = "CARWASH".equals(type);
        btnCarwash.setBackgroundResource(isCW ? R.drawable.bg_red_btn : R.drawable.bg_toggle_inactive);
        btnCarwash.setTextColor(isCW ? 0xFFFFFFFF : 0xFF888888);
        btnCarpet.setBackgroundResource(!isCW ? R.drawable.bg_red_btn : R.drawable.bg_toggle_inactive);
        btnCarpet.setTextColor(!isCW ? 0xFFFFFFFF : 0xFF888888);
        filterServices();
    }

    private void filterServices() {
        List<ServiceModel> filtered = new ArrayList<>();
        for (ServiceModel s : allServices) if (currentFilter.equals(s.serviceType)) filtered.add(s);
        adapter.setItems(filtered);
    }

    private void loadAll() {
        swipeRefresh.setRefreshing(true);
        // Load vehicle models first
        ApiClient.getService(session).listVehicleModels()
            .enqueue(new Callback<ApiResponse<List<VehicleModelItem>>>() {
                @Override public void onResponse(Call<ApiResponse<List<VehicleModelItem>>> c, Response<ApiResponse<List<VehicleModelItem>>> r) {
                    if (r.isSuccessful() && r.body() != null) vehicleModels = r.body().data;
                    loadServices();
                }
                @Override public void onFailure(Call<ApiResponse<List<VehicleModelItem>>> c, Throwable t) { loadServices(); }
            });
    }

    private void loadServices() {
        ApiClient.getService(session).getServices(null)
            .enqueue(new Callback<ApiResponse<List<ServiceModel>>>() {
                @Override public void onResponse(Call<ApiResponse<List<ServiceModel>>> c, Response<ApiResponse<List<ServiceModel>>> r) {
                    swipeRefresh.setRefreshing(false);
                    if (r.isSuccessful() && r.body() != null && r.body().success) {
                        allServices = r.body().data;
                        filterServices();
                    }
                }
                @Override public void onFailure(Call<ApiResponse<List<ServiceModel>>> c, Throwable t) {
                    swipeRefresh.setRefreshing(false);
                }
            });
    }

    private void showServiceForm(ServiceModel existing) {
        BottomSheetDialog bsd = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_service_form, null);
        bsd.setContentView(v);

        TextView tvTitle        = v.findViewById(R.id.tvTitle);
        EditText etName         = v.findViewById(R.id.etServiceName);
        EditText etDesc         = v.findViewById(R.id.etDescription);
        Spinner  spType         = v.findViewById(R.id.spinnerType);
        LinearLayout layoutPricing = v.findViewById(R.id.layoutPricingInputs);
        TextView tvError        = v.findViewById(R.id.tvError);
        Button   btnSave        = v.findViewById(R.id.btnSave);
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());

        String[] types = {"CARWASH", "CARPET"};
        spType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, types));

        // Build pricing inputs for each vehicle model
        Map<Integer, EditText> pricingFields = new HashMap<>();
        for (VehicleModelItem vm : vehicleModels) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, 4, 0, 4);
            TextView label = new TextView(this);
            label.setText(vm.name);
            label.setTextSize(12f);
            label.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            EditText et = new EditText(this);
            et.setHint("KES");
            et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            et.setBackgroundResource(R.drawable.bg_input_white);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 48, 1f);
            lp.setMarginStart(8);
            et.setLayoutParams(lp);
            et.setPadding(16, 0, 16, 0);
            pricingFields.put(vm.id, et);
            row.addView(label); row.addView(et);
            layoutPricing.addView(row);
        }

        if (existing != null) {
            tvTitle.setText("Edit Service");
            etName.setText(existing.name);
            etDesc.setText(existing.description);
            for (int i=0; i<types.length; i++) if (types[i].equals(existing.serviceType)) { spType.setSelection(i); break; }
            if (existing.pricings != null) {
                for (ServiceModel.Pricing p : existing.pricings) {
                    EditText et = pricingFields.get(p.vehicleModelId);
                    if (et != null) et.setText(String.format("%.0f", p.price));
                }
            }
        }

        btnSave.setOnClickListener(x -> {
            String name = etName.getText().toString().trim();
            if (name.isEmpty()) { tvError.setText("Service name required"); tvError.setVisibility(View.VISIBLE); return; }
            tvError.setVisibility(View.GONE);

            Map<String, Object> body = new HashMap<>();
            body.put("name", name);
            body.put("description", etDesc.getText().toString().trim());
            body.put("service_type", types[spType.getSelectedItemPosition()]);

            List<Map<String,Object>> pricing = new ArrayList<>();
            for (Map.Entry<Integer, EditText> entry : pricingFields.entrySet()) {
                String val = entry.getValue().getText().toString().trim();
                if (!val.isEmpty()) {
                    Map<String,Object> p = new HashMap<>();
                    p.put("vehicle_model_id", entry.getKey());
                    p.put("price", Double.parseDouble(val));
                    pricing.add(p);
                }
            }
            body.put("pricing", pricing);

            if (existing == null) {
                ApiClient.getService(session).createService(body)
                    .enqueue(new Callback<ApiResponse<ServiceModel>>() {
                        @Override public void onResponse(Call<ApiResponse<ServiceModel>> c2, Response<ApiResponse<ServiceModel>> r2) {
                            bsd.dismiss();
                            Toast.makeText(ServicesActivity.this, r2.isSuccessful() ? "Service created!" : "Failed", Toast.LENGTH_SHORT).show();
                            if (r2.isSuccessful()) loadAll();
                        }
                        @Override public void onFailure(Call<ApiResponse<ServiceModel>> c2, Throwable t) { bsd.dismiss(); }
                    });
            } else {
                ApiClient.getService(session).updateService(existing.id, body)
                    .enqueue(new Callback<ApiResponse<ServiceModel>>() {
                        @Override public void onResponse(Call<ApiResponse<ServiceModel>> c2, Response<ApiResponse<ServiceModel>> r2) {
                            bsd.dismiss();
                            Toast.makeText(ServicesActivity.this, r2.isSuccessful() ? "Updated!" : "Failed", Toast.LENGTH_SHORT).show();
                            if (r2.isSuccessful()) loadAll();
                        }
                        @Override public void onFailure(Call<ApiResponse<ServiceModel>> c2, Throwable t) { bsd.dismiss(); }
                    });
            }
        });
        bsd.show();
    }

    private void showServiceOptions(ServiceModel service) {
        String[] opts = {"Edit", "Toggle Active/Inactive", "Delete"};
        new android.app.AlertDialog.Builder(this).setTitle(service.name)
            .setItems(opts, (d, w) -> {
                if (w == 0) showServiceForm(service);
                else if (w == 1) toggleServiceActive(service);
                else deleteService(service);
            }).show();
    }

    private void toggleServiceActive(ServiceModel service) {
        Map<String,Object> body = new HashMap<>();
        body.put("is_active", !service.isActive);
        ApiClient.getService(session).updateService(service.id, body)
            .enqueue(new Callback<ApiResponse<ServiceModel>>() {
                @Override public void onResponse(Call<ApiResponse<ServiceModel>> c, Response<ApiResponse<ServiceModel>> r) {
                    Toast.makeText(ServicesActivity.this, r.isSuccessful() ? "Updated" : "Failed", Toast.LENGTH_SHORT).show();
                    if (r.isSuccessful()) loadAll();
                }
                @Override public void onFailure(Call<ApiResponse<ServiceModel>> c, Throwable t) {}
            });
    }

    private void deleteService(ServiceModel service) {
        new android.app.AlertDialog.Builder(this)
            .setTitle("Delete Service?")
            .setMessage("Delete \"" + service.name + "\"? This cannot be undone.")
            .setPositiveButton("Delete", (d, w) ->
                Toast.makeText(this, "Contact admin to delete services", Toast.LENGTH_SHORT).show())
            .setNegativeButton("Cancel", null).show();
    }

    private void showExportOptions() {
        String[] opts = {"Export PDF", "Export Excel"};
        new android.app.AlertDialog.Builder(this).setTitle("Export Services")
            .setItems(opts, (d, w) -> {
                if (w == 0) ExportHelper.exportServicesToPdf(this, adapter.getItems());
                else ExportHelper.exportServicesToExcel(this, adapter.getItems());
            }).show();
    }
}
