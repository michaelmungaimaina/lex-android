package com.lex.carwash.ui.supervisor;

import android.Manifest;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.db.LexDatabase;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.ui.attendant.AttendantDashboardActivity;
import com.lex.carwash.ui.auth.LoginActivity;
import com.lex.carwash.ui.carpet.CarpetJobActivity;
import com.lex.carwash.ui.home.adapters.HomePagerAdapter;
import com.lex.carwash.ui.home.fragments.PosFragment;
import com.lex.carwash.ui.licenses.LicensesActivity;
import com.lex.carwash.ui.payroll.PayrollActivity;
import com.lex.carwash.ui.savings.SavingsActivity;
import com.lex.carwash.ui.petty.PettyCashActivity;
import com.lex.carwash.ui.reports.ReportActivity;
import com.lex.carwash.ui.services.ServicesActivity;
import com.lex.carwash.ui.stock.StockActivity;
import com.lex.carwash.ui.users.UsersActivity;
import com.lex.carwash.util.NetworkUtil;
import java.util.Calendar;

public class HomeActivity extends AppCompatActivity {

    private static final int PERM_REQ = 1001;
    private static final String[] REQUIRED_PERMISSIONS = buildPermissions();

    private DrawerLayout drawerLayout;
    private ViewPager2 viewPager;
    private TabLayout tabLayout;
    private FloatingActionButton fabAdd;
    private TextView tvUserName, tvGreeting;
    private View dotSync;
    private SessionManager session;
    private LexDatabase db;
    private HomePagerAdapter pagerAdapter;

    private static String[] buildPermissions() {
        java.util.List<String> perms = new java.util.ArrayList<>();
        perms.add(Manifest.permission.CAMERA);
        perms.add(Manifest.permission.INTERNET);
        perms.add(Manifest.permission.ACCESS_NETWORK_STATE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_IMAGES);
            perms.add(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q)
                perms.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
        return perms.toArray(new String[0]);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Apply saved theme before super
        boolean darkMode = getSharedPreferences("lex_prefs", MODE_PRIVATE).getBoolean("dark_mode", false);
        AppCompatDelegate.setDefaultNightMode(darkMode
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        session = LexApplication.get().getSession();
        db      = LexApplication.get().getDatabase();

        bindViews();
        setupViewPager();
        setupTabs();
        setupDrawer();
        setupFab();
        setupTopBarActions();
        setupBottomNav();
        loadGreeting();
        requestPermissionsIfNeeded();
    }

    private void bindViews() {
        drawerLayout = findViewById(R.id.drawerLayout);
        viewPager    = findViewById(R.id.viewPager);
        tabLayout    = findViewById(R.id.tabLayout);
        fabAdd       = findViewById(R.id.fabAdd);
        tvUserName   = findViewById(R.id.tvUserName);
        tvGreeting   = findViewById(R.id.tvGreeting);
        dotSync      = findViewById(R.id.dotSync);
        ImageButton btnMenu = findViewById(R.id.btnMenu);
        if (btnMenu != null) btnMenu.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));
    }

    private void setupViewPager() {
        pagerAdapter = new HomePagerAdapter(this);
        viewPager.setAdapter(pagerAdapter);
        viewPager.setOffscreenPageLimit(3);
        // Smooth swipe transition
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                // Update FAB visibility - show on POS and CASH
                if (fabAdd != null) {
                    fabAdd.setVisibility(position == HomePagerAdapter.TAB_POS
                            || position == HomePagerAdapter.TAB_CASH ? View.VISIBLE : View.GONE);
                }
            }
        });
    }

    private void setupTabs() {
        String[] tabTitles = { "POS", "UNMATCHED", "CASH", "COMMISSIONS" };

        int[] tabIcons = {
                R.drawable.tab_pos_selector,
                R.drawable.tab_unmatched_selector,
                R.drawable.tab_cash_selector,
                R.drawable.tab_commission_selector
        };

        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {

            View view = LayoutInflater.from(this).inflate(R.layout.tab_item, null);

            ImageView icon = view.findViewById(R.id.tabIcon);
            TextView text = view.findViewById(R.id.tabText);

            icon.setImageResource(tabIcons[position]);
            text.setText(tabTitles[position]);

            tab.setCustomView(view);

        }).attach();

        // handle show/hide text on selection
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {

            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                View view = tab.getCustomView();
                if (view == null) return;

                TextView text = view.findViewById(R.id.tabText);
                ImageView icon = view.findViewById(R.id.tabIcon);

                // Show text with fade + slide
                text.setVisibility(View.VISIBLE);
                text.setAlpha(0f);
                text.setTranslationY(10f);

                text.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(200)
                        .start();

                // Scale up icon slightly
                icon.animate()
                        .scaleX(1.2f)
                        .scaleY(1.2f)
                        .setDuration(200)
                        .start();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
                View view = tab.getCustomView();
                if (view == null) return;

                TextView text = view.findViewById(R.id.tabText);
                ImageView icon = view.findViewById(R.id.tabIcon);

                // Fade out text
                text.animate()
                        .alpha(0f)
                        .translationY(10f)
                        .setDuration(150)
                        .withEndAction(() -> text.setVisibility(View.GONE))
                        .start();

                // Scale icon back to normal
                icon.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(150)
                        .start();
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });

        // ✅ Ensure first tab shows text initially
        tabLayout.post(() -> {
            TabLayout.Tab firstTab = tabLayout.getTabAt(0);
            if (firstTab != null && firstTab.getCustomView() != null) {

                View view = firstTab.getCustomView();
                TextView text = view.findViewById(R.id.tabText);
                ImageView icon = view.findViewById(R.id.tabIcon);

                text.setVisibility(View.VISIBLE);
                text.setAlpha(1f);
                text.setTranslationY(0f);

                icon.setScaleX(1.2f);
                icon.setScaleY(1.2f);
            }
        });
    }

    private void setupDrawer() {
        NavigationView navView = findViewById(R.id.navView);
        if (navView == null) return;
        navView.setNavigationItemSelectedListener(item -> {
            drawerLayout.closeDrawers();
            int id = item.getItemId();
            if      (id == R.id.nav_home)       { /* already here */ }
            else if (id == R.id.nav_carpet)     startActivity(new Intent(this, CarpetJobActivity.class));
            else if (id == R.id.nav_sales)      startActivity(new Intent(this, ReportActivity.class));
            else if (id == R.id.nav_stock)      startActivity(new Intent(this, StockActivity.class));
            else if (id == R.id.nav_petty)      startActivity(new Intent(this, PettyCashActivity.class));
            else if (id == R.id.nav_attend)     startActivity(new Intent(this, UsersActivity.class));
            else if (id == R.id.nav_services)   startActivity(new Intent(this, ServicesActivity.class));
            else if (id == R.id.nav_payroll)    startActivity(new Intent(this, PayrollActivity.class));
            else if (id == R.id.nav_savings)   startActivity(new Intent(this, SavingsActivity.class));
            else if (id == R.id.nav_customers)  showCustomersDialog();
            else if (id == R.id.nav_txns)       startActivity(new Intent(this, ReportActivity.class));
            else if (id == R.id.nav_app)        showAppInfo();
            else if (id == R.id.nav_license)    startActivity(new Intent(this, LicensesActivity.class));
            else if (id == R.id.nav_dev)        showDeveloperInfo();
            else if (id == R.id.nav_privacy)    showPrivacyPolicy();
            else if (id == R.id.nav_feedback)   showFeedbackDialog();
            else if (id == R.id.nav_rate)       showRateUs();
            else if (id == R.id.nav_theme)      toggleDarkMode();
            else if (id == R.id.nav_logout)     logout();
            return true;
        });
    }

    private void setupFab() {
        if (fabAdd == null) return;
        fabAdd.setOnClickListener(v -> {
            int tab = viewPager.getCurrentItem();
            if (tab == HomePagerAdapter.TAB_CASH) {
                // Cash tab - open carpet registration
                startActivity(new Intent(this, CarpetJobActivity.class));
            } else {
                // POS tab - open new vehicle transaction via bottom sheet
                showAddTransactionBottomSheet();
            }
        });
    }

    private void showAddTransactionBottomSheet() {
        // Launch new transaction - using BottomSheet approach
        com.google.android.material.bottomsheet.BottomSheetDialog bsd =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_add_transaction, null);
        bsd.setContentView(v);
        v.findViewById(R.id.btnNewVehicle).setOnClickListener(x -> {
            bsd.dismiss();
            startActivity(new Intent(this, NewTransactionActivity.class));
        });
        v.findViewById(R.id.btnNewCarpet).setOnClickListener(x -> {
            bsd.dismiss();
            startActivity(new Intent(this, CarpetJobActivity.class));
        });
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());
        bsd.show();
    }

    private void setupTopBarActions() {
        View btnSearch   = findViewById(R.id.btnSearch);
        View btnNotif    = findViewById(R.id.btnNotifications);
        View btnSettings = findViewById(R.id.btnSettings);
        if (btnSearch   != null) btnSearch.setOnClickListener(v -> showSearchDialog());
        if (btnNotif    != null) btnNotif.setOnClickListener(v -> {
            // Switch to UNMATCHED tab
            viewPager.setCurrentItem(HomePagerAdapter.TAB_UNMATCHED, true);
        });
        if (btnSettings != null) btnSettings.setOnClickListener(v -> showSettingsMenu(btnSettings));
    }

    private void setupBottomNav() {
        // Bottom nav items launch SEPARATE ACTIVITIES (not fragments)
        View navSales = findViewById(R.id.navSales);
        View navComm  = findViewById(R.id.navCommissions);
        View navDash  = findViewById(R.id.navDashboard);

        if (navSales != null) navSales.setOnClickListener(v ->
                startActivity(new Intent(this, ReportActivity.class)));
        if (navComm  != null) navComm.setOnClickListener(v ->
                startActivity(new Intent(this, PayrollActivity.class)));
        if (navDash  != null) navDash.setOnClickListener(v ->
                startActivity(new Intent(this, ReportActivity.class)));
    }

    private void loadGreeting() {
        if (tvUserName != null) tvUserName.setText(session.getUserName().toUpperCase());
        if (tvGreeting != null) {
            int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            tvGreeting.setText(h < 12 ? "Good Morning" : h < 17 ? "Good Afternoon" : "Good Evening");
        }
    }

    private void showSearchDialog() {
        com.google.android.material.bottomsheet.BottomSheetDialog bsd =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_search, null);
        bsd.setContentView(v);
        EditText etSearch = v.findViewById(R.id.etSearch);
        v.findViewById(R.id.btnSearch).setOnClickListener(x -> {
            String q = etSearch.getText().toString().trim();
            if (!q.isEmpty()) { bsd.dismiss(); /* trigger search in current fragment */ }
        });
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());
        bsd.show();
    }

    private void showSettingsMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "📦 Stock Management");
        popup.getMenu().add(0, 2, 0, "💵 Petty Cash");
        popup.getMenu().add(0, 3, 0, "📊 Reports");
        popup.getMenu().add(0, 4, 0, "👥 Attendants");
        popup.getMenu().add(0, 5, 0, "⚙️ Services");
        popup.getMenu().add(0, 6, 0, "💰 Payroll");
        popup.getMenu().add(0, 7, 0, "🌙 Toggle Dark Mode");
        popup.getMenu().add(0, 8, 0, "🚪 Logout");
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1: startActivity(new Intent(this, StockActivity.class)); break;
                case 2: startActivity(new Intent(this, PettyCashActivity.class)); break;
                case 3: startActivity(new Intent(this, ReportActivity.class)); break;
                case 4: startActivity(new Intent(this, UsersActivity.class)); break;
                case 5: startActivity(new Intent(this, ServicesActivity.class)); break;
                case 6: startActivity(new Intent(this, PayrollActivity.class)); break;
                case 7: toggleDarkMode(); break;
                case 8: logout(); break;
            }
            return true;
        });
        popup.show();
    }

    private void toggleDarkMode() {
        boolean current = getSharedPreferences("lex_prefs", MODE_PRIVATE).getBoolean("dark_mode", false);
        boolean newMode = !current;
        getSharedPreferences("lex_prefs", MODE_PRIVATE).edit().putBoolean("dark_mode", newMode).apply();
        AppCompatDelegate.setDefaultNightMode(newMode
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
    }

    // ── Permission handling ──────────────────────────────────────────────
    private void requestPermissionsIfNeeded() {
        java.util.List<String> needed = new java.util.ArrayList<>();
        for (String perm : REQUIRED_PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
                needed.add(perm);
            }
        }
        if (!needed.isEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toArray(new String[0]), PERM_REQ);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode != PERM_REQ) return;
        boolean allGranted = true;
        for (int r : results) if (r != PackageManager.PERMISSION_GRANTED) { allGranted = false; break; }
        if (!allGranted) showPermissionRationale();
    }

    private void showPermissionRationale() {
        new AlertDialog.Builder(this)
                .setTitle("Permissions Required")
                .setMessage("Camera and storage permissions are needed for carpet photos and exports. " +
                        "Please grant them in Settings.")
                .setPositiveButton("Open Settings", (d, w) -> {
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", getPackageName(), null));
                    startActivity(i);
                })
                .setNegativeButton("Later", null)
                .show();
    }

    // ── Info dialogs ────────────────────────────────────────────────────
    private void showAppInfo() {
        new AlertDialog.Builder(this).setTitle("Lex Carwash POS v2.0")
                .setMessage("Lex Carwash & Carpet Cleaners Management System\n\n" +
                        "• Vehicle POS — offline-first\n• Carpet Jobs — multi-carpet\n" +
                        "• M-Pesa STK Push\n• Commission tracking\n• Stock management\n" +
                        "• Petty cash ledger\n• E-Receipt generation\n• PDF & Excel exports\n" +
                        "• Dark & Light themes")
                .setPositiveButton("OK", null).show();
    }

    private void showDeveloperInfo() {
        new AlertDialog.Builder(this).setTitle("Developer")
                .setMessage("Developed with ❤️\n\nStack: Android Java + Node.js + MySQL\n" +
                        "M-Pesa: Safaricom Daraja API\nSMS: Africa's Talking\n" +
                        "Sync: Offline-first with UUID deduplication")
                .setPositiveButton("OK", null).show();
    }

    private void showPrivacyPolicy() {
        new AlertDialog.Builder(this).setTitle("Privacy Policy")
                .setMessage("Your data is stored securely on Lex Carwash servers.\n\n" +
                        "• Transaction data used for business reporting only\n" +
                        "• Phone numbers used for M-Pesa and SMS notifications\n" +
                        "• No data shared with third parties\n" +
                        "• Data retained per Kenyan tax regulations (7 years)")
                .setPositiveButton("OK", null).show();
    }

    private void showFeedbackDialog() {
        com.google.android.material.bottomsheet.BottomSheetDialog bsd =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.bottomsheet_feedback, null);
        bsd.setContentView(v);
        EditText etFeedback = v.findViewById(R.id.etFeedback);
        v.findViewById(R.id.btnSend).setOnClickListener(x -> {
            bsd.dismiss();
            Toast.makeText(this, "Thank you for your feedback!", Toast.LENGTH_SHORT).show();
        });
        v.findViewById(R.id.btnCancel).setOnClickListener(x -> bsd.dismiss());
        bsd.show();
    }

    private void showRateUs() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=" + getPackageName())));
        } catch (Exception e) {
            Toast.makeText(this, "Play Store not available", Toast.LENGTH_SHORT).show();
        }
    }

    private void showCustomersDialog() {
        Toast.makeText(this, "Customers — manage via web dashboard", Toast.LENGTH_SHORT).show();
    }

    private void logout() {
        new AlertDialog.Builder(this).setTitle("Logout").setMessage("Are you sure?")
                .setPositiveButton("Logout", (d, w) -> {
                    session.clearSession();
                    LexApplication.get().stopSyncService();
                    ApiClient.reset();
                    startActivity(new Intent(this, LoginActivity.class)
                            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                }).setNegativeButton("Cancel", null).show();
    }

    @Override protected void onResume() { super.onResume(); }

    @Override
    public void onBackPressed() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }
}
