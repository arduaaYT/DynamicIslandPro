# Dynamic Island Pro (Samsung Tablet & Telefon + Tüm Android)

Termux üzerinden doğrudan `.apk` olarak derlenebilen, harici kütüphane gerektirmeyen (saf Android SDK) uyarlanabilir Dynamic Island uygulaması.

## Özellikler
- **Cihaz Profili & Otomatik Boyutlandırma (`DeviceProfiler.java`)**:
  - Samsung Galaxy Tablet (One UI), Samsung Galaxy Telefon / Foldable ve diğer Android markalarını (Xiaomi, Pixel, OPPO, OnePlus vb.) otomatik tanır.
  - `DisplayCutout` (kamera deliği/çentik), `smallestScreenWidthDp` ve ekran çözünürlüğüne göre adanın kapalı/açık boyutunu ve kamera hizasını otomatik ayarlar.
- **Cihaz Adı & Canlı Donanım Bilgisi**:
  - Kapalı ve açık modda cihaz adını (`Settings.Global` `device_name` / `Build.MODEL`) gösterir.
  - Pil yüzdesi, şarj durumu, saat, RAM kullanımı, ekran yenileme hızı (`Hz`) ve çözünürlük bilgilerini sunar.
- **Bildirim & Medya Kontrolü**:
  - İsteğe bağlı Bildirim Dinleyicisi ile gelen bildirimleri adada açılır pencere olarak gösterir.
  - Müzik/medya çalarken oynat/duraklat, önceki ve sonraki parça kontrollerini sunar.
- **İnce Ayar Arayüzü**:
  - Ölçek, dikey/yatay konum, saydamlık ve otomatik kapanma süresi ayarlanabilir.

## Termux'ta APK Oluşturma Adımları
1. Zip dosyasını telefona/tablete indirin ve Termux'ta açın:
   ```bash
   unzip DynamicIslandTermux.zip -d DynamicIslandTermux
   cd DynamicIslandTermux
   chmod +x build_termux.sh
   ./build_termux.sh
   ```
2. Derleme tamamlandığında `DynamicIslandPro.apk` oluşur.
3. Kurmak için:
   ```bash
   termux-open DynamicIslandPro.apk
   ```
