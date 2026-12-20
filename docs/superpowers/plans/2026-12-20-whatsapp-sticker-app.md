# Mono Sticker Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Android app (Kotlin) that makes WhatsApp sticker packs from photos (static) and videos (animated WebP + sound) with a monochrome UI.

**Architecture:** Single `app` module. Pure-Kotlin core (models, validator, FFmpeg command builder, JSON repository rooted at a `File`) unit-tested on the JVM; Android edges (ContentProvider, media makers, Compose UI) thin over it. FFmpegKit does all video work; `Bitmap.compress` does photos.

**Tech Stack:** AGP 9.5.3 (built-in Kotlin), Kotlin compose plugin, Gradle 9.9.4, compileSdk 37 / targetSdk 36 / minSdk 24, Compose BOM 2026.12.00, Material3, Navigation Compose 2.10.2, Media3 1.11.1, Coil 3.7.0 (+gif), kotlinx.serialization 1.13.0, `com.antonkarpenko:ffmpeg-kit-full:3.0.0`, JUnit4, Robolectric + Roborazzi for screenshots.

**Spec:** `docs/superpowers/specs/2026-12-20-whatsapp-sticker-app-design.md`

## Global Constraints

- applicationId / namespace `com.monosticker.app`; provider authority `com.monosticker.app.stickercontentprovider`.
- Sticker 512×512 WebP; static ≤ 100 KB; animated ≤ 500 KB and ≤ 10 s.
- Sound `.opus` (Ogg/Opus, mono, 48 kHz, 32 kbps) ≤ 256 KB, ≤ 10 s, filename ≤ 128 chars, no `/` or `..`.
- Pack: 3–30 stickers; tray 96×96 PNG ≤ 50 KB; one pack is all-static or all-animated.
- Bump `imageDataVersion` on every sticker/sound add/remove.
- Colors: black `#000000`, white `#FFFFFF`, green `#25D366` (primary action), yellow `#FFD60A` (animated/sound), red `#FF453A` (delete/error). UI copy in Bahasa Indonesia.

## Review Focus

- Video without an audio track, or sound toggled off → sticker saved with no sound, `sticker_sound_file_name` empty (test in Task 3: `buildAudioCommand` not used; Task 2: provider row null sound).
- Very long/high-motion video that can't hit 500 KB at first try → falls back down the quality ladder; if all fail, user sees an error, nothing saved (Task 3 `qualityLadder` test).
- Pack with < 3 stickers or mixed type → "Tambah ke WhatsApp" disabled with the reason shown (Task 1 validator tests).
- WhatsApp not installed → button shows a message instead of crashing (Task 4 `resolveActivity` guard).
- Trim range longer than 10 s chosen → clamped to 10 s (Task 3 `clampTrim` test).

---

### Task 1: Project scaffold + core model + validator

**Files:** `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle/wrapper/*`, `gradlew`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/monosticker/app/data/Model.kt`, `.../data/PackValidator.kt`, test `app/src/test/java/com/monosticker/app/data/PackValidatorTest.kt`

**Interfaces – Produces:**
- `enum class PackType { STATIC, ANIMATED }`
- `@Serializable data class Sticker(val id: String, val fileName: String, val soundFileName: String? = null, val emojis: List<String> = listOf("🙂"))`
- `@Serializable data class StickerPack(val id: String, val name: String, val publisher: String, val type: PackType, val trayFileName: String? = null, val stickers: List<Sticker> = emptyList(), val imageDataVersion: Int = 1)`
- `sealed interface PackIssue { TooFew(min=3), TooMany(max=30), MissingTray, FileTooLarge(fileName, limit), SoundInvalid(fileName) }`
- `object PackValidator { fun validate(pack: StickerPack, sizeOf: (String) -> Long): List<PackIssue> }`, constants `MAX_STATIC=100*1024`, `MAX_ANIMATED=500*1024`, `MAX_TRAY=50*1024`, `MAX_SOUND=256*1024`.

- [ ] Write `PackValidatorTest`: 2 stickers → `TooFew`; 31 → `TooMany`; static sticker 101 KB → `FileTooLarge`; animated 499 KB ok; sound 257 KB → `SoundInvalid`; sound name `../x.opus` → `SoundInvalid`; valid 3-sticker pack with tray → empty list.
- [ ] Run `./gradlew :app:testDebugUnitTest` → FAIL (unresolved).
- [ ] Implement scaffold + model + validator.
- [ ] Run tests → PASS. Commit.

### Task 2: Repository + ContentProvider

**Files:** `.../data/StickerRepository.kt`, `.../whatsapp/StickerContentProvider.kt`, `.../MonoStickerApp.kt`, manifest; tests `StickerRepositoryTest.kt`, `StickerContentProviderTest.kt` (Robolectric).

**Interfaces – Produces:**
- `class StickerRepository(root: File)` with `val packs: StateFlow<List<StickerPack>>`, `fun pack(id): StickerPack?`, `fun createPack(name, publisher, type): StickerPack`, `fun deletePack(id)`, `fun addSticker(packId, stickerFile: File, soundFile: File?, trayCandidate: File?): Sticker` (moves files into `root/packs/<id>/`, sets tray if none, bumps version), `fun removeSticker(packId, stickerId)`, `fun file(packId, name): File`. Persists to `root/packs.json`. `MonoStickerApp.repository` lazily created on `filesDir`.
- Provider URIs: `metadata`, `metadata/*`, `stickers/*`, `stickers_asset/*/*`. Metadata columns: `sticker_pack_identifier, sticker_pack_name, sticker_pack_publisher, sticker_pack_icon, android_play_store_link, ios_app_download_link, sticker_pack_publisher_email, sticker_pack_publisher_website, sticker_pack_privacy_policy_website, sticker_pack_license_agreement_website, image_data_version, whatsapp_will_not_cache_stickers, animated_sticker_pack`. Sticker columns: `sticker_file_name, sticker_emoji, sticker_accessibility_text, sticker_sound_file_name`. Assets via `openAssetFile` → `AssetFileDescriptor` of the file.

- [ ] Tests: create/add/remove persists across new repository instance; version bumps on add and remove; tray auto-set from first sticker; provider `stickers/<id>` cursor returns sound name or null; `metadata` lists `animated_sticker_pack`=1 for ANIMATED.
- [ ] FAIL → implement → PASS. Commit.

### Task 3: Media makers

**Files:** `.../media/FfmpegCommands.kt` (pure), `.../media/VideoStickerMaker.kt`, `.../media/ImageStickerMaker.kt`; test `FfmpegCommandsTest.kt`.

**Interfaces – Produces:**
- `enum class FitMode { CROP, FIT }`
- `object FfmpegCommands { fun clampTrim(startMs: Long, endMs: Long, durationMs: Long): Pair<Long, Long>; val qualityLadder: List<Pair<Int /*fps*/, Int /*quality*/>>; fun buildWebpCommand(input: String, output: String, startMs: Long, durMs: Long, fps: Int, quality: Int, mode: FitMode): String; fun buildAudioCommand(input: String, output: String, startMs: Long, durMs: Long): String; fun buildTrayFrameCommand(...)}`
- `class VideoStickerMaker(context) { suspend fun make(uri: Uri, startMs: Long, endMs: Long, mode: FitMode, withSound: Boolean): Result<MadeSticker> }`
- `class ImageStickerMaker(context) { suspend fun make(uri: Uri, mode: FitMode): Result<MadeSticker> }`
- `data class MadeSticker(val sticker: File, val sound: File?, val tray: File)`

- [ ] Tests: `clampTrim(0, 15000, 20000)` → `(0, 10000)`; ladder non-empty and strictly decreasing in quality; WebP command contains `libwebp_anim`, `-loop 0`, `-an`, `512:512`, `crop=512:512` for CROP and `pad=512:512` for FIT; audio command contains `-c:a libopus`, `-b:a 32k`, `-ac 1`, `aresample=48000:async=1:first_pts=0`, `-map_metadata -1`, `-t 10.000` max.
- [ ] FAIL → implement → PASS. Makers: input via `FFmpegKitConfig.getSafParameterForRead`; probe audio stream with `FFprobeKit`; iterate ladder until file ≤ 500 KB; image loop quality 90→30 step 10 until ≤ 100 KB; tray PNG 96×96 (re-encode WebP if PNG > 50 KB). Commit.

### Task 4: Theme, navigation, screens, WhatsApp intent

**Files:** `.../ui/theme/*`, `.../ui/AppNav.kt`, `.../ui/home/HomeScreen.kt`, `.../ui/pack/PackScreen.kt`, `.../ui/editor/PhotoEditorScreen.kt`, `.../ui/editor/VideoEditorScreen.kt`, `.../ui/components/*`, `.../whatsapp/WhatsApp.kt`, `MainActivity.kt`; screenshot tests `ScreensScreenshotTest.kt`.

- `WhatsApp.addPackIntent(packId, name)` (`com.whatsapp.intent.action.ENABLE_STICKER_PACK`, extras `sticker_pack_id`, `sticker_pack_authority`, `sticker_pack_name`); `WhatsApp.isPackAdded(context, packId)` via `content://com.whatsapp.provider.sticker_whitelist_check/is_whitelisted` (and `.w4b`); manifest `<queries>` for `com.whatsapp`, `com.whatsapp.w4b`.
- Screens per spec; adaptive grid `GridCells.Adaptive(104.dp)`; editors two-pane at width ≥ 600dp; video editor uses ExoPlayer with sound, `RangeSlider` trim clamped to 10 s, sound switch, crop/fit segmented buttons, progress overlay while converting.
- [ ] Screenshot tests (Roborazzi) of Home (empty + filled), Pack, Video editor controls at phone and tablet widths, dark and light → record PNGs.
- [ ] `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL. Commit, push.
