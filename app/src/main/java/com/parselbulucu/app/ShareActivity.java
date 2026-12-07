package com.parselbulucu.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import java.util.ArrayList;

/**
 * Galeride / WhatsApp'ta bir görseli "Paylaş → Parsel Sorgu" ya da "Birlikte aç → Parsel Sorgu"
 * ile gönderince açılır: görseli okur ve "Parsel Sorgu'da açılsın mı?" penceresini gösterir.
 */
public class ShareActivity extends Activity {

    private AlertDialog progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Uri uri = extract(getIntent());
        if (uri == null) { finish(); return; }

        progress = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle("Parsel Sorgu")
                .setMessage("Görsel okunuyor…")
                .setOnCancelListener(d -> finish())
                .show();

        new Thread(() -> {
            ParselParser.Result r = null;
            String err = null;
            try {
                r = Ocr.read(this, uri);
                MahalleBul.fill(this, r);
            } catch (Exception e) {
                err = e.getMessage();
            }
            final ParselParser.Result fr = r;
            final String fe = err;
            runOnUiThread(() -> showResult(fr, fe));
        }).start();
    }

    @SuppressWarnings("deprecation")
    private static Uri extract(Intent in) {
        if (in == null) return null;
        String a = in.getAction();
        if (Intent.ACTION_SEND.equals(a)) {
            Object o = in.getParcelableExtra(Intent.EXTRA_STREAM);
            if (o instanceof Uri) return (Uri) o;
        } else if (Intent.ACTION_SEND_MULTIPLE.equals(a)) {
            ArrayList<Uri> list = in.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (list != null && !list.isEmpty()) return list.get(0);
        }
        if (in.getData() != null) return in.getData();
        ClipData clip = in.getClipData();
        if (clip != null && clip.getItemCount() > 0) return clip.getItemAt(0).getUri();
        return null;
    }

    private void showResult(ParselParser.Result r, String err) {
        if (isFinishing() || isDestroyed()) return;
        if (progress != null) { progress.setOnCancelListener(null); progress.dismiss(); }

        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setOnDismissListener(d -> finish());

        if (r == null) {
            b.setTitle("Görsel okunamadı").setMessage(err == null ? "Bilinmeyen hata" : err)
                    .setPositiveButton("Tamam", null).show();
            return;
        }
        if (!r.isParsel) {
            b.setTitle("Parsel bilgisi bulunamadı")
                    .setMessage("Bu görselde TKGM öznitelik bilgisi (il, ilçe, mahalle, ada, parsel) okunamadı.")
                    .setPositiveButton("Tamam", null).show();
            return;
        }

        String msg = r.summary();
        if (!r.hasLink()) msg += "\n\nMahalle TKGM'de bulunamadı (internet yok ya da ad okunamadı). TKGM açılınca il/ilçe/mahalleyi seçip ada/parseli gir; bilgiler panoya kopyalanacak.";

        b.setTitle("Parsel Sorgu'da açılsın mı?")
                .setMessage(msg)
                .setPositiveButton("Aç", (d, w) -> {
                    if (!r.hasLink()) copy(r);
                    Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse(r.url()));
                    try { startActivity(open); } catch (Exception e) {
                        Toast.makeText(this, "Tarayıcı açılamadı", Toast.LENGTH_LONG).show();
                    }
                })
                .setNeutralButton("Kopyala", (d, w) -> copy(r))
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    private void copy(ParselParser.Result r) {
        ClipboardManager cm = getSystemService(ClipboardManager.class);
        cm.setPrimaryClip(ClipData.newPlainText("Parsel", r.copyText()));
        Toast.makeText(this, "Parsel bilgileri kopyalandı", Toast.LENGTH_SHORT).show();
    }
}
