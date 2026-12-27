# RomCleaner Scanner 0.1.0

RomCleaner 0.1.0 is a read-only Android scanner prototype by **resilien.id**.

## What it does

- Shows shared-storage capacity, used space, and free space.
- Finds WhatsApp and WhatsApp Business media folders.
- Calculates WhatsApp media totals by category:
  - Videos
  - Images
  - Documents
  - Audio
  - Voice notes
  - Video notes
  - Statuses
  - GIFs
  - Stickers
  - Wallpapers
  - Profile photos
  - Other media
- Separates Received, Sent, and Private files where those folders exist.
- Shows the 200 largest files in a selected category and direction.
- Calculates the largest top-level shared-storage folders.
- Shares a plain-text scan report through Android's share sheet.
- Supports light and dark themes.
- Uses English as the default language.

## What it cannot do

- Delete files
- Move or rename files
- Clear app caches
- Use root
- Access the internet
- Read WhatsApp chat databases or backups as cleaning candidates

The scanner only reads directory entries and file metadata: name, path, size,
and modification time.

## Permission

On Android 11 and later, RomCleaner requests **All Files Access** so it can
read WhatsApp media folders under `Android/media`. The permission is broad, so
the prototype is intentionally read-only while scan accuracy is verified.

## Build

Requirements:

- JDK 17
- Android platform 34
- Android build-tools 34.0.0

```bash
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
./build.sh
```

The debug-signed APK is written to:

```text
dist/RomCleaner-0.1.0.apk
```

## Package

- Application ID: `id.resilien.romcleaner`
- Version: `0.1.0` (`versionCode 1`)
- Minimum SDK: 26
- Target SDK: 34
- Developer: resilien.id
