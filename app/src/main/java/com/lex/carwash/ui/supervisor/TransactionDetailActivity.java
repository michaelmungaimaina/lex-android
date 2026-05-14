package com.lex.carwash.ui.supervisor;

import android.content.Intent;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.util.FormatUtil;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TransactionDetailActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payment); // Reuse payment layout for detail
        SessionManager session = LexApplication.get().getSession();
        int serverId = getIntent().getIntExtra("server_id", 0);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        if (serverId > 0) {
            ApiClient.getService(session).getTransaction(serverId)
                    .enqueue(new Callback<ApiResponse<VehicleTransaction>>() {
                        @Override public void onResponse(Call<ApiResponse<VehicleTransaction>> c, Response<ApiResponse<VehicleTransaction>> r) {
                            if (r.isSuccessful() && r.body() != null && r.body().success) {
                                VehicleTransaction vt = r.body().data;
                                // populate
                                TextView tvTitle = findViewById(R.id.tvSummaryTitle);
                                TextView tvTotal = findViewById(R.id.tvSummaryTotal);
                                if (tvTitle != null && vt.vehicle != null)
                                    tvTitle.setText(vt.vehicle.registrationNumber);
                                if (tvTotal != null)
                                    tvTotal.setText(FormatUtil.currency(vt.totalAmount));
                                // Show pay button if outstanding
                                if (vt.balance > 0) {
                                    Button btnConfirm = findViewById(R.id.btnConfirm);
                                    if (btnConfirm != null) {
                                        btnConfirm.setOnClickListener(v -> {
                                            Intent i = new Intent(TransactionDetailActivity.this, PaymentActivity.class);
                                            i.putExtra("server_id", vt.id);
                                            i.putExtra("total", vt.balance);
                                            i.putExtra("reg", vt.vehicle != null ? vt.vehicle.registrationNumber : "");
                                            startActivity(i);
                                        });
                                    }
                                }
                            }
                        }
                        @Override public void onFailure(Call<ApiResponse<VehicleTransaction>> c, Throwable t) {}
                    });
        }
    }
}
