# Isolated recovery checks

Use an isolated debug application, not Spotify or a normal development installation, for destructive add-on registry checks:

```sh
./gradlew -p dev-app -PloaderQa=recovery assembleDebug
```

The APK uses package `app.spicetify.development.qa.recovery` and a separate Android data directory. The normal development package name and label remain unchanged unless the option is passed. Verify the APK's package name before installing, and use a new QA name if the target package already contains data. Never clear or replace either the existing Spotify or normal development package.

The QA app builds the same Java add-on registry and patch settings code as the extension. Use a commit-pinned fixture, synthetic values, and explicitly reviewed restore only in this sandbox. Expected results: current-only state is discarded; saved fixture settings return, add-ons are disabled, and safe mode is on. Compare the baseline and resulting UI before testing any capability. With the standalone app, playback-dependent Spotify behavior and native UI hooks are **not** validated.

After automated testing, remove only the uniquely named QA app if it was newly created for that run; keep the normal app and Spotify intact. Do not package account data, backup contents or real settings as test evidence.

## Catalog testing without network permission

Seed only a fresh QA instance with a pinned synthetic catalog using:

```sh
./gradlew -p dev-app -PloaderQa=offline assembleDebug
```

Then build the same QA package, with Internet permission removed, using:

```sh
./gradlew -p dev-app -PloaderQa=offline -PloaderQaOffline=true assembleDebug
```

Check both APKs have the exact QA package name and use `aapt2 dump permissions` to confirm that only the second lacks `android.permission.INTERNET`. Update **only the QA package you just created**, preserving its synthetic cache. A saved catalog should open without network access; installation and update review must still require a successful online refresh. This verifies the shared catalog code on Android, not Spotify's entire disconnected runtime. No emulator or host wireless settings need changing.

## Local regression tests

```sh
./gradlew -p dev-app testDebugUnitTest
```

The standalone build runs four allowlisted production test classes from their original test sources: backup and restore; installed draft session; HTTPS response and permission rules with mocked network inputs; and dependency, revocation and Safe Mode rules. The test-only files are staged by Gradle, not copied into the repository or packaged in the APK. This is JVM coverage using Android test doubles, not device verification or a Spotify release report.
