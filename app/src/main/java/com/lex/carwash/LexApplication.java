package com.lex.carwash;
import android.app.Application;
import android.content.Intent;
import com.lex.carwash.data.db.LexDatabase;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.service.SyncService;

public class LexApplication extends Application {
    private static LexApplication instance;
    private SessionManager sessionManager;
    private LexDatabase database;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        sessionManager = new SessionManager(this);
        database = LexDatabase.getInstance(this);
        if (sessionManager.isLoggedIn()) {
            startSyncService();
        }
    }

    public static LexApplication get() { return instance; }
    public SessionManager getSession() { return sessionManager; }
    public LexDatabase getDatabase() { return database; }

    public void startSyncService() {
        Intent intent = new Intent(this, SyncService.class);
        startService(intent);
    }
    public void stopSyncService() {
        stopService(new Intent(this, SyncService.class));
    }
}
