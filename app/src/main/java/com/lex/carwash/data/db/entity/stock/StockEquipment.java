package com.lex.carwash.data.db.entity.stock;
import androidx.room.*;

@Entity(tableName = "stock_equipment")
public class StockEquipment {
    @PrimaryKey(autoGenerate = true) public int id;
    @ColumnInfo(name = "name")              public String name;
    @ColumnInfo(name = "type")              public String type;
    @ColumnInfo(name = "serial_number")     public String serialNumber;
    @ColumnInfo(name = "status")            public String status;   // AVAILABLE, ASSIGNED, MAINTENANCE, OUT_OF_SERVICE
    @ColumnInfo(name = "assigned_to_id")    public int    assignedToId;
    @ColumnInfo(name = "assigned_to_name")  public String assignedToName;
    @ColumnInfo(name = "assigned_at")       public long   assignedAt;
    @ColumnInfo(name = "branch_id")         public int    branchId;
    @ColumnInfo(name = "created_at")        public long   createdAt;
    @ColumnInfo(name = "notes")             public String notes;
}
