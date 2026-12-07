package com.parselbulucu.app;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class ParselParserTest {

    private static ParselParser.Line L(String t, int l, int top) {
        return new ParselParser.Line(t, l, top, l + 10 * t.length(), top + 20);
    }

    /** Öznitelik Bilgisi tablosu: solda etiket, sağda değer; Mahalle No yok. */
    private static List<ParselParser.Line> tableWithoutMahalleNo() {
        return Arrays.asList(
                L("Öznitelik Bilgisi", 0, 0),
                L("İl", 0, 40), L("Ankara", 200, 40),
                L("İlçe", 0, 80), L("Çankaya", 200, 80),
                L("Mahalle/Köy", 0, 120), L("Kızılay", 200, 120),
                L("Ada", 0, 160), L("286", 200, 160),
                L("Parsel", 0, 200), L("5", 200, 200),
                L("Tapu Alanı", 0, 240), L("512,30 m²", 200, 240),
                L("Nitelik", 0, 280), L("Arsa", 200, 280));
    }

    @Test
    public void readsTableWithoutMahalleNo() {
        ParselParser.Result r = ParselParser.parse(tableWithoutMahalleNo(), "Öznitelik Bilgisi\nİl\nAnkara");
        assertEquals("Ankara", r.get("il"));
        assertEquals("Çankaya", r.get("ilce"));
        assertEquals("Kızılay", r.get("mahalle"));
        assertEquals("286", r.get("ada"));
        assertEquals("5", r.get("parsel"));
        assertEquals("512,30", r.get("alan"));
        assertEquals("", r.get("mahalleNo"));
        assertTrue(r.isParsel);
        assertTrue(r.hasPlaceNames());
        assertFalse(r.hasLink());
        assertEquals("https://parselsorgu.tkgm.gov.tr/", r.url());
    }

    @Test
    public void linkUsesMahalleNoOnceKnown() {
        ParselParser.Result r = ParselParser.parse(tableWithoutMahalleNo(), "");
        r.v.put("mahalleNo", "123456");
        r.mahalleNoFromNames = true;
        assertTrue(r.hasLink());
        assertTrue(r.url().startsWith("https://parselsorgu.tkgm.gov.tr/#ara/idari/123456/286/5/"));
        assertTrue(r.summary().contains("Mahalle No: 123456 (adlardan bulundu)"));
    }

    @Test
    public void readsMahalleNoWhenPresent() {
        List<ParselParser.Line> lines = Arrays.asList(
                L("Mahalle No", 0, 0), L("15O42", 200, 0),
                L("Ada", 0, 40), L("12", 200, 40),
                L("Parsel", 0, 80), L("7", 200, 80));
        ParselParser.Result r = ParselParser.parse(lines, "");
        assertEquals("15042", r.get("mahalleNo"));
        assertTrue(r.isParsel);
        assertTrue(r.url().startsWith("https://parselsorgu.tkgm.gov.tr/#ara/idari/15042/12/7/"));
    }

    @Test
    public void readsInlineLabels() {
        List<ParselParser.Line> lines = Arrays.asList(
                new ParselParser.Line("Ada 101", 0, 0, 100, 20),
                new ParselParser.Line("Parsel 3", 0, 40, 100, 60));
        ParselParser.Result r = ParselParser.parse(lines, "Tapu Alanı");
        assertEquals("101", r.get("ada"));
        assertEquals("3", r.get("parsel"));
        assertTrue(r.isParsel);
    }

    @Test
    public void plainPhotoIsNotParsel() {
        ParselParser.Result r = ParselParser.parse(
                Arrays.asList(new ParselParser.Line("Merhaba dünya", 0, 0, 100, 20)), "Merhaba dünya");
        assertFalse(r.isParsel);
    }

    @Test
    public void normFoldsTurkish() {
        assertEquals("cankayaisiksogut", ParselParser.norm("Çankaya Işık Söğüt"));
        assertEquals("mahallekoy", ParselParser.norm("Mahalle/Köy"));
    }
}
