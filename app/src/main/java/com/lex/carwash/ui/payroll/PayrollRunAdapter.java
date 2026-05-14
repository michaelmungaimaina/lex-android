package com.lex.carwash.ui.payroll;

import android.graphics.Color;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.*;
import com.lex.carwash.R;
import com.lex.carwash.data.network.model.PayrollPeriod;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.util.FormatUtil;
import java.util.*;

public class PayrollRunAdapter extends RecyclerView.Adapter<PayrollRunAdapter.VH> {
    interface Action { void on(PayrollPeriod run); }
    private final List<PayrollPeriod> items = new ArrayList<>();
    private final SessionManager session;
    private final Action onApprove, onPay, onExport;

    PayrollRunAdapter(SessionManager s, Action approve, Action pay, Action export) {
        this.session = s; this.onApprove = approve; this.onPay = pay; this.onExport = export;
    }

    void setItems(List<PayrollPeriod> list) {
        items.clear(); if (list != null) items.addAll(list); notifyDataSetChanged();
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_payroll_run, p, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        PayrollPeriod r = items.get(pos);
        h.tvPeriod.setText(r.periodStart + "  →  " + r.periodEnd);
        h.tvBranch.setText(r.branchId == 1 ? "Lower Kabete" : "Kamuti-ini");
        h.tvStatus.setText(r.status);
        int statusColor;
        switch (r.status != null ? r.status : "") {
            case "PAID":     statusColor = Color.parseColor("#00C851"); break;
            case "APPROVED": statusColor = Color.parseColor("#1E90FF"); break;
            default:         statusColor = Color.parseColor("#E8001D"); break;
        }
        h.tvStatus.setBackgroundColor(statusColor);
        h.tvCommissions.setText(FormatUtil.currency(r.totalCommissions));
        h.tvDeductions.setText(FormatUtil.currency(r.totalDeductions));
        h.tvNetPay.setText(FormatUtil.currency(r.totalNetPay));

        boolean canApprove = "DRAFT".equals(r.status) && session.canAuthorizeDiscount();
        boolean canPay     = "APPROVED".equals(r.status) && session.canAuthorizeDiscount();
        h.btnApprove.setEnabled(canApprove);
        h.btnApprove.setAlpha(canApprove ? 1f : 0.4f);
        h.btnPay.setEnabled(canPay);
        h.btnPay.setAlpha(canPay ? 1f : 0.4f);
        h.btnApprove.setOnClickListener(v -> onApprove.on(r));
        h.btnPay.setOnClickListener(v     -> onPay.on(r));
        h.btnExport.setOnClickListener(v  -> onExport.on(r));
    }

    @Override public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvPeriod, tvBranch, tvStatus, tvCommissions, tvDeductions, tvNetPay;
        Button btnApprove, btnPay, btnExport;
        VH(View v) { super(v);
            tvPeriod = v.findViewById(R.id.tvPeriod); tvBranch = v.findViewById(R.id.tvBranch);
            tvStatus = v.findViewById(R.id.tvStatus); tvCommissions = v.findViewById(R.id.tvCommissions);
            tvDeductions = v.findViewById(R.id.tvDeductions); tvNetPay = v.findViewById(R.id.tvNetPay);
            btnApprove = v.findViewById(R.id.btnApprove); btnPay = v.findViewById(R.id.btnPay);
            btnExport = v.findViewById(R.id.btnExport); }
    }
}
