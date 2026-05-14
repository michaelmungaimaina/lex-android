package com.lex.carwash.data.db.entity.stock;
import androidx.room.*;

@Entity(tableName = "stock_assignments")
public class StockAssignment {
    @PrimaryKey(autoGenerate = true) public int id;
    @ColumnInfo(name = "equipment_id")    public int    equipmentId;
    @ColumnInfo(name = "equipment_name")  public String equipmentName;
    @ColumnInfo(name = "attendant_id")    public int    attendantId;
    @ColumnInfo(name = "attendant_name")  public String attendantName;
    @ColumnInfo(name = "assigned_at")     public long   assignedAt;
    @ColumnInfo(name = "returned_at")     public long   returnedAt;
    @ColumnInfo(name = "status")          public String status;   // ASSIGNED, RETURNED
    @ColumnInfo(name = "branch_id")       public int    branchId;
    @ColumnInfo(name = "notes")           public String notes;
}
