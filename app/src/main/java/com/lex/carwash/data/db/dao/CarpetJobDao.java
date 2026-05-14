package com.lex.carwash.data.db.dao;
import androidx.lifecycle.LiveData;
import androidx.room.*;
import com.lex.carwash.data.db.entity.LocalCarpetJob;
import java.util.List;

@Dao
public interface CarpetJobDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) long insert(LocalCarpetJob job);
    @Update void update(LocalCarpetJob job);

    @Query("SELECT * FROM local_carpet_jobs ORDER BY created_at DESC")
    LiveData<List<LocalCarpetJob>> getAllLive();

    @Query("SELECT * FROM local_carpet_jobs WHERE sync_status='PENDING'")
    List<LocalCarpetJob> getPending();

    @Query("SELECT * FROM local_carpet_jobs WHERE id = :id")
    LocalCarpetJob getById(int id);

    @Query("UPDATE local_carpet_jobs SET sync_status='SYNCED', server_id=:serverId WHERE uuid=:uuid")
    void markSynced(String uuid, int serverId);

    @Query("UPDATE local_carpet_jobs SET sync_status='CONFLICT' WHERE uuid=:uuid")
    void markConflict(String uuid);

    @Query("SELECT COUNT(*) FROM local_carpet_jobs WHERE sync_status='PENDING'")
    int getPendingCount();
}
