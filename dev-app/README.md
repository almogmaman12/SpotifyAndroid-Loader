# Isolated recovery checks

Use an isolated debug application, not Spotify or a normal development installation, for destructive add-on registry checks:

```sh
./gradlew -p dev-app -PloaderQa=recovery assembleDebug
```

The APK uses package `app.spicetify.development.qa.recovery` and a separate Android data directory. The normal development package name and label remain unchanged unless the option is passed. Verify the APK's package name before installing, and use a new QA name if the target package already contains data. Never clear or replace either the existing Spotify or normal development package.

The QA app builds the same Java add-on registry and patch settings code as the extension. Use a commit-pinned fixture, synthetic values, and explicitly reviewed restore only in this sandbox. Expected results: current-only state is discarded; saved fixture settings return, add-ons are disabled, and safe mode is on. Compare the baseline and resulting UI before testing any capability. With the standalone app, playback-dependent Spotify behavior and native UI hooks are **not** validated.

After automated testing, remove only the uniquely named QA app if it was newly created for that run; keep the normal app and Spotify intact. Do not package account data, backup contents or real settings as test evidence.

