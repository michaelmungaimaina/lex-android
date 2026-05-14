package com.lex.carwash.ui.savings;

import android.content.*;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import com.lex.carwash.data.network.model.*;
import com.lex.carwash.util.FormatUtil;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * SavingsExportHelper — generates savings account statements as PDF (HTML)
 * and Excel (CSV) and shares them via FileProvider.
 */
public class SavingsExportHelper {

    private static final String FILE_PROVIDER = "com.lex.carwash.fileprovider";
    private static final SimpleDateFormat STAMP =
            new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault());
    private static final SimpleDateFormat DISPLAY =
            new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());

    // ────────────────────────────────────────────────────────────────────────
    // PDF STATEMENT
    // ────────────────────────────────────────────────────────────────────────

    /**
     * Generate a full HTML-based PDF statement for one savings account.
     */
    public static void exportStatementPdf(Context ctx,
                                          SavingsAccount account,
                                          List<SavingsTransaction> transactions,
                                          String dateFrom,
                                          String dateTo) {
        if (account == null) { Toast.makeText(ctx, "No account selected", Toast.LENGTH_SHORT).show(); return; }

        String html = buildStatementHtml(account, transactions, dateFrom, dateTo);
        String filename = "savings_statement_"
                + (account.name != null ? account.name.replaceAll("[^a-zA-Z0-9]","_") : "account")
                + "_" + STAMP.format(new Date()) + ".html";
        shareFile(ctx, html.getBytes(), filename, "text/html",
                "Savings Statement — " + account.name);
    }

    /**
     * Generate a branch-level summary PDF listing all attendants and their accounts.
     */
    public static void exportBranchSummaryPdf(Context ctx,
                                               List<SavingsAccount> accounts,
                                               String branchName) {
        if (accounts == null || accounts.isEmpty()) {
            Toast.makeText(ctx, "No accounts to export", Toast.LENGTH_SHORT).show();
            return;
        }
        String html = buildBranchSummaryHtml(accounts, branchName);
        String filename = "savings_summary_" + STAMP.format(new Date()) + ".html";
        shareFile(ctx, html.getBytes(), filename, "text/html", "Savings Summary — " + branchName);
    }

    // ────────────────────────────────────────────────────────────────────────
    // EXCEL / CSV STATEMENT
    // ────────────────────────────────────────────────────────────────────────

    /**
     * Export one account's transactions as CSV (Excel-compatible).
     */
    public static void exportStatementExcel(Context ctx,
                                             SavingsAccount account,
                                             List<SavingsTransaction> transactions) {
        if (account == null || transactions == null) {
            Toast.makeText(ctx, "Nothing to export", Toast.LENGTH_SHORT).show();
            return;
        }

        StringBuilder csv = new StringBuilder();
        // Header metadata
        csv.append("LEX CAR & CARPET CLEANERS — SAVINGS STATEMENT\n");
        csv.append("Account:,").append(csvEscape(account.name)).append("\n");
        String attName = account.attendant != null ? account.attendant.getFullName() : "—";
        csv.append("Attendant:,").append(csvEscape(attName)).append("\n");
        csv.append("Balance:,").append(String.format("%.2f", account.balance)).append("\n");
        csv.append("Generated:,").append(DISPLAY.format(new Date())).append("\n\n");

        // Column headers
        csv.append("Date,Time,Type,Description,Reference,Amount,Balance After (balance_after/running_balance)\n");

        // Data rows
        for (SavingsTransaction t : transactions) {
            String date = "", time = "";
            if (t.recordedAt != null && t.recordedAt.length() >= 10) {
                date = t.recordedAt.substring(0, 10);
                time = t.recordedAt.length() >= 16 ? t.recordedAt.substring(11, 16) : "";
            }
            String sign = t.isCredit() ? "+" : "-";
            csv.append(date).append(",")
               .append(time).append(",")
               .append(csvEscape(t.type)).append(",")
               .append(csvEscape(t.description)).append(",")
               .append(t.referenceType != null ? t.referenceType : "MANUAL").append(",")
               .append(sign).append(String.format("%.2f", t.amount)).append(",")
               .append(String.format("%.2f", t.balanceAfter)).append("\n");
        }

        // Summary
        double totalIn  = transactions.stream()
                .filter(SavingsTransaction::isCredit).mapToDouble(t -> t.amount).sum();
        double totalOut = transactions.stream()
                .filter(t -> !t.isCredit()).mapToDouble(t -> t.amount).sum();
        csv.append("\nTotal Deposits:,").append(String.format("%.2f", totalIn)).append("\n");
        csv.append("Total Withdrawals:,").append(String.format("%.2f", totalOut)).append("\n");
        csv.append("Closing Balance:,").append(String.format("%.2f", account.balance)).append("\n");

        String filename = "savings_"
                + (account.name != null ? account.name.replaceAll("[^a-zA-Z0-9]","_") : "account")
                + "_" + STAMP.format(new Date()) + ".csv";
        shareFile(ctx, csv.toString().getBytes(), filename, "text/csv",
                "Savings Statement — " + account.name);
    }

    /**
     * Export branch summary as CSV.
     */
    public static void exportBranchSummaryExcel(Context ctx, List<SavingsAccount> accounts) {
        if (accounts == null || accounts.isEmpty()) {
            Toast.makeText(ctx, "No accounts to export", Toast.LENGTH_SHORT).show();
            return;
        }

        StringBuilder csv = new StringBuilder();
        csv.append("LEX SAVINGS — BRANCH SUMMARY\n");
        csv.append("Generated:,").append(DISPLAY.format(new Date())).append("\n\n");
        csv.append("Attendant,Account Name,Status,Auto-Deduct,Balance,Total Saved,Total Withdrawn,Goal\n");

        for (SavingsAccount acc : accounts) {
            String attName = acc.attendant != null ? acc.attendant.getFullName() : "—";
            String goal    = acc.goalAmount != null ? String.format("%.0f", acc.goalAmount) : "—";
            csv.append(csvEscape(attName)).append(",")
               .append(csvEscape(acc.name)).append(",")
               .append(acc.status).append(",")
               .append(acc.autoDeductLabel()).append(",")
               .append(String.format("%.2f", acc.balance)).append(",")
               .append(String.format("%.2f", acc.totalSaved)).append(",")
               .append(String.format("%.2f", acc.totalWithdrawn)).append(",")
               .append(goal).append("\n");
        }

        double totalBal  = accounts.stream().mapToDouble(a -> a.balance).sum();
        double totalSav  = accounts.stream().mapToDouble(a -> a.totalSaved).sum();
        double totalWith = accounts.stream().mapToDouble(a -> a.totalWithdrawn).sum();
        csv.append("\nTOTALS,,,,")
           .append(String.format("%.2f", totalBal)).append(",")
           .append(String.format("%.2f", totalSav)).append(",")
           .append(String.format("%.2f", totalWith)).append(",—\n");

        String filename = "savings_branch_summary_" + STAMP.format(new Date()) + ".csv";
        shareFile(ctx, csv.toString().getBytes(), filename, "text/csv", "Savings Branch Summary");
    }

    // ────────────────────────────────────────────────────────────────────────
    // HTML BUILDERS
    // ────────────────────────────────────────────────────────────────────────

    private static String buildStatementHtml(SavingsAccount account,
                                              List<SavingsTransaction> txns,
                                              String dateFrom, String dateTo) {
        String attName = account.attendant != null ? account.attendant.getFullName() : "—";
        String period  = (dateFrom != null ? dateFrom : "All time")
                       + " — " + (dateTo != null ? dateTo : "Present");

        StringBuilder sb = new StringBuilder();
        sb.append(htmlHead("Savings Statement — " + account.name));

        // Letterhead
        sb.append("<div class='header'>")
          .append("<div class='logo'>LEX CAR &amp; CARPET CLEANERS</div>")
          .append("<div class='doc-title'>SAVINGS ACCOUNT STATEMENT</div>")
          .append("</div>");

        // Account info block
        sb.append("<div class='info-grid'>")
          .append("<div class='info-item'><span class='label'>ACCOUNT</span><span class='value'>")
          .append(esc(account.name)).append("</span></div>")
          .append("<div class='info-item'><span class='label'>EMPLOYEE</span><span class='value'>")
          .append(esc(attName)).append("</span></div>")
          .append("<div class='info-item'><span class='label'>PERIOD</span><span class='value'>")
          .append(period).append("</span></div>")
          .append("<div class='info-item'><span class='label'>STATUS</span><span class='value status-")
          .append(account.status != null ? account.status.toLowerCase() : "active").append("'>")
          .append(account.status).append("</span></div>")
          .append("<div class='info-item'><span class='label'>AUTO-DEDUCT</span><span class='value'>")
          .append(esc(account.autoDeductLabel())).append("</span></div>");

        if (account.goalAmount != null && account.goalAmount > 0) {
            float pct = account.goalProgress() * 100f;
            sb.append("<div class='info-item'><span class='label'>GOAL</span><span class='value'>")
              .append(account.goalName != null ? esc(account.goalName) : "Savings Goal")
              .append(" — ").append(FormatUtil.currency(account.goalAmount))
              .append(" (").append(String.format("%.0f%%", pct)).append(")</span></div>");
        }
        sb.append("</div>");

        // Summary bar
        double totalIn  = txns != null ? txns.stream().filter(SavingsTransaction::isCredit).mapToDouble(t -> t.amount).sum() : 0;
        double totalOut = txns != null ? txns.stream().filter(t -> !t.isCredit()).mapToDouble(t -> t.amount).sum() : 0;

        sb.append("<div class='summary-bar'>")
          .append("<div class='sum-item'><div class='sum-label'>OPENING BALANCE</div><div class='sum-value'>")
          .append(FormatUtil.currency(account.balance - totalIn + totalOut))
          .append("</div></div>")
          .append("<div class='sum-item green'><div class='sum-label'>TOTAL CREDITED</div><div class='sum-value'>")
          .append(FormatUtil.currency(totalIn)).append("</div></div>")
          .append("<div class='sum-item red'><div class='sum-label'>TOTAL DEBITED</div><div class='sum-value'>")
          .append(FormatUtil.currency(totalOut)).append("</div></div>")
          .append("<div class='sum-item highlight'><div class='sum-label'>CLOSING BALANCE</div><div class='sum-value'>")
          .append(FormatUtil.currency(account.balance)).append("</div></div>")
          .append("</div>");

        // Transactions table
        sb.append("<table>")
          .append("<thead><tr>")
          .append("<th>DATE</th><th>TIME</th><th>TYPE</th>")
          .append("<th>DESCRIPTION</th><th>REFERENCE</th>")
          .append("<th class='r'>AMOUNT</th><th class='r'>BALANCE</th>")
          .append("</tr></thead><tbody>");

        if (txns != null) {
            for (SavingsTransaction t : txns) {
                String date = t.recordedAt != null && t.recordedAt.length() >= 10 ? t.recordedAt.substring(0,10) : "—";
                String time = t.recordedAt != null && t.recordedAt.length() >= 16 ? t.recordedAt.substring(11,16) : "";
                boolean credit = t.isCredit();
                String amtClass = credit ? "credit" : "debit";
                String sign     = credit ? "+" : "−";
                String typeClass = "type-" + (t.type != null ? t.type.toLowerCase() : "other");

                sb.append("<tr>")
                  .append("<td>").append(date).append("</td>")
                  .append("<td>").append(time).append("</td>")
                  .append("<td><span class='badge ").append(typeClass).append("'>")
                  .append(t.type != null ? t.type : "—").append("</span></td>")
                  .append("<td>").append(esc(t.description)).append("</td>")
                  .append("<td>").append(t.referenceType != null ? t.referenceType : "MANUAL").append("</td>")
                  .append("<td class='r ").append(amtClass).append("'>")
                  .append(sign).append(FormatUtil.currency(t.amount)).append("</td>")
                  .append("<td class='r mono'>").append(FormatUtil.currency(t.balanceAfter /* balance_after */)).append("</td>")
                  .append("</tr>");
            }
        }

        sb.append("</tbody></table>");

        // Footer
        sb.append("<div class='footer'>")
          .append("Generated by Lex Carwash POS v2.0 &bull; ")
          .append(DISPLAY.format(new Date()))
          .append(" &bull; This statement is auto-generated and does not require a signature.")
          .append("</div>");

        sb.append("</body></html>");
        return sb.toString();
    }

    private static String buildBranchSummaryHtml(List<SavingsAccount> accounts, String branchName) {
        StringBuilder sb = new StringBuilder(htmlHead("Savings Summary — " + branchName));

        sb.append("<div class='header'>")
          .append("<div class='logo'>LEX CAR &amp; CARPET CLEANERS</div>")
          .append("<div class='doc-title'>SAVINGS — BRANCH SUMMARY</div>")
          .append("<div class='sub'>Branch: ").append(esc(branchName))
          .append(" &bull; ").append(DISPLAY.format(new Date())).append("</div>")
          .append("</div>");

        double totBal = 0, totSaved = 0, totWith = 0;
        // Group by attendant
        Map<String, List<SavingsAccount>> grouped = new LinkedHashMap<>();
        for (SavingsAccount acc : accounts) {
            String key = acc.attendant != null ? acc.attendant.getFullName() : "Unknown";
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(acc);
        }

        sb.append("<table>")
          .append("<thead><tr>")
          .append("<th>EMPLOYEE</th><th>ACCOUNT</th><th>AUTO-DEDUCT</th>")
          .append("<th class='r'>BALANCE</th><th class='r'>TOTAL SAVED</th>")
          .append("<th class='r'>WITHDRAWN</th><th>STATUS</th>")
          .append("</tr></thead><tbody>");

        for (Map.Entry<String, List<SavingsAccount>> entry : grouped.entrySet()) {
            String attName = entry.getKey();
            boolean firstRow = true;
            for (SavingsAccount acc : entry.getValue()) {
                sb.append("<tr>")
                  .append("<td>").append(firstRow ? esc(attName) : "").append("</td>")
                  .append("<td>").append(esc(acc.name)).append("</td>")
                  .append("<td>").append(esc(acc.autoDeductLabel())).append("</td>")
                  .append("<td class='r bold'>").append(FormatUtil.currency(acc.balance)).append("</td>")
                  .append("<td class='r credit'>").append(FormatUtil.currency(acc.totalSaved)).append("</td>")
                  .append("<td class='r debit'>").append(FormatUtil.currency(acc.totalWithdrawn)).append("</td>")
                  .append("<td><span class='badge type-").append(acc.status != null ? acc.status.toLowerCase() : "active").append("'>")
                  .append(acc.status).append("</span></td>")
                  .append("</tr>");
                totBal   += acc.balance;
                totSaved += acc.totalSaved;
                totWith  += acc.totalWithdrawn;
                firstRow = false;
            }
        }
        sb.append("<tr class='total-row'>")
          .append("<td colspan='3'><strong>TOTALS</strong></td>")
          .append("<td class='r bold'>").append(FormatUtil.currency(totBal)).append("</td>")
          .append("<td class='r credit'>").append(FormatUtil.currency(totSaved)).append("</td>")
          .append("<td class='r debit'>").append(FormatUtil.currency(totWith)).append("</td>")
          .append("<td></td></tr>");

        sb.append("</tbody></table>");
        sb.append("<div class='footer'>Generated by Lex Carwash POS v2.0 &bull; ")
          .append(DISPLAY.format(new Date())).append("</div></body></html>");
        return sb.toString();
    }

    // ────────────────────────────────────────────────────────────────────────
    // HTML TEMPLATE
    // ────────────────────────────────────────────────────────────────────────

    private static String htmlHead(String title) {
        return "<!DOCTYPE html><html><head><meta charset='UTF-8'/>" +
               "<title>" + esc(title) + "</title>" +
               "<style>" +
               "* { box-sizing:border-box; margin:0; padding:0; }" +
               "body { font-family: 'Arial',sans-serif; font-size:12px; color:#1C1B1F; padding:20px; }" +
               ".header { text-align:center; margin-bottom:20px; border-bottom:3px solid #E8001D; padding-bottom:12px; }" +
               ".logo { font-size:20px; font-weight:bold; color:#E8001D; letter-spacing:2px; }" +
               ".doc-title { font-size:14px; font-weight:bold; color:#333; margin-top:4px; letter-spacing:1px; }" +
               ".sub { font-size:11px; color:#666; margin-top:4px; }" +
               ".info-grid { display:flex; flex-wrap:wrap; gap:8px; margin-bottom:16px; background:#FFF5F5; padding:12px; border-radius:8px; }" +
               ".info-item { min-width:150px; flex:1; }" +
               ".label { font-size:9px; color:#888; text-transform:uppercase; letter-spacing:1px; display:block; }" +
               ".value { font-size:12px; color:#1C1B1F; font-weight:600; }" +
               ".status-active { color:#00C851; } .status-paused { color:#FF8800; } .status-closed { color:#E8001D; }" +
               ".summary-bar { display:flex; gap:8px; margin-bottom:16px; }" +
               ".sum-item { flex:1; text-align:center; padding:10px; background:#F5F5F5; border-radius:8px; }" +
               ".sum-item.green { background:#E8FFF0; } .sum-item.red { background:#FFF0F0; }" +
               ".sum-item.highlight { background:#E8001D; color:white; }" +
               ".sum-label { font-size:8px; text-transform:uppercase; letter-spacing:1px; opacity:0.7; }" +
               ".sum-value { font-size:15px; font-weight:bold; margin-top:4px; font-family:monospace; }" +
               "table { width:100%; border-collapse:collapse; margin-bottom:16px; }" +
               "thead th { background:#E8001D; color:white; padding:8px; font-size:10px; text-align:left; letter-spacing:0.5px; }" +
               "tbody tr:nth-child(even) { background:#FFF8F8; }" +
               "tbody td { padding:7px 8px; border-bottom:1px solid #F0E0E0; font-size:11px; }" +
               ".r { text-align:right; } .mono { font-family:monospace; } .bold { font-weight:bold; }" +
               ".credit { color:#00C851; font-weight:bold; font-family:monospace; }" +
               ".debit  { color:#E8001D; font-weight:bold; font-family:monospace; }" +
               ".badge { display:inline-block; padding:2px 8px; border-radius:10px; font-size:9px; font-weight:bold; color:white; }" +
               ".type-deduction,.type-deposit,.type-active { background:#1E90FF; }" +
               ".type-withdrawal,.type-debit { background:#FF8800; }" +
               ".type-adjustment { background:#9C27B0; }" +
               ".type-paused { background:#FF8800; }" +
               ".type-closed { background:#888; }" +
               ".total-row td { background:#FFEBEE; font-weight:bold; border-top:2px solid #E8001D; }" +
               ".footer { text-align:center; font-size:10px; color:#999; margin-top:20px; padding-top:10px; border-top:1px solid #EEE; }" +
               "</style></head><body>";
    }

    // ────────────────────────────────────────────────────────────────────────
    // UTILITIES
    // ────────────────────────────────────────────────────────────────────────

    private static void shareFile(Context ctx, byte[] data, String filename,
                                   String mimeType, String subject) {
        try {
            File dir = new File(ctx.getFilesDir(), "exports");
            if (!dir.exists()) dir.mkdirs();
            File file = new File(dir, filename);
            try (FileOutputStream fos = new FileOutputStream(file)) { fos.write(data); }

            Uri uri = FileProvider.getUriForFile(ctx, FILE_PROVIDER, file);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType(mimeType);
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.putExtra(Intent.EXTRA_SUBJECT, subject);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(Intent.createChooser(intent, "Share " + subject));
        } catch (IOException e) {
            Toast.makeText(ctx, "Export error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
                .replace("\"","&quot;").replace("'","&#39;");
    }

    private static String csvEscape(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n"))
            return "\"" + s.replace("\"","\"\"") + "\"";
        return s;
    }
}
