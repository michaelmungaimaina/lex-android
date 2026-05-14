package com.lex.carwash.ui.petty;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.*;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.db.LexDatabase;
import com.lex.carwash.data.db.entity.stock.PettyCashEntry;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.ui.stock.PettyCashAdapter;
import com.lex.carwash.util.FormatUtil;
import java.util.List;
import java.util.concurrent.Executors;

public class PettyCashActivity extends AppCompatActivity {

    private RecyclerView rvPetty;
    private TextView tvBalance, tvTotalIn, tvTotalOut;
    private PettyCashAdapter adapter;
    private SessionManager session;
    private LexDatabase db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_petty_cash);
        session = LexApplication.get().getSession();
        db      = LexApplication.get().getDatabase();

        rvPetty    = findViewById(R.id.rvPetty);
        tvBalance  = findViewById(R.id.tvBalance);
        tvTotalIn  = findViewById(R.id.tvTotalIn);
        tvTotalOut = findViewById(R.id.tvTotalOut);

        adapter = new PettyCashAdapter();
        rvPetty.setLayoutManager(new LinearLayoutManager(this));
        rvPetty.setAdapter(adapter);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnAddExpense).setOnClickListener(v -> showDialog(true));
        findViewById(R.id.btnAddFloat).setOnClickListener(v -> showDialog(false));

        load();
    }

    private void load() {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<PettyCashEntry> list = db.stockDao().getPettyCashByBranch(session.getBranchId());
            double totalIn = 0, totalOut = 0;
            for (PettyCashEntry e : list) {
                if ("CREDIT".equals(e.type)) totalIn += e.amount;
                else totalOut += e.amount;
            }
            final double balance = totalIn - totalOut;
            final double fIn = totalIn, fOut = totalOut;
            runOnUiThread(() -> {
                adapter.setItems(list);
                tvBalance.setText(FormatUtil.currency(balance));
                tvBalance.setTextColor(balance >= 0
                        ? getColor(R.color.green_status) : getColor(R.color.red_primary));
                if (tvTotalIn  != null) tvTotalIn.setText("In: "  + FormatUtil.currency(fIn));
                if (tvTotalOut != null) tvTotalOut.setText("Out: " + FormatUtil.currency(fOut));
            });
        });
    }

    private void showDialog(boolean isExpense) {
        View v = getLayoutInflater().inflate(R.layout.dialog_petty_cash, null);
        EditText etAmt  = v.findViewById(R.id.etPettyAmount);
        EditText etDesc = v.findViewById(R.id.etPettyDescription);
        Spinner spCat   = v.findViewById(R.id.spPettyCategory);
        String[] cats   = {"FUEL","SUPPLIES","MAINTENANCE","FOOD","TRANSPORT","UTILITIES","OTHER"};
        spCat.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, cats));

        new AlertDialog.Builder(this)
                .setTitle(isExpense ? "➖ Add Expense" : "➕ Add Float / Credit")
                .setView(v)
                .setPositiveButton("Save", (d, w) -> {
                    String ams  = etAmt.getText().toString().trim();
                    String desc = etDesc.getText().toString().trim();
                    if (ams.isEmpty() || desc.isEmpty()) {
                        Toast.makeText(this, "Fill amount and description", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Executors.newSingleThreadExecutor().execute(() -> {
                        PettyCashEntry pe = new PettyCashEntry();
                        pe.amount      = Double.parseDouble(ams);
                        pe.description = desc;
                        pe.category    = cats[spCat.getSelectedItemPosition()];
                        pe.type        = isExpense ? "EXPENSE" : "CREDIT";
                        pe.recordedBy  = session.getUserId();
                        pe.recordedAt  = System.currentTimeMillis();
                        pe.branchId    = session.getBranchId();
                        db.stockDao().insertPettyCash(pe);
                        runOnUiThread(this::load);
                    });
                }).setNegativeButton("Cancel", null).show();
    }
}
