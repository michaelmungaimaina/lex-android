package com.lex.carwash.ui.stock;

import android.graphics.Color;
import android.view.*;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.*;
import com.lex.carwash.R;
import com.lex.carwash.data.db.entity.stock.StockEquipment;
import java.util.*;

public class EquipmentAdapter extends RecyclerView.Adapter<EquipmentAdapter.VH> {
    interface OnLongPress { void onLong(StockEquipment eq); }
    private final List<StockEquipment> items = new ArrayList<>();
    private final OnLongPress longPress;
    EquipmentAdapter(OnLongPress lp) { this.longPress = lp; }
    void setItems(List<StockEquipment> list) { items.clear(); if(list!=null)items.addAll(list); notifyDataSetChanged(); }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_equipment, parent, false);
        return new VH(v);
    }
    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        StockEquipment eq = items.get(pos);
        h.tvName.setText(eq.name);
        h.tvType.setText(eq.type + (eq.serialNumber != null && !eq.serialNumber.isEmpty() ? " · SN:" + eq.serialNumber : ""));
        h.tvStatus.setText(eq.status);
        int color;
        switch (eq.status != null ? eq.status : "") {
            case "AVAILABLE":    color = Color.parseColor("#00C851"); break;
            case "ASSIGNED":     color = Color.parseColor("#FFB800"); break;
            case "MAINTENANCE":  color = Color.parseColor("#1E90FF"); break;
            default:             color = Color.parseColor("#E8001D"); break;
        }
        h.tvStatus.setTextColor(color);
        h.tvAssignedTo.setText(eq.assignedToName != null ? "Assigned to: " + eq.assignedToName : "Unassigned");
        h.tvAssignedTo.setVisibility("ASSIGNED".equals(eq.status) ? View.VISIBLE : View.GONE);
        h.itemView.setOnLongClickListener(v -> { longPress.onLong(eq); return true; });
    }
    @Override public int getItemCount() { return items.size(); }
    static class VH extends RecyclerView.ViewHolder {
        TextView tvName, tvType, tvStatus, tvAssignedTo;
        VH(View v) {
            super(v);
            tvName       = v.findViewById(R.id.tvEquipmentName);
            tvType       = v.findViewById(R.id.tvEquipmentType);
            tvStatus     = v.findViewById(R.id.tvEquipmentStatus);
            tvAssignedTo = v.findViewById(R.id.tvEquipmentAssigned);
        }
    }
}
