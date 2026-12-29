# Virdim

Çevrimdışı çalışan zikir ve vird uygulaması (Kotlin, Jetpack Compose, Room).

> Not: Bu proje Android SDK bulunmayan bir ortamda yazıldı; APK derlemesi henüz denenmedi.

## GitHub ile APK alma (bilgisayara Android Studio gerekmez)
1. https://github.com/new adresinde **Private** bir depo oluşturun (README eklemeyin).
2. GitHub Desktop: **File → Add local repository** → `Virdim` klasörü → "create a repository" → **Create repository**
   → **Publish repository** (Keep this code private işaretli).
3. Depoda **Actions** sekmesi → **APK derle** → yeşil tik çıkınca çalışmayı açın.
4. **Artifacts** altından **Virdim-apk** indirin, ZIP'i açın, `app-debug.apk` dosyasını telefona kurun.

`app/debug.keystore` yalnızca kişisel kullanım içindir. Depoyu herkese açık yaparsanız başkaları da aynı
imzayla APK üretebilir.

## Gerekenler (yerelde derlemek isterseniz)
- Android Studio (güncel kararlı sürüm; AGP 9.5'i desteklemelidir)
- JDK 17 veya üstü (Android Studio ile gelir)
- SDK Platform 37 ve Build-Tools 36 veya üstü
- İlk derlemede internet (bağımlılıklar indirilir)

## A) Android Studio ile APK
1. ZIP dosyasını `C:\Projeler\Virdim` gibi kısa ve Türkçe karaktersiz bir klasöre çıkarın.
2. Android Studio → **Open** → `Virdim` klasörünü seçin, **Trust Project** deyin.
3. **Tools → SDK Manager** içinden Android API 37 platformunu kurun.
4. Gradle eşitlemesinin bitmesini bekleyin.
5. **Build → Generate App Bundles or APKs → Generate APKs** (eski sürümlerde **Build → Build APK(s)**).
6. APK: `app\build\outputs\apk\debug\app-debug.apk`

## B) Komut satırından (Windows)
1. JDK yolunu tanımlayın (PowerShell):
   `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"`
2. Proje köküne `local.properties` dosyası oluşturun (Android Studio ile açtıysanız hazırdır):
   `sdk.dir=C\:\\Users\\KULLANICI_ADINIZ\\AppData\\Local\\Android\\Sdk`
3. `cd C:\Projeler\Virdim`
4. `.\gradlew.bat assembleDebug`
5. Testler için: `.\gradlew.bat testDebugUnitTest`

## Telefona kurma
**USB ile**
1. Telefonda **Ayarlar → Telefon hakkında → Yapı numarası**na 7 kez dokunun.
2. **Geliştirici seçenekleri → USB hata ayıklama**yı açın ve telefonu bağlayın; izni onaylayın.
3. `& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk`

**Kabloyla dosya kopyalayarak**
1. `app-debug.apk` dosyasını telefona kopyalayın.
2. Dosya yöneticisinden açın, "Bilinmeyen uygulamaları yükle" iznini verin ve kurun.

Uygulamayı silmeden ya da başka bir bilgisayarda derlenen APK'ya geçmeden önce JSON yedeği alın
(imza farklıysa güncelleme kurulmaz ve eski sürümü silmek gerekir).

## Arapça yazı tipi
`app/src/main/assets/fonts/Amiri-Regular.ttf` projeye eklidir (lisansı yanındaki dosyada).
Scheherazade New kullanmak isterseniz `ScheherazadeNew-Regular.ttf` dosyasını aynı klasöre koyup
Amiri'yi silin. Klasörde font yoksa uygulama sistem fontunu kullanır.

## Metin biçimi (.txt)
```
# Sabah
<Arapça satır>
Okunuş: <Latin okunuş>
Anlam: <Türkçe anlam>
33 defa
---
<sonraki blok>
```

## JSON içe aktarma biçimi
```
{"title": "Başlık", "sections": [{"title": "Sabah", "items": [
  {"arabic": "...", "transliteration": "...", "translation": "...", "repeat": 33}
]}]}
```

## Klasör yapısı
```
app/src/main/java/com/virdim/zikir/
  MainActivity.kt, ZikirApp.kt
  data/       Repository, yedek, ayarlar
  data/db/    Room varlıkları ve DAO
  importer/   Metin, HTML, dosya ve web içe aktarma
  ui/         Ekranlar, ViewModel'ler, gezinme, tema
```
