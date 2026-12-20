# Mono Sticker

Aplikasi Android (Kotlin + Jetpack Compose) untuk membuat paket stiker WhatsApp sendiri:

- **Stiker foto** – foto → WebP 512×512 (≤100 KB).
- **Stiker video bersuara** – potongan video ≤10 detik → animasi WebP (≤500 KB) + suara Opus
  (≤256 KB). Suara diputar saat stiker diketuk di WhatsApp (butuh WhatsApp Android ≥ 2.26.48.10;
  versi lama menerima stiker tanpa suara).

Tampilan hitam-putih dengan aksen hijau (aksi/WhatsApp), kuning (suara/animasi), merah (hapus);
mengikuti mode gelap/terang sistem dan menyesuaikan HP, landscape, serta tablet. Bahasa aplikasi: Inggris.

| Beranda | Paket | Editor video |
|---|---|---|
| ![](app/screenshots/home_dark_phone.png) | ![](app/screenshots/pack_ready_phone.png) | ![](app/screenshots/video_editor_phone.png) |

## Build

Butuh JDK 17+ dan Android SDK (compileSdk 37.2).

```bash
./gradlew :app:assembleDebug          # APK debug per ABI di app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest      # tes unit, Robolectric, dan integrasi FFmpeg (butuh ffmpeg di PATH; dilewati jika tidak ada)
./gradlew :app:recordRoborazziDebug   # perbarui screenshot di app/screenshots/
```

Build release memakai R8 dan belum ditandatangani; tambahkan `signingConfig` sendiri sebelum rilis.

## Cara kerja

- `media/StickerPipeline.kt` + `media/FfmpegCommands.kt` – FFmpeg (FFmpegKit `com.antonkarpenko:ffmpeg-kit-full`, LGPL):
  video di-decode sekali (decoder hardware MediaCodec, cadangan software) ke file 512×512 sementara,
  kualitas `libwebp_anim` dipilih dengan binary search memakai encode sampel pendek, lalu satu encode penuh.
  Suara (`libopus` mono 32 kbps sesuai resep WhatsApp) dan ikon dibuat paralel.
- `whatsapp/StickerContentProvider.kt` – kontrak ContentProvider WhatsApp, termasuk kolom
  `sticker_sound_file_name`.
- `data/PackValidator.kt` – semua aturan WhatsApp dicek sebelum paket dikirim (WhatsApp menolak
  seluruh paket jika satu file gagal).
- Dokumen desain dan rencana: `docs/superpowers/`.
