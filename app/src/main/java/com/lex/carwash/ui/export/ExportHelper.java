package com.lex.carwash.ui.export;

import android.content.*;
import android.net.Uri;
import android.os.*;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import com.lex.carwash.data.network.model.*;
import java.io.*;
import java.util.*;
import java.text.SimpleDateFormat;

/**
 * ExportHelper — generates PDF (HTML-based) and Excel (CSV-based) exports
 * for all major data types. Uses FileProvider to share files.
 */
public class ExportHelper {

    private static final String FILE_PROVIDER = "com.lex.carwash.fileprovider";
    private static final SimpleDateFormat STAMP = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault());

    // ── PDF (HTML) export helpers ─────────────────────────────────────

    public static void exportTransactionsToPdf(Context ctx, List<VehicleTransaction> txns) {
        StringBuilder html = new StringBuilder(htmlHeader("Transaction Report"));
        html.append("<h2>Vehicle Transactions</h2>");
        html.append("<p>Generated: ").append(new Date()).append("</p>");
        html.append("<table><tr><th>Time</th><th>Reg No</th><th>Model</th><th>Services</th><th>Amount</th><th>Mode</th><th>Status</th></tr>");
        double total = 0;
        for (VehicleTransaction t : txns) {
            String reg    = t.vehicle != null ? t.vehicle.registrationNumber : "—";
            String model  = t.vehicle != null && t.vehicle.vehicleModel != null ? t.vehicle.vehicleModel.name : "—";
            String svcs   = buildServicesString(t.serviceLines);
            String status = t.paymentStatus;
            html.append("<tr><td>").append(safeStr(t.transactionDate)).append("</td>")
                .append("<td>").append(reg).append("</td>")
                .append("<td>").append(model).append("</td>")
                .append("<td>").append(svcs).append("</td>")
                .append("<td class='amount'>").append(fmt(t.totalAmount)).append("</td>")
                .append("<td>CASH</td>")
                .append("<td class='").append(statusClass(status)).append("'>").append(status).append("</td>")
                .append("</tr>");
            total += t.totalAmount;
        }
        html.append("<tr class='total'><td colspan='4'><b>COUNT: ").append(txns.size()).append("</b></td>")
            .append("<td colspan='3'><b>SUM TOTAL: ").append(fmt(total)).append("</b></td></tr>");
        html.append("</table>").append(htmlFooter());
        shareHtml(ctx, html.toString(), "transactions_" + STAMP.format(new Date()) + ".html");
    }

    public static void exportCommissionsToPdf(Context ctx, List<?> items) {
        StringBuilder html = new StringBuilder(htmlHeader("Commission Report"));
        html.append("<h2>Commission Dashboard</h2><p>Rate: 25% | Generated: ").append(new Date()).append("</p>");
        html.append("<table><tr><th>Attendant</th><th>Carwash Sales</th><th>Carpet Sales</th><th>Total Sales</th></tr>");
        for (Object o : items) {
            if (o instanceof com.lex.carwash.ui.home.adapters.CommissionAdapter.AttendantCommission) {
                com.lex.carwash.ui.home.adapters.CommissionAdapter.AttendantCommission ac =
                        (com.lex.carwash.ui.home.adapters.CommissionAdapter.AttendantCommission) o;
                html.append("<tr><td>").append(ac.name).append("</td>")
                    .append("<td>").append(fmt(ac.carwashSales)).append("</td>")
                    .append("<td>").append(fmt(ac.carpetSales)).append("</td>")
                    .append("<td class='amount'>").append(fmt(ac.totalSales)).append("</td></tr>");
            }
        }
        html.append("</table>").append(htmlFooter());
        shareHtml(ctx, html.toString(), "commissions_" + STAMP.format(new Date()) + ".html");
    }

    public static void exportServicesToPdf(Context ctx, List<ServiceModel> services) {
        StringBuilder html = new StringBuilder(htmlHeader("Services Report"));
        html.append("<h2>Services &amp; Pricing</h2>");
        html.append("<table><tr><th>Name</th><th>Type</th><th>Status</th><th>Pricing Tiers</th></tr>");
        for (ServiceModel s : services) {
            html.append("<tr><td>").append(s.name).append("</td>")
                .append("<td>").append(s.serviceType).append("</td>")
                .append("<td>").append(s.isActive ? "ACTIVE" : "INACTIVE").append("</td>")
                .append("<td>").append(s.pricings != null ? s.pricings.size() : 0).append("</td></tr>");
        }
        html.append("</table>").append(htmlFooter());
        shareHtml(ctx, html.toString(), "services_" + STAMP.format(new Date()) + ".html");
    }

    public static void exportPayrollToPdf(Context ctx, List<PayrollPeriod> runs) {
        StringBuilder html = new StringBuilder(htmlHeader("Payroll Report"));
        html.append("<h2>Payroll Runs</h2>");
        html.append("<table><tr><th>Period</th><th>Branch</th><th>Commissions</th><th>Deductions</th><th>Net Pay</th><th>Status</th></tr>");
        for (PayrollPeriod r : runs) {
            html.append("<tr><td>").append(r.periodStart).append(" – ").append(r.periodEnd).append("</td>")
                .append("<td>").append(r.branchId).append("</td>")
                .append("<td>").append(fmt(r.totalCommissions)).append("</td>")
                .append("<td>").append(fmt(r.totalDeductions)).append("</td>")
                .append("<td class='amount'>").append(fmt(r.totalNetPay)).append("</td>")
                .append("<td>").append(r.status).append("</td></tr>");
        }
        html.append("</table>").append(htmlFooter());
        shareHtml(ctx, html.toString(), "payroll_" + STAMP.format(new Date()) + ".html");
    }

    public static void exportPayrollRunToPdf(Context ctx, PayrollPeriod run) {
        exportPayrollToPdf(ctx, Collections.singletonList(run));
    }

    public static void exportPayrollToExcel(Context ctx, List<PayrollPeriod> runs) {
        StringBuilder csv = new StringBuilder("Period Start,Period End,Branch,Commissions,Deductions,Net Pay,Status\n");
        for (PayrollPeriod r : runs) {
            csv.append(r.periodStart).append(",").append(r.periodEnd).append(",")
               .append(r.branchId).append(",").append(r.totalCommissions).append(",")
               .append(r.totalDeductions).append(",").append(r.totalNetPay).append(",")
               .append(r.status).append("\n");
        }
        shareCsv(ctx, csv.toString(), "payroll_" + STAMP.format(new Date()) + ".csv");
    }

    public static void exportServicesToExcel(Context ctx, List<ServiceModel> services) {
        StringBuilder csv = new StringBuilder("Name,Type,Description,Status,Pricing Tiers\n");
        for (ServiceModel s : services) {
            csv.append(escapeCsv(s.name)).append(",").append(s.serviceType).append(",")
               .append(escapeCsv(s.description)).append(",")
               .append(s.isActive ? "ACTIVE" : "INACTIVE").append(",")
               .append(s.pricings != null ? s.pricings.size() : 0).append("\n");
        }
        shareCsv(ctx, csv.toString(), "services_" + STAMP.format(new Date()) + ".csv");
    }

    public static void exportStockToPdf(Context ctx, List<com.lex.carwash.data.db.entity.stock.StockConsumable> stock) {
        StringBuilder html = new StringBuilder(htmlHeader("Stock Report"));
        html.append("<h2>Stock Consumables</h2>");
        html.append("<table><tr><th>Name</th><th>Category</th><th>Opening</th><th>Current</th><th>Used</th><th>Status</th></tr>");
        for (com.lex.carwash.data.db.entity.stock.StockConsumable s : stock) {
            double used = s.openingQuantity - s.currentQuantity;
            html.append("<tr><td>").append(s.name).append("</td>")
                .append("<td>").append(s.category).append("</td>")
                .append("<td>").append(s.openingQuantity).append("</td>")
                .append("<td>").append(s.currentQuantity).append("</td>")
                .append("<td>").append(String.format("%.3f", used)).append("</td>")
                .append("<td>").append(s.status).append("</td></tr>");
        }
        html.append("</table>").append(htmlFooter());
        shareHtml(ctx, html.toString(), "stock_" + STAMP.format(new Date()) + ".html");
    }

    // ── Private helpers ──────────────────────────────────────────────

    private static String htmlHeader(String title) {
        return "<!DOCTYPE html><html><head><meta charset='UTF-8'/>" +
               "<title>" + title + "</title>" +
               "<style>" +
               "body{font-family:Arial,sans-serif;margin:20px;color:#1C1B1F}" +
               "h2{color:#E8001D;border-bottom:2px solid #E8001D;padding-bottom:8px}" +
               "table{border-collapse:collapse;width:100%;margin-top:14px;font-size:12px}" +
               "th{background:#E8001D;color:#fff;padding:8px 10px;text-align:left}" +
               "td{padding:6px 10px;border-bottom:1px solid #E0C8C8}" +
               "tr:nth-child(even)td{background:#FFF0F0}" +
               ".amount{font-weight:bold;font-family:monospace}" +
               ".status-paid{color:#00C851;font-weight:bold}" +
               ".status-unpaid{color:#E8001D;font-weight:bold}" +
               ".status-partial{color:#FF8800;font-weight:bold}" +
               ".total td{background:#FFEBEE;font-weight:bold;border-top:2px solid #E8001D}" +
               "p{color:#666;font-size:11px}" +
               "</style></head><body>" +
               "<div style='text-align:center;margin-bottom:20px'>" +
               "<h1 style='color:#E8001D;margin:0'>LEX CAR &amp; CARPET CLEANERS</h1>" +
               "<p style='margin:4px 0'>" + title + "</p>" +
               "</div>";
    }

    private static String htmlFooter() {
        return "<p style='margin-top:20px;font-size:10px;color:#999;text-align:center'>" +
               "Generated by Lex Carwash POS v2.0 on " + new Date() + "</p></body></html>";
    }

    private static void shareHtml(Context ctx, String html, String filename) {
        try {
            File dir = new File(ctx.getFilesDir(), "exports");
            dir.mkdirs();
            File file = new File(dir, filename);
            try (FileWriter fw = new FileWriter(file)) { fw.write(html); }
            Uri uri = FileProvider.getUriForFile(ctx, FILE_PROVIDER, file);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/html");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.putExtra(Intent.EXTRA_SUBJECT, filename.replace(".html", ""));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(Intent.createChooser(intent, "Share Report"));
        } catch (Exception e) {
            Toast.makeText(ctx, "Export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private static void shareCsv(Context ctx, String csv, String filename) {
        try {
            File dir = new File(ctx.getFilesDir(), "exports");
            dir.mkdirs();
            File file = new File(dir, filename);
            try (FileWriter fw = new FileWriter(file)) { fw.write(csv); }
            Uri uri = FileProvider.getUriForFile(ctx, FILE_PROVIDER, file);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/csv");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.putExtra(Intent.EXTRA_SUBJECT, filename.replace(".csv", ""));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(Intent.createChooser(intent, "Share Spreadsheet"));
        } catch (Exception e) {
            Toast.makeText(ctx, "Export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private static String buildServicesString(List<?> lines) {
        if (lines == null || lines.isEmpty()) return "—";
        StringBuilder sb = new StringBuilder();
        for (Object l : lines) {
            String name = null;
            if (l instanceof com.lex.carwash.data.network.model.VehicleTransaction.ServiceLine) {
                com.lex.carwash.data.network.model.VehicleTransaction.ServiceLine sl =
                    (com.lex.carwash.data.network.model.VehicleTransaction.ServiceLine) l;
                name = sl.service != null ? sl.service.name : "Service";
            } else if (l instanceof com.lex.carwash.data.network.model.TransactionItem) {
                com.lex.carwash.data.network.model.TransactionItem ti =
                    (com.lex.carwash.data.network.model.TransactionItem) l;
                name = ti.service != null ? ti.service.name : "Service";
            }
            if (name != null) { if (sb.length() > 0) sb.append(", "); sb.append(name); }
        }
        return sb.length() > 0 ? sb.toString() : "—";
    }

    private static String statusClass(String s) {
        if ("PAID".equals(s)) return "status-paid";
        if ("UNPAID".equals(s)) return "status-unpaid";
        return "status-partial";
    }

    private static String fmt(double v) { return String.format("KES %,.0f", v); }
    private static String safeStr(Object o) { return o != null ? o.toString() : "—"; }
    private static String escapeCsv(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n"))
            return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }
}
