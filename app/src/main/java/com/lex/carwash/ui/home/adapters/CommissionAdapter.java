package com.lex.carwash.ui.home.adapters;

import android.graphics.Color;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.*;
import com.lex.carwash.R;
import com.lex.carwash.util.FormatUtil;
import java.util.*;

public class CommissionAdapter extends RecyclerView.Adapter<CommissionAdapter.VH> {

    public static class AttendantCommission {
        public int    userId;
        public String name;
        public double carwashSales;
        public double carpetSales;
        public double totalSales;
        public double carwashYesterday;
        public double carpetYesterday;
        public double totalYesterday;
        public double carwashVs;   // % change vs yesterday (negative = decrease)
        public double carpetVs;
        public double totalVs;
        public boolean isCurrentUser = false;
    }

    private final List<AttendantCommission> items = new ArrayList<>();
    private final boolean singleUserMode;

    public CommissionAdapter(boolean singleUserMode) {
        this.singleUserMode = singleUserMode;
    }

    public void setItems(List<AttendantCommission> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    public List<AttendantCommission> getItems() { return new ArrayList<>(items); }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_commission_attendant, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        AttendantCommission ac = items.get(pos);
        h.tvName.setText(ac.name.toUpperCase());

        // Carwash Sales KPI
        h.tvCarwashSales.setText(String.format("%,.0f", ac.carwashSales));
        h.tvCarwashYesterday.setText(String.format("%,.0f", ac.carwashYesterday));
        bindVs(h.tvCarwashVsPercent, ac.carwashVs);

        // Carpet Sales KPI
        h.tvCarpetSales.setText(String.format("%,.0f", ac.carpetSales));
        h.tvCarpetYesterday.setText(String.format("%,.0f", ac.carpetYesterday));
        bindVs(h.tvCarpetVsPercent, ac.carpetVs);

        // Total Sales KPI
        h.tvTotalSales.setText(String.format("%,.0f", ac.totalSales));
        h.tvTotalYesterday.setText(String.format("%,.0f", ac.totalYesterday));
        bindVs(h.tvTotalVsPercent, ac.totalVs);

        h.btnStats.setOnClickListener(v -> {
            // Navigate to attendant detail stats
        });
    }

    private void bindVs(TextView tv, double pct) {
        tv.setText(String.format("%.1f%%", Math.abs(pct)));
        tv.setTextColor(pct >= 0 ? Color.parseColor("#00C851") : Color.parseColor("#E8001D"));
    }

    @Override public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvName, tvCarwashSales, tvCarwashYesterday, tvCarwashVsPercent,
                 tvCarpetSales, tvCarpetYesterday, tvCarpetVsPercent,
                 tvTotalSales, tvTotalYesterday, tvTotalVsPercent;
        Button btnStats;
        VH(View v) {
            super(v);
            tvName = v.findViewById(R.id.tvAttendantName);
            tvCarwashSales = v.findViewById(R.id.tvCarwashSales);
            tvCarwashYesterday = v.findViewById(R.id.tvCarwashYesterday);
            tvCarwashVsPercent = v.findViewById(R.id.tvCarwashVsPercent);
            tvCarpetSales = v.findViewById(R.id.tvCarpetSales);
            tvCarpetYesterday = v.findViewById(R.id.tvCarpetYesterday);
            tvCarpetVsPercent = v.findViewById(R.id.tvCarpetVsPercent);
            tvTotalSales = v.findViewById(R.id.tvTotalSales);
            tvTotalYesterday = v.findViewById(R.id.tvTotalYesterday);
            tvTotalVsPercent = v.findViewById(R.id.tvTotalVsPercent);
            btnStats = v.findViewById(R.id.btnStats);
        }
    }
}
