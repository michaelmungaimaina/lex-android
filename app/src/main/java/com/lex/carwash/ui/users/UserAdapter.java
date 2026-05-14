package com.lex.carwash.ui.users;

import android.view.*; import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.*;
import com.lex.carwash.R;
import com.lex.carwash.data.network.model.UserModel;
import java.util.*;

public class UserAdapter extends RecyclerView.Adapter<UserAdapter.VH> {
    interface Action { void on(UserModel u); }
    private final List<UserModel> users = new ArrayList<>();
    private final Action onClick, onLong;
    UserAdapter(Action click, Action longPress) { this.onClick = click; this.onLong = longPress; }
    void setUsers(List<UserModel> list) { users.clear(); if(list!=null)users.addAll(list); notifyDataSetChanged(); }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_user, p, false));
    }
    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        UserModel u = users.get(pos);
        String initials = "";
        if (u.firstName!=null&&!u.firstName.isEmpty()) initials += u.firstName.charAt(0);
        if (u.lastName!=null&&!u.lastName.isEmpty()) initials += u.lastName.charAt(0);
        h.tvInitials.setText(initials.toUpperCase());
        h.tvFullName.setText(u.getFullName());
        h.tvPhone.setText(u.phone != null ? u.phone : "—");
        h.tvRole.setText(u.role != null ? u.role : "—");
        h.tvStatus.setText("Active");
        // Color role badge
        int color = 0xFFE8001D;
        if ("DIRECTOR".equals(u.role)) color = 0xFF8B0015;
        else if ("OPS_MANAGER".equals(u.role)) color = 0xFFC0001A;
        else if ("SUPERVISOR".equals(u.role)) color = 0xFF1E90FF;
        else if ("ATTENDANT".equals(u.role)) color = 0xFF00C851;
        h.tvRole.setBackgroundColor(color);
        h.itemView.setOnClickListener(v -> onClick.on(u));
        h.itemView.setOnLongClickListener(v -> { onLong.on(u); return true; });
    }
    @Override public int getItemCount() { return users.size(); }
    static class VH extends RecyclerView.ViewHolder {
        TextView tvInitials, tvFullName, tvPhone, tvRole, tvStatus;
        VH(View v) { super(v);
            tvInitials = v.findViewById(R.id.tvInitials); tvFullName = v.findViewById(R.id.tvFullName);
            tvPhone = v.findViewById(R.id.tvPhone); tvRole = v.findViewById(R.id.tvRole);
            tvStatus = v.findViewById(R.id.tvStatus); }
    }
}
