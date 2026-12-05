# Ship Monitoring & Tracking Application (Android)

Aplikasi mobile Android berbasis Java di Android Studio untuk memantau daftar kapal beserta posisi geografisnya secara dinamis melalui REST API dan visualisasi peta interaktif menggunakan MapLibre.

## Fitur Utama
- **Ship List (Daftar Kapal):** Menampilkan daftar kapal dari endpoint `/ship-groups/last-positions` dengan informasi nama kapal, MMSI/IMO, koordinat latitude & longitude, kecepatan, heading/course, status pergerakan, dan waktu pembaruan terakhir.
- **Pencarian & Pull-to-Refresh:** Pencarian kapal berdasarkan nama atau MMSI/IMO serta pembaruan data melalui *pull-to-refresh*, indikator *loading*, *error state* dengan tombol coba ulang, dan *empty state*.
- **Ship Maps (Peta Interaktif):** Menampilkan marker posisi kapal berdasarkan koordinat API, penyesuaian area tampilan peta (*camera bounds*), klik marker untuk menampilkan kartu informasi singkat, serta navigasi ke halaman detail kapal.
- **Ship Detail (Detail Kapal):** Menampilkan informasi detail kapal dan navigasi berdasarkan MMSI/identifier melalui endpoint `/ship-groups/last-positions/{MMSI}`, dilengkapi *mini-map*, tombol *refresh* data detail, dan tombol melihat posisi kapal di peta.

## Arsitektur & Library
- **Model (`Ship.java`):** Merepresentasikan data kapal dan posisi dari respons JSON API, termasuk penanganan fallback field kosong dan validasi koordinat.
- **API Service (`ShipApiService.java`):** Menjalankan request HTTP `GET` secara asynchronous di background thread (`ExecutorService`) dan meneruskan hasil ke UI thread (`Handler`), lengkap dengan timeout dan penanganan error.
- **UI & Interaksi (`MainActivity.java`, `ShipDetailActivity.java`):** Mengelola daftar kapal, pencarian, *pull-to-refresh*, peta utama, *mini-map*, dan detail kapal.

**Library utama:**
- AndroidX (`appcompat`, `material`, `activity`, `constraintlayout`, `swiperefreshlayout`)
- MapLibre GL Native Android SDK (`org.maplibre.gl:android-sdk:11.11.0`)

## Konfigurasi API Key & Keamanan
API key tidak di-hardcode di kode sumber dan dibaca dari `local.properties` melalui `BuildConfig`.

1. Buat atau buka file `local.properties` di folder root proyek.
2. Isi key berikut (tanpa mengunggah `local.properties` ke repositori publik):

## Cara Instalasi & Menjalankan
1. *Clone* repositori ini ke komputer lokal.
2. Buka proyek di **Android Studio**.
3. Tambahkan `SHIP_GROUP_KEY` dan `MAPTILER_API_KEY` ke file `local.properties`.
4. Lakukan **Sync Project with Gradle Files** lalu jalankan ke emulator/perangkat Android atau buat APK lewat **Build > Build Bundle(s) / APK(s) > Build APK(s)**.