package com.lex.carwash.ui.reports;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.util.DateUtil;
import com.lex.carwash.util.FormatUtil;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ReportActivity extends AppCompatActivity {

    private TextView tvReportDate, tvCarwashRev, tvCarpetRev, tvTotalCollected, tvOutstanding;
    private TextView tvMpesaAmt, tvCashAmt, tvCardAmt;
    private View barMpesa, barCash, barCard;
    private ProgressBar pbReport;
    private Button btnBranch1, btnBranch2;
    private SessionManager session;
    private int selectedBranchId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report);
        session = LexApplication.get().getSession();
        selectedBranchId = session.getBranchId();

        bindViews();
        if (tvReportDate != null) tvReportDate.setText(DateUtil.toDateOnly().toUpperCase());

        btnBranch1.setOnClickListener(v -> { selectedBranchId = 1; selectBranch(true); loadReport(); });
        btnBranch2.setOnClickListener(v -> { selectedBranchId = 2; selectBranch(false); loadReport(); });
        if (findViewById(R.id.btnBack) != null) findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        loadReport();
    }

    private void bindViews() {
        tvReportDate      = findViewById(R.id.tvReportDate);
        tvCarwashRev      = findViewById(R.id.tvCarwashRev);
        tvCarpetRev       = findViewById(R.id.tvCarpetRev);
        tvTotalCollected  = findViewById(R.id.tvTotalCollected);
        tvOutstanding     = findViewById(R.id.tvOutstanding);
        tvMpesaAmt        = findViewById(R.id.tvMpesaAmt);
        tvCashAmt         = findViewById(R.id.tvCashAmt);
        tvCardAmt         = findViewById(R.id.tvCardAmt);
        barMpesa          = findViewById(R.id.barMpesa);
        barCash           = findViewById(R.id.barCash);
        barCard           = findViewById(R.id.barCard);
        pbReport          = findViewById(R.id.pbReport);
        btnBranch1        = findViewById(R.id.btnBranch1);
        btnBranch2        = findViewById(R.id.btnBranch2);
    }

    private void selectBranch(boolean first) {
        if (btnBranch1 != null) {
            btnBranch1.setBackgroundResource(first ? R.drawable.bg_red_btn : R.drawable.bg_dark_card);
            btnBranch1.setTextColor(first ? 0xFFFFFFFF : 0xFF555555);
        }
        if (btnBranch2 != null) {
            btnBranch2.setBackgroundResource(!first ? R.drawable.bg_red_btn : R.drawable.bg_dark_card);
            btnBranch2.setTextColor(!first ? 0xFFFFFFFF : 0xFF555555);
        }
    }

    private void loadReport() {
        if (pbReport != null) pbReport.setVisibility(View.VISIBLE);
        String today = DateUtil.toDateOnly();
        ApiClient.getService(session).getDailyReport(selectedBranchId, today)
                .enqueue(new Callback<ApiResponse<DailyReport>>() {
                    @Override
                    public void onResponse(Call<ApiResponse<DailyReport>> c,
                                           Response<ApiResponse<DailyReport>> r) {
                        if (pbReport != null) pbReport.setVisibility(View.GONE);
                        if (r.isSuccessful() && r.body() != null && r.body().success) {
                            bindReport(r.body().data);
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<DailyReport>> c, Throwable t) {
                        if (pbReport != null) pbReport.setVisibility(View.GONE);
                    }
                });
    }

    private void bindReport(DailyReport report) {
        if (report == null) return;
        if (report.carwash != null) {
            set(tvCarwashRev, FormatUtil.currency(report.carwash.totalRevenue));
            set(tvOutstanding, FormatUtil.currency(report.carwash.totalOutstanding));
        }
        if (report.carpet != null) {
            set(tvCarpetRev, FormatUtil.currency(report.carpet.totalRevenue));
        }
        double total = 0;
        if (report.carwash != null) total += report.carwash.totalCollected;
        if (report.carpet  != null) total += report.carpet.totalCollected;
        set(tvTotalCollected, FormatUtil.currency(total));

        // Payment breakdown bars
        if (report.paymentBreakdown != null) {
            double maxAmount = 1;
            for (DailyReport.PaymentBreakdown pb : report.paymentBreakdown)
                if (pb.total > maxAmount) maxAmount = pb.total;
            for (DailyReport.PaymentBreakdown pb : report.paymentBreakdown) {
                float frac = (float)(pb.total / maxAmount);
                switch (pb.paymentMethod != null ? pb.paymentMethod.toUpperCase() : "") {
                    case "MPESA": setBar(barMpesa, tvMpesaAmt, frac, pb.total); break;
                    case "CASH":  setBar(barCash,  tvCashAmt,  frac, pb.total); break;
                    case "CARD":  setBar(barCard,  tvCardAmt,  frac, pb.total); break;
                }
            }
        }
    }

    private void set(TextView tv, String txt) { if (tv != null) tv.setText(txt); }

    private void setBar(View bar, TextView tv, float frac, double amount) {
        if (bar != null) {
            android.view.ViewGroup.LayoutParams lp = bar.getLayoutParams();
            if (bar.getParent() instanceof FrameLayout) {
                FrameLayout parent = (FrameLayout) bar.getParent();
                parent.post(() -> {
                    lp.width = (int)(parent.getWidth() * frac);
                    bar.setLayoutParams(lp);
                });
            }
        }
        if (tv != null) tv.setText(FormatUtil.currency(amount));
    }
}
