package com.lex.carwash.service;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.lex.carwash.LexApplication;
import com.lex.carwash.data.db.LexDatabase;
import com.lex.carwash.data.db.entity.*;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.ApiService;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.util.DateUtil;
import com.lex.carwash.util.NetworkUtil;
import java.util.*;
import java.util.concurrent.*;

public class SyncService extends Service {
    private static final String TAG = "LexSyncService";
    private static final long SYNC_INTERVAL_MS = 60_000L;

    private ScheduledExecutorService scheduler;
    private LexDatabase db;
    private SessionManager session;
    private Gson gson;

    @Override
    public void onCreate() {
        super.onCreate();
        db = LexDatabase.getInstance(this);
        session = LexApplication.get().getSession();
        gson = new Gson();
        scheduler = Executors.newSingleThreadScheduledExecutor();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        scheduler.scheduleWithFixedDelay(
                this::performSync, 5, SYNC_INTERVAL_MS / 1000, TimeUnit.SECONDS);
        return START_STICKY;
    }

    private void performSync() {
        if (!session.isLoggedIn() || !NetworkUtil.isConnected(this)) return;
        Log.d(TAG, "Starting sync...");
        try {
            syncTransactions();
            syncCarpetJobs();
            pullData();
        } catch (Exception e) {
            Log.e(TAG, "Sync error: " + e.getMessage());
        }
    }

    private void syncTransactions() {
        List<LocalTransaction> pending = db.transactionDao().getPending();
        if (pending.isEmpty()) return;

        SyncModels.SyncPushRequest req = new SyncModels.SyncPushRequest();
        req.transactions = new ArrayList<>();
        req.carpetJobs = new ArrayList<>();

        for (LocalTransaction lt : pending) {
            SyncModels.SyncTransaction st = new SyncModels.SyncTransaction();
            st.uuid = lt.uuid;
            st.branchId = lt.branchId;
            st.vehicleId = lt.vehicleId;
            st.vehicleRegistration = lt.vehicleRegistration;
            st.vehicleModelId = lt.vehicleModelId;
            st.supervisorId = lt.supervisorId;
            st.transactionDate = DateUtil.toISO(lt.transactionDate);
            st.totalAmount = lt.totalAmount;
            st.paymentStatus = lt.paymentStatus;
            if (lt.servicesJson != null) {
                st.services = gson.fromJson(lt.servicesJson,
                        new TypeToken<List<SyncModels.SyncService>>() {}.getType());
            }
            req.transactions.add(st);
        }

        try {
            ApiService api = ApiClient.getService(session);
            SyncModels.SyncPushResponse resp = api.pushSync(req).execute().body();
            if (resp != null && resp.success && resp.results != null) {
                for (SyncModels.SyncPushResponse.SyncResult r : resp.results.transactions) {
                    if ("SYNCED".equals(r.status) || "DUPLICATE".equals(r.status)) {
                        db.transactionDao().markSynced(r.uuid, r.id != null ? r.id : 0);
                    } else {
                        db.transactionDao().markConflict(r.uuid);
                    }
                }
                Log.d(TAG, "Synced " + req.transactions.size() + " transactions");
            }
        } catch (Exception e) {
            Log.e(TAG, "Transaction sync error: " + e.getMessage());
        }
    }

    private void syncCarpetJobs() {
        List<LocalCarpetJob> pending = db.carpetJobDao().getPending();
        if (pending.isEmpty()) return;

        SyncModels.SyncPushRequest req = new SyncModels.SyncPushRequest();
        req.transactions = new ArrayList<>();
        req.carpetJobs = new ArrayList<>();

        for (LocalCarpetJob lj : pending) {
            SyncModels.SyncCarpetJob sj = new SyncModels.SyncCarpetJob();
            sj.uuid = lj.uuid;
            sj.branchId = lj.branchId;
            sj.supervisorId = lj.supervisorId;
            sj.clientId   = lj.clientId > 0 ? lj.clientId : null;
            sj.clientName  = lj.clientName;
            sj.clientPhone = lj.clientPhone;
            sj.jobDate = DateUtil.toISO(lj.jobDate);
            sj.carpetType = lj.carpetType;
            sj.squareFootage = lj.squareFootage;
            sj.pricePerSqft = lj.pricePerSqft;
            sj.totalAmount = lj.totalAmount;
            sj.notes       = lj.notes;
            sj.commissionPerAttendant = lj.commissionPerAttendant;
            if (lj.attendantIdsJson != null) {
                sj.attendantIds = gson.fromJson(lj.attendantIdsJson,
                        new TypeToken<List<Integer>>() {}.getType());
            }
            req.carpetJobs.add(sj);
        }

        try {
            ApiService api = ApiClient.getService(session);
            SyncModels.SyncPushResponse resp = api.pushSync(req).execute().body();
            if (resp != null && resp.success && resp.results != null) {
                for (SyncModels.SyncPushResponse.SyncResult r : resp.results.carpetJobs) {
                    if ("SYNCED".equals(r.status) || "DUPLICATE".equals(r.status)) {
                        db.carpetJobDao().markSynced(r.uuid, r.id != null ? r.id : 0);
                    } else {
                        db.carpetJobDao().markConflict(r.uuid);
                    }
                }
                Log.d(TAG, "Synced " + req.carpetJobs.size() + " carpet jobs");
            }
        } catch (Exception e) {
            Log.e(TAG, "Carpet sync error: " + e.getMessage());
        }
    }

    private void pullData() {
        try {
            ApiService api = ApiClient.getService(session);
            SyncModels.SyncPullResponse resp = api.pullSync(session.getBranchId()).execute().body();
            if (resp != null && resp.success && resp.data != null) {
                Gson g = new Gson();
                // Cache services
                if (resp.data.services != null) {
                    List<CachedService> cs = new ArrayList<>();
                    for (ServiceModel s : resp.data.services) {
                        CachedService c = new CachedService();
                        c.id = s.id; c.name = s.name;
                        c.serviceType = s.serviceType; c.isActive = s.isActive;
                        c.pricingsJson = g.toJson(s.pricings);
                        cs.add(c);
                    }
                    db.cacheDao().insertServices(cs);
                }
                // Cache vehicle models
                if (resp.data.vehicleModels != null) {
                    List<CachedVehicleModel> cv = new ArrayList<>();
                    for (VehicleModelItem v : resp.data.vehicleModels) {
                        CachedVehicleModel m = new CachedVehicleModel();
                        m.id = v.id; m.name = v.name; cv.add(m);
                    }
                    db.cacheDao().insertVehicleModels(cv);
                }
                // Cache users
                if (resp.data.users != null) {
                    List<CachedUser> cu = new ArrayList<>();
                    for (UserModel u : resp.data.users) {
                        CachedUser c = new CachedUser();
                        c.id = u.id; c.firstName = u.firstName; c.lastName = u.lastName;
                        c.phone = u.phone; c.role = u.role; c.branchId = u.branchId;
                        cu.add(c);
                    }
                    db.cacheDao().insertUsers(cu);
                }
                if (resp.data.syncTimestamp != null) {
                    session.setLastSyncTimestamp(resp.data.syncTimestamp);
                }
                Log.d(TAG, "Pull sync complete");
            }
        } catch (Exception e) {
            Log.e(TAG, "Pull sync error: " + e.getMessage());
        }
    }

    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onDestroy() { super.onDestroy(); if (scheduler != null) scheduler.shutdown(); }
}
