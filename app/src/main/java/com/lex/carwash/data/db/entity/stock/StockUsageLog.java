package com.lex.carwash.data.db.entity.stock;
import androidx.room.*;

@Entity(tableName = "stock_usage_logs")
public class StockUsageLog {
    @PrimaryKey(autoGenerate = true) public int id;
    @ColumnInfo(name = "consumable_id")   public int    consumableId;
    @ColumnInfo(name = "consumable_name") public String consumableName;
    @ColumnInfo(name = "amount_used")     public double amountUsed;
    @ColumnInfo(name = "unit")            public String unit;
    @ColumnInfo(name = "note")            public String note;
    @ColumnInfo(name = "recorded_by")     public int    recordedBy;
    @ColumnInfo(name = "recorded_at")     public long   recordedAt;
}
