package com.parselbulucu.app;

import android.Manifest;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

/**
 * Galeriye yeni görsel eklendiğinde (WhatsApp'tan gelen, ekran görüntüsü, indirilen...)
 * Android tarafından uyandırılır; yeni görselleri okur, parsel bilgisi varsa bildirim gösterir.
 */
public class ImageJobService extends JobService {

    static final int JOB_ID = 38394;
    static final int MAX_PER_RUN = 15;

    static void schedule(Context c) {
        JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(c, ImageJobService.class))
                .addTriggerContentUri(new JobInfo.TriggerContentUri(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS))
                .setTriggerContentUpdateDelay(1500)
                .setTriggerContentMaxDelay(6000)
                .build();
        c.getSystemService(JobScheduler.class).schedule(job);
    }

    static void cancel(Context c) {
        c.getSystemService(JobScheduler.class).cancel(JOB_ID);
    }

    static boolean canRead(Context c) {
        String p = Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED) return true;
        return Build.VERSION.SDK_INT >= 34 && c.checkSelfPermission(
                "android.permission.READ_MEDIA_VISUAL_USER_SELECTED") == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            try {
                scan();
            } catch (Throwable ignored) {
            } finally {
                if (Prefs.enabled(this)) schedule(this); // içerik tetikleyicileri tek seferliktir
                jobFinished(params, false);
            }
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }

    private void scan() {
        if (!Prefs.enabled(this) || !canRead(this)) return;
        long last = Prefs.lastId(this);
        if (last == Long.MAX_VALUE) { Prefs.setLastId(this, Prefs.currentMaxId(this)); return; }
        long max = last;
        String[] proj = {MediaStore.Images.Media._ID};
        try (Cursor cur = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, proj,
                MediaStore.Images.Media._ID + ">?", new String[]{String.valueOf(last)},
                MediaStore.Images.Media._ID + " ASC")) {
            if (cur == null) return;
            int done = 0;
            while (cur.moveToNext() && done < MAX_PER_RUN) {
                long id = cur.getLong(0);
                done++;
                max = Math.max(max, id);
                Uri uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
                try {
                    ParselParser.Result r = Ocr.read(this, uri);
                    if (r.isParsel) {
                        MahalleBul.fill(this, r);
                        Notifier.show(this, id, r);
                    }
                } catch (Exception ignored) {
                }
            }
        }
        Prefs.setLastId(this, max);
    }
}
