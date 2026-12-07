# Parsel Bulucu (Android)

Telefona gelen görsellerde (WhatsApp, ekran görüntüsü, galeri) TKGM **Öznitelik Bilgisi**
ekranı varsa "Parsel Sorgu'da açılsın mı?" bildirimi gösterir. Bildirime dokununca
parselsorgu.tkgm.gov.tr o parselle (Mahalle No / Ada / Parsel) açılır.

- Yazı okuma telefonun içinde yapılır (Google ML Kit), görseller hiçbir yere gönderilmez.
- Mahalle No görselde yoksa il, ilçe ve mahalle adlarından TKGM'de bulunur.
- Elle kullanım: görseli aç → Paylaş → **Parsel Sorgu**.

## APK'yı almak — yol 1: GitHub (bilgisayar programı kurmadan)
1. github.com'da ücretsiz hesap aç → **New repository** → ad: `parsel-bulucu` (Private olabilir).
2. **uploading an existing file** bağlantısına tıkla, bu klasörün İÇİNDEKİ her şeyi sürükle
   (gizli `.github` klasörü dahil; görünmüyorsa "Add file → Create new file" ile
   `.github/workflows/apk.yml` adında dosya oluşturup içeriğini yapıştır) → **Commit changes**.
3. **Actions** sekmesi → "APK oluştur" çalışır (~5 dk). Bitince içine gir, en altta
   **ParselBulucu-apk** dosyasını indir, zipten `app-debug.apk` çıkar.
4. APK'yı telefona at (WhatsApp'tan kendine gönderebilirsin), aç → "Bilinmeyen kaynaklara izin ver" → Yükle.

## Yol 2: Android Studio
Klasörü Android Studio ile aç → **Build → Build APK(s)**.

## İlk ayar (telefonda)
1. Parsel Bulucu'yu aç → **Yeni görselleri otomatik kontrol et** anahtarını aç.
2. Fotoğraflar izninde **Tümüne izin ver**, bildirim iznine **İzin ver**.
3. **Pil kısıtlamasını kaldır** → Parsel Bulucu → Kısıtlanmamış.
   Xiaomi/Redmi, Oppo, Realme, Huawei'de ayrıca "Otomatik başlat" izni ver.
4. WhatsApp → Ayarlar → Sohbetler → **Medya görünürlüğü** açık olmalı
   (yoksa WhatsApp görselleri galeriye düşmez, uygulama da göremez).
5. **Galeriden bir görselle dene** ile örnek ekran görüntüsünü test et.

## Bilinen sınırlar
- Uyarı, görsel telefona *geldiği/kaydedildiği* anda çıkar; Android başka uygulamada açık olan
  fotoğrafı görmeye izin vermez. Eski fotoğraflar için Paylaş → Parsel Sorgu kullan.
- Görselde Mahalle No yoksa il/ilçe/mahalle adlarından TKGM'nin listelerinde aranır
  (bunun için internet gerekir; görsel gönderilmez, yalnızca il/ilçe listeleri indirilir).
  Bulunamazsa TKGM ana sayfası açılır, bilgiler panoya kopyalanır.
