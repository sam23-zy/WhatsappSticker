# Mono Sticker — WhatsApp sticker maker (Android, Kotlin)

Tanggal: 2026-12-20 · Status: disetujui ("Lanjut ikut anda")

## Intent

Aplikasi Android untuk membuat sendiri paket stiker WhatsApp dari foto dan video
milik pengguna, lalu menambahkannya ke WhatsApp. Dua jenis stiker:

- **Stiker biasa**: dari foto, statis.
- **Stiker video**: dari video, bergerak (animated WebP) **dengan suara**, seperti
  sound sticker WhatsApp (ikon gelombang suara, diputar saat diketuk).

Tampilan: monokrom hitam-putih, rapi, dengan sedikit warna aksen yang bermakna;
responsif di HP, tablet dan landscape.

## Fakta platform yang mengikat (WhatsApp/stickers README + wiki, Des 2026)

- Sejak 10 Des 2026, aplikasi pihak ketiga boleh menambah suara ke stiker lewat
  kolom ContentProvider `sticker_sound_file_name`, file disajikan di
  `<authority>/stickers_asset/<pack_id>/<sound_file>`.
- Suara: Ogg/Opus `.opus` (disarankan) atau AAC `.m4a`; ≤10 detik; ≤256 KB keras
  (disarankan ≤100 KB); nama ≤128 karakter, tanpa `/` atau `..`. Mono + loudnorm
  disarankan. Opus tidak boleh ada gap granule → `aresample=48000:async=1:first_pts=0`.
- Butuh WhatsApp Android ≥ 2.26.48.10. Versi lama mengabaikan suara.
- Jika satu suara gagal validasi, **seluruh paket ditolak** → aplikasi wajib
  memvalidasi sebelum mengirim.
- `image_data_version` harus dinaikkan setiap stiker/suara berubah.
- Stiker 512×512 WebP; statis ≤100 KB; animasi ≤500 KB, ≤10 detik, frame ≥8 ms.
- Paket 3–30 stiker, ikon tray 96×96 statis ≤50 KB, statis dan animasi tidak
  boleh dicampur dalam satu paket. Stiker bersuara/tidak boleh dicampur.

## Goals

- Buat paket (nama, pembuat, jenis: Biasa atau Video).
- Tambah stiker dari foto (crop/fit ke kotak) atau dari video (pilih potongan ≤10
  detik, preview dengan suara, suara on/off, crop/fit).
- Konversi di perangkat: video → animated WebP ≤500 KB + Opus ≤256 KB.
- Tombol "Tambah ke WhatsApp" aktif bila paket valid; status "sudah ditambahkan".
- UI responsif: grid adaptif, editor dua kolom di layar lebar.

## Non-goals

- Toko/unduhan paket online, akun, sinkron cloud.
- Editor lanjutan (teks, stiker hapus latar, coretan) — bisa nanti.
- Dukungan iOS.

## Anti-goals

- Paket yang ditolak WhatsApp tanpa penjelasan (validasi wajib, pesan jelas).
- Tampilan ramai warna; warna hanya untuk makna (aksi utama, animasi/suara, hapus).

## Approaches (dipertimbangkan)

1. **FFmpeg on-device (dipilih)** — `com.antonkarpenko:ffmpeg-kit-full:3.0.0`
   (LGPL, FFmpeg 9.1, Maven Central, 15 Des 2026) berisi `libwebp_anim` dan
   `libopus`. Satu alat untuk trim, crop, scale, WebP animasi dan Opus. Kode
   ringkas dan andal; APK bertambah ±15–20 MB per ABI.
2. Media platform Android (MediaCodec + MediaMuxer Ogg) + libwebp via NDK — APK
   kecil, tetapi banyak kode native dan rawan perbedaan codec antar-HP.
3. Hanya stiker tanpa suara — ditolak: tidak memenuhi permintaan.

Pengguna menyerahkan pilihan teknis ("ikut anda"); dipilih #1.

## Desain

**Stack**: Kotlin, Jetpack Compose + Material 3, Navigation Compose, Media3
ExoPlayer (preview video bersuara), Coil 3 (gambar + animated WebP),
kotlinx.serialization (penyimpanan JSON lokal), FFmpegKit. minSdk 24.

**Data**: `filesDir/packs.json` (daftar paket + stiker), file stiker di
`filesDir/packs/<packId>/`. Satu `StickerRepository` (singleton) dipakai UI dan
ContentProvider.

**Layar**:
- *Beranda*: daftar paket (kartu hitam, garis tipis), label jenis, jumlah
  stiker, tombol "Paket baru". Kosong → empty state yang mengajak membuat paket.
- *Detail paket*: grid adaptif stiker (3 kolom HP, lebih banyak di layar lebar),
  badge 🔊 untuk stiker bersuara, tombol tambah stiker, hapus stiker, tombol hijau
  "Tambah ke WhatsApp" + checklist syarat (min 3 stiker, dsb).
- *Editor foto*: preview kotak, mode Crop/Fit, simpan.
- *Editor video*: player dengan suara, rentang potong (maks 10 dtk), suara
  on/off, Crop/Fit, proses konversi dengan progres, simpan.
- Layar lebar (≥600dp): editor dua kolom (preview | kontrol).

**Warna**: dasar #000/#FFF (mengikuti mode gelap/terang sistem, default gelap),
abu netral untuk garis/teks sekunder. Aksen: hijau #25D366 (aksi utama/WhatsApp),
kuning #FFD60A (animasi/suara), merah #FF453A (hapus/error).

**Konversi video** (FFmpeg): filter `fps`, `scale` + `crop` (Crop) atau
`pad` transparan (Fit) ke 512×512, encoder `libwebp_anim`, `-loop 0`; coba
berurutan beberapa kombinasi (fps, kualitas) sampai ≤500 KB. Audio:
`-ac 1 -af loudnorm,aresample=48000:async=1:first_pts=0 -c:a libopus -b:a 32k
-map_metadata -1`, hanya jika video punya trek audio dan suara aktif; dicek ≤256 KB.

**Foto**: Bitmap → 512×512 → `WEBP_LOSSY` dengan kualitas turun sampai ≤100 KB.
**Tray**: dari stiker pertama (frame awal untuk video) → PNG 96×96 ≤50 KB.

**Integrasi WhatsApp**: `StickerContentProvider` (authority
`${applicationId}.stickercontentprovider`, permission `com.whatsapp.sticker.READ`)
dengan kolom sesuai sampel resmi + `sticker_sound_file_name`; intent
`com.whatsapp.intent.action.ENABLE_STICKER_PACK`; cek whitelist untuk status
"sudah ditambahkan"; `<queries>` untuk paket WhatsApp.

## Diserahkan ke pembuat

Detail tata letak, ikon, teks UI (Bahasa Indonesia), urutan kombinasi kompresi.
