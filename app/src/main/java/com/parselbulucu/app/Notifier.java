package com.parselbulucu.app;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;

final class Notifier {
    private Notifier() {}

    static final String CHANNEL = "parsel_bulundu";

    static void ensureChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Parsel bulundu",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Görselde TKGM parsel bilgisi bulununca açılır uyarı gösterir");
        nm.createNotificationChannel(ch);
    }

    static void show(Context c, long imageId, ParselParser.Result r) {
        if (Build.VERSION.SDK_INT >= 33
                && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        ensureChannel(c);
        int id = (int) (imageId & 0x7fffffff);

        Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse(r.url()));
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent openPi = PendingIntent.getActivity(c, id, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        String text = r.title() + (r.place().isEmpty() ? "" : " · " + r.place());
        String big = r.summary() + (r.hasLink() ? ""
                : "\n\nMahalle No okunamadı: TKGM'de il/ilçe/mahalleyi elle seçmen gerekecek.");

        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Parsel Sorgu'da açılsın mı?")
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(big))
                .setContentIntent(openPi)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_RECOMMENDATION)
                .addAction(new Notification.Action.Builder((Icon) null, "Parsel Sorgu'da aç", openPi).build())
                .build();
        c.getSystemService(NotificationManager.class).notify(id, n);
    }
}
