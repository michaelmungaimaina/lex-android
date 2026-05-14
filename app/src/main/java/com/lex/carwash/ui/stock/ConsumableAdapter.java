package com.lex.carwash.ui.stock;

import android.graphics.Color;
import android.view.*;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.*;
import com.lex.carwash.R;
import com.lex.carwash.data.db.entity.stock.StockConsumable;
import com.lex.carwash.util.DateUtil;
import java.util.*;

public class ConsumableAdapter extends RecyclerView.Adapter<ConsumableAdapter.VH> {
    interface OnLongPress { void onLong(StockConsumable sc); }
    private final List<StockConsumable> items = new ArrayList<>();
    private final OnLongPress longPress;
    ConsumableAdapter(OnLongPress lp) { this.longPress = lp; }
    void setItems(List<StockConsumable> list) { items.clear(); if(list!=null)items.addAll(list); notifyDataSetChanged(); }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_consumable, parent, false);
        return new VH(v);
    }
    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        StockConsumable sc = items.get(pos);
        h.tvName.setText(sc.name);
        h.tvCategory.setText(sc.category + " · " + sc.unit);
        double pct = sc.openingQuantity > 0 ? (sc.currentQuantity / sc.openingQuantity) * 100 : 0;
        h.tvQty.setText(String.format("%.1f / %.1f %s (%.0f%%)", sc.currentQuantity, sc.openingQuantity, sc.unit, pct));
        h.tvStatus.setText(sc.status);
        h.tvStatus.setTextColor("OPEN".equals(sc.status) ? Color.parseColor("#00C851") : Color.parseColor("#E8001D"));
        h.tvOpened.setText("Opened: " + (sc.openedAt > 0 ? DateUtil.toDateOnly(sc.openedAt) : "—"));
        if (sc.finishedAt > 0) h.tvOpened.setText(h.tvOpened.getText() + " → " + DateUtil.toDateOnly(sc.finishedAt));
        // Usage bar width via progress
        int p = (int) Math.max(0, 100 - pct);
        h.barUsed.setLayoutParams(new android.widget.LinearLayout.LayoutParams(0,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, p));
        h.barRemaining.setLayoutParams(new android.widget.LinearLayout.LayoutParams(0,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, (int)pct));
        h.itemView.setOnLongClickListener(v -> { longPress.onLong(sc); return true; });
    }
    @Override public int getItemCount() { return items.size(); }
    static class VH extends RecyclerView.ViewHolder {
        TextView tvName, tvCategory, tvQty, tvStatus, tvOpened;
        View barUsed, barRemaining;
        VH(View v) {
            super(v);
            tvName      = v.findViewById(R.id.tvConsumableName);
            tvCategory  = v.findViewById(R.id.tvConsumableCategory);
            tvQty       = v.findViewById(R.id.tvConsumableQty);
            tvStatus    = v.findViewById(R.id.tvConsumableStatus);
            tvOpened    = v.findViewById(R.id.tvConsumableOpened);
            barUsed     = v.findViewById(R.id.barUsed);
            barRemaining= v.findViewById(R.id.barRemaining);
        }
    }
}
