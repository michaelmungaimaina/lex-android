package com.lex.carwash.data.db.entity.stock;
import androidx.room.*;

@Entity(tableName = "stock_consumables")
public class StockConsumable {
    @PrimaryKey(autoGenerate = true) public int id;
    @ColumnInfo(name = "name")             public String name;
    @ColumnInfo(name = "category")         public String category;
    @ColumnInfo(name = "unit")             public String unit;
    @ColumnInfo(name = "opening_quantity") public double openingQuantity;
    @ColumnInfo(name = "current_quantity") public double currentQuantity;
    @ColumnInfo(name = "status")           public String status;   // OPEN, FINISHED
    @ColumnInfo(name = "opened_at")        public long   openedAt;
    @ColumnInfo(name = "finished_at")      public long   finishedAt;
    @ColumnInfo(name = "branch_id")        public int    branchId;
    @ColumnInfo(name = "added_by")         public int    addedBy;
    @ColumnInfo(name = "created_at")       public long   createdAt;
    @ColumnInfo(name = "notes")            public String notes;
}
