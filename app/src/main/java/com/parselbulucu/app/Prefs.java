package com.parselbulucu.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.provider.MediaStore;

final class Prefs {
    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("parsel", Context.MODE_PRIVATE);
    }

    static boolean enabled(Context c) { return sp(c).getBoolean("enabled", false); }
    static void setEnabled(Context c, boolean on) { sp(c).edit().putBoolean("enabled", on).apply(); }

    static long lastId(Context c) { return sp(c).getLong("lastId", Long.MAX_VALUE); }
    static void setLastId(Context c, long id) { sp(c).edit().putLong("lastId", id).apply(); }

    /** Galerideki en son görselin kimliği: açıldığında eski fotoğrafları taramamak için. */
    static long currentMaxId(Context c) {
        String[] proj = {MediaStore.Images.Media._ID};
        try (Cursor cur = c.getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                proj, null, null, MediaStore.Images.Media._ID + " DESC")) {
            if (cur != null && cur.moveToFirst()) return cur.getLong(0);
        } catch (Exception ignored) {
        }
        return 0;
    }
}
