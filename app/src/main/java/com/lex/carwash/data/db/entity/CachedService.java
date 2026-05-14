package com.lex.carwash.data.db.entity;
import androidx.room.*;

@Entity(tableName = "cached_services")
public class CachedService {
    @PrimaryKey public int id;
    @ColumnInfo(name = "name") public String name;
    @ColumnInfo(name = "service_type") public String serviceType;
    @ColumnInfo(name = "pricings_json") public String pricingsJson;
    @ColumnInfo(name = "is_active") public boolean isActive;
}
