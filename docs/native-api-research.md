# Native API evidence

The SDK intentionally does not invent Spotify private route names, field numbers or response schemas. API 8 uses public Android MediaSession interfaces and fails closed unless the session's media identity matches the current bridge track. Its queue is not necessarily Spotify's true shuffled upcoming queue. Lyrics, queue mutation, playlist mutation, shuffle/repeat and precise playback events require additional target-APK evidence.

Use a legally obtained local stock Spotify 9.2.4.2644 APK, with the SHA-256 documented in the README. Run `java --class-path <dexlib2-and-dependencies-classpath> scripts/InspectPlayerAbi.java <local-stock.apk>` with JDK 21 and the same dexlib2 classpath used by existing Verify*Dex tools. This helper emits a local inventory of protobuf field constants, exact Esperanto route literals matching the relevant services and player command model signatures. It never runs the APK or sends data over the network. Review its output before sharing. No arbitrary APK strings, credentials, account data or lyric text are extracted. The script has not yet been run against the target APK in this environment. Inventory is not proof of callable routes or access rights; require fixture tests and device validation before exposing any new native feature.

## Simplified local command
The Gradle task resolves the existing dexlib2 test classpath instead of requiring a manually assembled classpath. On Windows, with the project's normal JDK 21 build environment:
```powershell
.\gradlew.bat :patches:inspectPlayerAbi "-PspotifyApk=C:\path\to\stock-spotify.apk" --console=plain --no-daemon | Tee-Object -FilePath player-abi-report.txt
```
Replace the path with your actual local stock APK. Gradle may need its ordinary build dependencies and existing GitHub package access; no APK bytes are uploaded by the inventory task. Review the report, then share the report rather than redistributing the APK. The APK SHA-256 must match the documented target before interpreting results as target-specific evidence. The task's wiring can be checked in CI; running it against the actual target remains a separate local operation.

## Evidence from the supplied split bundle (2026-12-07)
The privately supplied APKM metadata identifies version 9.2.4.2644, build 148916300. Its base.apk SHA-256 is `334a93e6ca8c6e0a2acf38526bd7a3dffeceaaffaa42ac50078913cd1c80545e`; it differs from the documented universal APK. The embedded v2/v3 signer certificate fingerprint matches the documented Spotify certificate (certificate extraction only, not full signature verification). Static local inspection of 14 DEX files confirms these definitions:

| Message | Observed fields |
| --- | --- |
| ContextPlayerState | position_as_of_timestamp 11 (OptionalInt64), duration 12 (OptionalInt64), playing 13, paused 14, buffering 15, options 17 (ContextPlayerOptions), prev_tracks 20, next_tracks 21, queue_revision 25 |
| ContextPlayerOptions | shuffling_context 1, repeating_context 2, repeating_track 3 |
| Queue | queue_revision 1, track 2, next_tracks 3, prev_tracks 4 |
| GetQueueRequest | logical_playback_identifier 1 |
| AddToQueueRequest | track 1, options 2, logging_params 3 |
| SetQueueRequest | next_tracks 1, prev_tracks 2, queue_revision 3, options 4, logging_params 5 |
| PlayAsNextInQueueRequest | tracks 1, options 2, logging_params 3 |
| LyricsResponse.LyricsLine | start_time_ms 1, words 2, syllables 3 |
| LyricsV3Response.LyricsLine | start_time_ms 1, end_time_ms 2, words 3, sync_data 4 |

The DEX string tables include the ContextPlayer service and GetQueue/AddToQueue/SetQueue/Pause/Resume/SeekTo/SkipPrev method names. These are not yet proven request call sites. PlaylistModificationRequest and RootlistModificationRequest classes are present. Lyrics response message layouts exist but no authorized retrieval path or runtime behavior is established. API 12 reuses only the existing GetState subscription and verifies added field constants during patching; it does not enable queue mutation, playlist mutation, or lyrics retrieval. No APK or extracted DEX files have been committed. Test the universal build's ABI and actual device behavior before claiming runtime support.

### Confirmed call-site inventory
Instruction-aligned DEX inspection confirms `Lp/ci10;-><init>` constructs the default GetQueueRequest, calls ClientBase.callStream with the ContextPlayer service and GetQueue method, then maps bytes through EsQueue.Queue's parser (`Lp/hzo0;->apply`), and maps the parsed queue (`Lp/rw90;->apply`). The same client class's a/b methods build AddToQueueRequest/SetQueueRequest and callSingle; SetQueue converts a queue revision string to a long and sends both provided-track lists. `Lp/ai10;->c/e/g` callSingle Pause/SeekTo/SkipPrev, and `Lp/njn;->e` calls Resume. `Lp/ow7;->L` contains PlaylistService/Modify. API 12 now requests a single GetQueue stream response on a reviewed page action; the bridge cancels on first answer or after 2.5 seconds, validates current URI and occurrence, and exposes at most 64 entries in each direction. This is read-only and not yet device-validated. Queue mutation requires further revision and command handling tests; no write operation is enabled. The obfuscated call-site identifiers are specific to the supplied build.

### Split-archive and call-site inspection
The local ABI inventory also accepts the previously supplied style of `.apkm` split archive. It reads only the exact root `base.apk` into a temporary file, bounds archive/entry size and count, emits both archive and base SHA-256 fingerprints, and deletes the temporary file. No split is installed, executed or uploaded. The report now includes methods with co-occurring relevant service/method string literals and `ClientBase.callSingle`/`callStream` references; these are candidates for manual instruction-level argument-flow review, not proof of a working route or entitlement. No automatic native write or lyrics access is enabled. Synthetic archive extraction tests run in CI.

### Reinspection of the reuploaded APKM (2026-12-07)
Archive SHA-256: `34fa60ba40e5a2f96550c0eb7f08fb3fdd6c1a1cb6fb975b87e311e85e019095`. The root base APK SHA-256 exactly matches the previously recorded split base. No APK bytes were uploaded to GitHub. Inspection of instruction-aligned DEX call sites and declared static field constants confirms:
- `Lp/bi10;->b` builds SetOptionsRequest from SetOptionsCommand and calls `Lp/njn;->f`; the latter invokes ContextPlayer/SetOptions. Response mapping includes ResponseWithReasons in `Lp/hzt1;->apply`.
- SetOptionsRequest: repeating_track 1, repeating_context 2, shuffling_context 3, options 4; all three flags are OptionalBoolean wrappers with value field 1. CommandOptions.only_for_local_device is boolean field 2; override_restrictions is field 1 and is never set by the new implementation.
- `Lp/ci10;->a` constructs AddToQueueRequest from a ContextTrack, then calls ContextPlayer/AddToQueue. Track is field 1 and options field 2. The response mapping includes ResponseWithReasons in `Lp/e280;->apply`. API 14 exposes only a single track append, with a matching local media session and explicit action. The actual command can still be refused by Spotify; no access checks are overridden.
- SetQueue consumes the revision and both provided-track lists. The current bounded URI-only read snapshot cannot preserve all native metadata/provider/removed/blocked fields, so it is not a safe basis for queue replacement. Remove/reorder remains unsupported.
- Lyrics Retrofit definitions include v2 and v3 response classes with distinct ordinary and preview lines and cap status. These are evidence of a service contract, not a permission to retrieve or expose all lyrics. No new direct lyrics request or entitlement override is introduced. A future read-only integration must use already authorized, correctly associated playback responses and preserve availability/preview limits.

### Conservative SetQueue preparation
The reuploaded APK confirms `Lp/ci10;->b` constructs SetQueueRequest from both provided-track lists and a Long.parseLong revision, invokes ContextPlayer/SetQueue, and maps the returned bytes through ResponseWithReasons in `Lp/q0u1;->apply`. Request fields: next_tracks 1, prev_tracks 2, queue_revision 3, options 4. ProvidedTrack has context_track 1, removed 2, blocked 3, provider 4. Removed/blocked are repeated data, not simple booleans. API 15 refuses edits involving those fields on the selected track or crossed entries, and preserves all untouched ProvidedTrack messages. It never attempts to turn a restricted item into an unrestricted item. A fresh response is required for each request. Static evidence does not prove that the native service enforces the revision or returns a complete queue in every circumstance. Device verification is mandatory before stable publication.
