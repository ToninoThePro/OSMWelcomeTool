# OSM Welcome Tool — Code Reference

## Purpose

Android app that monitors OpenStreetMap changesets, identifies newcomers, and tracks welcomed users.
Integrates OSMCha, persists data locally, and supports background sync. Designed to be a **good API
citizen** — minimizes load on OSM, Nominatim, and OSMCha servers. Features a "Cartographic Material"
UI with expressive spacing and smooth transitions.

---

## Entry point

`WelcomeToolApplication.kt` — `@HiltAndroidApp`, initializes logging (Timber).
`MainActivity.kt` — `@AndroidEntryPoint`, Navigation Host for `user_list`, `user_detail`,
`settings`.

---

## Package map

### `ui/screens/`

| File                       | Role                                                                                                        |
|----------------------------|-------------------------------------------------------------------------------------------------------------|
| `MainViewModel.kt`         | Fetches changesets → enriches details → `UserAnalyzer` → Persistence. Paginates Room (size 100).            |
| `ChangesetsViewModel.kt`   | Manages state for changeset listing and details.                                                            |
| `UserListScreen.kt`        | Expressive cards (24dp radius), Fading Edge scroll effect, Category filters, **stale data warning banner**. |
| `UserDetailScreen.kt`      | Large avatar (120dp) + name in `headlineMedium`, StatusCards, Detail cards (24dp radius), Action buttons.   |
| `ChangesetListScreen.kt`   | Lists recent changesets in the area.                                                                        |
| `ChangesetDetailScreen.kt` | Details of a specific changeset.                                                                            |
| `SettingsScreen.kt`        | Expandable sections with expressive spacing (20-24dp padding), Card-based UI (24dp radius), Fading Edge.    |
| `OnboardingScreen.kt`      | Initial setup for bbox and permissions.                                                                     |

### `ui/components/`

| File               | Role                                                                                                            |
|--------------------|-----------------------------------------------------------------------------------------------------------------|
| `BBoxMiniMap.kt`   | Visualizes the monitored bounding box.                                                                          |
| `ChangesetCard.kt` | Reusable card for changeset data.                                                                               |
| `ProfileAvatar.kt` | AsyncImage with fallback for user avatars.                                                                      |

### `ui/theme/`

| File         | Role                                                                                                            |
|--------------|-----------------------------------------------------------------------------------------------------------------|
| `Color.kt`   | Cartographic Material palette: Grass Green (Primary), Water Blue (Secondary), Earth Brown (Tertiary).           |
| `Type.kt`    | Scale: Display-lg (57sp), Headline-lg (32sp), Title-lg (22sp), Body-lg (16sp). Plus Jakarta Sans approximation. |
| `Theme.kt`   | M3 Theme setup with Dynamic Color support.                                                                      |

### `data/`

- `model/`: Retrofit DTOs (`OsmUser`, `OsmChaResponse`, `NominatimPlace`).
- `entity/`: Room entities (`UserEntity`, `UserAreaActivityEntity`).
- `network/`: API Services (`OsmApiService`, `OsmChaService`, `NominatimApiService`).
- `repository/`: Network and local storage repositories. `SecureTokenStorage` for OSMCha encryption.

### `domain/`

- `UserAnalyzer.kt`: Stateless classification: newcomer/returning/power-user.

### `worker/`

- `OsmSyncWorker.kt`: Periodic check for new changesets and newcomers.

---

## Scan strategy (critical for API citizenship)

### Constants

| Constant                  | Value | Context                                                   |
|---------------------------|-------|-----------------------------------------------------------|
| `MAX_PHASE_A_PAGES`       | 10    | `ChangesetSyncManager.kt` — max pages per Phase A sync    |
| `PAGE_LIMIT`              | 100   | OSM API `limit` param (matches API max)                   |
| `MIN_SYNC_INTERVAL_MS`    | 10m   | Phase A skipped if the same bbox synced more recently     |
| `PHASE_B_CADENCE_MS`      | 30m   | Minimum gap between Phase B runs                          |
| `PHASE_B_SLOW_CADENCE_MS` | 4h    | Phase B poll interval for changesets older than 2h        |
| `MAX_TRACKING_AGE_HOURS`  | 24    | Tracking stops after a final fetch at this age            |
| `LOCAL_PAGE_SIZE`         | 100   | Room query page size (`MainViewModel.kt`)                 |

### Phase A (`executePhaseA`)

1. Skipped when the bbox synced less than `MIN_SYNC_INTERVAL_MS` ago, unless `force = true`
   (pull-to-refresh, bbox change, manual sync).
2. Fetches up to `MAX_PHASE_A_PAGES` pages of 100 changesets, walking backward with a cursor.
3. Stops early on an empty page, when a page adds no new IDs (anti-loop), or when it reaches
   `forwardCursorId` (already synced).
4. Deduplication by changeset ID; the newest changeset per user feeds `UserAnalyzer`.

### Phase B (`executePhaseB`)

1. Runs at most every `PHASE_B_CADENCE_MS` per bbox.
2. Changesets younger than 2h are polled every run; older ones every `PHASE_B_SLOW_CADENCE_MS`.
3. At `MAX_TRACKING_AGE_HOURS` the changeset is fetched one last time (so its final open/closed
   state is stored) and tracking stops.

### Background sync (`OsmSyncWorker`)

1. Skips entirely when the last sync is younger than `MIN_SYNC_INTERVAL_MS`.
2. Runs Phase A + Phase B, then notifications; backs off to 120 min when nothing new arrived.

### User detail refresh

- Stale users (Room `lastUpdated` > 24h) are fetched in batches of 50 from the batch OSM API
  (`/api/0.6/users.json?users=id1,id2,...`).
- Users dormant > 15 days (`DORMANT_USER_THRESHOLD_MS`) are skipped even if TTL expired.

---

## Offline behavior

- Room data is served regardless of connectivity.
- `UserListScreen` shows a **stale data warning** (banner/card) when no fresh data is available,
  including `lastUpdated` timestamp from the most recent fetch.
- ViewModel tracks sync status; UI observes it.
- No automatic retry on reconnection — waits for next scheduled worker or user-triggered sync.

---

## Caching layers (top to bottom)

| Layer                             | Detail                                              | TTL              |
|-----------------------------------|-----------------------------------------------------|------------------|
| OkHttp disk cache (50 MB, shared) | Shared across all OkHttp clients                    | Server Cache-Control |
| Network interceptor Cache-Control | OSM user + `users.json`: 86400s, changesets: 300s   | 24h / 5m         |
|                                   | OSMCha: 3600s (changeset detail 86400s)             | 1h / 24h         |
|                                   | Nominatim: 604800s                                  | 7d               |
| Application TTL (`MainViewModel`) | `USER_CACHE_TTL_MS`                                 | 24h              |
|                                   | `OSMCHA_AUTO_REFRESH_DAYS`                          | 1d               |
| Room database                     | Indefinite persistence                              | No eviction (yet) |
| DataStore (registries)            | Welcomed/notified IDs                               | Indefinite       |

The cache is divided into categories (OSM API, OSMCha, Nominatim, Avatar) which can be
enabled/disabled independently in Settings (`CacheCategory.kt`, `CacheRegistry.kt`).

---

## Rate limiting

- HTTP 429 detection is implemented via `RateLimitInterceptor` which parses `Retry-After` headers.
- Throws `RateLimitException` to trigger appropriate backoff.
- WorkManager worker has `EXPONENTIAL` backoff (30s base) on failure.
- `retryOnConnectionFailure(true)` on OkHttp handles TCP-level retransmission.

---

## Room schema

- `users`: Core profile and analysis status.
- `user_area_activity`: User presence across bboxes (Composite PK: `bbox`, `userId`).

---

## External APIs

| Service   | Base URL                               | Notes                                                                       |
|-----------|----------------------------------------|-----------------------------------------------------------------------------|
| OSM API   | `https://api.openstreetmap.org/`       | Public, no auth needed for reads                                            |
| OSMCha    | `https://osmcha.org/api/v1/`           | Bearer token (AES256 encrypted)                                             |
| Nominatim | `https://nominatim.openstreetmap.org/` | Requires `User-Agent` header. Respect usage policy (1 req/sec recommended). |

---

## Key constants

| Constant               | Value                   | File                    |
|------------------------|-------------------------|-------------------------|
| OSMCha token length    | 40                      | `SecureTokenStorage.kt` |
| WorkManager min period | 15 min                  | `WorkerUtils.kt`        |
| Default sync interval  | 30 min                  | `SettingsScreen.kt`     |
| User cache TTL         | 24h                     | `MainViewModel.kt`      |
| Dormant user threshold | 15 days                 | `MainViewModel.kt`      |
| Primary Color          | `#436900` (Grass Green) | `Color.kt`              |

---

## Data flow (detailed)

1. `MainViewModel` scans changeset windows (8 initial / 1 periodic + up to 3 deep).
2. Batched user profile lookups (`users.json?users=`, 50 ids per call) in the worker.
3. 24h cache TTL for user data in Room.
4. UI served via paginated JOIN queries (`UserDao.getUsersForBBoxPage`).
5. If offline or stale, UI shows warning + `lastUpdated` timestamp.

## UI Patterns (Cartographic Material / Stitch Design)

- **Rounded Edges**: Main containers use `RoundedCornerShape(24.dp)`.
- **Fading Edge**: Scroll areas use `verticalGradient` with `BlendMode.DstIn` to soften top
  transitions.
- **Expressive Spacing**: Internal padding of 20dp-24dp in cards.
- **Stale data states**: Warning banner indicating data recency (shown when connectivity lost or
  cache expired).
