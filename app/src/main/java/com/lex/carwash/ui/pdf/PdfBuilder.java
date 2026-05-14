package com.lex.carwash.ui.pdf;

import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.util.Log;
import android.widget.Toast;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;
import com.lex.carwash.R;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;

/**
 * PdfBuilder — fluent, reusable iText5 PDF generator for Lex Carwash.
 *
 * Usage (any screen):
 *   new PdfBuilder(context)
 *       .title("VEHICLE STATEMENT")
 *       .subtitle("KBZ 123A  ·  Jan–Apr 2026")
 *       .columns(new String[]{"DATE","SERVICE","DEBIT","CREDIT","BALANCE"},
 *                new float[] { 1.8f,  3f,     1.4f,  1.4f,   1.4f })
 *       .rows(myDataRows)          // List<String[]>
 *       .totals(new String[]{"","TOTALS","5,000","3,500","1,500"})
 *       .build("stmt_KBZ123.pdf",
 *              file -> PdfBuilder.share(ctx, file, "Vehicle Statement"));
 */
public class PdfBuilder {

    private static final String TAG = "PdfBuilder";
    private static final String FILE_PROVIDER = "com.lex.carwash.fileprovider";

    // ── Brand colours ────────────────────────────────────────────────────────
    private static final BaseColor RED     = new BaseColor(0xE8, 0x00, 0x1D);
    private static final BaseColor RED_ALT = new BaseColor(0xFF, 0xEE, 0xEE);
    private static final BaseColor GRAY    = new BaseColor(0x44, 0x44, 0x44);

    // ── Fonts ────────────────────────────────────────────────────────────────
    private static final Font F_HDR   = new Font(Font.FontFamily.HELVETICA,   16, Font.BOLD,   RED);
    private static final Font F_SUB   = new Font(Font.FontFamily.TIMES_ROMAN, 10, Font.NORMAL, GRAY);
    private static final Font F_DATE  = new Font(Font.FontFamily.TIMES_ROMAN,  8, Font.NORMAL, GRAY);
    private static final Font F_COL   = new Font(Font.FontFamily.HELVETICA,    9, Font.BOLD,   BaseColor.WHITE);
    private static final Font F_CELL  = new Font(Font.FontFamily.TIMES_ROMAN,  9, Font.NORMAL, BaseColor.BLACK);
    private static final Font F_CELA  = new Font(Font.FontFamily.TIMES_ROMAN,  9, Font.NORMAL, new BaseColor(0x22,0x22,0x44));
    private static final Font F_TOT   = new Font(Font.FontFamily.TIMES_ROMAN, 10, Font.BOLD,   RED);
    private static final Font F_FOOT  = new Font(Font.FontFamily.TIMES_ROMAN,  8, Font.ITALIC, GRAY);

    // ── Builder fields ───────────────────────────────────────────────────────
    private final Context ctx;
    private String   title    = "REPORT";
    private String   subtitle = "";
    private String[] cols;
    private float[]  widths;
    private final List<String[]> dataRows = new ArrayList<>();
    private String[] totalRow;
    private boolean  landscape = false;

    public PdfBuilder(Context ctx) { this.ctx = ctx; }

    public PdfBuilder title(String t)              { this.title     = t;      return this; }
    public PdfBuilder subtitle(String s)           { this.subtitle  = s;      return this; }
    public PdfBuilder landscape()                  { this.landscape = true;   return this; }
    public PdfBuilder columns(String[] c, float[] w){ this.cols = c; this.widths = w; return this; }
    public PdfBuilder rows(List<String[]> r)        { dataRows.addAll(r);     return this; }
    public PdfBuilder row(String[] r)               { dataRows.add(r);        return this; }
    public PdfBuilder totals(String[] r)            { this.totalRow  = r;     return this; }

    public interface Done { void onFile(File f); }

    /** Runs on background thread; calls {@code done} on main thread. */
    public void build(String filename, Done done) {
        new Thread(() -> {
            try {
                File dir  = new File(ctx.getFilesDir(), "exports");
                if (!dir.exists()) dir.mkdirs();
                File file = new File(dir, filename);
                generate(file);
                new android.os.Handler(android.os.Looper.getMainLooper())
                        .post(() -> { if (done != null) done.onFile(file); });
            } catch (Exception e) {
                Log.e(TAG, "PDF error", e);
                new android.os.Handler(android.os.Looper.getMainLooper())
                        .post(() -> Toast.makeText(ctx, "PDF: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    // ── Generation ───────────────────────────────────────────────────────────
    private void generate(File file) throws Exception {
        Document doc = new Document();
        doc.setMargins(24, 24, 32, 48);
        doc.setPageSize(landscape ? PageSize.A4.rotate() : PageSize.A4);
        PdfWriter writer = PdfWriter.getInstance(doc, new FileOutputStream(file));
        writer.setFullCompression();
        writer.setPageEvent(new Footer(title));
        doc.open();
        addLetterhead(doc);
        addTitleBar(doc);
        gap(doc);
        if (cols != null) doc.add(dataTable());
        gap(doc);
        addSignLine(doc);
        doc.close();
    }

    // ── Letterhead (logo or text fallback) ───────────────────────────────────
    private void addLetterhead(Document doc) throws Exception {
        PdfPTable t = new PdfPTable(new float[]{1f, 4f, 1f});
        t.setWidthPercentage(100);
        t.getDefaultCell().setBorder(PdfPCell.NO_BORDER);

        t.addCell(emptyCell());

        PdfPCell centre = new PdfPCell();
        centre.setBorder(PdfPCell.NO_BORDER);
        centre.setHorizontalAlignment(Element.ALIGN_CENTER);
        try {
            Drawable d = ContextCompat.getDrawable(ctx, R.drawable.header);
            if (d instanceof BitmapDrawable) {
                Bitmap bmp = ((BitmapDrawable) d).getBitmap();
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                bmp.compress(Bitmap.CompressFormat.PNG, 90, baos);
                Image img = Image.getInstance(baos.toByteArray());
                img.scaleToFit(260, 70);
                centre.addElement(img);
            }
        } catch (Exception ignored) {
            centre.addElement(new Paragraph("LEX CAR & CARPET CLEANERS", F_HDR));
        }
        t.addCell(centre);
        t.addCell(emptyCell());
        doc.add(t);

        // Red bottom line
        PdfPTable line = new PdfPTable(1);
        line.setWidthPercentage(100);
        PdfPCell lc = new PdfPCell(new Phrase(" "));
        lc.setBorderWidthBottom(2f); lc.setBorderColorBottom(RED);
        lc.setBorderWidthTop(0); lc.setBorderWidthLeft(0); lc.setBorderWidthRight(0);
        lc.setPaddingBottom(4f);
        line.addCell(lc);
        doc.add(line);
        gap(doc);
    }

    // ── Title bar ────────────────────────────────────────────────────────────
    private void addTitleBar(Document doc) throws DocumentException {
        PdfPTable t = new PdfPTable(new float[]{5f, 2f});
        t.setWidthPercentage(100);

        PdfPCell left = new PdfPCell();
        left.setBorderWidthBottom(1.5f); left.setBorderColorBottom(RED);
        left.setBorderWidthTop(0); left.setBorderWidthLeft(0); left.setBorderWidthRight(0);
        left.setPaddingBottom(5f);
        left.addElement(new Paragraph(title, F_HDR));
        if (!subtitle.isEmpty()) left.addElement(new Paragraph(subtitle, F_SUB));
        t.addCell(left);

        String stamp = new SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(new Date());
        PdfPCell right = new PdfPCell(new Phrase("Printed: " + stamp, F_DATE));
        right.setHorizontalAlignment(Element.ALIGN_RIGHT);
        right.setVerticalAlignment(Element.ALIGN_BOTTOM);
        right.setBorderWidthBottom(1.5f); right.setBorderColorBottom(RED);
        right.setBorderWidthTop(0); right.setBorderWidthLeft(0); right.setBorderWidthRight(0);
        right.setPaddingBottom(5f);
        t.addCell(right);
        doc.add(t);
    }

    // ── Data table ───────────────────────────────────────────────────────────
    private PdfPTable dataTable() throws DocumentException {
        PdfPTable t = new PdfPTable(widths);
        t.setWidthPercentage(100);
        t.setHeaderRows(1);

        for (String h : cols) {
            PdfPCell c = new PdfPCell(new Phrase(h, F_COL));
            c.setBackgroundColor(RED); c.setBorder(Rectangle.NO_BORDER);
            c.setHorizontalAlignment(Element.ALIGN_CENTER);
            c.setVerticalAlignment(Element.ALIGN_MIDDLE);
            c.setPadding(5f);
            t.addCell(c);
        }

        boolean alt = false;
        for (String[] row : dataRows) {
            BaseColor bg = alt ? RED_ALT : BaseColor.WHITE;
            for (int i = 0; i < cols.length; i++) {
                String val = (i < row.length) ? row[i] : "";
                // Right-align last 3 columns (amounts)
                int align = (cols.length > 3 && i >= cols.length - 3)
                        ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT;
                PdfPCell c = new PdfPCell(new Phrase(val, alt ? F_CELA : F_CELL));
                c.setBackgroundColor(bg); c.setBorder(Rectangle.NO_BORDER);
                c.setHorizontalAlignment(align); c.setVerticalAlignment(Element.ALIGN_MIDDLE);
                c.setPaddingTop(4f); c.setPaddingBottom(4f);
                c.setPaddingLeft(3f); c.setPaddingRight(3f);
                t.addCell(c);
            }
            alt = !alt;
        }

        if (totalRow != null) {
            BaseColor tot = new BaseColor(0xFF, 0xF0, 0xF0);
            for (int i = 0; i < cols.length; i++) {
                String val = (i < totalRow.length) ? totalRow[i] : "";
                int align = (cols.length > 3 && i >= cols.length - 3)
                        ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT;
                PdfPCell c = new PdfPCell(new Phrase(val, F_TOT));
                c.setBackgroundColor(tot);
                c.setBorderWidthTop(1.2f); c.setBorderColorTop(RED);
                c.setBorderWidthBottom(0); c.setBorderWidthLeft(0); c.setBorderWidthRight(0);
                c.setHorizontalAlignment(align); c.setPadding(5f);
                t.addCell(c);
            }
        }
        return t;
    }

    // ── Signature line ───────────────────────────────────────────────────────
    private void addSignLine(Document doc) throws DocumentException {
        PdfPTable t = new PdfPTable(new float[]{2f, 2f, 2f});
        t.setWidthPercentage(100);
        t.addCell(emptyCell()); t.addCell(emptyCell());
        PdfPCell sig = new PdfPCell(new Phrase("Authorised Signatory", F_DATE));
        sig.setHorizontalAlignment(Element.ALIGN_CENTER);
        sig.setBorderWidthTop(0.8f); sig.setBorderColorTop(GRAY);
        sig.setBorderWidthBottom(0); sig.setBorderWidthLeft(0); sig.setBorderWidthRight(0);
        sig.setPaddingTop(5f);
        t.addCell(sig);
        doc.add(t);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────
    private static PdfPCell emptyCell() {
        PdfPCell c = new PdfPCell(new Phrase(""));
        c.setBorder(PdfPCell.NO_BORDER);
        return c;
    }
    private static void gap(Document doc) throws DocumentException {
        doc.add(new Paragraph(" "));
    }

    /** Share a generated PDF file via system share sheet. */
    public static void share(Context ctx, File file, String subject) {
        try {
            Uri uri = FileProvider.getUriForFile(ctx, FILE_PROVIDER, file);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("application/pdf");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.putExtra(Intent.EXTRA_SUBJECT, subject);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(Intent.createChooser(i, "Share " + subject));
        } catch (Exception e) {
            Toast.makeText(ctx, "Share failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    /** Share a CSV file via system share sheet. */
    public static void shareCsv(Context ctx, File file, String subject) {
        try {
            Uri uri = FileProvider.getUriForFile(ctx, FILE_PROVIDER, file);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/csv");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.putExtra(Intent.EXTRA_SUBJECT, subject);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(Intent.createChooser(i, "Export " + subject));
        } catch (Exception e) {
            Toast.makeText(ctx, "Export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    // ── Page footer ──────────────────────────────────────────────────────────
    static class Footer extends PdfPageEventHelper {
        private final String title;
        Footer(String t) { this.title = t; }
        @Override
        public void onEndPage(PdfWriter w, Document doc) {
            try {
                PdfPTable t = new PdfPTable(new float[]{5f, 1f});
                t.setTotalWidth(doc.getPageSize().getWidth()
                        - doc.leftMargin() - doc.rightMargin());

                Font ft = new Font(Font.FontFamily.TIMES_ROMAN, 7, Font.ITALIC,
                        new BaseColor(0x88, 0x88, 0x88));
                BaseColor red = new BaseColor(0xE8, 0x00, 0x1D);

                PdfPCell lc = new PdfPCell(new Phrase("Lex Car & Carpet Cleaners  ·  " + title, ft));
                lc.setBorderWidthTop(0.5f); lc.setBorderColorTop(red);
                lc.setBorderWidthBottom(0); lc.setBorderWidthLeft(0); lc.setBorderWidthRight(0);
                lc.setPaddingTop(3f);
                t.addCell(lc);

                PdfPCell rc = new PdfPCell(new Phrase("Page " + w.getPageNumber(), ft));
                rc.setHorizontalAlignment(Element.ALIGN_RIGHT);
                rc.setBorderWidthTop(0.5f); rc.setBorderColorTop(red);
                rc.setBorderWidthBottom(0); rc.setBorderWidthLeft(0); rc.setBorderWidthRight(0);
                rc.setPaddingTop(3f);
                t.addCell(rc);

                t.writeSelectedRows(0, -1,
                        doc.leftMargin(), doc.bottomMargin() + 5, w.getDirectContent());
            } catch (Exception ignored) {}
        }
    }
}