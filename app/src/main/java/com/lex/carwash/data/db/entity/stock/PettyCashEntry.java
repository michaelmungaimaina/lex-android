package com.lex.carwash.data.db.entity.stock;
import androidx.room.*;

@Entity(tableName = "petty_cash")
public class PettyCashEntry {
    @PrimaryKey(autoGenerate = true) public int id;
    @ColumnInfo(name = "type")         public String type;        // EXPENSE, CREDIT
    @ColumnInfo(name = "amount")       public double amount;
    @ColumnInfo(name = "description")  public String description;
    @ColumnInfo(name = "category")     public String category;
    @ColumnInfo(name = "recorded_by")  public int    recordedBy;
    @ColumnInfo(name = "recorded_at")  public long   recordedAt;
    @ColumnInfo(name = "branch_id")    public int    branchId;
    @ColumnInfo(name = "receipt_ref")  public String receiptRef;
}
