package com.lex.carwash.data.db.dao;

import androidx.room.*;
import com.lex.carwash.data.db.entity.stock.*;
import java.util.List;

@Dao
public interface StockDao {
    // ── Consumables ──────────────────────────────────────
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertConsumable(StockConsumable sc);

    @Update void updateConsumable(StockConsumable sc);
    @Delete void deleteConsumable(StockConsumable sc);

    @Query("SELECT * FROM stock_consumables ORDER BY status ASC, created_at DESC")
    List<StockConsumable> getAllConsumables();

    @Query("SELECT * FROM stock_consumables WHERE branch_id=:branchId AND status='OPEN'")
    List<StockConsumable> getOpenConsumables(int branchId);

    // ── Usage Logs ───────────────────────────────────────
    @Insert void insertUsageLog(StockUsageLog log);

    @Query("SELECT * FROM stock_usage_logs WHERE consumable_id=:id ORDER BY recorded_at DESC")
    List<StockUsageLog> getUsageLogsForConsumable(int id);

    @Query("SELECT * FROM stock_usage_logs ORDER BY recorded_at DESC LIMIT 100")
    List<StockUsageLog> getAllUsageLogs();

    // ── Equipment ────────────────────────────────────────
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertEquipment(StockEquipment eq);

    @Update void updateEquipment(StockEquipment eq);
    @Delete void deleteEquipment(StockEquipment eq);

    @Query("SELECT * FROM stock_equipment ORDER BY status ASC, created_at DESC")
    List<StockEquipment> getAllEquipment();

    @Query("SELECT * FROM stock_equipment WHERE branch_id=:branchId")
    List<StockEquipment> getEquipmentByBranch(int branchId);

    // ── Assignments ──────────────────────────────────────
    @Insert void insertAssignment(StockAssignment sa);
    @Update void updateAssignment(StockAssignment sa);

    @Query("SELECT * FROM stock_assignments ORDER BY assigned_at DESC")
    List<StockAssignment> getAllAssignments();

    @Query("SELECT * FROM stock_assignments WHERE equipment_id=:equipId AND status='ASSIGNED'")
    List<StockAssignment> getOpenAssignmentsForEquipment(int equipId);

    @Query("SELECT * FROM stock_assignments WHERE equipment_id=:equipId ORDER BY assigned_at DESC")
    List<StockAssignment> getAllAssignmentsForEquipment(int equipId);

    @Query("SELECT * FROM stock_assignments WHERE attendant_id=:attId AND status='ASSIGNED'")
    List<StockAssignment> getOpenAssignmentsForAttendant(int attId);

    // ── Petty Cash ───────────────────────────────────────
    @Insert void insertPettyCash(PettyCashEntry pe);
    @Update void updatePettyCash(PettyCashEntry pe);
    @Delete void deletePettyCash(PettyCashEntry pe);

    @Query("SELECT * FROM petty_cash ORDER BY recorded_at DESC")
    List<PettyCashEntry> getAllPettyCash();

    @Query("SELECT * FROM petty_cash WHERE branch_id=:branchId ORDER BY recorded_at DESC")
    List<PettyCashEntry> getPettyCashByBranch(int branchId);
}
