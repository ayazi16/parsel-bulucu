package com.parselbulucu.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TKGM "Öznitelik Bilgisi" ekran görüntüsünden okunan metin satırlarını
 * (konumlarıyla birlikte) alan/değer çiftlerine çevirir. Android'e bağımlı değildir.
 */
public final class ParselParser {

    public static final class Line {
        public final String text;
        public final int l, t, r, b;
        public Line(String text, int l, int t, int r, int b) {
            this.text = text == null ? "" : text; this.l = l; this.t = t; this.r = r; this.b = b;
        }
        int cy() { return (t + b) / 2; }
        int h() { return Math.max(1, b - t); }
    }

    public static final class Result {
        public final Map<String, String> v = new LinkedHashMap<>();
        public boolean isParsel;
        /** Mahalle No görselde yoktu; il/ilçe/mahalle adlarından TKGM'den bulundu. */
        public boolean mahalleNoFromNames;

        /** İl, ilçe ve mahalle adları okunduysa Mahalle No bunlardan bulunabilir. */
        public boolean hasPlaceNames() {
            return !get("il").isEmpty() && !get("ilce").isEmpty() && !get("mahalle").isEmpty();
        }

        public String get(String k) { String s = v.get(k); return s == null ? "" : s; }

        public boolean hasLink() {
            return !get("mahalleNo").isEmpty() && !get("ada").isEmpty() && !get("parsel").isEmpty();
        }

        public String url() {
            if (!hasLink()) return "https://parselsorgu.tkgm.gov.tr/";
            return "https://parselsorgu.tkgm.gov.tr/#ara/idari/" + get("mahalleNo") + "/" + get("ada")
                    + "/" + get("parsel") + "/" + System.currentTimeMillis();
        }

        public String title() { return "Ada " + get("ada") + " / Parsel " + get("parsel"); }

        public String place() { return join(" / ", get("il"), get("ilce"), get("mahalle")); }

        public String summary() {
            StringBuilder s = new StringBuilder();
            s.append(title());
            String p = place();
            if (!p.isEmpty()) s.append("\n").append(p);
            if (!get("mevkii").isEmpty()) s.append("\nMevkii: ").append(get("mevkii"));
            String a = join(" · ", get("alan").isEmpty() ? "" : get("alan") + " m²", get("nitelik"));
            if (!a.isEmpty()) s.append("\n").append(a);
            if (!get("mahalleNo").isEmpty()) s.append("\nMahalle No: ").append(get("mahalleNo"))
                    .append(mahalleNoFromNames ? " (adlardan bulundu)" : "");
            return s.toString();
        }

        public String copyText() {
            return "İl: " + get("il") + "\nİlçe: " + get("ilce") + "\nMahalle/Köy: " + get("mahalle")
                    + "\nMahalle No: " + get("mahalleNo") + "\nAda: " + get("ada") + "\nParsel: " + get("parsel")
                    + "\nTapu Alanı: " + get("alan") + "\nNitelik: " + get("nitelik") + "\nMevkii: " + get("mevkii")
                    + (hasLink() ? "\nKonum: " + url() : "");
        }
    }

    static final String[] KEYS = {"il", "ilce", "mahalle", "mahalleNo", "ada", "parsel", "alan", "nitelik", "mevkii"};
    static final String[][] VARIANTS = {
            {"il"}, {"ilce"}, {"mahallekoy", "mahalle"}, {"mahalleno", "mahallenumarasi"},
            {"ada", "adano"}, {"parsel", "parselno"}, {"tapualani", "yuzolcumu"},
            {"nitelik", "niteligi"}, {"mevkii", "mevki"}
    };

    static boolean numeric(String k) { return k.equals("mahalleNo") || k.equals("ada") || k.equals("parsel"); }

    static String join(String sep, String... parts) {
        StringBuilder b = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isEmpty()) continue;
            if (b.length() > 0) b.append(sep);
            b.append(p);
        }
        return b.toString();
    }

    public static String norm(String s) {
        String x = s.toLowerCase(Locale.forLanguageTag("tr-TR"));
        StringBuilder b = new StringBuilder();
        for (char c : x.toCharArray()) {
            switch (c) {
                case 'ı': case 'î': b.append('i'); break;
                case 'ç': b.append('c'); break;
                case 'ş': b.append('s'); break;
                case 'ğ': b.append('g'); break;
                case 'ö': b.append('o'); break;
                case 'ü': case 'û': b.append('u'); break;
                case 'â': b.append('a'); break;
                default:
                    if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) b.append(c);
            }
        }
        return b.toString();
    }

    static int keyFor(String normed) {
        for (int i = 0; i < VARIANTS.length; i++)
            for (String v : VARIANTS[i]) if (v.equals(normed)) return i;
        return -1;
    }

    static void put(Result r, String k, String raw) {
        if (r.v.containsKey(k) || raw == null) return;
        String s = raw.trim().replaceFirst("^[:=\\-\\s]+", "");
        if (numeric(k)) {
            if (!s.matches(".*\\d.*")) return;
            s = s.replaceAll("[Oo]", "0").replaceAll("[Il|İı]", "1").replaceAll("\\D", "");
            if (s.isEmpty() || s.length() > 8) return;
        } else if (k.equals("alan")) {
            s = s.replaceAll("(?i)\\s*m\\s*[2²]$", "").trim();
        }
        if (!s.isEmpty()) r.v.put(k, s);
    }

    public static Result parse(List<Line> lines, String fullText) {
        Result res = new Result();
        if (lines == null) lines = new ArrayList<>();
        int n = lines.size();
        int[] labelOf = new int[n];
        Arrays.fill(labelOf, -1);
        for (int i = 0; i < n; i++) labelOf[i] = keyFor(norm(lines.get(i).text));

        // 1) Tablo düzeni: etiketin sağında, aynı hizadaki en yakın satır değerdir.
        for (int i = 0; i < n; i++) {
            if (labelOf[i] < 0) continue;
            Line L = lines.get(i);
            int best = -1, bestDx = Integer.MAX_VALUE;
            for (int j = 0; j < n; j++) {
                if (j == i || labelOf[j] >= 0) continue;
                Line c = lines.get(j);
                if (c.l < L.l + (L.r - L.l) / 2) continue;
                int tol = Math.max(L.h(), c.h()) * 3 / 4;
                if (Math.abs(c.cy() - L.cy()) > tol) continue;
                int dx = c.l - L.r;
                if (dx < bestDx) { bestDx = dx; best = j; }
            }
            if (best >= 0) put(res, KEYS[labelOf[i]], lines.get(best).text);
        }

        // 2) Aynı satırda "Ada 286" gibi yazılmışsa.
        for (int i = 0; i < n; i++) {
            if (labelOf[i] >= 0) continue;
            String[] w = lines.get(i).text.trim().split("\\s+");
            for (int c = Math.min(2, w.length - 1); c >= 1; c--) {
                int k = keyFor(norm(String.join(" ", Arrays.copyOfRange(w, 0, c))));
                if (k >= 0) {
                    put(res, KEYS[k], String.join(" ", Arrays.copyOfRange(w, c, w.length)));
                    break;
                }
            }
        }

        // 3) Son çare: düz metinde arama.
        String ft = fullText == null ? "" : fullText;
        regex(res, "mahalleNo", ft, "(?iu)mahalle\\s*no\\.?\\s*[:\\n]?\\s*([0-9OoIl]{3,8})");
        regex(res, "ada", ft, "(?iu)(?:^|\\s)ada\\s*(?:no)?\\s*[:\\n]?\\s*([0-9OoIl]{1,7})\\b");
        regex(res, "parsel", ft, "(?iu)parsel\\s*(?:no)?\\s*[:\\n]?\\s*([0-9OoIl]{1,7})\\b");

        String nf = norm(ft);
        res.isParsel = !res.get("ada").isEmpty() && !res.get("parsel").isEmpty()
                && (!res.get("mahalleNo").isEmpty() || nf.contains("oznitelik") || nf.contains("tapualani")
                    || nf.contains("mahallekoy") || res.hasPlaceNames());
        return res;
    }

    static void regex(Result r, String k, String text, String pattern) {
        if (r.v.containsKey(k)) return;
        Matcher m = Pattern.compile(pattern).matcher(text);
        if (m.find()) put(r, k, m.group(1));
    }
}
