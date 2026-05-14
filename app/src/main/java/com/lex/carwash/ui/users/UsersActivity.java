package com.lex.carwash.ui.users;

import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import java.util.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class UsersActivity extends AppCompatActivity {

    private RecyclerView rvUsers;
    private SwipeRefreshLayout swipeRefresh;
    private EditText etSearch;
    private Spinner spinnerRole;
    private UserAdapter adapter;
    private SessionManager session;
    private List<UserModel> allUsers = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_users);
        session = LexApplication.get().getSession();

        rvUsers       = findViewById(R.id.rvUsers);
        swipeRefresh  = findViewById(R.id.swipeRefresh);
        etSearch      = findViewById(R.id.etSearch);
        spinnerRole   = findViewById(R.id.spinnerRole);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnAddUser).setOnClickListener(v -> showUserForm(null));

        // Role filter spinner
        String[] roles = {"All Roles", "DIRECTOR", "OPS_MANAGER", "PAYROLL_ADMIN", "SUPERVISOR", "ATTENDANT"};
        spinnerRole.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, roles));
        spinnerRole.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) { filterUsers(); }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        // Search watcher
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { filterUsers(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        adapter = new UserAdapter(
            user -> showUserForm(user),        // on-click = edit
            user -> showUserOptions(user)      // on-long-press = options
        );
        rvUsers.setLayoutManager(new LinearLayoutManager(this));
        rvUsers.setAdapter(adapter);

        swipeRefresh.setColorSchemeResources(R.color.red_primary);
        swipeRefresh.setOnRefreshListener(this::loadUsers);
        loadUsers();
    }

    private void loadUsers() {
        swipeRefresh.setRefreshing(true);
        ApiClient.getService(session).getUsers(null, null)
            .enqueue(new Callback<ApiResponse<List<UserModel>>>() {
                @Override public void onResponse(Call<ApiResponse<List<UserModel>>> c,
                                                 Response<ApiResponse<List<UserModel>>> r) {
                    swipeRefresh.setRefreshing(false);
                    if (r.isSuccessful() && r.body() != null && r.body().success) {
                        allUsers = r.body().data;
                        filterUsers();
                    }
                }
                @Override public void onFailure(Call<ApiResponse<List<UserModel>>> c, Throwable t) {
                    swipeRefresh.setRefreshing(false);
                    Toast.makeText(UsersActivity.this, "Failed to load users", Toast.LENGTH_SHORT).show();
                }
            });
    }

    private void filterUsers() {
        String query = etSearch.getText().toString().toLowerCase();
        String role  = spinnerRole.getSelectedItem() != null ? spinnerRole.getSelectedItem().toString() : "All Roles";

        List<UserModel> filtered = new ArrayList<>();
        for (UserModel u : allUsers) {
            boolean roleMatch = "All Roles".equals(role) || role.equals(u.role);
            boolean queryMatch = query.isEmpty()
                    || u.getFullName().toLowerCase().contains(query)
                    || (u.phone != null && u.phone.contains(query));
            if (roleMatch && queryMatch) filtered.add(u);
        }
        adapter.setUsers(filtered);
    }

    private void showUserForm(UserModel existing) {
        BottomSheetDialog bsd = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_user_form, null);
        bsd.setContentView(v);

        TextView tvTitle      = v.findViewById(R.id.tvTitle);
        EditText etFirstName  = v.findViewById(R.id.etFirstName);
        EditText etLastName   = v.findViewById(R.id.etLastName);
        EditText etPhone      = v.findViewById(R.id.etPhone);
        EditText etEmail      = v.findViewById(R.id.etEmail);
        EditText etPassword   = v.findViewById(R.id.etPassword);
        EditText etNationalId = v.findViewById(R.id.etNationalId);
        EditText etBankAcc    = v.findViewById(R.id.etBankAccount);
        Spinner  spRole       = v.findViewById(R.id.spinnerRole);
        Spinner  spBranch     = v.findViewById(R.id.spinnerBranch);
        TextView tvError      = v.findViewById(R.id.tvError);
        Button   btnSave      = v.findViewById(R.id.btnSave);
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());

        // Populate role spinner
        String[] roles = {"DIRECTOR","OPS_MANAGER","PAYROLL_ADMIN","SUPERVISOR","ATTENDANT"};
        spRole.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, roles));

        // Populate branch spinner
        String[] branches = {"Lower Kabete", "Kamuti-ini"};
        spBranch.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, branches));

        if (existing != null) {
            tvTitle.setText("Edit User");
            etFirstName.setText(existing.firstName);
            etLastName.setText(existing.lastName);
            etPhone.setText(existing.phone);
            etEmail.setText(existing.email);
            etPassword.setHint("Leave blank to keep password");
            // Set role selection
            for (int i = 0; i < roles.length; i++) if (roles[i].equals(existing.role)) { spRole.setSelection(i); break; }
        }

        btnSave.setOnClickListener(x -> {
            String fn = etFirstName.getText().toString().trim();
            String ln = etLastName.getText().toString().trim();
            String ph = etPhone.getText().toString().trim();
            String pw = etPassword.getText().toString().trim();

            if (fn.isEmpty() || ln.isEmpty() || ph.isEmpty()) {
                tvError.setText("First name, last name, and phone are required");
                tvError.setVisibility(View.VISIBLE); return;
            }
            if (existing == null && pw.isEmpty()) {
                tvError.setText("Password is required for new users");
                tvError.setVisibility(View.VISIBLE); return;
            }
            tvError.setVisibility(View.GONE);
            btnSave.setEnabled(false);
            btnSave.setText("Saving…");

            // Build request body
            java.util.Map<String,Object> body = new java.util.HashMap<>();
            body.put("first_name", fn);
            body.put("last_name", ln);
            body.put("phone", ph);
            body.put("email", etEmail.getText().toString().trim());
            if (!pw.isEmpty()) body.put("password", pw);
            body.put("role", roles[spRole.getSelectedItemPosition()]);
            body.put("branch_id", spBranch.getSelectedItemPosition() + 1);
            if (!etNationalId.getText().toString().trim().isEmpty())
                body.put("national_id", etNationalId.getText().toString().trim());
            if (!etBankAcc.getText().toString().trim().isEmpty())
                body.put("bank_account", etBankAcc.getText().toString().trim());

            if (existing == null) {
                ApiClient.getService(session).createUser(body)
                    .enqueue(new Callback<ApiResponse<UserModel>>() {
                        @Override public void onResponse(Call<ApiResponse<UserModel>> c2, Response<ApiResponse<UserModel>> r2) {
                            bsd.dismiss();
                            if (r2.isSuccessful() && r2.body() != null && r2.body().success) {
                                Toast.makeText(UsersActivity.this, "User created!", Toast.LENGTH_SHORT).show();
                                loadUsers();
                            } else {
                                Toast.makeText(UsersActivity.this, "Failed to create user", Toast.LENGTH_SHORT).show();
                            }
                        }
                        @Override public void onFailure(Call<ApiResponse<UserModel>> c2, Throwable t) { bsd.dismiss(); }
                    });
            } else {
                ApiClient.getService(session).updateUser(existing.id, body)
                    .enqueue(new Callback<ApiResponse<UserModel>>() {
                        @Override public void onResponse(Call<ApiResponse<UserModel>> c2, Response<ApiResponse<UserModel>> r2) {
                            bsd.dismiss();
                            Toast.makeText(UsersActivity.this,
                                r2.isSuccessful() ? "Updated!" : "Failed", Toast.LENGTH_SHORT).show();
                            if (r2.isSuccessful()) loadUsers();
                        }
                        @Override public void onFailure(Call<ApiResponse<UserModel>> c2, Throwable t) { bsd.dismiss(); }
                    });
            }
        });
        bsd.show();
    }

    private void showUserOptions(UserModel user) {
        String[] opts = {"Edit", "Reset Password", "View Ledger", "Deactivate"};
        new android.app.AlertDialog.Builder(this)
            .setTitle(user.getFullName())
            .setItems(opts, (d, w) -> {
                switch (w) {
                    case 0: showUserForm(user); break;
                    case 1: showResetPasswordSheet(user); break;
                    case 2: startActivity(new android.content.Intent(this,
                            com.lex.carwash.ui.attendant.AttendantDashboardActivity.class)
                            .putExtra("attendant_id", user.id)); break;
                    case 3: confirmDeactivate(user); break;
                }
            }).show();
    }

    private void showResetPasswordSheet(UserModel user) {
        BottomSheetDialog bsd = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_reset_password, null);
        bsd.setContentView(v);
        EditText etNew = v.findViewById(R.id.etNewPassword);
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());
        v.findViewById(R.id.btnReset).setOnClickListener(x -> {
            String pw = etNew.getText().toString().trim();
            if (pw.length() < 8) { etNew.setError("Min 8 characters"); return; }
            java.util.Map<String,Object> body = new java.util.HashMap<>();
            body.put("new_password", pw);
            ApiClient.getService(session).resetPassword(user.id, body)
                .enqueue(new Callback<ApiResponse<Object>>() {
                    @Override public void onResponse(Call<ApiResponse<Object>> c2, Response<ApiResponse<Object>> r2) {
                        bsd.dismiss();
                        Toast.makeText(UsersActivity.this,
                            r2.isSuccessful() ? "Password reset!" : "Failed", Toast.LENGTH_SHORT).show();
                    }
                    @Override public void onFailure(Call<ApiResponse<Object>> c2, Throwable t) { bsd.dismiss(); }
                });
        });
        bsd.show();
    }

    private void confirmDeactivate(UserModel user) {
        new android.app.AlertDialog.Builder(this)
            .setTitle("Deactivate User")
            .setMessage("Deactivate " + user.getFullName() + "? They will lose access to the app.")
            .setPositiveButton("Deactivate", (d, w) -> {
                ApiClient.getService(session).deactivateUser(user.id)
                    .enqueue(new Callback<ApiResponse<Object>>() {
                        @Override public void onResponse(Call<ApiResponse<Object>> c2, Response<ApiResponse<Object>> r2) {
                            Toast.makeText(UsersActivity.this,
                                r2.isSuccessful() ? "Deactivated" : "Failed", Toast.LENGTH_SHORT).show();
                            if (r2.isSuccessful()) loadUsers();
                        }
                        @Override public void onFailure(Call<ApiResponse<Object>> c2, Throwable t) {}
                    });
            }).setNegativeButton("Cancel", null).show();
    }
}
