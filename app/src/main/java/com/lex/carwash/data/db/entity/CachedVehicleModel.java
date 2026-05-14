package com.lex.carwash.data.db.entity;
import androidx.annotation.NonNull;
import androidx.room.*;

@Entity(tableName = "cached_vehicle_models")
public class CachedVehicleModel {
    @PrimaryKey public int id;
    @ColumnInfo(name = "name") public String name;
    @NonNull
    @Override public String toString() { return name; }
}
