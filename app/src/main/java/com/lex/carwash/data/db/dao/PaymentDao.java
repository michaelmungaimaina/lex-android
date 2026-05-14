package com.lex.carwash.data.db.dao;

import androidx.room.*;
import com.lex.carwash.data.db.entity.OfflinePayment;
import java.util.List;

@Dao
public interface PaymentDao {
    @Insert
    void insertOfflinePayment(OfflinePayment payment);

    @Query("SELECT * FROM offline_payments WHERE synced = 0")
    List<OfflinePayment> getPendingPayments();

    @Update
    void updatePayment(OfflinePayment payment);

    @Query("DELETE FROM offline_payments WHERE id = :id")
    void deletePayment(int id);
}
