package com.lex.carwash.ui.savings;

import android.app.*;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.ApiService;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.util.FormatUtil;
import java.util.*;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.Calendar;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SavingsActivity extends AppCompatActivity {

    // Views
    private Spinner spinnerAttendant, spinnerAccount;
    private androidx.cardview.widget.CardView cardSummary;
    private TextView tvSubtitle, tvAccountName, tvAccountStatus, tvBalance;
    private TextView tvTotalSaved, tvTotalWithdrawn, tvAutoDeduct, tvGoalName, tvGoalPercent, tvGoalAmount;
    private LinearLayout layoutGoal, layoutDateFilter, layoutTxnHeader, layoutFooter;
    private ProgressBar progressGoal;
    private RecyclerView rvTransactions;
    private SwipeRefreshLayout swipeRefresh;
    private Button btnDeposit, btnWithdraw, btnStatement, btnDateFrom, btnDateTo, btnFilterApply;
    private ImageButton btnEditAccount, btnAddAccount, btnExportSummary;
    private TextView tvFooterCount, tvFooterBalance;

    // Data
    private SessionManager session;
    private SavingsTransactionAdapter adapter;
    private List<UserModel> attendants = new ArrayList<>();
    private List<SavingsAccount> currentAttendantAccounts = new ArrayList<>();
    private List<SavingsAccount> allAccounts = new ArrayList<>();
    private SavingsAccount selectedAccount;
    private String filterDateFrom, filterDateTo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_savings);

        session = LexApplication.get().getSession();
        bindViews();
        setupRecyclerView();
        setupListeners();
        loadInitialData();
    }

    // ── View binding ─────────────────────────────────────────────────────────
    private void bindViews() {
        spinnerAttendant  = findViewById(R.id.spinnerAttendant);
        spinnerAccount    = findViewById(R.id.spinnerAccount);
        cardSummary       = findViewById(R.id.cardSummary);
        tvSubtitle        = findViewById(R.id.tvSubtitle);
        tvAccountName     = findViewById(R.id.tvAccountName);
        tvAccountStatus   = findViewById(R.id.tvAccountStatus);
        tvBalance         = findViewById(R.id.tvBalance);
        tvTotalSaved      = findViewById(R.id.tvTotalSaved);
        tvTotalWithdrawn  = findViewById(R.id.tvTotalWithdrawn);
        tvAutoDeduct      = findViewById(R.id.tvAutoDeduct);
        tvGoalName        = findViewById(R.id.tvGoalName);
        tvGoalPercent     = findViewById(R.id.tvGoalPercent);
        tvGoalAmount      = findViewById(R.id.tvGoalAmount);
        layoutGoal        = findViewById(R.id.layoutGoal);
        layoutDateFilter  = findViewById(R.id.layoutDateFilter);
        layoutTxnHeader   = findViewById(R.id.layoutTxnHeader);
        layoutFooter      = findViewById(R.id.layoutFooter);
        progressGoal      = findViewById(R.id.progressGoal);
        rvTransactions    = findViewById(R.id.rvTransactions);
        swipeRefresh      = findViewById(R.id.swipeRefresh);
        btnDeposit        = findViewById(R.id.btnDeposit);
        btnWithdraw       = findViewById(R.id.btnWithdraw);
        btnStatement      = findViewById(R.id.btnStatement);
        btnDateFrom       = findViewById(R.id.btnDateFrom);
        btnDateTo         = findViewById(R.id.btnDateTo);
        btnFilterApply    = findViewById(R.id.btnFilterApply);
        btnEditAccount    = findViewById(R.id.btnEditAccount);
        btnAddAccount     = findViewById(R.id.btnAddAccount);
        btnExportSummary  = findViewById(R.id.btnExportSummary);
        tvFooterCount     = findViewById(R.id.tvFooterCount);
        tvFooterBalance   = findViewById(R.id.tvFooterBalance);

        ImageButton btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());
    }

    // ── RecyclerView ─────────────────────────────────────────────────────────
    private void setupRecyclerView() {
        adapter = new SavingsTransactionAdapter();
        rvTransactions.setLayoutManager(new LinearLayoutManager(this));
        rvTransactions.setAdapter(adapter);
        swipeRefresh.setColorSchemeResources(R.color.red_primary);
        swipeRefresh.setOnRefreshListener(this::refreshTransactions);
    }

    // ── Listeners ────────────────────────────────────────────────────────────
    private void setupListeners() {
        // Attendant spinner selection
        spinnerAttendant.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                onAttendantSelected(pos);
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });

        // Account spinner selection
        spinnerAccount.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                onAccountSelected(pos);
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });

        btnAddAccount.setOnClickListener(v -> showCreateAccountSheet());
        btnExportSummary.setOnClickListener(v -> showExportOptions());
        btnDeposit.setOnClickListener(v -> showDepositSheet());
        btnWithdraw.setOnClickListener(v -> showWithdrawSheet());
        btnStatement.setOnClickListener(v -> showStatementSheet());
        btnEditAccount.setOnClickListener(v -> showEditAccountSheet());

        // Date filter buttons
        btnDateFrom.setOnClickListener(v -> showDatePicker(true));
        btnDateTo.setOnClickListener(v   -> showDatePicker(false));
        btnFilterApply.setOnClickListener(v -> loadTransactions());
    }

    // ── Initial data load ────────────────────────────────────────────────────
    private void loadInitialData() {
        if (session.isAttendant()) {
            // Attendant sees only their own accounts — load directly
            loadAccountsForAttendant(session.getUserId(), session.getUserName());
        } else {
            // Admin/supervisor — load all attendants for dropdown
            loadAttendants();
        }
    }

    private void loadAttendants() {
        ApiClient.getService(session).getUsers(session.getBranchId(), "ATTENDANT")
            .enqueue(new Callback<ApiResponse<List<UserModel>>>() {
                @Override public void onResponse(Call<ApiResponse<List<UserModel>>> c,
                                                  Response<ApiResponse<List<UserModel>>> r) {
                    if (r.isSuccessful() && r.body() != null && r.body().success) {
                        attendants = r.body().data;
                        if (attendants == null) attendants = new ArrayList<>();
                        populateAttendantSpinner();
                    } else {
                        showError("Failed to load attendants");
                    }
                }
                @Override public void onFailure(Call<ApiResponse<List<UserModel>>> c, Throwable t) {
                    showError("Network error: " + t.getMessage());
                }
            });
    }

    private void populateAttendantSpinner() {
        if (attendants.isEmpty()) {
            Toast.makeText(this, "No attendants found for this branch", Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> names = new ArrayList<>();
        names.add("— Select Attendant —");
        for (UserModel u : attendants) names.add(u.getFullName());
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerAttendant.setAdapter(adapter);
    }

    private void onAttendantSelected(int pos) {
        if (pos <= 0 || pos > attendants.size()) {
            hideAccountDetails();
            return;
        }
        UserModel selected = attendants.get(pos - 1);
        loadAccountsForAttendant(selected.id, selected.getFullName());
    }

    private void loadAccountsForAttendant(int attendantId, String name) {
        tvSubtitle.setText(name);
        ApiClient.getService(session).getSavingsAccounts(attendantId, null)
            .enqueue(new Callback<ApiResponse<List<SavingsAccount>>>() {
                @Override public void onResponse(Call<ApiResponse<List<SavingsAccount>>> c,
                                                  Response<ApiResponse<List<SavingsAccount>>> r) {
                    if (r.isSuccessful() && r.body() != null && r.body().success) {
                        currentAttendantAccounts = r.body().data != null ? r.body().data : new ArrayList<>();
                        populateAccountSpinner();
                    } else {
                        currentAttendantAccounts = new ArrayList<>();
                        populateAccountSpinner();
                    }
                }
                @Override public void onFailure(Call<ApiResponse<List<SavingsAccount>>> c, Throwable t) {
                    showError("Network error: " + t.getMessage());
                }
            });
    }

    private void populateAccountSpinner() {
        List<String> names = new ArrayList<>();
        if (currentAttendantAccounts.isEmpty()) {
            names.add("No accounts — tap + to create");
        } else {
            for (SavingsAccount acc : currentAttendantAccounts) {
                names.add(acc.name + "  (" + FormatUtil.currency(acc.balance) + ")");
            }
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerAccount.setAdapter(adapter);

        if (!currentAttendantAccounts.isEmpty()) {
            onAccountSelected(0);
        } else {
            hideAccountDetails();
        }
    }

    private void onAccountSelected(int pos) {
        if (pos < 0 || pos >= currentAttendantAccounts.size()) {
            hideAccountDetails();
            return;
        }
        selectedAccount = currentAttendantAccounts.get(pos);
        showAccountDetails(selectedAccount);
        loadTransactions();
    }

    // ── Account details panel ─────────────────────────────────────────────────
    private void showAccountDetails(SavingsAccount acc) {
        if (acc == null) { hideAccountDetails(); return; }
        cardSummary.setVisibility(View.VISIBLE);
        layoutDateFilter.setVisibility(View.VISIBLE);
        layoutTxnHeader.setVisibility(View.VISIBLE);
        layoutFooter.setVisibility(View.VISIBLE);

        tvAccountName.setText(acc.name);
        tvAccountStatus.setText(acc.status != null ? acc.status : "ACTIVE");
        tvBalance.setText(FormatUtil.currency(acc.balance));
        tvTotalSaved.setText(FormatUtil.currency(acc.totalSaved));
        tvTotalWithdrawn.setText(FormatUtil.currency(acc.totalWithdrawn));
        tvAutoDeduct.setText("⚡ " + acc.autoDeductLabel());

        // Goal progress
        if (acc.goalAmount != null && acc.goalAmount > 0) {
            layoutGoal.setVisibility(View.VISIBLE);
            float pct = acc.goalProgress();
            tvGoalName.setText((acc.goalName != null ? acc.goalName : "Goal") + ": " + FormatUtil.currency(acc.goalAmount));
            tvGoalPercent.setText(String.format("%.0f%%", pct * 100f));
            progressGoal.setProgress(Math.round(pct * 100f));
            tvGoalAmount.setText("KES " + String.format("%.0f", acc.balance)
                    + " of " + String.format("%.0f", acc.goalAmount) + " saved");
        } else {
            layoutGoal.setVisibility(View.GONE);
        }

        // Button states
        boolean canEdit   = !session.isAttendant();
        boolean canWrite  = !session.isAttendant();
        btnDeposit.setEnabled(canWrite && !"CLOSED".equals(acc.status));
        btnWithdraw.setEnabled(canWrite && !"CLOSED".equals(acc.status) && acc.balance > 0);
        btnEditAccount.setVisibility(canEdit ? View.VISIBLE : View.GONE);
    }

    private void hideAccountDetails() {
        cardSummary.setVisibility(View.GONE);
        layoutDateFilter.setVisibility(View.GONE);
        layoutTxnHeader.setVisibility(View.GONE);
        layoutFooter.setVisibility(View.GONE);
        adapter.setItems(null);
    }

    // ── Transactions ──────────────────────────────────────────────────────────
    private void loadTransactions() {
        if (selectedAccount == null) return;
        swipeRefresh.setRefreshing(true);

        ApiClient.getService(session).getSavingsTransactions(
                selectedAccount.id, filterDateFrom, filterDateTo)
            .enqueue(new Callback<ApiResponse<SavingsStatementResponse>>() {
                @Override public void onResponse(Call<ApiResponse<SavingsStatementResponse>> c,
                                                  Response<ApiResponse<SavingsStatementResponse>> r) {
                    swipeRefresh.setRefreshing(false);
                    if (r.isSuccessful() && r.body() != null && r.body().success) {
                        SavingsStatementResponse data = r.body().data;
                        List<SavingsTransaction> txns = data != null ? data.transactions : new ArrayList<>();
                        adapter.setItems(txns);
                        updateFooter(txns);
                        // Refresh account balance from response
                        if (data != null && data.account != null) {
                            selectedAccount = data.account;
                            showAccountDetails(selectedAccount);
                            // Refresh spinner label
                            refreshAccountSpinnerLabel();
                        }
                    } else {
                        adapter.setItems(new ArrayList<>());
                        showError("Failed to load transactions");
                    }
                }
                @Override public void onFailure(Call<ApiResponse<SavingsStatementResponse>> c, Throwable t) {
                    swipeRefresh.setRefreshing(false);
                    showError("Network error: " + t.getMessage());
                }
            });
    }

    private void refreshTransactions() { loadTransactions(); }

    private void refreshAccountSpinnerLabel() {
        if (selectedAccount == null) return;
        int pos = currentAttendantAccounts.indexOf(selectedAccount);
        if (pos < 0) {
            for (int i = 0; i < currentAttendantAccounts.size(); i++) {
                if (currentAttendantAccounts.get(i).id == selectedAccount.id) { pos = i; break; }
            }
        }
        if (pos >= 0) currentAttendantAccounts.set(pos, selectedAccount);
        populateAccountSpinner();
        if (pos >= 0) spinnerAccount.setSelection(pos);
    }

    private void updateFooter(List<SavingsTransaction> txns) {
        if (txns == null) txns = new ArrayList<>();
        double totalIn  = txns.stream().filter(SavingsTransaction::isCredit).mapToDouble(t -> t.amount).sum();
        double totalOut = txns.stream().filter(t -> !t.isCredit()).mapToDouble(t -> t.amount).sum();
        tvFooterCount.setText(txns.size() + " transactions  ↑" + FormatUtil.currency(totalIn)
                + "  ↓" + FormatUtil.currency(totalOut));
        tvFooterBalance.setText(selectedAccount != null
                ? FormatUtil.currency(selectedAccount.balance) : "KES 0");
    }

    // ── BottomSheet: Create Account ───────────────────────────────────────────
    private void showCreateAccountSheet() {
        BottomSheetDialog bsd = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_new_savings_account, null);
        bsd.setContentView(v);

        Spinner  spAtt          = v.findViewById(R.id.spinnerAttendant);
        EditText etName         = v.findViewById(R.id.etAccountName);
        EditText etDesc         = v.findViewById(R.id.etDescription);
        Switch   swAutoDeduct   = v.findViewById(R.id.switchAutoDeduct);
        LinearLayout layoutAuto = v.findViewById(R.id.layoutAutoDeductSettings);
        Spinner  spDeductType   = v.findViewById(R.id.spinnerDeductType);
        EditText etDeductVal    = v.findViewById(R.id.etDeductValue);
        EditText etGoalName     = v.findViewById(R.id.etGoalName);
        EditText etGoalAmount   = v.findViewById(R.id.etGoalAmount);
        TextView tvError        = v.findViewById(R.id.tvError);
        Button   btnSave        = v.findViewById(R.id.btnSave);
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());

        // Populate attendant spinner
        List<String> attNames = new ArrayList<>();
        attNames.add("— Select Attendant —");
        for (UserModel u : attendants) attNames.add(u.getFullName());
        spAtt.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, attNames));

        // Auto-deduct type options
        String[] deductTypes = {"FIXED — KES per payroll", "PERCENTAGE — % of net pay"};
        spDeductType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, deductTypes));

        swAutoDeduct.setOnCheckedChangeListener((b, checked) ->
                layoutAuto.setVisibility(checked ? View.VISIBLE : View.GONE));

        btnSave.setOnClickListener(x -> {
            int attPos  = spAtt.getSelectedItemPosition();
            String name = etName.getText().toString().trim();

            if (attPos <= 0 || attPos > attendants.size()) {
                showFieldError(tvError, "Please select an attendant"); return;
            }
            if (TextUtils.isEmpty(name)) {
                showFieldError(tvError, "Account name is required"); return;
            }
            if (swAutoDeduct.isChecked()) {
                String val = etDeductVal.getText().toString().trim();
                if (TextUtils.isEmpty(val) || Double.parseDouble(val) <= 0) {
                    showFieldError(tvError, "Enter a valid deduction amount/percentage"); return;
                }
            }
            tvError.setVisibility(View.GONE);
            btnSave.setEnabled(false);
            btnSave.setText("Creating…");

            int selectedAttId = attendants.get(attPos - 1).id;
            Map<String, Object> body = new HashMap<>();
            body.put("attendant_id", selectedAttId);
            body.put("branch_id", session.getBranchId());
            body.put("name", name);
            body.put("description", etDesc.getText().toString().trim());
            body.put("auto_deduct_enabled", swAutoDeduct.isChecked());
            if (swAutoDeduct.isChecked()) {
                boolean isPct = spDeductType.getSelectedItemPosition() == 1;
                body.put("auto_deduct_type", isPct ? "PERCENTAGE" : "FIXED");
                body.put("auto_deduct_value", Double.parseDouble(etDeductVal.getText().toString().trim()));
            }
            String goalNameStr  = etGoalName.getText().toString().trim();
            String goalAmtStr   = etGoalAmount.getText().toString().trim();
            if (!TextUtils.isEmpty(goalNameStr))  body.put("goal_name", goalNameStr);
            if (!TextUtils.isEmpty(goalAmtStr))   body.put("goal_amount", Double.parseDouble(goalAmtStr));

            ApiClient.getService(session).createSavingsAccount(body)
                .enqueue(new Callback<ApiResponse<SavingsAccount>>() {
                    @Override public void onResponse(Call<ApiResponse<SavingsAccount>> c2,
                                                      Response<ApiResponse<SavingsAccount>> r2) {
                        bsd.dismiss();
                        if (r2.isSuccessful() && r2.body() != null && r2.body().success) {
                            Toast.makeText(SavingsActivity.this, "Account created!", Toast.LENGTH_SHORT).show();
                            // Reload accounts for this attendant
                            spinnerAttendant.setSelection(attPos);
                            loadAccountsForAttendant(selectedAttId, attendants.get(attPos - 1).getFullName());
                        } else {
                            String msg = r2.body() != null && r2.body().message != null
                                    ? r2.body().message : "Failed to create account";
                            Toast.makeText(SavingsActivity.this, msg, Toast.LENGTH_LONG).show();
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<SavingsAccount>> c2, Throwable t) {
                        bsd.dismiss();
                        Toast.makeText(SavingsActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
        });
        bsd.show();
    }

    // ── BottomSheet: Deposit ──────────────────────────────────────────────────
    private void showDepositSheet() {
        if (selectedAccount == null) return;
        BottomSheetDialog bsd = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_savings_deposit, null);
        bsd.setContentView(v);

        TextView tvTitle    = v.findViewById(R.id.tvTitle);
        TextView tvBal      = v.findViewById(R.id.tvCurrentBalance);
        EditText etAmount   = v.findViewById(R.id.etAmount);
        EditText etDesc     = v.findViewById(R.id.etDescription);
        TextView tvError    = v.findViewById(R.id.tvError);
        Button   btnSave    = v.findViewById(R.id.btnSave);
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());

        tvTitle.setText("Deposit to: " + selectedAccount.name);
        tvBal.setText("Current Balance: " + FormatUtil.currency(selectedAccount.balance));

        btnSave.setOnClickListener(x -> {
            String amtStr = etAmount.getText().toString().trim();
            if (TextUtils.isEmpty(amtStr) || Double.parseDouble(amtStr) <= 0) {
                showFieldError(tvError, "Enter a valid amount"); return;
            }
            tvError.setVisibility(View.GONE);
            btnSave.setEnabled(false); btnSave.setText("Depositing…");

            Map<String, Object> body = new HashMap<>();
            body.put("amount", Double.parseDouble(amtStr));
            body.put("description", etDesc.getText().toString().trim());

            ApiClient.getService(session).savingsDeposit(selectedAccount.id, body)
                .enqueue(new Callback<ApiResponse<SavingsTransactionResult>>() {
                    @Override public void onResponse(Call<ApiResponse<SavingsTransactionResult>> c2,
                                                      Response<ApiResponse<SavingsTransactionResult>> r2) {
                        bsd.dismiss();
                        if (r2.isSuccessful() && r2.body() != null && r2.body().success) {
                            double newBal = r2.body().data != null ? r2.body().data.newBalance : selectedAccount.balance;
                            Toast.makeText(SavingsActivity.this,
                                    "Deposited! New balance: " + FormatUtil.currency(newBal),
                                    Toast.LENGTH_SHORT).show();
                            selectedAccount.balance = newBal;
                            showAccountDetails(selectedAccount);
                            loadTransactions();
                        } else {
                            String msg = r2.body() != null ? r2.body().message : "Deposit failed";
                            Toast.makeText(SavingsActivity.this, msg, Toast.LENGTH_LONG).show();
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<SavingsTransactionResult>> c2, Throwable t) {
                        bsd.dismiss();
                        Toast.makeText(SavingsActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
        });
        bsd.show();
    }

    // ── BottomSheet: Withdraw ─────────────────────────────────────────────────
    private void showWithdrawSheet() {
        if (selectedAccount == null) return;
        BottomSheetDialog bsd = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_savings_withdraw, null);
        bsd.setContentView(v);

        TextView tvTitle  = v.findViewById(R.id.tvTitle);
        TextView tvAvail  = v.findViewById(R.id.tvAvailableBalance);
        EditText etAmount = v.findViewById(R.id.etAmount);
        EditText etReason = v.findViewById(R.id.etReason);
        TextView tvError  = v.findViewById(R.id.tvError);
        Button   btnSave  = v.findViewById(R.id.btnSave);
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());

        tvTitle.setText("Withdraw from: " + selectedAccount.name);
        tvAvail.setText("Available: " + FormatUtil.currency(selectedAccount.balance));

        btnSave.setOnClickListener(x -> {
            String amtStr   = etAmount.getText().toString().trim();
            String reason   = etReason.getText().toString().trim();
            if (TextUtils.isEmpty(amtStr)) { showFieldError(tvError, "Enter amount"); return; }
            double amt = Double.parseDouble(amtStr);
            if (amt <= 0) { showFieldError(tvError, "Amount must be > 0"); return; }
            if (amt > selectedAccount.balance) {
                showFieldError(tvError, "Insufficient balance. Max: " + FormatUtil.currency(selectedAccount.balance));
                return;
            }
            if (TextUtils.isEmpty(reason)) { showFieldError(tvError, "Reason is required"); return; }
            tvError.setVisibility(View.GONE);
            btnSave.setEnabled(false); btnSave.setText("Processing…");

            Map<String, Object> body = new HashMap<>();
            body.put("amount", amt);
            body.put("reason", reason);
            body.put("description", reason);

            ApiClient.getService(session).savingsWithdraw(selectedAccount.id, body)
                .enqueue(new Callback<ApiResponse<SavingsTransactionResult>>() {
                    @Override public void onResponse(Call<ApiResponse<SavingsTransactionResult>> c2,
                                                      Response<ApiResponse<SavingsTransactionResult>> r2) {
                        bsd.dismiss();
                        if (r2.isSuccessful() && r2.body() != null && r2.body().success) {
                            double newBal = r2.body().data != null ? r2.body().data.newBalance : selectedAccount.balance - amt;
                            Toast.makeText(SavingsActivity.this,
                                    "Withdrawn! Remaining: " + FormatUtil.currency(newBal),
                                    Toast.LENGTH_SHORT).show();
                            selectedAccount.balance = newBal;
                            showAccountDetails(selectedAccount);
                            loadTransactions();
                        } else {
                            String msg = r2.body() != null ? r2.body().message : "Withdrawal failed";
                            Toast.makeText(SavingsActivity.this, msg, Toast.LENGTH_LONG).show();
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<SavingsTransactionResult>> c2, Throwable t) {
                        bsd.dismiss();
                        Toast.makeText(SavingsActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
        });
        bsd.show();
    }

    // ── BottomSheet: Statement ────────────────────────────────────────────────
    private void showStatementSheet() {
        if (selectedAccount == null) return;
        BottomSheetDialog bsd = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_savings_statement, null);
        bsd.setContentView(v);

        Button btnFrom   = v.findViewById(R.id.btnDateFrom);
        Button btnTo     = v.findViewById(R.id.btnDateTo);
        Button btnPdf    = v.findViewById(R.id.btnPdf);
        Button btnExcel  = v.findViewById(R.id.btnExcel);
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());

        final String[] fromDate = {null};
        final String[] toDate   = {null};

        btnFrom.setOnClickListener(x -> pickDate(date -> { fromDate[0] = date; btnFrom.setText(date); }));
        btnTo.setOnClickListener(x   -> pickDate(date -> { toDate[0]   = date; btnTo.setText(date); }));

        btnPdf.setOnClickListener(x -> {
            bsd.dismiss();
            fetchAndExportStatement(fromDate[0], toDate[0], true);
        });
        btnExcel.setOnClickListener(x -> {
            bsd.dismiss();
            fetchAndExportStatement(fromDate[0], toDate[0], false);
        });
        bsd.show();
    }

    private void fetchAndExportStatement(String from, String to, boolean pdf) {
        if (selectedAccount == null) return;
        ApiClient.getService(session).getSavingsTransactions(selectedAccount.id, from, to)
            .enqueue(new Callback<ApiResponse<SavingsStatementResponse>>() {
                @Override public void onResponse(Call<ApiResponse<SavingsStatementResponse>> c,
                                                  Response<ApiResponse<SavingsStatementResponse>> r) {
                    if (r.isSuccessful() && r.body() != null && r.body().success) {
                        SavingsStatementResponse data = r.body().data;
                        List<SavingsTransaction> txns = data != null ? data.transactions : new ArrayList<>();
                        SavingsAccount acc = data != null && data.account != null ? data.account : selectedAccount;
                        if (pdf) SavingsExportHelper.exportStatementPdf(SavingsActivity.this, acc, txns, from, to);
                        else     SavingsExportHelper.exportStatementExcel(SavingsActivity.this, acc, txns);
                    } else {
                        Toast.makeText(SavingsActivity.this, "Failed to load statement data", Toast.LENGTH_SHORT).show();
                    }
                }
                @Override public void onFailure(Call<ApiResponse<SavingsStatementResponse>> c, Throwable t) {
                    Toast.makeText(SavingsActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
    }

    // ── BottomSheet: Edit Account ─────────────────────────────────────────────
    private void showEditAccountSheet() {
        if (selectedAccount == null) return;
        BottomSheetDialog bsd = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_new_savings_account, null);
        bsd.setContentView(v);

        TextView tvTitle      = v.findViewById(R.id.tvTitle);
        Spinner  spAtt        = v.findViewById(R.id.spinnerAttendant);
        EditText etName       = v.findViewById(R.id.etAccountName);
        EditText etDesc       = v.findViewById(R.id.etDescription);
        Switch   swAuto       = v.findViewById(R.id.switchAutoDeduct);
        LinearLayout layoutA  = v.findViewById(R.id.layoutAutoDeductSettings);
        Spinner  spType       = v.findViewById(R.id.spinnerDeductType);
        EditText etVal        = v.findViewById(R.id.etDeductValue);
        EditText etGoalN      = v.findViewById(R.id.etGoalName);
        EditText etGoalA      = v.findViewById(R.id.etGoalAmount);
        Button   btnSave      = v.findViewById(R.id.btnSave);
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());

        tvTitle.setText("Edit Account");
        spAtt.setVisibility(View.GONE);  // can't change attendant

        // Pre-fill
        etName.setText(selectedAccount.name);
        etDesc.setText(selectedAccount.description);
        swAuto.setChecked(selectedAccount.autoDeductEnabled);
        layoutA.setVisibility(selectedAccount.autoDeductEnabled ? View.VISIBLE : View.GONE);
        if (selectedAccount.goalName   != null) etGoalN.setText(selectedAccount.goalName);
        if (selectedAccount.goalAmount != null) etGoalA.setText(String.format("%.0f", selectedAccount.goalAmount));

        String[] deductTypes = {"FIXED — KES per payroll", "PERCENTAGE — % of net pay"};
        spType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, deductTypes));
        spType.setSelection("PERCENTAGE".equals(selectedAccount.autoDeductType) ? 1 : 0);
        etVal.setText(String.format("%.2f", selectedAccount.autoDeductValue));

        swAuto.setOnCheckedChangeListener((b, chk) -> layoutA.setVisibility(chk ? View.VISIBLE : View.GONE));

        btnSave.setText("SAVE CHANGES");
        btnSave.setOnClickListener(x -> {
            Map<String, Object> body = new HashMap<>();
            body.put("name",                    etName.getText().toString().trim());
            body.put("description",             etDesc.getText().toString().trim());
            body.put("auto_deduct_enabled",     swAuto.isChecked());
            if (swAuto.isChecked()) {
                body.put("auto_deduct_type", spType.getSelectedItemPosition() == 1 ? "PERCENTAGE" : "FIXED");
                body.put("auto_deduct_value", Double.parseDouble(etVal.getText().toString().trim()));
            }
            String gn = etGoalN.getText().toString().trim();
            String ga = etGoalA.getText().toString().trim();
            if (!TextUtils.isEmpty(gn)) body.put("goal_name", gn);
            if (!TextUtils.isEmpty(ga)) body.put("goal_amount", Double.parseDouble(ga));

            ApiClient.getService(session).updateSavingsAccount(selectedAccount.id, body)
                .enqueue(new Callback<ApiResponse<SavingsAccount>>() {
                    @Override public void onResponse(Call<ApiResponse<SavingsAccount>> c2,
                                                      Response<ApiResponse<SavingsAccount>> r2) {
                        bsd.dismiss();
                        if (r2.isSuccessful() && r2.body() != null && r2.body().success) {
                            Toast.makeText(SavingsActivity.this, "Account updated!", Toast.LENGTH_SHORT).show();
                            selectedAccount = r2.body().data;
                            showAccountDetails(selectedAccount);
                            refreshAccountSpinnerLabel();
                        } else {
                            Toast.makeText(SavingsActivity.this, "Update failed", Toast.LENGTH_SHORT).show();
                        }
                    }
                    @Override public void onFailure(Call<ApiResponse<SavingsAccount>> c2, Throwable t) {
                        bsd.dismiss();
                    }
                });
        });
        bsd.show();
    }

    // ── Export Summary ────────────────────────────────────────────────────────
    private void showExportOptions() {
        String[] opts = {"📄 Summary PDF", "📊 Summary Excel", "Cancel"};
        new AlertDialog.Builder(this)
            .setTitle("Export Branch Savings Summary")
            .setItems(opts, (d, w) -> {
                if (w == 0 || w == 1) {
                    loadAllAccountsAndExport(w == 0);
                }
            }).show();
    }

    private void loadAllAccountsAndExport(boolean pdf) {
        ApiClient.getService(session).getSavingsAccounts(null, null)
            .enqueue(new Callback<ApiResponse<List<SavingsAccount>>>() {
                @Override public void onResponse(Call<ApiResponse<List<SavingsAccount>>> c,
                                                  Response<ApiResponse<List<SavingsAccount>>> r) {
                    if (r.isSuccessful() && r.body() != null && r.body().success) {
                        String branch = "Branch " + session.getBranchId();
                        if (pdf) SavingsExportHelper.exportBranchSummaryPdf(SavingsActivity.this, r.body().data, branch);
                        else     SavingsExportHelper.exportBranchSummaryExcel(SavingsActivity.this, r.body().data);
                    } else {
                        Toast.makeText(SavingsActivity.this, "Failed to load accounts", Toast.LENGTH_SHORT).show();
                    }
                }
                @Override public void onFailure(Call<ApiResponse<List<SavingsAccount>>> c, Throwable t) {
                    Toast.makeText(SavingsActivity.this, "Network error", Toast.LENGTH_SHORT).show();
                }
            });
    }

    // ── Date filter ───────────────────────────────────────────────────────────
    private void showDatePicker(boolean isFrom) {
        Calendar cal = Calendar.getInstance();
        DatePickerDialog dp = new DatePickerDialog(this,
            (view, y, m, d) -> {
                String date = String.format(Locale.getDefault(), "%04d-%02d-%02d", y, m+1, d);
                if (isFrom) { filterDateFrom = date; btnDateFrom.setText(date); }
                else        { filterDateTo   = date; btnDateTo.setText(date); }
            },
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        dp.show();
    }

    interface DateCallback { void onDate(String date); }
    private void pickDate(DateCallback cb) {
        Calendar cal = Calendar.getInstance();
        new DatePickerDialog(this, (view, y, m, d) ->
            cb.onDate(String.format(Locale.getDefault(), "%04d-%02d-%02d", y, m+1, d)),
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private void showFieldError(TextView tv, String msg) {
        tv.setText(msg); tv.setVisibility(View.VISIBLE);
    }

    private void showError(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    // ── Response wrapper models ───────────────────────────────────────────────
    public static class SavingsStatementResponse {
        public SavingsAccount account;
        public List<SavingsTransaction> transactions;
        public Object summary;
    }

    public static class SavingsTransactionResult {
        @com.google.gson.annotations.SerializedName("new_balance") public double newBalance;
        public SavingsTransaction data;
    }
}
