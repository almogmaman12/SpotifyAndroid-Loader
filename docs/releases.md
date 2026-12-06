# Fork preview releases

The **Check** workflow builds the tested .mpp artifact on each main push. The separate **Publish loader preview** workflow is manually dispatched on main and repeats the tests before publishing a GitHub prerelease. It refuses to overwrite existing releases and checks that main has not moved. Only then does it write loader-bundle.json. If publishing succeeds but the manifest commit fails, inspect the release and repair the manifest; do not overwrite the artifact. Increase the Gradle version for each new preview release.

Once loader-bundle.json exists, add this URL in Morphe Manager > Sources > Add > Remote:

```
https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/refs/heads/main/loader-bundle.json
```

Both loader-bundle.json and the standard patches-bundle.json point to this fork's published release. You may also add the GitHub repository URL in Morphe. This fork releases only .mpp patch bundles, not Spotify APKs. The preview source has no detached signature yet; use the trusted repository. Repatch and install with the same key as before to preserve app data. Add-on updates do not require this repatch.
