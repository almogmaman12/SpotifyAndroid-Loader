# Native API evidence

The SDK intentionally does not invent Spotify private route names, field numbers or response schemas. API 8 uses public Android MediaSession interfaces and fails closed unless the session's media identity matches the current bridge track. Its queue is not necessarily Spotify's true shuffled upcoming queue. Lyrics, queue mutation, playlist mutation, shuffle/repeat and precise playback events require additional target-APK evidence.

Use a legally obtained local stock Spotify 9.2.4.2644 APK, with the SHA-256 documented in the README. Run `java --class-path <dexlib2-and-dependencies-classpath> scripts/InspectPlayerAbi.java <local-stock.apk>` with JDK 21 and the same dexlib2 classpath used by existing Verify*Dex tools. This helper emits a local inventory of protobuf field constants, exact Esperanto route literals matching the relevant services and player command model signatures. It never runs the APK or sends data over the network. Review its output before sharing. No arbitrary APK strings, credentials, account data or lyric text are extracted. The script has not yet been run against the target APK in this environment. Inventory is not proof of callable routes or access rights; require fixture tests and device validation before exposing any new native feature.

## Simplified local command
The Gradle task resolves the existing dexlib2 test classpath instead of requiring a manually assembled classpath. On Windows, with the project's normal JDK 21 build environment:
```powershell
.\gradlew.bat :patches:inspectPlayerAbi "-PspotifyApk=C:\path\to\stock-spotify.apk" --console=plain --no-daemon | Tee-Object -FilePath player-abi-report.txt
```
Replace the path with your actual local stock APK. Gradle may need its ordinary build dependencies and existing GitHub package access; no APK bytes are uploaded by the inventory task. Review the report, then share the report rather than redistributing the APK. The APK SHA-256 must match the documented target before interpreting results as target-specific evidence. The task's wiring can be checked in CI; running it against the actual target remains a separate local operation.
