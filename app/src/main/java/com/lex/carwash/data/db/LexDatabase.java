package com.lex.carwash.data.db;

import android.content.Context;
import androidx.room.*;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.lex.carwash.data.db.dao.*;
import com.lex.carwash.data.db.entity.*;
import com.lex.carwash.data.db.entity.stock.*;

@Database(
    entities = {
        LocalTransaction.class,
        LocalCarpetJob.class,
        CachedService.class,
        CachedVehicleModel.class,
        CachedUser.class,
        StockConsumable.class,
        StockEquipment.class,
        StockAssignment.class,
        StockUsageLog.class,
        PettyCashEntry.class,
            OfflinePayment.class
    },
    version = 3,
    exportSchema = false
)
public abstract class LexDatabase extends RoomDatabase {
    private static volatile LexDatabase INSTANCE;

    public abstract TransactionDao transactionDao();
    public abstract CarpetJobDao   carpetJobDao();
    public abstract CacheDao       cacheDao();
    public abstract StockDao       stockDao();
    public abstract PaymentDao     paymentDao();

    public static LexDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (LexDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            LexDatabase.class,
                            "lex_local.db"
                    )//.addMigrations(MIGRATION_2_3)
                            .fallbackToDestructiveMigration().build();
                }
            }
        }
        return INSTANCE;
    }

    // Migration from version 2 to 3
    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            // 1. Create a temporary table
            database.execSQL(
                    "CREATE TABLE offline_payments_temp (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "transaction_id INTEGER NOT NULL, " +
                            "transaction_uuid TEXT, " +
                            "server_id INTEGER NOT NULL, " +
                            "amount REAL NOT NULL, " +
                            "payment_method TEXT, " +
                            "payment_date INTEGER, " +  // Allow NULL temporarily
                            "synced INTEGER NOT NULL DEFAULT 0" +
                            ")"
            );

            // Add any missing columns to existing tables if needed
            try {
                database.execSQL("ALTER TABLE local_transactions ADD COLUMN server_id INTEGER DEFAULT 0");
            } catch (Exception e) {
                // Column might already exist
            }
        }
    };
}
