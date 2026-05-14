package com.lex.carwash.ui.carpet;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.gson.Gson;
import com.lex.carwash.LexApplication;
import com.lex.carwash.R;
import com.lex.carwash.data.db.LexDatabase;
import com.lex.carwash.data.db.entity.CachedUser;
import com.lex.carwash.data.db.entity.LocalCarpetJob;
import com.lex.carwash.data.network.ApiClient;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.data.prefs.SessionManager;
import com.lex.carwash.util.*;
import java.util.*;
import java.util.concurrent.Executors;

public class CarpetJobActivity extends AppCompatActivity {

    private static final double RATE_NORMAL = 30.0;
    private static final double RATE_FLUFFY = 35.0;
    private static final int    RC_PHOTO    = 101;

    static class CarpetCard {
        int index;
        String carpetType = "NORMAL";
        double rate = RATE_NORMAL;
        double squareFootage = 0, totalAmount = 0, offerAmount = 0, discount = 0;
        List<Integer> attendantIds   = new ArrayList<>();
        List<String>  attendantNames = new ArrayList<>();
        String photoLocalPath;
        View   cardView;
        TextView  tvCarpetNumber, tvSqft, tvRate, tvCalcTotal,
                  tvCarpetAttendants, tvCarpetCommission, tvDiscountInfo;
        EditText  etLength, etWidth, etClientOffer;
        ImageView ivCarpetPhoto;
        View      layoutPhotoUpload, layoutDiscountBanner;
    }

    private AutoCompleteTextView actvClientName;
    private EditText etClientPhone;
    private LinearLayout layoutCarpetCards;
    private Button btnAddCarpet, btnSaveAll;
    private ProgressBar pbSave;
    private TextView tvGrandTotal, tvDiscountNotice;
    private ScrollView scrollView;

    private final List<CarpetCard> cards = new ArrayList<>();
    private final List<CachedUser> allAttendants = new ArrayList<>();
    private int clientId = -1, activePhotoIdx = -1;
    private SessionManager session;
    private LexDatabase db;
    private final Gson gson = new Gson();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_carpet_job);
        session = LexApplication.get().getSession();
        db      = LexApplication.get().getDatabase();

        actvClientName    = findViewById(R.id.actvClientName);
        etClientPhone     = findViewById(R.id.etClientPhone);
        layoutCarpetCards = findViewById(R.id.layoutCarpetCards);
        btnAddCarpet      = findViewById(R.id.btnAddCarpet);
        btnSaveAll        = findViewById(R.id.btnSaveAll);
        pbSave            = findViewById(R.id.pbSave);
        tvGrandTotal      = findViewById(R.id.tvGrandTotal);
        scrollView        = findViewById(R.id.scrollView);
        tvDiscountNotice  = findViewById(R.id.tvDiscountNotice);

        ImageButton btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());
        if (btnAddCarpet != null) btnAddCarpet.setOnClickListener(v -> addCarpetCard());
        if (btnSaveAll   != null) btnSaveAll.setOnClickListener(v -> saveAllJobs());

        loadAttendants();
        setupClientSearch();
        addCarpetCard();
    }

    private void loadAttendants() {
        Executors.newSingleThreadExecutor().execute(() ->
            allAttendants.addAll(db.cacheDao().getAttendants(session.getBranchId())));
    }

    private void setupClientSearch() {
        if (actvClientName == null) return;
        ArrayAdapter<String> ac = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line);
        actvClientName.setAdapter(ac);
        actvClientName.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void afterTextChanged(Editable s) {
                if (s.length() < 2 || !NetworkUtil.isConnected(CarpetJobActivity.this)) return;
                ApiClient.getService(session).searchClients(s.toString())
                    .enqueue(new retrofit2.Callback<ApiResponse<List<ClientModel>>>() {
                        @Override public void onResponse(retrofit2.Call<ApiResponse<List<ClientModel>>> c,
                                                         retrofit2.Response<ApiResponse<List<ClientModel>>> r) {
                            if (r.isSuccessful() && r.body() != null && r.body().data != null) {
                                ac.clear();
                                for (ClientModel cm : r.body().data) ac.add(cm.name + " | " + cm.phone);
                                ac.notifyDataSetChanged();
                            }
                        }
                        @Override public void onFailure(retrofit2.Call<ApiResponse<List<ClientModel>>> c, Throwable t) {}
                    });
            }
        });
    }

    private void addCarpetCard() {
        CarpetCard cc = new CarpetCard();
        cc.index = cards.size() + 1;
        View card = LayoutInflater.from(this).inflate(R.layout.item_carpet_entry, layoutCarpetCards, false);

        cc.tvCarpetNumber    = card.findViewById(R.id.tvCarpetNumber);
        cc.tvSqft            = card.findViewById(R.id.tvSqft);
        cc.tvRate            = card.findViewById(R.id.tvRate);
        cc.tvCalcTotal       = card.findViewById(R.id.tvCalcTotal);
        cc.tvCarpetAttendants= card.findViewById(R.id.tvCarpetAttendants);
        cc.tvCarpetCommission= card.findViewById(R.id.tvCarpetCommission);
        cc.tvDiscountInfo    = card.findViewById(R.id.tvDiscountInfo);
        cc.etLength          = card.findViewById(R.id.etLength);
        cc.etWidth           = card.findViewById(R.id.etWidth);
        cc.etClientOffer     = card.findViewById(R.id.etClientOffer);
        cc.ivCarpetPhoto     = card.findViewById(R.id.ivCarpetPhoto);
        cc.layoutPhotoUpload = card.findViewById(R.id.layoutPhotoUpload);
        cc.layoutDiscountBanner = card.findViewById(R.id.layoutDiscountBanner);

        if (cc.tvCarpetNumber != null) cc.tvCarpetNumber.setText("CARPET #" + cc.index);

        if (cc.layoutPhotoUpload != null) cc.layoutPhotoUpload.setOnClickListener(v -> {
            activePhotoIdx = cards.indexOf(cc);
            Intent i = new Intent(Intent.ACTION_PICK,
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            startActivityForResult(i, RC_PHOTO);
        });

        LinearLayout btnN = card.findViewById(R.id.btnNormal);
        LinearLayout btnF = card.findViewById(R.id.btnFluffy);
        if (btnN != null) btnN.setOnClickListener(v -> {
            cc.carpetType = "NORMAL"; cc.rate = RATE_NORMAL;
            btnN.setBackgroundResource(R.drawable.bg_red_btn);
            if (btnF != null) btnF.setBackgroundResource(R.drawable.bg_input_white);
            recalcCard(cc);
        });
        if (btnF != null) btnF.setOnClickListener(v -> {
            cc.carpetType = "FLUFFY"; cc.rate = RATE_FLUFFY;
            btnF.setBackgroundResource(R.drawable.bg_red_btn);
            if (btnN != null) btnN.setBackgroundResource(R.drawable.bg_input_white);
            recalcCard(cc);
        });

        SimpleTextWatcher dim = new SimpleTextWatcher() {
            @Override public void afterTextChanged(Editable s) { recalcCard(cc); }
        };
        if (cc.etLength != null) cc.etLength.addTextChangedListener(dim);
        if (cc.etWidth  != null) cc.etWidth.addTextChangedListener(dim);
        if (cc.etClientOffer != null) cc.etClientOffer.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void afterTextChanged(Editable s) { processOffer(cc); }
        });

        View attRow = card.findViewById(R.id.layoutAttendantPicker);
        if (attRow != null) attRow.setOnClickListener(v -> showAttendantPicker(cc));

        View btnRm = card.findViewById(R.id.btnRemoveCarpet);
        if (btnRm != null) btnRm.setOnClickListener(v -> {
            if (cards.size() <= 1) { Toast.makeText(this,"At least one carpet required",Toast.LENGTH_SHORT).show(); return; }
            cards.remove(cc); layoutCarpetCards.removeView(card); renumberCards(); updateGrandTotal();
        });

        cc.cardView = card; cards.add(cc); layoutCarpetCards.addView(card);
        updateGrandTotal();
        if (scrollView != null) scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));
    }

    private void renumberCards() {
        for (int i = 0; i < cards.size(); i++) {
            cards.get(i).index = i + 1;
            if (cards.get(i).tvCarpetNumber != null) cards.get(i).tvCarpetNumber.setText("CARPET #" + (i+1));
        }
    }

    private void recalcCard(CarpetCard cc) {
        try {
            double len = Double.parseDouble(cc.etLength != null ? cc.etLength.getText().toString().trim() : "0");
            double wid = Double.parseDouble(cc.etWidth  != null ? cc.etWidth.getText().toString().trim()  : "0");
            if (len <= 0 || wid <= 0) return;
            cc.squareFootage = len * wid;
            cc.totalAmount   = cc.squareFootage * cc.rate;
            if (cc.tvSqft    != null) cc.tvSqft.setText(String.format("%.2f", cc.squareFootage));
            if (cc.tvRate    != null) cc.tvRate.setText(String.valueOf((int) cc.rate));
            if (cc.tvCalcTotal != null) cc.tvCalcTotal.setText(FormatUtil.currency(cc.totalAmount));
            updateCommission(cc);
            processOffer(cc);
        } catch (NumberFormatException e) { cc.squareFootage = 0; cc.totalAmount = 0; }
        updateGrandTotal();
    }

    private void processOffer(CarpetCard cc) {
        if (cc.totalAmount <= 0 || cc.etClientOffer == null) return;
        String offerStr = cc.etClientOffer.getText().toString().trim();
        if (offerStr.isEmpty()) {
            cc.offerAmount = 0; cc.discount = 0;
            if (cc.layoutDiscountBanner != null) cc.layoutDiscountBanner.setVisibility(View.GONE);
        } else {
            try {
                double offer = Double.parseDouble(offerStr);
                if (offer > 0 && offer < cc.totalAmount) {
                    cc.offerAmount = offer; cc.discount = cc.totalAmount - offer;
                    double pct = (cc.discount / cc.totalAmount) * 100;
                    if (cc.tvDiscountInfo != null)
                        cc.tvDiscountInfo.setText(String.format(
                            "Discount: %s (%.1f%%) — Requires Director/OpsManager approval",
                            FormatUtil.currency(cc.discount), pct));
                    if (cc.layoutDiscountBanner != null) cc.layoutDiscountBanner.setVisibility(View.VISIBLE);
                } else {
                    cc.offerAmount = offer > 0 ? offer : 0; cc.discount = 0;
                    if (cc.layoutDiscountBanner != null) cc.layoutDiscountBanner.setVisibility(View.GONE);
                }
                updateCommission(cc);
            } catch (NumberFormatException ignored) {}
        }
        updateGrandTotal();
    }

    private void updateCommission(CarpetCard cc) {
        if (cc.tvCarpetCommission == null) return;
        double eff  = cc.offerAmount > 0 ? cc.offerAmount : cc.totalAmount;
        double comm = eff * 0.25;
        int n = cc.attendantIds.size();
        cc.tvCarpetCommission.setText(n > 0
            ? String.format("Commission: %s ÷ %d = %s each", FormatUtil.currency(comm), n, FormatUtil.currency(comm/n))
            : String.format("Commission: %s (unassigned)", FormatUtil.currency(comm)));
    }

    private void showAttendantPicker(CarpetCard cc) {
        if (allAttendants.isEmpty()) {
            Toast.makeText(this, "No attendants cached. Sync first.", Toast.LENGTH_SHORT).show(); return;
        }
        String[] names   = new String[allAttendants.size()];
        boolean[] checked = new boolean[allAttendants.size()];
        for (int i = 0; i < allAttendants.size(); i++) {
            names[i]   = allAttendants.get(i).getFullName();
            checked[i] = cc.attendantIds.contains(allAttendants.get(i).id);
        }
        List<Integer> selIds = new ArrayList<>(cc.attendantIds);
        List<String>  selNames = new ArrayList<>(cc.attendantNames);
        new android.app.AlertDialog.Builder(this)
            .setTitle("Attendants for Carpet #" + cc.index)
            .setMultiChoiceItems(names, checked, (d, idx, isChecked) -> {
                int uid = allAttendants.get(idx).id;
                String uname = allAttendants.get(idx).getFullName();
                if (isChecked) { if (!selIds.contains(uid)) { selIds.add(uid); selNames.add(uname); } }
                else { selIds.remove(Integer.valueOf(uid)); selNames.remove(uname); }
            })
            .setPositiveButton("Assign", (d, w) -> {
                cc.attendantIds.clear(); cc.attendantIds.addAll(selIds);
                cc.attendantNames.clear(); cc.attendantNames.addAll(selNames);
                if (cc.tvCarpetAttendants != null)
                    cc.tvCarpetAttendants.setText(selNames.isEmpty()
                        ? "Tap to assign attendant(s)"
                        : "👤 " + String.join(", ", selNames));
                updateCommission(cc);
            })
            .setNegativeButton("Cancel", null).show();
    }

    private void updateGrandTotal() {
        double grand = 0; boolean anyDiscount = false;
        for (CarpetCard cc : cards) {
            grand += cc.offerAmount > 0 ? cc.offerAmount : cc.totalAmount;
            if (cc.discount > 0) anyDiscount = true;
        }
        if (tvGrandTotal != null) tvGrandTotal.setText(FormatUtil.currency(grand));
        if (tvDiscountNotice != null) {
            tvDiscountNotice.setVisibility(anyDiscount ? View.VISIBLE : View.GONE);
            if (anyDiscount) tvDiscountNotice.setText(
                "⚠️ Discounts on this job need Director/Ops Manager approval before payment collection.");
        }
    }

    private void saveAllJobs() {
        String clientName = actvClientName != null ? actvClientName.getText().toString().trim() : "";
        if (clientName.isEmpty()) { if (actvClientName!=null) actvClientName.setError("Client name required"); return; }
        boolean anyValid = false;
        for (CarpetCard cc : cards) if (cc.squareFootage > 0) { anyValid = true; break; }
        if (!anyValid) { Toast.makeText(this,"Enter dimensions for at least one carpet",Toast.LENGTH_SHORT).show(); return; }

        if (btnSaveAll != null) { btnSaveAll.setEnabled(false); btnSaveAll.setText("Saving…"); }
        if (pbSave != null) pbSave.setVisibility(View.VISIBLE);
        String phone = etClientPhone != null ? etClientPhone.getText().toString().trim() : "";
        long   now   = System.currentTimeMillis();

        Executors.newSingleThreadExecutor().execute(() -> {
            int saved = 0;
            for (CarpetCard cc : cards) {
                if (cc.squareFootage <= 0) continue;
                double eff      = cc.offerAmount > 0 ? cc.offerAmount : cc.totalAmount;
                double commEach = cc.attendantIds.isEmpty() ? eff*0.25 : (eff*0.25)/cc.attendantIds.size();

                LocalCarpetJob lj     = new LocalCarpetJob();
                lj.uuid               = UUIDHelper.generate();
                lj.branchId           = session.getBranchId();
                lj.supervisorId       = session.getUserId();
                lj.clientId           = clientId > 0 ? clientId : 0;
                lj.clientName         = clientName;
                lj.clientPhone        = phone;
                lj.jobDate            = now;
                lj.carpetType         = cc.carpetType;
                lj.squareFootage      = cc.squareFootage;
                lj.pricePerSqft       = cc.rate;
                lj.totalAmount        = cc.totalAmount;
                lj.amountPaid         = 0;
                lj.paymentStatus      = "PENDING";
                lj.photoLocalPath     = cc.photoLocalPath;
                lj.attendantIdsJson   = gson.toJson(cc.attendantIds);
                lj.commissionPerAttendant = commEach;
                lj.notes              = cc.discount > 0
                    ? String.format("DISCOUNT_PENDING: offer=%.0f actual=%.0f diff=%.0f",
                        cc.offerAmount, cc.totalAmount, cc.discount)
                    : null;
                lj.syncStatus         = "PENDING";
                lj.createdAt          = now;
                db.carpetJobDao().insert(lj);
                saved++;
            }
            final int count = saved;
            runOnUiThread(() -> {
                if (pbSave != null) pbSave.setVisibility(View.GONE);
                Toast.makeText(this, count + " carpet job(s) saved!", Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == RC_PHOTO && res == RESULT_OK && data != null
                && activePhotoIdx >= 0 && activePhotoIdx < cards.size()) {
            CarpetCard cc = cards.get(activePhotoIdx);
            Uri uri = data.getData();
            if (uri != null && cc.ivCarpetPhoto != null) {
                cc.ivCarpetPhoto.setImageURI(uri);
                cc.ivCarpetPhoto.setVisibility(View.VISIBLE);
                cc.photoLocalPath = uri.toString();
            }
        }
    }

    abstract static class SimpleTextWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
        @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
    }
}
