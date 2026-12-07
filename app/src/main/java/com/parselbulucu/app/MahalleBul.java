package com.parselbulucu.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Görselde Mahalle No yoksa il/ilçe/mahalle adlarından TKGM'den bulur ve sonuca ekler.
 * Bulunan kimlikler telefonda saklanır; aynı mahalle için bir daha internete çıkılmaz.
 * Ana iş parçacığında çağırmayın.
 */
final class MahalleBul {
    private MahalleBul() {}

    static void fill(Context c, ParselParser.Result r) {
        if (r == null || !r.isParsel || !r.get("mahalleNo").isEmpty() || !r.hasPlaceNames()) return;
        String key = "mno|" + ParselParser.norm(r.get("il")) + "|" + ParselParser.norm(r.get("ilce"))
                + "|" + ParselParser.norm(r.get("mahalle"));
        SharedPreferences sp = c.getSharedPreferences("mahalle_no", Context.MODE_PRIVATE);
        String id = sp.getString(key, null);
        if (id == null) {
            id = IdariYapi.findMahalleNo(IdariYapi.HTTP, r.get("il"), r.get("ilce"), r.get("mahalle"));
            if (id != null) sp.edit().putString(key, id).apply();
        }
        if (id != null) {
            r.v.put("mahalleNo", id);
            r.mahalleNoFromNames = true;
        }
    }
}
