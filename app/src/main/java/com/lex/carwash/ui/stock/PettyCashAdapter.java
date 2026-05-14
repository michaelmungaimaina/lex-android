package com.lex.carwash.ui.stock;

import android.graphics.Color;
import android.view.*;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.*;
import com.lex.carwash.R;
import com.lex.carwash.data.db.entity.stock.PettyCashEntry;
import com.lex.carwash.util.DateUtil;
import com.lex.carwash.util.FormatUtil;
import java.util.*;

public class PettyCashAdapter extends RecyclerView.Adapter<PettyCashAdapter.VH> {
    private final List<PettyCashEntry> items = new ArrayList<>();
    public void setItems(List<PettyCashEntry> list) { items.clear(); if(list!=null)items.addAll(list); notifyDataSetChanged(); }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_petty_cash, parent, false);
        return new VH(v);
    }
    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        PettyCashEntry pe = items.get(pos);
        boolean isExpense = "EXPENSE".equals(pe.type);
        h.tvDesc.setText(pe.description);
        h.tvCategory.setText(pe.category);
        h.tvDate.setText(DateUtil.toDisplay(pe.recordedAt));
        h.tvAmount.setText((isExpense ? "- " : "+ ") + FormatUtil.currency(pe.amount));
        h.tvAmount.setTextColor(isExpense ? Color.parseColor("#E8001D") : Color.parseColor("#00C851"));
        h.tvType.setText(pe.type);
        h.tvType.setTextColor(isExpense ? Color.parseColor("#E8001D") : Color.parseColor("#00C851"));
    }
    @Override public int getItemCount() { return items.size(); }
    static class VH extends RecyclerView.ViewHolder {
        TextView tvDesc, tvCategory, tvDate, tvAmount, tvType;
        VH(View v) {
            super(v);
            tvDesc     = v.findViewById(R.id.tvPettyDesc);
            tvCategory = v.findViewById(R.id.tvPettyCategory);
            tvDate     = v.findViewById(R.id.tvPettyDate);
            tvAmount   = v.findViewById(R.id.tvPettyAmount);
            tvType     = v.findViewById(R.id.tvPettyType);
        }
    }
}
