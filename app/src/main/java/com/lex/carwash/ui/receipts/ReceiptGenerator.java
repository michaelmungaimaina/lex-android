package com.lex.carwash.ui.receipts;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import android.widget.Toast;
import com.lex.carwash.data.network.model.CarpetJob;
import com.lex.carwash.data.network.model.VehicleTransaction;
import com.lex.carwash.util.DateUtil;
import com.lex.carwash.util.FormatUtil;
import java.io.*;
import java.util.List;

/**
 * Generates a professional HTML e-receipt and shares it via system Share Sheet.
 * Triggered by long-pressing a transaction item in HomeActivity RecyclerView.
 */
public class ReceiptGenerator {

    public static void generateAndShare(Context ctx, VehicleTransaction vt) {
        String html = buildCarwashHtml(vt);
        String fn   = "Receipt_" + (vt.vehicle != null ? vt.vehicle.registrationNumber.replace(" ","_") : "txn") + ".html";
        shareHtml(ctx, html, fn);
    }

    public static void generateAndShare(Context ctx, CarpetJob cj) {
        String html = buildCarpetHtml(cj);
        String fn   = "CarpetReceipt_" + (cj.client != null ? cj.client.name.replace(" ","_") : "job") + ".html";
        shareHtml(ctx, html, fn);
    }

    /* ─── Carwash receipt HTML ─── */
    private static String buildCarwashHtml(VehicleTransaction vt) {
        String reg    = vt.vehicle != null ? vt.vehicle.registrationNumber : "—";
        String model  = vt.vehicle != null && vt.vehicle.vehicleModel != null ? vt.vehicle.vehicleModel.name : "";
        String branch = vt.branch != null ? vt.branch.name : "";
        String date   = vt.transactionDate != null ? vt.transactionDate.substring(0, 10) : DateUtil.toDateOnly();
        String status = vt.paymentStatus != null ? vt.paymentStatus.toUpperCase() : "PENDING";

        StringBuilder serviceRows = new StringBuilder();
        if (vt.serviceLines != null) {
            for (VehicleTransaction.ServiceLine sl : vt.serviceLines) {
                String svcName = sl.service != null ? sl.service.name : "—";
                // Attendants for this service
                StringBuilder attNames = new StringBuilder();
                if (sl.attendants != null) {
                    for (int i = 0; i < sl.attendants.size(); i++) {
                        if (i > 0) attNames.append(", ");
                        VehicleTransaction.AttendantData a = sl.attendants.get(i);
                        if (a.attendant != null) attNames.append(a.attendant.firstName).append(" ").append(a.attendant.lastName);
                    }
                }
                serviceRows.append(String.format(
                    "<tr><td>%s</td><td class='sub'>%s</td><td class='amt'>KES %.0f</td></tr>",
                    svcName, attNames.length() > 0 ? attNames : "—", sl.unitPrice));
            }
        }

        String payStatusClass = "PAID".equals(status) || "COMPLETE".equals(status) ? "green" : "red";

        return "<!DOCTYPE html><html><head><meta charset='UTF-8'>" +
            "<meta name='viewport' content='width=device-width,initial-scale=1'>" +
            "<style>" +
            "body{font-family:Arial,sans-serif;max-width:400px;margin:0 auto;padding:20px;color:#222;}" +
            ".header{background:#E8001D;color:#fff;padding:20px;text-align:center;border-radius:12px 12px 0 0;}" +
            ".header h1{font-size:36px;margin:0;letter-spacing:6px;}" +
            ".header p{margin:4px 0;font-size:12px;opacity:.8;letter-spacing:2px;}" +
            ".body{border:1px solid #eee;padding:20px;}" +
            ".vehicle-box{background:#F5E8E8;border-radius:8px;padding:14px;margin-bottom:16px;text-align:center;}" +
            ".reg{font-size:28px;font-weight:bold;letter-spacing:4px;color:#E8001D;font-family:monospace;}" +
            ".model{font-size:13px;color:#888;letter-spacing:2px;margin-top:4px;}" +
            "table{width:100%;border-collapse:collapse;margin:12px 0;}" +
            "th{background:#f5f5f5;padding:8px;font-size:11px;text-align:left;letter-spacing:1px;}" +
            "td{padding:8px;border-bottom:1px solid #f0e8e8;font-size:13px;}" +
            "td.amt{text-align:right;font-weight:bold;}" +
            "td.sub{font-size:11px;color:#888;}" +
            ".total-row{background:#E8001D;color:#fff;}" +
            ".total-row td{font-size:15px;font-weight:bold;letter-spacing:1px;}" +
            ".status{display:inline-block;padding:4px 14px;border-radius:20px;font-size:11px;font-weight:bold;letter-spacing:2px;}" +
            ".green{background:#E8FFE8;color:#007730;}" +
            ".red{background:#FFE8E8;color:#C0001A;}" +
            ".footer{text-align:center;padding:16px;font-size:11px;color:#aaa;}" +
            "</style></head><body>" +
            "<div class='header'><h1>LEX</h1>" +
            "<p>CARWASH &amp; CARPET CLEANERS</p>" +
            "<p>" + branch.toUpperCase() + "</p></div>" +
            "<div class='body'>" +
            "<div class='vehicle-box'>" +
            "<div class='reg'>" + reg + "</div>" +
            "<div class='model'>" + model + "</div>" +
            "</div>" +
            "<p style='font-size:11px;color:#888;'>Date: <b>" + date + "</b> &nbsp;|&nbsp; " +
            "Branch: <b>" + branch + "</b></p>" +
            "<table><thead><tr><th>SERVICE</th><th>ATTENDANT</th><th>AMOUNT</th></tr></thead>" +
            "<tbody>" + serviceRows +
            "<tr class='total-row'><td colspan='2'>TOTAL</td><td class='amt'>" + FormatUtil.currency(vt.totalAmount) + "</td></tr>" +
            "<tr><td colspan='2' style='font-size:11px;color:#666;'>Amount Paid</td><td class='amt' style='color:green;'>" + FormatUtil.currency(vt.amountPaid) + "</td></tr>" +
            (vt.balance > 0 ? "<tr><td colspan='2' style='font-size:11px;color:#C0001A;'>Balance Due</td><td class='amt' style='color:#C0001A;'>" + FormatUtil.currency(vt.balance) + "</td></tr>" : "") +
            "</tbody></table>" +
            "<p style='text-align:center;margin-top:12px;'>" +
            "<span class='status " + payStatusClass + "'>" + status + "</span></p>" +
            "</div>" +
            "<div class='footer'>" +
            "Thank you for choosing Lex Carwash!<br>" +
            "From Your Ride to Your Living Room, We've Got You Covered" +
            "</div></body></html>";
    }

    /* ─── Carpet receipt HTML ─── */
    private static String buildCarpetHtml(CarpetJob cj) {
        String client = cj.client != null ? cj.client.name : "—";
        String phone  = cj.client != null ? cj.client.phone : "";
        String branch = String.valueOf(String.valueOf(cj.branchId) != null);// ? cj.branch.name : "";
        String date   = cj.jobDate != null ? cj.jobDate.substring(0, 10) : DateUtil.toDateOnly();

        // Attendants
        StringBuilder attNames = new StringBuilder();
        if (cj.attendants != null) {
            for (int i = 0; i < cj.attendants.size(); i++) {
                if (i > 0) attNames.append(", ");
                CarpetJob.CarpetAttendant a = cj.attendants.get(i);
                if (a.attendant != null)
                    attNames.append(a.attendant.firstName).append(" ").append(a.attendant.lastName);
            }
        }

        return "<!DOCTYPE html><html><head><meta charset='UTF-8'>" +
            "<meta name='viewport' content='width=device-width,initial-scale=1'>" +
            "<style>" +
            "body{font-family:Arial,sans-serif;max-width:400px;margin:0 auto;padding:20px;color:#222;}" +
            ".header{background:#1E90FF;color:#fff;padding:20px;text-align:center;border-radius:12px 12px 0 0;}" +
            ".header h1{font-size:28px;margin:0;letter-spacing:4px;}" +
            ".body{border:1px solid #eee;padding:20px;}" +
            "table{width:100%;border-collapse:collapse;}" +
            "th{background:#f5f5f5;padding:8px;font-size:11px;}" +
            "td{padding:8px;border-bottom:1px solid #eee;font-size:13px;}" +
            "td.val{font-weight:bold;text-align:right;}" +
            ".total-row{background:#1E90FF;color:#fff;}" +
            ".footer{text-align:center;padding:16px;font-size:11px;color:#aaa;}" +
            "</style></head><body>" +
            "<div class='header'><h1>CARPET RECEIPT</h1>" +
            "<p>LEX CARWASH &amp; CARPET CLEANERS</p></div>" +
            "<div class='body'>" +
            "<table>" +
            "<tr><td>Client</td><td class='val'>" + client + "</td></tr>" +
            "<tr><td>Phone</td><td class='val'>" + phone + "</td></tr>" +
            "<tr><td>Branch</td><td class='val'>" + branch + "</td></tr>" +
            "<tr><td>Date</td><td class='val'>" + date + "</td></tr>" +
            "<tr><td>Carpet Type</td><td class='val'>" + (cj.carpetType != null ? cj.carpetType : "—") + "</td></tr>" +
            "<tr><td>Square Footage</td><td class='val'>" + String.format("%.0f sqft", cj.squareFootage) + "</td></tr>" +
            "<tr><td>Rate</td><td class='val'>KES " + String.format("%.0f/sqft", cj.pricePerSqft) + "</td></tr>" +
            "<tr><td>Attendant(s)</td><td class='val'>" + (attNames.length() > 0 ? attNames : "—") + "</td></tr>" +
            "<tr class='total-row'><td>TOTAL AMOUNT</td><td class='val'>" + FormatUtil.currency(cj.totalAmount) + "</td></tr>" +
            "<tr><td>Amount Paid</td><td class='val'>" + FormatUtil.currency(cj.amountPaid) + "</td></tr>" +
            (cj.balance > 0 ? "<tr><td style='color:#C0001A;'>Balance Due</td><td class='val' style='color:#C0001A;'>" + FormatUtil.currency(cj.balance) + "</td></tr>" : "") +
            "</table></div>" +
            "<div class='footer'>Thank you for choosing Lex Carwash!</div>" +
            "</body></html>";
    }

    private static void shareHtml(Context ctx, String html, String filename) {
        try {
            File dir = new File(ctx.getCacheDir(), "receipts");
            dir.mkdirs();
            File file = new File(dir, filename);
            try (FileWriter fw = new FileWriter(file)) { fw.write(html); }

            Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", file);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/html");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.putExtra(Intent.EXTRA_SUBJECT, "Receipt - Lex Carwash");
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(Intent.createChooser(share, "Share Receipt via…"));
        } catch (Exception e) {
            Toast.makeText(ctx, "Could not generate receipt: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
