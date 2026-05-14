package com.lex.carwash.ui.supervisor;

import android.graphics.Color;
import android.view.*;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.*;
import com.lex.carwash.R;
import com.lex.carwash.data.db.entity.LocalTransaction;
import com.lex.carwash.data.network.model.VehicleTransaction;
import com.lex.carwash.util.DateUtil;
import com.lex.carwash.util.FormatUtil;
import java.util.*;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.VH> {

    public interface OnItemClickListener { void onItemClick(int localId, Integer serverId); }
    public interface OnItemLongListener  { void onItemLongClick(int localId, Integer serverId, VehicleTransaction serverTxn, Row row); }

    private final List<Row> rows = new ArrayList<>();
    private OnItemClickListener clickListener;
    private OnItemLongListener  longListener;

    public void setClickListener(OnItemClickListener l) { this.clickListener = l; }
    public void setLongListener(OnItemLongListener l)   { this.longListener  = l; }

    // ── Row wrapper ──────────────────────────────────────────────────────────
    public static class Row {
        public LocalTransaction   local;
        public VehicleTransaction server;
        public Row(LocalTransaction l)   { this.local  = l; }
        public Row(VehicleTransaction s) { this.server = s; }

        public String  getReg()      { return local != null ? local.vehicleRegistration : (server != null && server.vehicle != null ? server.vehicle.registrationNumber : "—"); }
        public String  getModel()    { return local != null ? local.vehicleModelName    : (server != null && server.vehicle != null && server.vehicle.vehicleModel != null ? server.vehicle.vehicleModel.name : "—"); }
        public double  getTotal()    { return local != null ? local.totalAmount  : (server != null ? server.totalAmount  : 0); }
        public double  getPaid()     { return local != null ? local.amountPaid   : (server != null ? server.amountPaid   : 0); }
        public double  getBalance()  { return getTotal() - getPaid(); }
        public String  getStatus()   { return local != null ? (local.syncStatus.equals("PENDING") ? "SYNCING" : local.paymentStatus) : (server != null ? server.paymentStatus : "PENDING"); }
        public Integer getServerId() { return local != null ? local.serverId : (server != null ? server.id : null); }
        public int     getLocalId()  { return local != null ? local.id : -1; }
        public boolean isOffline()   { return server == null; }
    }

    // ── Data ─────────────────────────────────────────────────────────────────
    public void submitLocal(List<LocalTransaction> list) {
        rows.clear();
        if (list != null) for (LocalTransaction lt : list) rows.add(new Row(lt));
        notifyDataSetChanged();
    }

    public void submitServer(List<VehicleTransaction> list) {
        rows.clear();
        if (list != null) for (VehicleTransaction vt : list) rows.add(new Row(vt));
        notifyDataSetChanged();
    }

    public double getTotalAmount() { return rows.stream().mapToDouble(Row::getTotal).sum(); }
    public double getTotalPaid()   { return rows.stream().mapToDouble(Row::getPaid).sum(); }

    // ── ViewHolder ────────────────────────────────────────────────────────────
    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_transaction, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        Row row = rows.get(pos);

        // Time
        if (row.local != null) {
            h.tvTime.setText(DateUtil.toTimeOnly(row.local.transactionDate));
            if (h.tvSyncDot != null) h.tvSyncDot.setVisibility("PENDING".equals(row.local.syncStatus) ? View.VISIBLE : View.GONE);
        } else if (row.server != null) {
            String d = row.server.transactionDate;
            h.tvTime.setText(d != null && d.length() >= 16 ? d.substring(11, 16) : "—");
            if (h.tvSyncDot != null) h.tvSyncDot.setVisibility(View.GONE);
        }

        h.tvReg.setText(row.getReg());
        h.tvModel.setText(row.getModel());
        h.tvAmount.setText(String.format("%,.0f", row.getTotal()));

        // Services + payment mode
        if (row.server != null && row.server.serviceLines != null) {
            StringBuilder svc = new StringBuilder();
            for (VehicleTransaction.ServiceLine sl : row.server.serviceLines) {
                if (svc.length() > 0) svc.append(" · ");
                svc.append(sl.service != null ? sl.service.name : "");
            }
            h.tvService.setText(svc.length() > 0 ? svc : "—");
        } else {
            h.tvService.setText(row.local != null ? "(offline)" : "—");
        }

        h.tvMode.setText("—");
        setStatus(h.tvStatus, row.getStatus());
        showBalance(h.tvBalance, row.getTotal(), row.getPaid());

        // Attendant strip
        if (row.server != null && row.server.serviceLines != null) {
            StringBuilder atts = new StringBuilder();
            for (VehicleTransaction.ServiceLine sl : row.server.serviceLines) {
                if (sl.attendants != null) {
                    for (VehicleTransaction.AttendantData a : sl.attendants) {
                        if (a.attendant != null) {
                            if (atts.length() > 0) atts.append(", ");
                            atts.append(a.attendant.firstName);
                        }
                    }
                }
            }
            if (atts.length() > 0 && h.tvAttendantStrip != null) {
                h.tvAttendantStrip.setText("👤 " + atts);
                h.tvAttendantStrip.setVisibility(View.VISIBLE);
            } else if (h.tvAttendantStrip != null) {
                h.tvAttendantStrip.setVisibility(View.GONE);
            }
        } else if (h.tvAttendantStrip != null) {
            h.tvAttendantStrip.setVisibility(View.GONE);
        }

        // Clicks
        h.itemView.setOnClickListener(v -> { if (clickListener != null) clickListener.onItemClick(row.getLocalId(), row.getServerId()); });
        h.itemView.setOnLongClickListener(v -> { if (longListener != null) longListener.onItemLongClick(row.getLocalId(), row.getServerId(), row.server, row); return true; });
    }

    // ── Balance strip ─────────────────────────────────────────────────────────
    private void showBalance(TextView tv, double total, double paid) {
        if (tv == null || total <= 0) { if (tv != null) tv.setVisibility(View.GONE); return; }
        double diff = paid - total;
        if (Math.abs(diff) < 0.5) {
            tv.setVisibility(View.GONE);
        } else if (diff < 0) {
            tv.setText("  ▲ BALANCE DUE: " + FormatUtil.currency(Math.abs(diff)));
            tv.setBackgroundColor(Color.parseColor("#FFEEEE"));
            tv.setTextColor(Color.parseColor("#C0001A"));
            tv.setVisibility(View.VISIBLE);
            } else {
                tv.setText("  ⟳ CREDIT: " + FormatUtil.currency(diff));
                tv.setBackgroundColor(Color.parseColor("#E8FFE8"));
                tv.setTextColor(Color.parseColor("#00A040"));
                tv.setVisibility(View.VISIBLE);
            }
    }

    private void setStatus(TextView tv, String status) {
        if (tv == null) return;
        if (status == null) status = "PENDING";
        tv.setText(status);
        switch (status.toUpperCase()) {
            case "PAID": case "COMPLETE":
                tv.setBackgroundResource(R.drawable.bg_status_complete); tv.setTextColor(Color.WHITE); break;
            case "PARTIAL":
                tv.setBackgroundResource(R.drawable.bg_status_manual); tv.setTextColor(Color.parseColor("#333333")); break;
            case "SYNCING":
                tv.setBackgroundColor(Color.parseColor("#FF8800")); tv.setTextColor(Color.WHITE); break;
            default:
                tv.setBackgroundResource(R.drawable.bg_status_pending); tv.setTextColor(Color.WHITE); break;
        }
    }

    @Override public int getItemCount() { return rows.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvTime, tvSyncDot, tvReg, tvModel, tvService, tvAmount, tvMode, tvStatus, tvBalance, tvAttendantStrip;
        VH(View v) {
            super(v);
            tvTime          = v.findViewById(R.id.tvTime);
            tvSyncDot       = v.findViewById(R.id.tvSyncDot);
            tvReg           = v.findViewById(R.id.tvReg);
            tvModel         = v.findViewById(R.id.tvModel);
            tvService       = v.findViewById(R.id.tvService);
            tvAmount        = v.findViewById(R.id.tvAmount);
            tvMode          = v.findViewById(R.id.tvMode);
            tvStatus        = v.findViewById(R.id.tvStatus);
            tvBalance       = v.findViewById(R.id.tvBalance);
            tvAttendantStrip= v.findViewById(R.id.tvAttendantStrip);
        }
    }
}
