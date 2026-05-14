package com.lex.carwash.ui.auth;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.ui.attendant.AttendantDashboardActivity;
import com.lex.carwash.ui.supervisor.HomeActivity;

public class SplashActivity extends AppCompatActivity {

    private static final int SPLASH_DURATION = 2800;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        TextView tvLex      = findViewById(R.id.tvLex);
        TextView tvSub1     = findViewById(R.id.tvSub1);
        TextView tvSub2     = findViewById(R.id.tvSub2);
        TextView tvTagline  = findViewById(R.id.tvTagline);
        TextView tvWelcome  = findViewById(R.id.tvWelcome);
        ProgressBar pb      = findViewById(R.id.progressBar);

        // Staggered fade-in animations
        animateFadeIn(tvLex,     0,    300);
        animateFadeIn(tvSub1,    200,  400);
        animateFadeIn(tvSub2,    350,  400);
        animateFadeIn(tvTagline, 600,  500);
        animateFadeIn(tvWelcome, 900,  500);

        // Progress bar animation
        ObjectAnimator progressAnim = ObjectAnimator.ofInt(pb, "progress", 0, 100);
        progressAnim.setDuration(SPLASH_DURATION - 400);
        progressAnim.setStartDelay(300);
        progressAnim.start();

        new Handler(Looper.getMainLooper()).postDelayed(this::navigate, SPLASH_DURATION);
    }

    private void animateFadeIn(View view, long delay, long duration) {
        view.setAlpha(0f);
        view.setTranslationY(20f);
        ObjectAnimator alpha = ObjectAnimator.ofFloat(view, "alpha", 0f, 1f);
        ObjectAnimator transY = ObjectAnimator.ofFloat(view, "translationY", 20f, 0f);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(alpha, transY);
        set.setDuration(duration);
        set.setStartDelay(delay);
        set.start();
    }

    private void navigate() {
        SessionManager session = LexApplication.get().getSession();
        Intent intent;
        if (!session.isLoggedIn()) {
            intent = new Intent(this, LoginActivity.class);
        } else if (session.isAttendant()) {
            intent = new Intent(this, AttendantDashboardActivity.class);
        } else {
            intent = new Intent(this, HomeActivity.class);
        }
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
}
