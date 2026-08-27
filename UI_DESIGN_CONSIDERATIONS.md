# Sharing Plus — UI Rebuild Brief

This project's entire visual layer (every Compose screen, theme system, icon set, and shared
UI component) has been deliberately removed. What remains is a complete, working **backend**:
networking (Wi-Fi Direct + Bluetooth LE), file transfer, persistence, and a single ViewModel
that already implements every piece of app logic. Your job is to design and build a brand new
UI on top of it — you have full creative freedom on visuals, layout, and navigation structure.
This document tells you what exists, what the new UI must integrate with, and what design
problems the previous UI solved that are worth knowing about (whether you solve them the same
way or differently is entirely your call).

**Nothing in this document is a visual spec to replicate.** It's a functional contract (what
the backend expects/provides) plus a set of hard-won lessons from the previous UI. Treat the
"design language" section as *inspiration and prior art*, not a checklist to copy.

---

## 1. What kind of app this is

Sharing Plus is a peer-to-peer file-sharing app (photos, videos, documents, apps, anything) —
think "Xender" or "Quick Share," but fully offline. Two nearby phones running this app find
each other and transfer files directly, device to device, with no internet, no cloud, no
account. Two radios cooperate:

- **Wi-Fi Direct** does the actual file transfer (it's the only radio with the throughput for
  large files).
- **Bluetooth LE** is used only to *find* nearby devices faster than Wi-Fi Direct's own slow
  discovery cycle (~10-12s) — it bootstraps a Wi-Fi Direct connection by exchanging each
  device's Wi-Fi Direct address over a quick BLE handshake, the same way Google Quick Share
  bootstraps its own transfers. No file bytes ever move over Bluetooth.

Keep that mental model in mind: **the app should feel instant and local**, not like a cloud
upload/download flow. No spinners implying "talking to a server" — there is no server.

---

## 2. What was removed vs. what remains

**Removed (frontend — you're rebuilding this):**
- Every screen (`ui/screens/*.kt` — Dashboard, Send, Receive, Select Files, Browse Files,
  History, Settings, My QR, Scan QR, Transferring, Onboarding, Splash, and a PIN-confirmation
  overlay).
- The whole theme system (`ui/theme/*.kt` — Material You integration, curated color palettes,
  gradient/background effects, reduced-motion handling, typography).
- Shared visual components (`ui/SleekComponents.kt`, `ui/GroupedList.kt`,
  `ui/settings/*.kt`, `ui/common/*.kt`, `ui/components/*.kt`) — cards, pill buttons, list
  groupings, a hue color slider, predictive-back handling, radar/pulse animations.
- The icon mapping (`ui/PulseIcons.kt`) and the file-preview dialog + thumbnail loader
  (`ui/FilePreview.kt` — this held a `PreviewableFile` model bridging the three different file
  representations into one previewable shape; you'll need to rebuild something like it if you
  want the same long-press-to-preview feature — see §7).
- `MainActivity.kt` was stripped down to a bare stub. It still creates notification channels
  and captures incoming "Share to Sharing Plus" intents from other apps, but its entire
  Compose `setContent {}`, back-stack, and screen-routing logic is gone. You will rebuild this
  as part of the UI work — it's marked with a `TODO` where `setContent {}` used to go.

**Remains (backend — do not need to be rebuilt, only integrated with):**
- `ui/PulseViewModel.kt` — the single ViewModel that owns *all* app state and logic. This is
  your primary integration point; see §4 for its full public surface.
- `data/` — Room database (`PulseDatabase`, `PulseDao`, `FileItemEntity`, `TransferEntity`),
  and two DataStore-backed preference classes (`ThemePrefs`, `StoragePrefs`).
- `net/` — `WifiDirectManager`, `BleNearbyManager`, `FileTransfer.kt` (the actual send/receive
  socket logic), `LocalFileSystem.kt` (folder browser backend), `QrPairing.kt`,
  `SafFileWriter.kt`, `DeviceFiles.kt` (MediaStore queries).
- `service/SparkTransferService.kt` — the foreground service that keeps a transfer alive.
- `util/` — notification helpers, Wi-Fi/Bluetooth-enable helpers, file-opener, share-intent
  handler, GitHub update checker, battery-optimization helper, recent-devices store.
- `res/` — app icon, launcher assets, `themes.xml`, `strings.xml`, and the XML configs
  (`file_paths.xml` for the FileProvider, backup rules). These weren't touched; adjust them if
  your redesign calls for it, but they aren't part of the Compose UI layer that was removed.

None of the backend files import anything from the deleted UI code — the separation was
already clean. The reverse isn't true: **the new UI must be written against the exact public
API described below**, since that's the only surface available to bind to.

---

## 3. Build setup already in place

- **Jetpack Compose**, Material 3, `compose-bom = "2025.05.01"`.
- **Coil** (`coil-compose`) is a live dependency — `AsyncImage` is available for thumbnails
  without adding anything.
- **Material Icons Extended** is a live dependency — the full icon set (`Icons.Filled.*`,
  `Icons.AutoMirrored.*`, etc.) is available.
- **Room** (DB version 4) and **DataStore Preferences** are set up and working.
- Retrofit/Moshi/OkHttp are present in the version catalog but **commented out** in
  `app/build.gradle.kts` — nothing currently depends on them (the GitHub update checker uses
  plain `HttpURLConnection` + `org.json` instead). Leave them commented out unless you have a
  specific reason to enable them.
- `applicationId = "com.willyshare.willykez"`, currently `versionCode = 2`, `versionName =
  "2.0"`.
- Kotlin 2.2.10 — modern language features (e.g. `entries` on enums) are safe to use.

---

## 4. Backend contract: `PulseViewModel`

This is a large ViewModel (~1100 lines) because it owns everything: discovery, connection,
transfer, history, file browsing, QR pairing, and settings persistence. You obtain it the
standard way: `val viewModel: PulseViewModel = viewModel()`. Below is its public surface,
grouped by feature area. Everything listed is a `StateFlow` (read with `.collectAsState()`)
unless noted as a plain function.

### Connection / discovery
- `wifiDirect: WifiDirectManager` — exposes `.peers`, `.isDiscovering`, `.thisDeviceName`,
  `.lastError`, `.isWifiP2pEnabled`, `.hostHasPeer` (also re-exposed directly below).
- `bleNearby: BleNearbyManager` — exposes `.nearbyDevices` (`List<BleNearbyDevice>`) and
  `.isActive`.
- `discoveredDevices: StateFlow<List<WifiP2pDevice>>` — Wi-Fi Direct peers found so far.
- `nearbyBleDevices: StateFlow<List<BleNearbyDevice>>` — devices spotted over BLE, each with a
  `wifiP2pAddress: String?` (null until resolved via GATT — show these as "still identifying"
  until non-null), a `name`, and a `readyToReceive: Boolean` (false = busy with another
  transfer right now).
- `isDiscovering`, `thisDeviceName`, `wifiDirectError: StateFlow<String?>`.
- `targetIp`, `targetPort`, `targetName`, `targetSource: StateFlow<TargetSource>` — the
  currently-connected-or-connecting peer.  `TargetSource` is an enum: `WIFI_DIRECT`,
  `QR_PAIR`, `NONE`.
- `linkState: StateFlow<LinkState>` — a derived, high-level connection state:
  `IDLE`, `RESOLVING` (BLE found someone, still fetching their address), `CONNECTED`,
  `TRANSFERRING`. Good for a single top-level status indicator.
- `connectTimeoutMessage: StateFlow<String?>` — set when a connect attempt sits unresolved for
  15s and gets auto-cancelled. Show it and clear it (`connectTimeoutMessage.value = null`) —
  the old UI paired this with a "Show my QR instead" fallback button, since QR pairing is a
  proven alternate path when Wi-Fi Direct negotiation is flaky.
- `startPeerDiscovery()`, `stopPeerDiscovery()`, `connectToPeer(device: WifiP2pDevice, onStatus:
  (String) -> Unit)`, `connectToBleDevice(device: BleNearbyDevice, onStatus: (String) ->
  Unit)`, `resetConnection()`, `refreshBle()`.
- `recentDevices: StateFlow<List<RecentDevicesStore.RecentDevice>>` and
  `setDeviceTrusted(address: String, trusted: Boolean)` — devices connected to before; the old
  UI auto-reconnected to a trusted device the instant it reappeared in the peer list, no tap
  needed.
- `bleFastDiscoveryEnabled: StateFlow<Boolean>` / `setBleFastDiscoveryEnabled(Boolean)` — the
  user-facing "Fast discovery (Bluetooth)" toggle.

### Sending
- `hasPendingCart: StateFlow<Boolean>` — true when files are staged to send.
- `pendingSharedFiles: StateFlow<List<SendableFile>>` / `setPendingSharedFiles(files)` — files
  that arrived via another app's share intent, waiting for a target device to be picked.
  `SendableFile` = `{ uri: Uri, name: String, sizeBytes: Long, relativePath: String? }`.
- `sendProgress: StateFlow<TransferProgress>` — see §5 for shape.
- `startTransferSession(onComplete: (Boolean) -> Unit)`, `cancelTransferSession()`,
  `prepareSendToConnectedPeer()`.
- `startPullSession(onComplete: (Boolean) -> Unit)` — the "pull" flow (receiver requests files
  from the sender rather than the sender pushing).
- `isFastConnectSupported: Boolean`, `highSpeedMode: StateFlow<Boolean>` /
  `setHighSpeedMode(Boolean)`, `fastConnectStatus: StateFlow<String?>`.

### Receiving
- `isListening: StateFlow<Boolean>` — receiving is always-on for the app's process lifetime,
  not tied to any one screen being open.
- `senderConnected: StateFlow<Boolean>`, `connectedPeerIp: StateFlow<String?>`,
  `hostHasPeer: StateFlow<Boolean>`.
- `receiveProgress: StateFlow<TransferProgress>`.
- `receiveTreeUri: StateFlow<String?>` / `setReceiveDestination(treeUri: Uri?)` /
  `receiveDestinationLabel(uriString: String?): String` — where received files are saved (SAF
  tree, or null for the app default location).
- `startReceiving()`, `stopReceiving()`.

### PIN confirmation (security handshake)
- `pinConfirmation: StateFlow<PendingPinConfirmation?>` — `{ pin: String, peerLabel: String,
  isIncoming: Boolean, isPullIntent: Boolean }`. Non-null means a match-code needs a human
  yes/no on *this* device right now. The old UI mounted a single overlay for this **globally**,
  above every screen, rather than per-screen, since it can appear regardless of which screen is
  open.
- `respondToPinConfirmation(accept: Boolean)`, `cancelPendingHandshake()`.

### QR pairing (alternate to Wi-Fi Direct discovery)
- `myQrPayload: StateFlow<String?>` / `refreshMyQrPayload()` — this device's own QR code data.
- `applyScannedPayload(raw: String): Boolean` — call with a scanned QR's raw string; returns
  whether it was valid.
- `clearTarget()`.

### File picking (device media)
- `allFiles: StateFlow<List<FileItemEntity>>`, `isLoadingFiles: StateFlow<Boolean>`,
  `isLoadingApps: StateFlow<Boolean>` — see §6, files load in two stages (fast categories,
  then Apps in the background) on purpose.
- `selectedCategoryTab: MutableStateFlow<String>` — one of `"All"`, `"Photos"`, `"Videos"`,
  `"Audio"`, `"Documents"`, `"Apps"` (settable directly).
- `loadDeviceFiles(force: Boolean = false)` — call once permissions are granted; it's
  idempotent per app session unless `force = true`.
- `toggleFileSelection(fileId: String, currentSelected: Boolean)`.
- `clearSelections()`.

### Folder browser (raw filesystem, alternate to the media picker)
- `storageRoots: List<StorageRoot>` — `{ label: String, path: String }`, e.g. "Internal
  storage", "SD card".
- `browsePathStack: StateFlow<List<String>>`, `browseEntries: StateFlow<List<LocalFileNode>>`,
  `browseLoading: StateFlow<Boolean>`.
- `browseSelectedFiles` / `browseSelectedFolders: StateFlow<Set<String>>`,
  `browseSelectionSummary: StateFlow<Pair<Int, Long>>` (count, total bytes).
- `browseIntoRoot(root: StorageRoot)`, `browseInto(node: LocalFileNode)`, `browseUp(): Boolean`,
  `browseJumpTo(depth: Int)`, `toggleBrowseFile(path)`, `toggleBrowseFolder(path)`,
  `clearBrowseSelection()`.
- `LocalFileNode` = `{ path: String, name: String, isDirectory: Boolean, sizeBytes: Long,
  lastModified: Long }`.

### History
- `transfers: StateFlow<List<TransferEntity>>` — see §5 for shape. Has `isSend: Boolean` to
  separate sent vs. received, and `sourceUri`/`savedPath` for thumbnailing (§7).
- `deleteTransfer(transfer: TransferEntity)`, `clearAllHistory()`.

### Updates (GitHub-distributed, no Play Store auto-update)
- `updateInfo: StateFlow<UpdateInfo?>` — `{ versionName: String, releaseUrl: String,
  releaseNotes: String }`, null until checked or if already current.
- `isCheckingUpdate: StateFlow<Boolean>`, `hasCheckedUpdate: StateFlow<Boolean>`.
- `checkForUpdate()` — **manual only, by design** (see §8 on why).

---

## 5. Key data shapes

```kotlin
// data/FileItemEntity.kt — a file discovered via MediaStore (the device media picker)
data class FileItemEntity(
    val id: String, val name: String,
    val category: String,        // "Photos" | "Videos" | "Documents" | "Apps" | "Audio" (plural!)
    val sizeBytes: Long, val iconEmoji: String, val uri: String,
    val isSelected: Boolean = false, val dateModifiedMs: Long = 0L
)

// data/TransferEntity.kt — one row in History
data class TransferEntity(
    val id: String, val fileName: String,
    val category: String,        // "PHOTO" | "VIDEO" | "DOC" | "APP" | "AUDIO" | "ARCHIVE" (singular!)
    val sizeBytes: Long, val timestamp: Long, val deviceName: String,
    val isSend: Boolean, val status: String,   // "COMPLETED" | "FAILED" | "IN_PROGRESS"
    val savedPath: String? = null,   // where a RECEIVED file was written on disk
    val sourceUri: String? = null    // where a SENT file was read from (content:// or file://)
)

// net/FileTransfer.kt
data class TransferProgress(
    val files: List<FileProgressItem> = emptyList(),
    val overallBytes: Long = 0L, val overallTotal: Long = 0L, val overallSpeed: Double = 0.0,
    val isConnecting: Boolean = false, val isComplete: Boolean = false, val error: String? = null
)
data class FileProgressItem(
    val key: String, val name: String, val totalBytes: Long,
    val transferredBytes: Long = 0L, val speedBytesPerSec: Double = 0.0, val isComplete: Boolean = false
)
```

**Important gotcha:** `FileItemEntity.category` and `TransferEntity.category` use *different
vocabularies* (plural "Photos" vs. singular "PHOTO") — this was a real bug in the old UI
(mismatched, so sent files logged under the wrong category) that got fixed with a mapping
function inside `PulseViewModel` (`mapPickerCategory`). You don't need to re-solve this — just
be aware the two entities don't share a category string space, and don't assume `.uppercase()`
converts one into the other.

---

## 6. Why file loading is staged (don't undo this)

`loadDeviceFiles()` deliberately loads Photos/Videos/Audio/Documents first (fast, each a
single MediaStore query) and defers the Apps category to a second background stage, because
scanning installed apps + every loose `.apk` file on storage (parsing each one's manifest) can
take real seconds. `isLoadingFiles` covers the fast stage; `isLoadingApps` covers the slow one.
If your picker UI shows a single "loading" spinner gating *all* categories on the slow Apps
scan, you'll reintroduce the exact performance complaint that caused this staging to exist.
Show Photos/Videos/etc. as soon as `isLoadingFiles` goes false, and treat `isLoadingApps` as a
separate, Apps-tab-only indicator.

Also: `loadDeviceFiles()` is called once automatically when the ViewModel is constructed (if
permissions are already granted) — the scan starts at app launch, not when the picker screen
opens. Don't call it again on every screen visit; it's a no-op after the first successful load
unless you pass `force = true` (e.g. for a pull-to-refresh gesture).

---

## 7. File preview / thumbnails (removed feature worth rebuilding)

The old UI had a well-regarded feature worth re-implementing: **tap to select, long-press to
preview** (mirroring the pattern most people already know from Instagram/Photos apps), plus
real thumbnails in History instead of plain category icons. The specific implementation
(`ui/FilePreview.kt`) is gone, but the pattern and the data you need are still there:

- Compose's `Modifier.combinedClickable(onClick = ..., onLongClick = ...)` is the tool for
  tap-vs-long-press.
- A photo can be loaded directly with Coil's `AsyncImage` from `FileItemEntity.uri`,
  `LocalFileNode.path`, or `TransferEntity.savedPath`/`sourceUri`.
- A video thumbnail needs an actual decoded frame, not just an icon — the previous
  implementation used `context.contentResolver.loadThumbnail(uri, ...)` for `content://` URIs
  (API 29+) and `android.media.ThumbnailUtils.createVideoThumbnail(File, ...)` for plain
  file-path URIs, with a category-icon fallback if extraction fails or the source no longer
  resolves (e.g. an expired share-intent grant).
- Everything else (audio/docs/apps/archives) doesn't have a natural "preview" — a large icon +
  an "Open with…" action (via `util/FileOpener.kt`, still present) is enough.
- `TransferEntity.category` (singular vocabulary) is the right thing to switch on for
  thumbnail type once you're working with a history row; `FileItemEntity.category` (plural)
  for the media picker.

You don't have to rebuild this exact feature — it's your call — but it was a genuine
UX improvement over a flat icon grid, and the backend already gives you everything (`sourceUri`
on `TransferEntity` exists specifically to make sent-file thumbnails possible) needed to do it
again if you want to.

---

## 8. Screens the old UI had (functional inventory, not a visual spec)

Route names from the old `MainActivity`'s dispatcher, purely as a functional checklist of what
the app needs to let someone do — **feel free to rename, restructure, merge, or split these
however your design calls for**:

| Old route | Purpose |
|---|---|
| `splash` | Brief branding screen while cold-start init finishes, then routes to onboarding (first launch) or dashboard. |
| `onboarding` | First-launch explainer, sets a "has onboarded" flag so it only shows once. |
| `dashboard` | Home/root screen: quick actions (Send/Receive), recent transfer activity, connection status banner. Bottom-nav root. |
| `send` | Peer discovery + connect (Wi-Fi Direct list + BLE-detected devices), Wi-Fi/Bluetooth-off banners with one-tap enable. |
| `receive` | Shows this device is listening/reachable, incoming sender info, in-progress receive. |
| `my_qr` | This device's QR code for pairing without Wi-Fi Direct discovery. |
| `scan_qr` | Camera scanner to pair with another device's QR. |
| `select` | The media picker (Photos/Videos/Audio/Documents/Apps tabs), grid or list view. |
| `browse` | Raw folder browser (alternate to the media picker), for arbitrary files/folders. |
| `transfer` | Active transfer progress (per-file + overall), cancel action. |
| `history` | Past transfers — **the old UI added All/Sent/Received filter tabs here since a mixed list was confusing** ("did I send that or receive it?"); worth keeping that distinction in whatever form you design. Bottom-nav root. |
| `settings` | Wi-Fi Direct device name, receive destination, BLE toggle, appearance/theme, battery optimization, storage, developer/about info, update check. Bottom-nav root. |

Plus a globally-mounted **PIN confirmation overlay** (not a route — shown above whatever
screen is active whenever `pinConfirmation` is non-null) and a share-intent entry path (see
`MainActivity`'s `TODO` — another app shares files in, and the flow should land the person
directly on picking who to send them to, skipping the picker since files are already chosen).

---

## 9. Permissions the UI needs to request

Already declared in the manifest — your UI is responsible for requesting the runtime ones at
the right moments (not necessarily all at launch):

- **Wi-Fi Direct discovery:** `NEARBY_WIFI_DEVICES` (API 33+) or `ACCESS_FINE_LOCATION` /
  `ACCESS_COARSE_LOCATION` (below 33) — Android still requires location permission for Wi-Fi
  Direct peer discovery on older versions, which surprises people; a permission-rationale
  explanation earned its place in the old UI.
- **Bluetooth:** `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT` (API 31+; legacy
  `BLUETOOTH`/`BLUETOOTH_ADMIN` below that).
- **Media access:** `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO` (API 33+) or
  `READ_EXTERNAL_STORAGE` (below 33) for the file picker.
- **Camera:** for QR scanning.
- **Notifications:** `POST_NOTIFICATIONS` (API 33+) for transfer-progress notifications.
- Wi-Fi and Bluetooth themselves may be *off* even with permission granted —
  `util/WifiEnableHelper.kt` and `util/BluetoothEnableHelper.kt` both exist and provide
  `isXEnabled(context)` + a way to prompt enabling without leaving the app (a Settings panel
  for Wi-Fi, the direct `ACTION_REQUEST_ENABLE` system dialog for Bluetooth). The old UI showed
  a small inline banner with an "Enable" button rather than blocking the whole screen.

---

## 10. Design language of the previous UI (reference, not a mandate)

None of this is required — you have full freedom to design something entirely different. It's
included because these were considered choices that solved specific problems, in case you find
them useful starting points:

- **"Feels local, not cloud."** No upload/download metaphors, no server-style loading
  language. Discovery and transfer language emphasized proximity ("nearby devices," "found in
  under a second").
- **A three/four-state connection indicator** per discovered device (Spotted → Nearby →
  Connecting → Connected/Busy) rather than just a spinner or a bare "tap to connect," since
  people want to know *why* a device isn't connectable yet (still resolving its address vs.
  already busy with someone else).
- **Distinguishing "found via Bluetooth, not yet fully resolved" from "ready to connect"** —
  BLE finds a device's *presence* almost instantly, but its Wi-Fi Direct address takes a
  moment longer to arrive via a GATT read; a UI that treats these as the same state will make
  taps on not-yet-ready devices feel broken.
- **A visible distinction between sent and received** everywhere history/thumbnails appear —
  this came directly from user feedback that a merged list was genuinely confusing.
- **Respecting a system-level "reduce motion" accessibility setting** globally, not per
  animation — every animated effect in the old UI checked one shared flag.
- **Material You** as a baseline with several **curated color palette** alternatives and a
  **custom seed color** option (see `data/ThemePrefs.kt`'s `ColorSource`/`PaletteStyleOpt`
  enums for the exact palette vocabulary that already exists and is wired to persist — you
  don't have to support all of it, but the persistence layer is there if you want to).
- **Background visual effects were made independently toggleable** (a static gradient wash,
  separate from whether it visibly animates) after user feedback that an always-on animated
  background element felt intrusive — worth remembering if you're designing any ambient/
  decorative motion: give people an off switch, and prefer that "off" dims rather than
  abruptly vanishes.
- **A connection that hangs shows a way out.** A stuck Wi-Fi Direct connection attempt used to
  spin forever with no recovery; the backend now auto-cancels after 15s
  (`connectTimeoutMessage`) specifically so the UI has something to show instead of an
  infinite spinner — surface it, and consider offering the QR-pairing screen as a fallback
  right there, since that was a real path out of a flaky Wi-Fi Direct negotiation.

---

## 11. A note on trust

This backend has been hardened over several iterations against real, specific failure modes:
unbounded socket connects that could hang 60-120s with zero feedback, transient Wi-Fi Direct
negotiation failures right after a prior group tears down, BLE devices whose address hasn't
resolved yet, MediaStore scans that used to block the whole picker on a slow Apps query. You
don't need to re-solve any of that — it's handled. Your job is entirely the presentation layer:
make the states this backend already tracks (`RESOLVING`, `CONNECTED`, `TRANSFERRING`, a timed-
out connection, a busy BLE peer, staged file loading) legible and pleasant to someone using the
app, in whatever visual style you choose.
