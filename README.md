# Gendev Short

**Gendev Short** adalah aplikasi Android khusus **YouTube Shorts** yang sangat ringan, cepat, hemat data, dengan desain **Material 3** dan dukungan login akun Google yang ada di perangkat.

> **Catatan Arsitektur**: Di lingkungan build Android ini (tanpa toolchain Rust/Tauri 2), **Gendev Short** dibangun sebagai aplikasi **Native Android (Kotlin + Jetpack Compose + WebView Optimized)** — ukuran APK jauh lebih ramping dan startup lebih cepat dibanding membundel runtime WebView lintas platform.

## Fitur Utama

- **Khusus YouTube Shorts**: Mengunci navigasi hanya pada feed Shorts dan menyembunyikan tab non-Shorts (Beranda, Promo, Banner Upsell) agar fokus dan ringan.
- **Mode Hemat Data (3 Profil)**:
  - **Normal**: Kualitas penuh, hanya membersihkan elemen non-Shorts.
  - **Hemat Data** *(Default)*: Memblokir request iklan/analitik/telemetry berat, mengaktifkan cache agresif, dan mengoptimalkan preload video.
  - **Ultra Hemat**: Meminimalkan aset dekoratif & thumbnail berat untuk penghematan kuota maksimal.
- **Statistik Hemat Data Real-Time**: Menghitung request yang diblokir dan estimasi KB/MB yang dihemat (sesi ini & total).
- **Login Akun Google di HP**:
  - Memilih akun Google langsung dari **Pemilih Akun Sistem Android** (`AccountManager.newChooseAccountIntent`, tanpa izin berisiko).
  - Pre-fill email akun terpilih saat masuk ke sesi YouTube dengan penyimpanan cookie persisten.
- **Bookmark & Riwayat Lokal (Room Database)**: Simpan Short favorit, cari riwayat tontonan, bagikan, atau putar ulang kapan saja.
- **Tampilan Material 3 Adaptif**: Mendukung tema **Gelap OLED**, **Terang**, dan **Ikuti Sistem**, plus layout adaptif (`NavigationBar` di ponsel, `NavigationRail` di tablet/foldable).
- **Deep Link Support**: Tautan `youtube.com/shorts/...`, `m.youtube.com/shorts/...`, dan `youtu.be/...` dapat langsung dibuka di Gendev Short.

## Struktur Proyek

```text
.
├── .github/workflows/
│   └── android-release.yml       # CI/CD otomatis: versioning, tag, build, checksum, release
├── VERSION                       # Sumber versi utama (mis. 1.0.0)
├── app/
│   ├── build.gradle.kts          # Konfigurasi APK, dependensi ringan, Robolectric repo
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/
│       │   ├── MainActivity.kt
│       │   ├── data/             # Room DB, Repository, DataStore Preferences, Models
│       │   ├── engine/           # ShortsUrlPolicy, ShortsScriptInjector, CacheUtils, FormatUtils
│       │   └── ui/
│       │       ├── GendevShortApp.kt
│       │       ├── MainViewModel.kt
│       │       ├── screens/      # ShortsPlayerScreen, SavedShortsScreen, DataSaverScreen, AccountScreen
│       │       └── theme/        # Material 3 Colors, Typography (Plus Jakarta Sans + JetBrains Mono), Shapes
│       └── res/                  # Custom adaptive icon, ilustrasi, font lokal, strings.xml
└── settings.gradle.kts
```

## Build Lokal

Pastikan **JDK 21** dan **Android SDK** telah terpasang.

```bash
# Jalankan unit test
gradle :app:testDebugUnitTest --no-daemon

# Build Debug APK
gradle :app:assembleDebug --no-daemon

# Build Release APK (dengan versi kustom)
gradle :app:assembleRelease -PappVersionCode=1 -PappVersionName=1.0.0-build.001 --no-daemon
```

## GitHub Actions CI/CD & Versioning Otomatis

Workflow `.github/workflows/android-release.yml` berjalan otomatis pada setiap `push` ke branch `main`/`master` maupun `workflow_dispatch`:

1. Membaca versi dasar dari file `VERSION`.
2. Menghitung nomor build berikutnya dari Git tag yang sudah ada (`v1.0.0-build.001`, `v1.0.0-build.002`, ...) sehingga tag selalu unik.
3. Menggunakan **JDK 21 (Temurin)**, Android SDK bawaan `ubuntu-latest`, dan **Gradle 9.3.1** (sesuai `gradle-wrapper.properties`).
4. Memeriksa GitHub Secrets untuk signing Release APK:
   - `SIGNING_KEYSTORE_BASE64` — isi file `.jks` dalam format Base64 (alias `upload`)
   - `SIGNING_STORE_PASSWORD` — password keystore
   - `SIGNING_KEY_PASSWORD` — password key
   > Jika secrets belum diatur, workflow membuat keystore fallback `my-upload-key.jks` khusus untuk verifikasi CI (bukan identitas signing produksi).
5. Membangun **Release APK** & **Debug APK**, menghasilkan checksum **SHA-256**, mengunggah ke GitHub Artifacts, membuat Git tag unik, dan memublikasikan **GitHub Release** secara otomatis.

## Cara Instalasi

1. Unduh file `GendevShort-v*-release.apk` dari tab **Releases** atau **Actions Artifacts** di GitHub.
2. (Opsional) Verifikasi integritas file dengan checksum `.sha256`.
3. Buka APK di perangkat Android (izinkan *Instal aplikasi dari sumber tidak dikenal* jika diminta) lalu instal.
