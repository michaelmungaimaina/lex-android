package com.lex.carwash.data.db.dao;
import androidx.lifecycle.LiveData;
import androidx.room.*;
import com.lex.carwash.data.db.entity.LocalTransaction;
import java.util.List;

@Dao
public interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) long insert(LocalTransaction t);
    @Update void update(LocalTransaction t);
    @Delete void delete(LocalTransaction t);

    @Query("SELECT * FROM local_transactions ORDER BY created_at DESC")
    LiveData<List<LocalTransaction>> getAllLive();

    @Query("SELECT * FROM local_transactions ORDER BY created_at DESC LIMIT :limit")
    List<LocalTransaction> getAll(int limit);

    @Query("SELECT * FROM local_transactions WHERE sync_status = 'PENDING' ORDER BY created_at ASC")
    List<LocalTransaction> getPending();

    @Query("SELECT * FROM local_transactions WHERE id = :id")
    LocalTransaction getById(int id);

    @Query("SELECT * FROM local_transactions WHERE uuid = :uuid LIMIT 1")
    LocalTransaction getByUuid(String uuid);

    @Query("UPDATE local_transactions SET sync_status='SYNCED', server_id=:serverId WHERE uuid=:uuid")
    void markSynced(String uuid, int serverId);

    @Query("UPDATE local_transactions SET sync_status='CONFLICT' WHERE uuid=:uuid")
    void markConflict(String uuid);

    @Query("UPDATE local_transactions SET amount_paid=:paid, payment_status=:status WHERE id=:id")
    void updatePayment(int id, double paid, String status);

    @Query("SELECT COUNT(*) FROM local_transactions WHERE sync_status='PENDING'")
    int getPendingCount();

    @Query("SELECT SUM(total_amount) FROM local_transactions WHERE date(transaction_date/1000,'unixepoch') = date('now')")
    double getTodayTotal();

    @Query("DELETE FROM local_transactions WHERE id = :id")
    void deleteById(int id);

    // Add this method to get local transaction by server ID
    @Query("SELECT * FROM local_transactions WHERE server_id = :serverId")
    LocalTransaction getByServerId(int serverId);

    // Update by server_id directly
    @Query("UPDATE local_transactions SET amount_paid=:paid, payment_status=:status WHERE server_id = :serverId")
    void updatePaymentByServerId(int serverId, double paid, String status);

    // Update by UUID
    @Query("UPDATE local_transactions SET amount_paid=:paid, payment_status=:status WHERE uuid = :uuid")
    void updatePaymentByUuid(String uuid, double paid, String status);

    @Query("UPDATE local_transactions SET amount_paid = amount_paid + :additionalAmount, payment_status = :status WHERE id = :id")
    void addPayment(int id, double additionalAmount, String status);

    @Query("UPDATE local_transactions SET amount_paid = :paid, payment_status = :status, sync_status = 'PENDING' WHERE id = :id")
    void updatePaymentOffline(int id, double paid, String status);

    @Query("SELECT * FROM local_transactions WHERE payment_status != 'PAID' AND sync_status = 'SYNCED'")
    List<LocalTransaction> getSyncedButUnpaid();

}