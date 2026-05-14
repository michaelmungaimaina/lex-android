package com.lex.carwash.data.db.entity;
import androidx.room.*;

@Entity(tableName = "cached_users")
public class CachedUser {
    @PrimaryKey public int id;
    @ColumnInfo(name = "first_name") public String firstName;
    @ColumnInfo(name = "last_name") public String lastName;
    @ColumnInfo(name = "phone") public String phone;
    @ColumnInfo(name = "role") public String role;
    @ColumnInfo(name = "branch_id") public int branchId;
    public String getFullName() { return firstName + " " + lastName; }
}
