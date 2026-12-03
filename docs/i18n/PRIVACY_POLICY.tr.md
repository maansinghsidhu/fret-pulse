# FretPulse — Gizlilik Politikası

**Son Güncelleme:** 2026-12-03 · **Paket Kimliği:** `io.appfactory.fretpulse`

> **Diller:** [English](../../PRIVACY_POLICY.md) | [Español](PRIVACY_POLICY.es.md) | [Português (Brasil)](PRIVACY_POLICY.pt-BR.md) | [Français](PRIVACY_POLICY.fr.md) | [Deutsch](PRIVACY_POLICY.de.md) | [Italiano](PRIVACY_POLICY.it.md) | [日本語](PRIVACY_POLICY.ja.md) | [한국어](PRIVACY_POLICY.ko.md) | [简体中文](PRIVACY_POLICY.zh-CN.md) | [हिन्दी](PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](PRIVACY_POLICY.id.md) | **Türkçe** | [العربية](PRIVACY_POLICY.ar.md)

## 1. %100 Cihaz İçi Ses ve DSP İşleme
Akort perde algılama (YIN/MPM), metronom sentezi, WSOLA zaman esnetme ve transpoz, FFT kromagram akor/ton/BPM çıkarımı ve HPSS kanal ayrıştırma **%100 cihazınızda çalışır**. Mikrofon sesi ve içe aktarılan çalışma parçaları telefonunuzdan asla dışarı çıkmaz.

## 2. Sıfır Reklam ve Sıfır İzleyici
FretPulse hiçbir **reklam SDK\'sı**, **davranışsal analitik** veya **üçüncü taraf izleme kütüphanesi** içermez.

## 3. Açık Kaynak Çevrimdışı Mod (`foss` Sürümü)
Açık kaynaklı `foss` derlemesi (F-Droid, IzzyOnDroid ve GitHub Releases üzerinden dağıtılır) **sıfır `INTERNET` izni** beyan eder. Kayıtlı şarkı ön ayarları, özel akortlar, çalışma serileri ve JSON yedekleri yalnızca yerel cihaz depolamasında kalır.

## 4. İsteğe Bağlı Bulut Yedeği (`play` Sürümü)
Hesap girişi tamamen isteğe bağlıdır. Google Play sürümünde Google ile giriş yapmayı seçerseniz yalnızca şarkı ön ayarlarınız, özel akortlarınız ve çalışma istatistiklerinizin üst verileri kiracı yalıtımlı bulut çalışma alanınıza (`tenants/fret-pulse/users/{uid}/...`) eşitlenir. Ses dosyalarınız cihazınızda yerel olarak kalır. İstediğiniz zaman **Tezgâh Ayarları** bölümünden çıkış yapabilirsiniz.

## 5. Yerel Depolama Kontrolü ve Veri Taşınabilirliği
Verileriniz üzerinde her zaman tam kontrole sahipsiniz:
- Şarkı ön ayarlarınızı, özel akortlarınızı ve çalışma istatistiklerinizi doğrudan **Tezgâh Ayarları** içinden JSON olarak dışa aktarın ve geri yükleyin.
- ChordPro (`.cho`), yazdırılabilir PDF çalışma sayfaları ve A-B WAV döngü kliplerini yerel olarak dışa aktarın.
- Tek tek parçaları veya özel akortları tek dokunuşla istediğiniz zaman silin.
