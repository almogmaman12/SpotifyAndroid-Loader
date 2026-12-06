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
        SpotifyStyle.infoRow(content, "Loader 0.2 · API 1",
                "Rules and experimental isolated JavaScript. Automatic updates are not available yet.");
        SpotifyStyle.toggleRow(content, "Safe mode", "Pause all downloaded add-ons without deleting them.",
                store.safeMode(), (button, on) -> change(screen, content, () -> store.setSafeMode(on)));
        SpotifyStyle.actionRow(content, "Install or update from GitHub",
                "Use a commit-pinned raw JSON link. Review the package before installing.", view -> install(screen, content, store));
        SpotifyStyle.actionRow(content, "Refresh status", "Show current add-on state and recent errors.", view -> build(screen, content));
        SpotifyStyle.sectionTitle(content, "Installed add-ons", true);
        if (store.list().isEmpty()) SpotifyStyle.infoRow(content, "No add-ons installed", "Install a compatible rules-v1 or javascript-v1 package.");
        for (AddonStore.Entry entry : store.list()) {
            String id = entry.addon.id;
            SpotifyStyle.toggleRow(content, entry.addon.name, id + " · v" + entry.addon.version +
                    " · " + entry.addon.runtime + " · player.read, notifications.show" + (store.safeMode() ? " · paused" : "") + (entry.error.isEmpty() ? "" : "\n" + entry.error),
                    entry.enabled, (button, on) -> {
                        if (!on) change(screen, content, () -> store.setEnabled(id, false));
                        else new AlertDialog.Builder(screen).setTitle("Enable " + entry.addon.name)
                                .setMessage("Allow local track change detection and toast notifications? " + (entry.addon.script != null ? "Runs JavaScript in the Android sandbox, if supported." : "No JavaScript."))
                                .setPositiveButton("Enable", (d, w) -> change(screen, content, () -> store.setEnabled(id, true)))
                                .setNegativeButton("Cancel", (d,w) -> build(screen, content))
                                .setOnCancelListener(d -> build(screen, content)).show();
                    });
            if (entry.canRollback) SpotifyStyle.actionRow(content, "Roll back " + entry.addon.name,
                    "Restore previous version, disabled.", v -> change(screen, content, () -> store.rollback(id)));
            SpotifyStyle.actionRow(content, "Remove " + entry.addon.name, AddonSource.publisher(entry.source),
                    v -> new AlertDialog.Builder(screen).setTitle("Remove " + entry.addon.name + "?")
                            .setPositiveButton("Remove", (d,w) -> change(screen, content, () -> store.remove(id)))
                            .setNegativeButton("Cancel", null).show());
        }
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
                    Toast.makeText(screen, "Downloading add-on for review", Toast.LENGTH_SHORT).show();
                    new Thread(() -> {
                        try {
                            String raw = AddonSource.download(source);
                            AddonPackage addon = AddonPackage.parse(raw);
                            String hash = AddonSource.fingerprint(raw);
                            new Handler(Looper.getMainLooper()).post(() -> {
                                if (!content.isAttachedToWindow()) return;
                                new AlertDialog.Builder(screen).setTitle(addon.name + " · v" + addon.version)
                                        .setMessage("Publisher: " + AddonSource.publisher(source) + "\nID: " + addon.id +
                                                "\nPermissions: player.read, notifications.show\nRuntime: " + addon.runtime + (addon.script == null ? "\nMessage: " + addon.message : "\nJavaScript source:\n" + addon.script) +
                                                "\nSHA-256 (download fingerprint, not a signature):\n" + hash +
                                                "\nInstalls disabled. Enable separately after review.")
                                        .setNegativeButton("Cancel", null).setPositiveButton("Install", (dialog, which) ->
                                                change(screen, content, () -> store.install(addon, source))).show();
                            });
                        } catch (Exception error) {
                            new Handler(Looper.getMainLooper()).post(() -> {
                                if (content.isAttachedToWindow()) Toast.makeText(screen,
                                        "Install failed: " + error.getMessage(), Toast.LENGTH_LONG).show();
                            });
                        }
                    }, "SpotifyAndroid add-on download").start();
                }).show();
    }
}
