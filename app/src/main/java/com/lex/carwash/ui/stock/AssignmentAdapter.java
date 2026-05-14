package com.lex.carwash.ui.stock;

import android.graphics.Color;
import android.view.*;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.*;
import com.lex.carwash.R;
import com.lex.carwash.data.db.entity.stock.StockAssignment;
import com.lex.carwash.util.DateUtil;
import java.util.*;

public class AssignmentAdapter extends RecyclerView.Adapter<AssignmentAdapter.VH> {
    private final List<StockAssignment> items = new ArrayList<>();
    void setItems(List<StockAssignment> list) { items.clear(); if(list!=null)items.addAll(list); notifyDataSetChanged(); }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_assignment, parent, false);
        return new VH(v);
    }
    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        StockAssignment sa = items.get(pos);
        h.tvItem.setText(sa.equipmentName);
        h.tvAttendant.setText("→ " + sa.attendantName);
        h.tvAssigned.setText("Out: " + DateUtil.toDisplay(sa.assignedAt));
        h.tvReturned.setText("RETURNED".equals(sa.status) && sa.returnedAt > 0
                ? "In: " + DateUtil.toDisplay(sa.returnedAt) : "NOT YET RETURNED");
        h.tvReturned.setTextColor("RETURNED".equals(sa.status) ? Color.parseColor("#00C851") : Color.parseColor("#E8001D"));
        h.tvStatus.setText(sa.status);
        h.tvStatus.setTextColor("RETURNED".equals(sa.status) ? Color.parseColor("#00C851") : Color.parseColor("#FFB800"));
    }
    @Override public int getItemCount() { return items.size(); }
    static class VH extends RecyclerView.ViewHolder {
        TextView tvItem, tvAttendant, tvAssigned, tvReturned, tvStatus;
        VH(View v) {
            super(v);
            tvItem      = v.findViewById(R.id.tvAssignmentItem);
            tvAttendant = v.findViewById(R.id.tvAssignmentAttendant);
            tvAssigned  = v.findViewById(R.id.tvAssignedAt);
            tvReturned  = v.findViewById(R.id.tvReturnedAt);
            tvStatus    = v.findViewById(R.id.tvAssignmentStatus);
        }
    }
}
