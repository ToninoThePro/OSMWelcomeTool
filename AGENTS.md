# AGENTS.md

## Project Overview

- **OSMWelcomeTool** is a single-module Android application in `:app` built with Kotlin,
  Jetpack Compose, Hilt, Room, DataStore, WorkManager, Retrofit/OkHttp, MapLibre, and Coil 3.
- **Primary Goal**: Monitor OpenStreetMap (OSM) changesets within configured bounding boxes,
  identify newcomers / returning / power users, track welcomed users, and check OsmCha flags.
- **Documentation**:
  - `CODEREF.md`: Detailed code reference and package map.
  - `data/ROADMAP.md`: Known gaps and planned work.

---

## Architecture & Package Structure

The codebase is organized into clean, domain-driven packages:

```
com.antoninofaro.welcometool/
├── MainActivity.kt                      # Compose Navigation Host & Entry Activity
├── WelcomeToolApplication.kt           # Application class (@HiltAndroidApp, WorkManager & Coil config)
├── data/
│   ├── cache/                           # Disk/Memory cache controls (CacheRegistry, CacheCategory, CacheSizeCalculator)
│   ├── entity/                          # Room Entities (UserEntity, ChangesetEntity, UserAreaActivityEntity, AreaSyncStateEntity)
│   ├── local/                           # Room Database (AppDatabase), DAOs (UserDao, ChangesetDao, AreaSyncStateDao), Local Models
│   ├── model/                           # DTOs, UI Data Models, Result wrappers
│   ├── network/                         # Retrofit API Services (OsmApiService, OsmChaService, NominatimApiService)
│   │   └── interceptor/                 # Network Interceptors (RateLimitInterceptor, CacheControlInterceptors)
│   └── repository/                      # Repositories (OsmRepository, OsmChaRepository, NominatimRepository, SettingsRepository, Storages)
├── di/                                  # Hilt Modules (DatabaseModule, DataStoreModule, NetworkModule, CacheModule)
├── domain/                              # Business Logic (UserAnalyzer, ChangesetSyncManager, OsmChangeParser)
├── ui/
│   ├── components/                      # Shared Composable components (ProfileAvatar, ChangesetCard, BBoxMiniMap, Scrollbars)
│   ├── navigation/                      # AppNavigation Compose Navigation Graph & Routes
│   ├── screens/                         # Feature Screens (subpackaged):
│   │   ├── changesets/                  # Changeset List & Detail screens, ViewModels, and Sections
│   │   ├── licenses/                    # Licenses & About screen
│   │   ├── onboarding/                  # App Onboarding flow
│   │   ├── settings/                    # SettingsScreen, SettingsViewModel, and Section composables
│   │   ├── userdetail/                  # UserDetailScreen and Header/Card/Section composables
│   │   └── userlist/                    # UserListScreen, MainViewModel, UserListItem, and Sections
│   └── theme/                           # Cartographic Material Theme (Color, Type, Theme)
├── utils/                               # Helper utilities (BBoxUtils, NotificationHelper, WorkerUtils, TimeUtils, Mappers)
└── worker/                              # WorkManager Workers (OsmSyncWorker)
```

---

## Core Philosophy: API Citizenship

The app must minimize network requests to external servers (OSM API, Nominatim, OSMCha).

1. **Zero Avoidable Load**: Never fetch what can be served from cache or local Room DB.
2. **Gentle Rate-Limiting**: `RateLimitInterceptor` inspects `Retry-After` (HTTP 429) and throws `RateLimitException` with exponential backoff.
3. **Data Freshness Transparency**: UI displays warnings and timestamps (`lastUpdated`) when data is served offline or stale.
4. **Nominatim Policy**: area searches are serialized to at most 1 request/second (`NominatimRepository`).

---

## Scan & Sync Strategy

### Phase A: Recent Changeset Sync (`ChangesetSyncManager.executePhaseA`)
- Fetches new changesets for a bounding box using backward cursor pagination.
- Anti-loop safeguard stops if no new changeset IDs are found.
- Early exit triggers when encountering changesets already synced (`id <= forwardCursorId`).
- Skipped when the last sync of the same area completed less than `MIN_SYNC_INTERVAL_MS`
  (10 minutes) ago; explicit user refreshes pass `force = true`.

### Phase B: Active Changeset Tracking (`ChangesetSyncManager.executePhaseB`)
- Monitors open changesets in Room: polled every 30 minutes under 2 hours old, then every
  4 hours; tracking stops at 24 hours (OSM auto-closes idle changesets).
- Updates closed status, total changes, comment counts, and stops tracking once closed or expired.

### Background Sync (`OsmSyncWorker`)
- Scheduled via WorkManager (default interval: 30 minutes, minimum 15 minutes).
- Fetches user profile details in batches (`users.json?users=`, 50 ids per call) and persists them
  in Room so the UI reuses them.
- Debug builds log a per-host request counter (`NetworkStats`) at the end of every run.

---

## Business Logic & Analysis Thresholds (`UserAnalyzer.kt`)

Do not alter business classification thresholds unless explicitly requested:
- **Newcomer**: Account age < 60 days.
- **Power User**: Total edits > 1000.
- **Returning User**: Not a newcomer or power user, with a recent > 365-day gap between edits or total edits < 300.
- **Regular User**: Active users not matching newcomer, returning, or power user criteria.

---

## Code Quality Standards & Conventions

- **Filtering Logic**: Prefer database-level filtering (in DAOs) over in-memory filtering (in ViewModels) to prevent pagination bugs, offset misalignment, and empty result sets.
- **UI vs Notification Filters**: Decouple UI list filters (e.g. `selectedEditors`) from notification-specific settings (`filterEditorQuery`). A setting meant for background alerts must not inadvertently hide items from a direct UI list view.
- **Line Length Limit**: 100 characters per line (enforced via `.editorconfig` / Spotless / ktlint).
- **File Length Target**: Target file length is under 400 lines. Split large screens into subcomponent files (`...Sections.kt`).
- **Dependencies**: Use standard Kotlin/Android libraries first. Do not add unrequested third-party libraries.
- **Known Large File Exceptions**:
  - `MainViewModel.kt` (~880 lines): Coordinates user list pagination, Room sync, and filtering. Refactoring deferred due to complexity.
  - `ChangesetsViewModel.kt` (~558 lines): Coordinates changeset list, diff parsing, and OSMCha sync. Refactoring deferred due to complexity.

---

## Verification & Build Commands

- **Build Application**: `./gradlew assembleDebug`
- **Run Unit Tests**: `./gradlew testDebugUnitTest`
