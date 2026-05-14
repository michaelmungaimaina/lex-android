package com.lex.carwash.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.ApiService;
import com.lex.carwash.data.network.model.LoginRequest;
import com.lex.carwash.data.network.model.LoginResponse;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.ui.attendant.AttendantDashboardActivity;
import com.lex.carwash.ui.supervisor.HomeActivity;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {

    private EditText etUsername, etPassword;
    private Button btnLogin;
    private ProgressBar pbLogin;
    private TextView tvError;
    private SessionManager session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        session    = LexApplication.get().getSession();
        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        btnLogin   = findViewById(R.id.btnLogin);
        pbLogin    = findViewById(R.id.pbLogin);
        tvError    = findViewById(R.id.tvError);

        btnLogin.setOnClickListener(v -> attemptLogin());

        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            attemptLogin();
            return true;
        });
    }

    private void attemptLogin() {
        String username = etUsername.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        tvError.setVisibility(View.GONE);

        if (TextUtils.isEmpty(username)) {
            etUsername.setError("Username required");
            return;
        }
        if (TextUtils.isEmpty(password)) {
            etPassword.setError("Password required");
            return;
        }

        setLoading(true);

        ApiService api = ApiClient.getService(null);
        api.login(new LoginRequest(username, password)).enqueue(new Callback<LoginResponse>() {
            @Override
            public void onResponse(Call<LoginResponse> call, Response<LoginResponse> response) {
                setLoading(false);
                if (response.isSuccessful() && response.body() != null) {
                    LoginResponse resp = response.body();
                    if (resp.success && resp.token != null) {
                        LoginResponse.UserData u = resp.user;
                        session.saveSession(resp.token != null ? resp.token : "",
                                resp.refreshToken != null ? resp.refreshToken : "",
                                u.id, u.name, u.role, u.branchId);
                        ApiClient.reset(); // rebuild with new token
                        LexApplication.get().startSyncService();
                        navigateByRole();
                    } else {
                        showError("Invalid credentials. Please try again.");
                    }
                } else if (response.code() == 401) {
                    showError("Invalid username or password.");
                } else {
                    showError("Server error. Please try again.");
                }
            }

            @Override
            public void onFailure(Call<LoginResponse> call, Throwable t) {
                setLoading(false);
                showError("No connection. Check your network.");
            }
        });
    }

    private void navigateByRole() {
        Intent intent;
        if (session.isAttendant()) {
            intent = new Intent(this, AttendantDashboardActivity.class);
        } else {
            intent = new Intent(this, HomeActivity.class);
        }
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private void setLoading(boolean loading) {
        btnLogin.setVisibility(loading ? View.GONE : View.VISIBLE);
        pbLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void showError(String msg) {
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
    }
}
