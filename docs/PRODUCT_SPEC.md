# RomCleaner Product Specification

## Identity

- Product name: **RomCleaner**
- Developer: **resilien.id**
- Default language: **English**
- Platform: Android
- Initial test device: Poco C65

## Purpose

RomCleaner gives users one place to understand and safely reclaim Android
storage. It combines broad system-cleaning tools with a focused WhatsApp media
cleaner.

## Safety model

1. Scan without deleting.
2. Group findings by tool and category.
3. Show file count, total size, and representative paths.
4. Let the user exclude folders and individual findings.
5. Require an explicit confirmation before permanent deletion.
6. Report what was deleted, what failed, and how much space was reclaimed.

Automatic scheduled deletion is disabled by default. WhatsApp chat databases
and backups are never included in WhatsApp media results.

## Main screens

### Dashboard

- Device storage used and available
- Latest scan summary
- WhatsApp media total and category breakdown
- System-tool cards with sizes and review actions
- Safety status, including exclusions and scheduler state

### WhatsApp Cleaner

- WhatsApp and WhatsApp Business support
- Categories: Videos, Images, Documents, Audio, Voice Notes, Video Notes,
  Statuses, GIFs, Stickers, Wallpapers, and Profile Photos
- Received, Sent, and Private tabs where applicable
- Sort by size, date, or name
- Filter by age and minimum size
- Preview before selection
- Batch selection with a persistent total-size bar
- Permanent-delete confirmation

### System tools

- CorpseFinder
- AppCleaner
- SystemCleaner
- Deduplicator
- Storage Analyzer
- App Control
- Media Squeeze
- Swiper
- Scheduler

### Tools and safety settings

- Root mode status
- Accessibility Service status, only when needed
- Folder exclusions
- Review-before-delete preference
- Scheduler state
- Update-check preference
- Theme: System, Light, or Dark

## Access strategy

- Use the least access that can complete each task.
- Request All Files Access only for media and shared-storage tools that need it.
- Use root only for protected cache and app-remnant locations.
- Do not enable Accessibility Service when root already provides the required
  capability.
- Keep network access optional and explain every outbound request.

## Delivery phases

### Phase 1: Mockup

Interactive light/dark UI with sample data and complete navigation.

### Phase 2: Read-only scanner prototype

Build an APK that reads storage and WhatsApp media folders, reports accurate
totals, and cannot delete anything.

### Phase 3: Reviewed deletion

Enable deletion only after scanner results are verified on the target device.
Add exclusions, confirmation, failure reporting, and an activity log.

### Phase 4: System tools

Add cache, app-remnant, duplicate, analyzer, and app-control tools behind the
same review model.
