package com.lex.carwash.ui.common;

import android.view.*;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.*;
import com.lex.carwash.R;
import com.lex.carwash.data.db.entity.CachedUser;
import java.util.*;

public class AttendantChipAdapter extends RecyclerView.Adapter<AttendantChipAdapter.VH> {

    public interface OnSelectionChanged { void onChanged(List<Integer> selectedIds); }

    private final List<CachedUser> users = new ArrayList<>();
    private final Set<Integer> selected = new LinkedHashSet<>();
    private OnSelectionChanged listener;

    public void setListener(OnSelectionChanged l) { this.listener = l; }

    public void setUsers(List<CachedUser> list) {
        users.clear();
        if (list != null) users.addAll(list);
        notifyDataSetChanged();
    }

    public List<Integer> getSelectedIds() { return new ArrayList<>(selected); }
    public int getSelectedCount() { return selected.size(); }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_attendant_chip, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        CachedUser u = users.get(position);
        String initials = "";
        if (u.firstName != null && !u.firstName.isEmpty()) initials += u.firstName.charAt(0);
        if (u.lastName != null && !u.lastName.isEmpty()) initials += u.lastName.charAt(0);
        h.tvInitials.setText(initials.toUpperCase());
        h.tvName.setText(u.getFullName());

        boolean sel = selected.contains(u.id);
        h.itemView.setBackgroundResource(sel
                ? R.drawable.bg_chip_red : R.drawable.bg_chip_outline);
        h.tvName.setTextColor(sel ? 0xFFFFFFFF : 0xFF444444);

        h.itemView.setOnClickListener(v -> {
            if (selected.contains(u.id)) selected.remove(u.id);
            else selected.add(u.id);
            notifyItemChanged(position);
            if (listener != null) listener.onChanged(getSelectedIds());
        });
    }

    @Override public int getItemCount() { return users.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvInitials, tvName;
        VH(View v) {
            super(v);
            tvInitials = v.findViewById(R.id.tvChipInitials);
            tvName     = v.findViewById(R.id.tvChipName);
        }
    }
}
