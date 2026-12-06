package app.spicetify.extension.spotify.settings;

import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import app.spicetify.extension.spotify.addons.AddonPackage;
import app.spicetify.extension.spotify.addons.AddonSource;
import app.spicetify.extension.spotify.addons.AddonStore;
import app.spicetify.extension.spotify.extensions.AddonRuntime;

final class AddonSettings {
    private AddonSettings() {}

    static void build(SpicetifySettingsScreen screen, LinearLayout content) {
        AddonStore store = new AddonStore(screen);
        content.removeAllViews();
        SpotifyStyle.infoRow(content, "Loader 0.3 · APIs 1 and 2",
                "Isolated JavaScript, local storage, diagnostics and reviewed update checks.");
        SpotifyStyle.toggleRow(content, "Safe mode", "Pause all downloaded add-ons without deleting them.",
                store.safeMode(), (button, on) -> change(screen, content, () -> store.setSafeMode(on)));
        SpotifyStyle.actionRow(content, "Install or update from GitHub",
                "Use a commit-pinned raw JSON link. Review the package before installing.", view -> install(screen, content, store));
        SpotifyStyle.actionRow(content, "Refresh status", "Show current add-on state and recent errors.", view -> build(screen, content));
        SpotifyStyle.sectionTitle(content, "Installed add-ons", true);
        if (store.list().isEmpty()) SpotifyStyle.infoRow(content, "No add-ons installed", "Install a compatible rules-v1, javascript-v1 or javascript-v2 package.");
        for (AddonStore.Entry entry : store.list()) {
            String id = entry.addon.id;
            SpotifyStyle.toggleRow(content, entry.addon.name, id + " · v" + entry.addon.version +
                    " · " + entry.addon.runtime + " · " + permissions(entry.addon) + (store.safeMode() ? " · paused" : "") + (entry.error.isEmpty() ? "" : "\n" + entry.error),
                    entry.enabled, (button, on) -> {
                        if (!on) change(screen, content, () -> store.setEnabled(id, false));
                        else new AlertDialog.Builder(screen).setTitle("Enable " + entry.addon.name)
                                .setMessage("Grant these permissions? " + permissions(entry.addon) + "\n" + (entry.addon.script != null ? "Runs JavaScript in the Android sandbox, if supported." : "No JavaScript."))
                                .setPositiveButton("Enable", (d, w) -> change(screen, content, () -> store.setEnabledReviewed(entry)))
                                .setNegativeButton("Cancel", (d,w) -> build(screen, content))
                                .setOnCancelListener(d -> build(screen, content)).show();
                    });
            if (entry.addon.script != null) SpotifyStyle.actionRow(content, "Diagnostics: " + entry.addon.name,
                    entry.runs + " successful events" + (entry.lastRun == 0 ? "" : " · last " + new java.util.Date(entry.lastRun)), v ->
                            new AlertDialog.Builder(screen).setTitle("Diagnostics")
                                    .setMessage("Successful events: " + entry.runs + "\nLast log: " + entry.log +
                                            "\nLast error: " + entry.error).setPositiveButton("Close", null).show());
            if (entry.addon.permissions.contains("storage.local")) SpotifyStyle.actionRow(content, "Clear data: " + entry.addon.name,
                    "Delete this add-on's local storage, including its rollback copy.", v ->
                            new AlertDialog.Builder(screen).setTitle("Clear local data?")
                                    .setPositiveButton("Clear", (d,w) -> change(screen, content, () -> store.clearStorage(id)))
                                    .setNegativeButton("Cancel", null).show());
            SpotifyStyle.actionRow(content, "Check update: " + entry.addon.name,
                    "Look for a newer version at the same GitHub repository path.", v -> download(screen, content, store, entry.source, entry));
            if (entry.canRollback) SpotifyStyle.actionRow(content, "Roll back " + entry.addon.name,
                    "Restore previous version, disabled.", v -> change(screen, content, () -> store.rollback(id)));
            SpotifyStyle.actionRow(content, "Remove " + entry.addon.name, AddonSource.publisher(entry.source),
                    v -> new AlertDialog.Builder(screen).setTitle("Remove " + entry.addon.name + "?")
                            .setPositiveButton("Remove", (d,w) -> change(screen, content, () -> store.remove(id)))
                            .setNegativeButton("Cancel", null).show());
        }
    }

    private static String permissions(AddonPackage addon) {
        java.util.List<String> scopes = new java.util.ArrayList<>(addon.permissions);
        java.util.Collections.sort(scopes);
        return android.text.TextUtils.join(", ", scopes);
    }

    private interface Change { void run() throws Exception; }

    private static void change(SpicetifySettingsScreen screen, LinearLayout content, Change action) {
        try { action.run(); AddonRuntime.reload(screen); }
        catch (Exception error) { Toast.makeText(screen, error.getMessage(), Toast.LENGTH_LONG).show(); }
        build(screen, content);
    }

    private static void install(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store) {
        EditText input = new EditText(screen);
        input.setSingleLine(true);
        input.setHint("https://raw.githubusercontent.com/…");
        SpotifyStyle.style(input);
        new AlertDialog.Builder(screen).setTitle("Install add-on").setView(input)
                .setNegativeButton("Cancel", null).setPositiveButton("Review", (d,w) -> {
                    String source = input.getText().toString().trim();
                    download(screen, content, store, source, null);
                }).show();
    }

    private static final java.util.concurrent.atomic.AtomicBoolean DOWNLOADING = new java.util.concurrent.atomic.AtomicBoolean();

    private static void download(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store,
                                 String source, AddonStore.Entry expected) {
        if (!DOWNLOADING.compareAndSet(false, true)) {
            Toast.makeText(screen, "Another download is running", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(screen, "Checking GitHub", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                String pinned = expected == null ? source : AddonSource.latest(source);
                String raw = AddonSource.download(pinned);
                AddonPackage addon = AddonPackage.parse(raw);
                if (expected != null && !expected.addon.id.equals(addon.id))
                    throw new IllegalArgumentException("Update ID mismatch");
                String hash = AddonSource.fingerprint(raw);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (!content.isAttachedToWindow()) return;
                    if (expected != null && addon.version <= expected.addon.version) {
                        Toast.makeText(screen, "No newer compatible version", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    new AlertDialog.Builder(screen).setTitle(addon.name + " · v" + addon.version)
                            .setMessage("Publisher: " + AddonSource.publisher(pinned) + "\nID: " + addon.id +
                                    "\nPermissions: " + permissions(addon) + "\nRuntime: " + addon.runtime +
                                    (addon.script == null ? "\nMessage: " + addon.message : "\nJavaScript source:\n" + addon.script) +
                                    "\nSHA-256 (download fingerprint, not a signature):\n" + hash +
                                    "\nInstalls disabled. Enable separately after review.")
                            .setNegativeButton("Cancel", null).setPositiveButton("Install", (d,w) ->
                                    change(screen, content, () -> {
                                        if (expected == null) store.install(addon, pinned);
                                        else store.installReviewedUpdate(expected, addon, pinned);
                                    })).show();
                });
            } catch (Exception error) {
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (content.isAttachedToWindow()) Toast.makeText(screen,
                            "Download failed: " + error.getMessage(), Toast.LENGTH_LONG).show();
                });
            } finally { DOWNLOADING.set(false); }
        }, "SpotifyAndroid add-on download").start();
    }
}
