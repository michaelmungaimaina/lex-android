package com.lex.carwash.data.db.dao;
import androidx.room.*;
import com.lex.carwash.data.db.entity.*;
import java.util.List;

@Dao
public interface CacheDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertServices(List<CachedService> services);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertVehicleModels(List<CachedVehicleModel> models);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertUsers(List<CachedUser> users);

    @Query("SELECT * FROM cached_services WHERE is_active=1 AND service_type=:type")
    List<CachedService> getServices(String type);

    @Query("SELECT * FROM cached_services WHERE is_active=1")
    List<CachedService> getAllServices();

    @Query("SELECT name FROM cached_services WHERE id=:id")
    String getServiceName(int id);

    @Query("SELECT * FROM cached_vehicle_models")
    List<CachedVehicleModel> getVehicleModels();

    @Query("SELECT * FROM cached_users WHERE branch_id=:branchId AND role='ATTENDANT'")
    List<CachedUser> getAttendants(int branchId);

    @Query("SELECT * FROM cached_users WHERE branch_id=:branchId")
    List<CachedUser> getUsersByBranch(int branchId);
}
