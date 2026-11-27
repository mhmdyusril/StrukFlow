# StrukFlow — Offline-First Android Expense Tracker & AI Receipt Scanner

**StrukFlow** adalah aplikasi Android native pencatat pengeluaran harian berbasis **Offline-First** yang menggabungkan pemindaian struk fisik otomatis (**CameraX + ML Kit OCR + Gemini AI**) dengan sinkronisasi cloud latar belakang (**WorkManager + Supabase**).

Dirancang dengan pendekatan **Material 3 (Cobalt Ledger)** yang bersih, mendukung tema Terang & Gelap, serta tetap 100% fungsional tanpa koneksi internet.

---

## Fitur Utama

* **AI Receipt Scanner (Online + Offline Fallback):**
  * Ambil foto struk langsung lewat **CameraX** (dilengkapi bingkai panduan sudut & Flash) atau pilih dari **Galeri**.
  * **ML Kit Text Recognition v2 (Unbundled)** mengekstrak teks struk secara lokal agar ukuran APK tetap ramping.
  * **Gemini API JSON Parser** dengan *auto-model discovery* & *multi-model failover* (`HTTP 404/429/503`) untuk mengekstrak merchant, daftar item, total nominal, dan kategori.
  * **Offline Regex Fallback:** Jika tidak ada internet atau API key belum diisi, parser regex lokal tetap mengekstrak merchant, total, dan kategori secara otomatis.
  * **Layar Periksa Struk:** Menampilkan kartu **Potongan Struk** agar pengguna bisa memverifikasi hasil bacaan sebelum menyimpan.
* **True Offline-First Architecture:**
  * **Room Database** sebagai *Single Source of Truth* — seluruh operasi CRUD dan *soft-delete + Undo Snackbar* langsung berjalan lokal tanpa *blocking loading*.
  * **WorkManager (`HiltWorker`)** menjadwalkan sinkronisasi otomatis ke **Supabase** saat perangkat online dengan strategi resolusi konflik **Last-Write-Wins (LWW)** berbasis `updated_at`.
* **Dashboard & Laporan Visual:**
  * Ringkasan total pengeluaran bulanan, progress bar budget adaptif, grafik aktivitas 7 hari terakhir, dan daftar transaksi dikelompokkan per tanggal.
  * Halaman **Laporan** dengan grafik cincin (*Canvas Ring Chart*) interaktif per kategori dan rata-rata pengeluaran harian.
* **Ekspor CSV:** Bagikan laporan transaksi dalam format `.csv` langsung melalui Android Share Sheet (`FileProvider`).

---

## Arsitektur & Struktur Multi-Module

```mermaid
flowchart LR
    APP[":app\nUI, NavHost, ViewModels,\nScanner, SyncWorker, CSV"] --> UI[":core:ui\nMaterial 3 Theme,\nFormatters"]
    APP --> DB[":core:database\nRoom DB, DAO,\nDataStore, Hilt"]
    APP --> MODEL[":core:model\nDomain Models,\nEnums"]
    DB --> MODEL
    UI --> MODEL
```

| Modul | Tanggung Jawab |
| :--- | :--- |
| `:app` | Entry point, Type-Safe Navigation Compose, Screens & ViewModels, CameraX + ML Kit + Gemini Scanner, WorkManager + Supabase Sync, CSV Exporter. |
| `:core:model` | Pure Kotlin domain models (`Transaction`, `ExpenseCategory`, `SyncStatus`, `ThemeMode`, `ReceiptLineItem`). |
| `:core:database` | Room Database (`TransactionEntity`, `TransactionDao`), Jetpack DataStore (`UserPreferencesRepository`), Hilt `DatabaseModule`. |
| `:core:ui` | Material 3 **Cobalt Ledger** Light/Dark theme, typography (`tnum`), Rupiah & date formatters. |

---

## Tech Stack

* **Language & UI:** Kotlin 2.0, Jetpack Compose, Material 3, Type-Safe Navigation Compose
* **Architecture & DI:** Clean Architecture, MVVM / Unidirectional Data Flow (`StateFlow`), Hilt, Multi-Module Gradle + Version Catalog (`libs.versions.toml`)
* **Local Storage & Background:** Room (KSP), Jetpack DataStore, WorkManager (`HiltWorker`)
* **Camera & AI:** CameraX, Google ML Kit Text Recognition v2 (Play Services Unbundled), Gemini REST API (`OkHttp` + `kotlinx.serialization`)
* **Cloud Sync:** Supabase Auth & PostgREST API dengan Row Level Security (RLS)
* **Testing & CI:** JUnit 4, Kotlinx Coroutines Test, GitHub Actions CI

---

## Cara Menjalankan Project

1. Clone repository dan buka di **Android Studio** (JDK 17, Android SDK API 34).
2. Build & jalankan unit test:
   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```
3. *(Opsional) Aktifkan AI Parsing:*
   * Dapatkan API key gratis di [Google AI Studio](https://aistudio.google.com/apikey).
   * Masuk ke tab **Setelan → Gemini API Key** di dalam aplikasi.
4. *(Opsional) Aktifkan Cloud Sync Supabase:*
   * Jalankan script [supabase_schema.sql](supabase_schema.sql) di SQL Editor Supabase project kamu.
   * Masukkan **Project URL** dan **Anon Public Key** di tab **Setelan → Konfigurasi Server Supabase**, lalu daftar/login akun.
