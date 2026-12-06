package com.parselbulucu.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_PERMS = 1;
    private static final int REQ_PICK = 2;

    private Switch sw;
    private TextView status;
    private boolean ignoreSwitch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        sw = findViewById(R.id.swAuto);
        status = findViewById(R.id.status);
        Button test = findViewById(R.id.btnTest);
        Button battery = findViewById(R.id.btnBattery);
        Button settings = findViewById(R.id.btnSettings);

        Notifier.ensureChannel(this);

        sw.setChecked(Prefs.enabled(this));
        sw.setOnCheckedChangeListener((b, on) -> {
            if (ignoreSwitch) return;
            if (on) {
                if (hasAllPerms()) enable(); else requestPerms();
            } else {
                Prefs.setEnabled(this, false);
                ImageJobService.cancel(this);
                updateStatus();
            }
        });

        test.setOnClickListener(v -> {
            Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
            pick.setType("image/*");
            startActivityForResult(Intent.createChooser(pick, "Görsel seç"), REQ_PICK);
        });

        battery.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
            catch (Exception e) { openAppSettings(); }
        });

        settings.setOnClickListener(v -> openAppSettings());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Prefs.enabled(this) && ImageJobService.canRead(this)) ImageJobService.schedule(this);
        updateStatus();
    }

    private String readPerm() {
        return Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES
                : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    private boolean granted(String p) {
        return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasAllPerms() {
        boolean read = granted(readPerm());
        boolean notif = Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS);
        return read && notif;
    }

    private void requestPerms() {
        List<String> p = new ArrayList<>();
        p.add(readPerm());
        if (Build.VERSION.SDK_INT >= 34) p.add("android.permission.READ_MEDIA_VISUAL_USER_SELECTED");
        if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS);
        requestPermissions(p.toArray(new String[0]), REQ_PERMS);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode != REQ_PERMS) return;
        if (ImageJobService.canRead(this)) {
            enable();
        } else {
            setSwitch(false);
            status.setText("Fotoğraflara erişim izni verilmedi. \"Uygulama izinleri\" düğmesinden Fotoğraflar → \"Tümüne izin ver\" seç.");
        }
    }

    private void enable() {
        Prefs.setEnabled(this, true);
        Prefs.setLastId(this, Prefs.currentMaxId(this));
        ImageJobService.schedule(this);
        updateStatus();
    }

    private void setSwitch(boolean on) {
        ignoreSwitch = true;
        sw.setChecked(on);
        ignoreSwitch = false;
    }

    private void updateStatus() {
        boolean on = Prefs.enabled(this);
        setSwitch(on);
        StringBuilder s = new StringBuilder();
        if (!on) {
            s.append("Kapalı. Açınca telefona gelen yeni görseller kontrol edilir.");
        } else {
            s.append("Açık ✓  Yeni gelen görsellerde parsel bilgisi bulununca bildirim çıkar.");
            if (!granted(readPerm()))
                s.append("\n\n⚠ Fotoğraflara sadece seçili erişim var. Tüm yeni görselleri görebilmesi için izinlerden \"Tümüne izin ver\" seç.");
            if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS))
                s.append("\n\n⚠ Bildirim izni kapalı; uyarı gösterilemez.");
        }
        status.setText(s.toString());
    }

    private void openAppSettings() {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null));
        startActivity(i);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Intent i = new Intent(this, ShareActivity.class);
            i.setAction(Intent.ACTION_VIEW);
            i.setDataAndType(data.getData(), "image/*");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        }
    }
}
