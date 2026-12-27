# RomCleaner

RomCleaner is an Android storage-cleaning app by **resilien.id**. It combines
system-cleaning tools with a dedicated WhatsApp media cleaner in one calm,
review-first interface.

> Current stage: interactive UI mockup plus a read-only Android scanner
> prototype (0.1.0). The scanner cannot delete, move, or rename files.

## Product principles

- **Scan, review, then delete.** Nothing is removed automatically by default.
- **English by default.** Additional locales can be added later without
  changing the source language.
- **White, grey, and light blue.** The visual system supports light and dark
  themes from the first mockup.
- **Power with explicit controls.** Root and broad storage access are opt-in,
  visible, and reversible where Android allows it.
- **Chat data is protected.** WhatsApp databases and backups are excluded from
  media-cleaning flows.

## Planned tools

- Dashboard with storage overview and scan summary
- WhatsApp Cleaner for images, videos, documents, audio, voice notes, statuses,
  GIFs, stickers, wallpapers, and profile photos
- Received, Sent, and Private media tabs
- CorpseFinder for remnants of uninstalled apps
- AppCleaner for app caches
- SystemCleaner for temporary files, logs, and thumbnails
- Deduplicator using file hashes
- Storage Analyzer
- App Control
- Media Squeeze
- Swiper
- Scheduler, disabled by default
- Folder exclusions and a complete pre-delete review

## Repository layout

```text
app/        Android scanner prototype source
docs/       Product, design, and scanner specifications
mockup/     Standalone interactive HTML mockup
build.sh    Framework-only APK build script
```

## Build the scanner prototype

Requirements: JDK 17, Android platform 34, and build-tools 34.0.0.

```bash
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
./build.sh
```

The debug-signed APK is written to `dist/RomCleaner-0.1.0.apk`. See
[`docs/SCANNER_V0_1.md`](docs/SCANNER_V0_1.md) for scope and safety limits.

## Developer

**resilien.id**

RomCleaner is an independent product. It is not affiliated with WhatsApp,
Meta, SD Maid, or d4rken.
