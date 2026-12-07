package com.parselbulucu.app;

import static org.junit.Assert.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class IdariYapiTest {

    private static String fc(String... idText) {
        StringBuilder b = new StringBuilder("{\"type\":\"FeatureCollection\",\"features\":[");
        for (int i = 0; i < idText.length; i += 2) {
            if (i > 0) b.append(',');
            b.append("{\"type\":\"Feature\",\"geometry\":{\"type\":\"Polygon\",\"coordinates\":[[[32.1,39.9],[32.2,39.9]]]},")
                    .append("\"properties\":{\"text\":\"").append(idText[i + 1]).append("\",\"id\":")
                    .append(idText[i]).append("}}");
        }
        return b.append("]}").toString();
    }

    private static IdariYapi.Item it(String id, String name) { return new IdariYapi.Item(id, name); }

    @Test
    public void parsesGeoJsonList() {
        List<IdariYapi.Item> l = IdariYapi.parse(fc("6", "ANKARA", "34", "\\u0130STANBUL"));
        assertEquals(2, l.size());
        assertEquals("6", l.get(0).id);
        assertEquals("ANKARA", l.get(0).name);
        assertEquals("İSTANBUL", l.get(1).name);
    }

    @Test
    public void parsesIdBeforeText() {
        List<IdariYapi.Item> l = IdariYapi.parse("{\"features\":[{\"properties\":{\"id\":\"77\",\"text\":\"Yeni\"}}]}");
        assertEquals(1, l.size());
        assertEquals("77", l.get(0).id);
        assertEquals("Yeni", l.get(0).name);
    }

    @Test
    public void matchesIgnoringCaseAccentsAndSuffix() {
        List<IdariYapi.Item> l = Arrays.asList(it("1", "Kızılay"), it("2", "Kocatepe"), it("3", "Yenişehir"));
        assertEquals("1", IdariYapi.best(l, "KIZILAY").id);
        assertEquals("1", IdariYapi.best(l, "Kızılay Mahallesi").id);
        assertEquals("3", IdariYapi.best(l, "yenisehir mah.").id);
        assertEquals("2", IdariYapi.best(Arrays.asList(it("2", "KOCATEPE MAHALLESİ")), "Kocatepe").id);
    }

    @Test
    public void toleratesSmallOcrErrors() {
        List<IdariYapi.Item> l = Arrays.asList(it("1", "Bahçelievler"), it("2", "Emek"));
        assertEquals("1", IdariYapi.best(l, "Bahcelievier").id);
        assertNull(IdariYapi.best(l, "Emre")); // kısa adlarda tahmin yok
    }

    @Test
    public void ambiguousOrUnknownGivesNull() {
        List<IdariYapi.Item> l = Arrays.asList(it("1", "Cumhuriyet"), it("2", "Cumhuriyet"));
        assertNull(IdariYapi.best(l, "Cumhuriyet"));
        assertNull(IdariYapi.best(Arrays.asList(it("1", "Kızılay")), "Bambaşka"));
    }

    @Test
    public void mahalleAndKoyWithSameNamePickFullMatch() {
        List<IdariYapi.Item> l = Arrays.asList(it("1", "Karaağaç Mahallesi"), it("2", "Karaağaç Köyü"));
        assertEquals("2", IdariYapi.best(l, "KARAAĞAÇ KÖYÜ").id);
        assertNull(IdariYapi.best(l, "Karaağaç"));
    }

    @Test
    public void findsMahalleNoThroughLists() {
        Map<String, String> api = new HashMap<>();
        api.put("idariYapi/ilListe", fc("23", "Adana", "40", "Ankara"));
        api.put("idariYapi/ilceListe/40", fc("401", "Altındağ", "402", "Çankaya"));
        api.put("idariYapi/mahalleListe/402", fc("150001", "Kızılay", "150002", "Kocatepe"));
        List<String> calls = new ArrayList<>();
        IdariYapi.Fetcher f = p -> {
            calls.add(p);
            String s = api.get(p);
            if (s == null) throw new IOException("404 " + p);
            return s;
        };
        assertEquals("150002", IdariYapi.findMahalleNo(f, "ANKARA", "ÇANKAYA", "KOCATEPE"));
        assertEquals(3, calls.size());
        assertNull(IdariYapi.findMahalleNo(f, "Ankara", "Keçiören", "Kocatepe"));
        assertNull(IdariYapi.findMahalleNo(f, "Ankara", "Çankaya", ""));
    }

    @Test
    public void networkErrorGivesNull() {
        assertNull(IdariYapi.findMahalleNo(p -> { throw new IOException("yok"); }, "Ankara", "Çankaya", "Kızılay"));
    }
}
