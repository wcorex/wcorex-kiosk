# WCoreX Yıkama Kiosk (Android / Pavo)

Pavo cihazına kurulan satış ekranı. Ekranın kendisi WCoreX'tedir (`https://wcorex.com/kiosk`); bu uygulama tam ekran, kilitli bir kabuktur.

## Nasıl çalışır
1. **İlk açılış:** işletme yöneticisi e-posta + şifreyle bir kez giriş yapar. Cihazda yönetim oturumu **açılmaz**.
2. **Makine seçimi:** kiosk hangi yıkama makinesine (Dış API anahtarına) satış yapacak; görünüm (Açık / Koyu / Cihaza göre); çıkış PIN'i.
3. **Satış ekranı:** yalnız o makinenin programları. Müşteri seçer → WCoreX ödeme isteğini Pavo UniCloud ile bu cihaza gönderir → Pavo ödeme ekranı açılır → sonuç kioskta görünür.
4. **Makine (PLC):** ödemeyi mevcut Yıkama API'sinden görür (`GET /api/v1/yikama/satislar?durum=ODENDI&teslimEdilmemis=true`), yıkamayı başlatınca `POST /api/v1/yikama/satislar/{id}/teslim`.

Uygulama yalnız `/kiosk` adreslerini açar; panel ve başka siteler engellenir. Geri tuşu kapalıdır.
**Ekran sabitleme (lock task) bilerek kullanılmaz:** sabitleme Pavo'nun ödeme ekranının açılmasını engeller.

## Derleme
**Android Studio:** klasörü açın → Gradle eşitlemesi biter → *Build › Build APK(s)*.
Komut satırı: `gradle assembleRelease` (Gradle 8.7, JDK 17). Test sunucusu için: `gradle assembleRelease -PkioskUrl=https://test.wcorex.com/kiosk`.

**GitHub Actions:** depoya gönderin → *Actions › APK derle › Run workflow* → çıktı "WCoreX-Kiosk-apk".

**İmza:** dağıtımdan önce kendi anahtarınızla imzalayın. Kök klasöre `keystore.properties` (depoya koymayın):
```
storeFile=kiosk.jks
storePassword=…
keyAlias=wcorex-kiosk
keyPassword=…
```
Anahtar oluşturma: `keytool -genkeypair -v -keystore kiosk.jks -alias wcorex-kiosk -keyalg RSA -keysize 2048 -validity 10000`.
Actions için aynı bilgileri depo sırlarına girin: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Anahtar yoksa APK deneme anahtarıyla imzalanır (yalnız test için). **Aynı anahtarı saklayın**; güncellemeler aynı anahtarla imzalanmazsa cihaza kurulmaz.

## Pavo cihazına kurulum
1. APK'yı Pavo'nun izin verdiği yöntemle yükleyin.
2. Uygulamayı açın → yönetici girişi → makine seçimi → *Kiosku başlat*.
3. Ana ekran tuşuna basın → "WCoreX Kiosk"u **Her zaman** seçin (cihaz izin veriyorsa). Cihaz açılınca da kendiliğinden başlar.
4. Panelde Hızlı Satış › Ayarlar › Dış API › **Kiosk cihazları** listesinde görünür; buradan bağlantı kaldırılabilir.

## Kiosktan çıkış
Satış ekranında üstteki makine adına **3 saniye basılı tutun** → yönetici PIN'i → Android Ayarları açılır (ana ekran seçimini değiştirebilirsiniz).
