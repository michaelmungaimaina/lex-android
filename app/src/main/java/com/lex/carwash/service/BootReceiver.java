package com.lex.carwash.service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.lex.carwash.LexApplication;
import com.lex.carwash.data.prefs.SessionManager;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            SessionManager session = new SessionManager(context);
            if (session.isLoggedIn()) {
                LexApplication app = (LexApplication) context.getApplicationContext();
                app.startSyncService();
            }
        }
    }
}
