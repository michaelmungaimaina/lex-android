package com.lex.carwash.ui.savings;

import android.graphics.Color;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.lex.carwash.R;
import com.lex.carwash.data.network.model.SavingsTransaction;
import com.lex.carwash.util.FormatUtil;
import java.util.*;

public class SavingsTransactionAdapter extends RecyclerView.Adapter<SavingsTransactionAdapter.VH> {

    private final List<SavingsTransaction> items = new ArrayList<>();

    public void setItems(List<SavingsTransaction> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    public List<SavingsTransaction> getItems() { return new ArrayList<>(items); }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_savings_transaction, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        SavingsTransaction txn = items.get(pos);

        // Date + time
        if (txn.recordedAt != null && txn.recordedAt.length() >= 10) {
            h.tvDate.setText(txn.recordedAt.substring(0, 10));
            h.tvTime.setText(txn.recordedAt.length() >= 16 ? txn.recordedAt.substring(11, 16) : "");
        } else {
            h.tvDate.setText("—");
            h.tvTime.setText("");
        }

        // Type badge with colour coding
        h.tvType.setText(shortType(txn.type));
        int typeBg;
        switch (txn.type != null ? txn.type : "") {
            case "DEPOSIT":    typeBg = Color.parseColor("#00C851"); break;
            case "DEDUCTION":  typeBg = Color.parseColor("#1E90FF"); break;
            case "WITHDRAWAL": typeBg = Color.parseColor("#FF8800"); break;
            case "ADJUSTMENT": typeBg = Color.parseColor("#9C27B0"); break;
            default:           typeBg = Color.parseColor("#888888"); break;
        }
        h.tvType.setBackgroundColor(typeBg);

        h.tvDescription.setText(txn.description != null ? txn.description : "—");

        // Amount: green for credits, red for withdrawals
        boolean isCredit = txn.isCredit();
        String prefix = isCredit ? "+" : "−";
        h.tvAmount.setText(prefix + FormatUtil.currency(txn.amount));
        h.tvAmount.setTextColor(isCredit
                ? Color.parseColor("#00C851")
                : Color.parseColor("#E8001D"));

        // Running balance
        h.tvBalance.setText(FormatUtil.currency(txn.balanceAfter));

        // Alternate row background for readability
        if (pos % 2 == 0) {
            h.itemView.setBackgroundColor(Color.parseColor("#08000000"));
        } else {
            h.itemView.setBackgroundColor(Color.TRANSPARENT);
        }
    }

    private String shortType(String type) {
        if (type == null) return "—";
        switch (type) {
            case "DEDUCTION":  return "AUTO";
            case "DEPOSIT":    return "DEP";
            case "WITHDRAWAL": return "WITH";
            case "ADJUSTMENT": return "ADJ";
            default: return type.substring(0, Math.min(4, type.length()));
        }
    }

    @Override public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvDate, tvTime, tvType, tvDescription, tvAmount, tvBalance;
        VH(View v) {
            super(v);
            tvDate        = v.findViewById(R.id.tvDate);
            tvTime        = v.findViewById(R.id.tvTime);
            tvType        = v.findViewById(R.id.tvType);
            tvDescription = v.findViewById(R.id.tvDescription);
            tvAmount      = v.findViewById(R.id.tvAmount);
            tvBalance     = v.findViewById(R.id.tvBalance);
        }
    }
}
