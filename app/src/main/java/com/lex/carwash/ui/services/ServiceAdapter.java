package com.lex.carwash.ui.services;

import android.view.*; import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.*;
import com.lex.carwash.R;
import com.lex.carwash.data.network.model.ServiceModel;
import java.util.*;

public class ServiceAdapter extends RecyclerView.Adapter<ServiceAdapter.VH> {
    interface Action { void on(ServiceModel s); }
    private final List<ServiceModel> items = new ArrayList<>();
    private final Action onClick, onLong;
    ServiceAdapter(Action click, Action longPress) { this.onClick=click; this.onLong=longPress; }
    void setItems(List<ServiceModel> list) { items.clear(); if(list!=null)items.addAll(list); notifyDataSetChanged(); }
    List<ServiceModel> getItems() { return new ArrayList<>(items); }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_service, p, false));
    }
    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        ServiceModel s = items.get(pos);
        h.tvName.setText(s.name);
        h.tvType.setText(s.serviceType);
        h.tvDesc.setText(s.description != null ? s.description : "");
        h.tvStatus.setText(s.isActive ? "ACTIVE" : "INACTIVE");
        h.tvStatus.setBackgroundResource(s.isActive ? R.drawable.bg_status_complete : R.drawable.bg_status_pending);
        int pCount = s.pricings != null ? s.pricings.size() : 0;
        h.tvPricingCount.setText(pCount + " pricing tiers");
        if (pCount > 0) {
            h.layoutPricing.setVisibility(View.VISIBLE);
            StringBuilder sb = new StringBuilder();
            for (int i=0; i<Math.min(3, s.pricings.size()); i++) {
                ServiceModel.Pricing p = s.pricings.get(i);
                sb.append(p.vehicleModel != null ? p.vehicleModel.name : "Model " + p.vehicleModelId)
                  .append(": KES ").append(String.format("%.0f", p.price)).append("  ");
            }
            if (s.pricings.size() > 3) sb.append("...");
            h.tvPricingPreview.setText(sb.toString().trim());
        } else {
            h.layoutPricing.setVisibility(View.GONE);
        }
        h.itemView.setOnClickListener(v -> onClick.on(s));
        h.itemView.setOnLongClickListener(v -> { onLong.on(s); return true; });
    }
    @Override public int getItemCount() { return items.size(); }
    static class VH extends RecyclerView.ViewHolder {
        TextView tvName, tvType, tvDesc, tvStatus, tvPricingCount, tvPricingPreview;
        LinearLayout layoutPricing;
        VH(View v) { super(v);
            tvName=v.findViewById(R.id.tvServiceName); tvType=v.findViewById(R.id.tvServiceType);
            tvDesc=v.findViewById(R.id.tvServiceDesc); tvStatus=v.findViewById(R.id.tvStatus);
            tvPricingCount=v.findViewById(R.id.tvPricingCount);
            tvPricingPreview=v.findViewById(R.id.tvPricingPreview);
            layoutPricing=v.findViewById(R.id.layoutPricing); }
    }
}
