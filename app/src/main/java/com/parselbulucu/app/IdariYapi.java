package com.parselbulucu.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * İl, ilçe ve mahalle adlarından TKGM'nin mahalle kimliğini (Parsel Sorgu'daki "Mahalle No") bulur.
 * TKGM'nin Parsel Sorgu sitesinin kendi kullandığı il → ilçe → mahalle listelerini sorgular.
 * Android'e bağımlı değildir; ağ çağrısı yapar, ana iş parçacığında çağırmayın.
 */
public final class IdariYapi {
    private IdariYapi() {}

    /** Listelerden gelen bir kayıt: TKGM kimliği ve adı. */
    public static final class Item {
        public final String id, name;
        public Item(String id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name + "(" + id + ")"; }
    }

    /** Listeleri indiren taraf; testlerde sahtesi verilir. */
    public interface Fetcher {
        String get(String path) throws IOException;
    }

    /** Parsel Sorgu sitesinin kullandığı adresler; ilki olmazsa sıradakine geçilir. */
    static final String[] BASES = {
            "https://cbsapi.tkgm.gov.tr/megsiswebapi.v3.1/api/",
            "https://cbsapi.tkgm.gov.tr/megsiswebapi.v3/api/",
            "https://cbsservis.tkgm.gov.tr/megsiswebapi.v3/api/",
    };

    public static final Fetcher HTTP = path -> {
        IOException last = null;
        for (String base : BASES) {
            try {
                return httpGet(base + path);
            } catch (IOException e) {
                last = e;
            }
        }
        throw last == null ? new IOException("TKGM'ye ulaşılamadı") : last;
    };

    /**
     * Adlardan mahalle kimliğini bulur. Bulamazsa (ad eşleşmedi, internet yok...) null döner.
     */
    public static String findMahalleNo(Fetcher f, String il, String ilce, String mahalle) {
        if (blank(il) || blank(ilce) || blank(mahalle)) return null;
        try {
            Item i = best(parse(f.get("idariYapi/ilListe")), il);
            if (i == null) return null;
            Item c = best(parse(f.get("idariYapi/ilceListe/" + i.id)), ilce);
            if (c == null) return null;
            Item m = best(parse(f.get("idariYapi/mahalleListe/" + c.id)), mahalle);
            return m == null ? null : m.id;
        } catch (Exception e) {
            return null;
        }
    }

    // ---- Liste ayrıştırma -------------------------------------------------------------------

    private static final Pattern PROPS = Pattern.compile("\"properties\"\\s*:\\s*\\{([^{}]*)\\}");
    private static final Pattern TEXT = Pattern.compile("\"(?:text|ad|adi|name)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern ID = Pattern.compile("\"id\"\\s*:\\s*\"?(\\d+)\"?");

    /** TKGM'nin GeoJSON listesinden (features[].properties.{id,text}) kayıtları çıkarır. */
    public static List<Item> parse(String json) {
        List<Item> out = new ArrayList<>();
        if (json == null) return out;
        Matcher pm = PROPS.matcher(json);
        while (pm.find()) {
            String p = pm.group(1);
            Matcher t = TEXT.matcher(p), i = ID.matcher(p);
            if (t.find() && i.find()) out.add(new Item(i.group(1), unescape(t.group(1))));
        }
        return out;
    }

    static String unescape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) { b.append(c); continue; }
            char n = s.charAt(++i);
            switch (n) {
                case 'u':
                    if (i + 4 < s.length()) {
                        try {
                            b.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                            i += 4;
                            break;
                        } catch (NumberFormatException ignored) { }
                    }
                    b.append('u');
                    break;
                case 'n': b.append('\n'); break;
                case 't': b.append('\t'); break;
                default: b.append(n);
            }
        }
        return b.toString();
    }

    // ---- Ad eşleştirme ----------------------------------------------------------------------

    /** Adın sonunda olabilecek, eşleşmede yok sayılan sözcükler. */
    static final Set<String> SUFFIX = new HashSet<>(Arrays.asList(
            "mahallesi", "mahalle", "mah", "mh", "koyu", "koy", "belde", "beldesi",
            "il", "ili", "ilce", "ilcesi"));

    /** "Yeni Mah." → "yeni", "KARAKÖY KÖYÜ" → "karakoy". */
    static String key(String s) {
        String x = s.toLowerCase(Locale.forLanguageTag("tr-TR")).replaceAll("\\(.*?\\)", " ");
        List<String> w = new ArrayList<>();
        for (String p : x.split("[^\\p{L}\\p{N}]+")) {
            String n = ParselParser.norm(p);
            if (!n.isEmpty()) w.add(n);
        }
        while (w.size() > 1 && SUFFIX.contains(w.get(w.size() - 1))) w.remove(w.size() - 1);
        return String.join("", w);
    }

    /**
     * Listeden ada en uygun kaydı seçer: önce birebir, sonra ek sözcükler atılmış hali,
     * en son okuma hatalarına karşı küçük farklarla. Birden çok aday kalırsa null döner.
     */
    public static Item best(List<Item> items, String name) {
        if (items == null || items.isEmpty() || blank(name)) return null;
        String full = ParselParser.norm(name);
        Item one = unique(items, it -> ParselParser.norm(it.name).equals(full));
        if (one != null) return one;
        String k = key(name);
        if (k.isEmpty()) return null;
        one = unique(items, it -> key(it.name).equals(k));
        if (one != null) return one;

        int limit = k.length() <= 4 ? 0 : k.length() <= 8 ? 1 : 2;
        Item bestItem = null;
        int bestD = Integer.MAX_VALUE;
        boolean tie = false;
        for (Item it : items) {
            int d = distance(k, key(it.name));
            if (d < bestD) { bestD = d; bestItem = it; tie = false; }
            else if (d == bestD) tie = true;
        }
        return bestD <= limit && !tie ? bestItem : null;
    }

    private interface Test { boolean ok(Item it); }

    /** Koşula uyan tek kayıt (aynı kimlik tekrar etse de); yoksa ya da birden çoksa null. */
    private static Item unique(List<Item> items, Test t) {
        Item found = null;
        for (Item it : items) {
            if (!t.ok(it)) continue;
            if (found != null && !found.id.equals(it.id)) return null;
            found = it;
        }
        return found;
    }

    static int distance(String a, String b) {
        int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev; prev = cur; cur = tmp;
        }
        return prev[b.length()];
    }

    static boolean blank(String s) { return s == null || s.trim().isEmpty(); }

    // ---- Ağ -----------------------------------------------------------------------------------

    static String httpGet(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(15000);
            c.setRequestProperty("Accept", "application/json, text/plain, */*");
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) ParselBulucu");
            c.setRequestProperty("Origin", "https://parselsorgu.tkgm.gov.tr");
            c.setRequestProperty("Referer", "https://parselsorgu.tkgm.gov.tr/");
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code + " " + url);
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                String body = out.toString(StandardCharsets.UTF_8.name());
                if (parse(body).isEmpty()) throw new IOException("Beklenmeyen yanıt " + url);
                return body;
            }
        } finally {
            c.disconnect();
        }
    }
}
