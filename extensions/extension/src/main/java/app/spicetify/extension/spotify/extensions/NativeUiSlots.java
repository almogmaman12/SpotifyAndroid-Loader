package app.spicetify.extension.spotify.extensions;

import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;
import app.spicetify.extension.spotify.addons.AddonStore;
import app.spicetify.extension.spotify.addons.UiSlotContribution;
import app.spicetify.extension.spotify.settings.InstalledPatches;
import org.json.JSONObject;

/** Native slot adapters invoked only by explicitly supported, verified Spotify view adapters. */
public final class NativeUiSlots {

    private NativeUiSlots() {}
    private static final String PROBE_TAG = "LoaderLyricsUi";
    private static boolean inlineObserved, fullscreenFrameObserved, fullscreenContentObserved;

    /** Process-local, bounded diagnostics. No track, lyric data or account fields. */
    public static void observeInline() {
        if (!inlineObserved && Looper.myLooper() == Looper.getMainLooper()) {
            inlineObserved = true;
            android.util.Log.d(PROBE_TAG, "inline Compose tag reached");
        }
    }

    public static void observeFullscreenFrame() {
        if (!fullscreenFrameObserved && Looper.myLooper() == Looper.getMainLooper()) {
            fullscreenFrameObserved = true;
            android.util.Log.d(PROBE_TAG, "fullscreen frame Compose tag reached");
        }
    }

    public static void observeFullscreenContent() {
        if (!fullscreenContentObserved && Looper.myLooper() == Looper.getMainLooper()) {
            fullscreenContentObserved = true;
            android.util.Log.d(PROBE_TAG, "fullscreen content Compose tag reached");
        }
    }


    /**
     * Starts a lease for an explicitly selected installed provider. No current Spotify layout is
     * wired to this adapter until its granted renderer and exact owned mount point are verified.
     */
    public static LyricsLease lyrics(FrameLayout verifiedHost, View original, String selectedId) {
        return fullscreenLyrics(verifiedHost, original, selectedId);
    }

    public static LyricsLease inlineLyrics(FrameLayout verifiedHost, View original, String selectedId) {
        return bind(verifiedHost, original, selectedId, UiSlotContribution.INLINE_LYRICS);
    }

    public static LyricsLease fullscreenLyrics(FrameLayout verifiedHost, View original, String selectedId) {
        return bind(verifiedHost, original, selectedId, UiSlotContribution.FULLSCREEN_LYRICS);
    }

    private static LyricsLease bind(FrameLayout verifiedHost, View original, String selectedId, String slot) {
        if (verifiedHost == null || original == null || selectedId == null
                || Looper.myLooper() != Looper.getMainLooper()) return null;
        return new LyricsLease(verifiedHost, original, selectedId, slot);
    }

    public static final class LyricsLease implements Runnable, View.OnAttachStateChangeListener, AutoCloseable {
        private final FrameLayout host;
        private final UiSlotMount mount;
        private final AddonStore store;
        private final AddonStore.Entry selected;
        private final UiSlotContribution recipe;
        private final Runnable registryChanged = this::eligibilityChanged;
        private final android.view.ViewTreeObserver.OnWindowFocusChangeListener focusChanged = focused -> {
            if (focused) refresh();
            else { hostRemoveCallbacks(); mountRestore(); }
        };
        private android.view.ViewTreeObserver observedTree;
        private boolean eligible;
        private boolean closed;

        private LyricsLease(FrameLayout host, View original, String id, String slot) {
            this.host = host;
            mount = new UiSlotMount(host, original);
            store = new AddonStore(host.getContext());
            selected = store.list().stream().filter(e -> id.equals(e.addon.id)).findFirst().orElse(null);
            recipe = selected == null ? null : selected.addon.uiSlots.stream()
                    .filter(s -> slot.equals(s.slot)).findFirst().orElse(null);
            host.addOnAttachStateChangeListener(this);
            store.watchUiEligibility(registryChanged);
            if (host.isAttachedToWindow()) watchFocus();
            eligibilityChanged();
        }

        private void hostRemoveCallbacks() { host.removeCallbacks(this); }
        private void mountRestore() { mount.restore(); }
        private void watchFocus() {
            observedTree = host.getViewTreeObserver();
            if (observedTree.isAlive()) observedTree.addOnWindowFocusChangeListener(focusChanged);
        }
        private void eligibilityChanged() {
            if (closed) return;
            eligible = recipe != null && store.isCurrent(selected);
            if (eligible) refresh();
            else { hostRemoveCallbacks(); mountRestore(); }
        }

        // A renderer adapter calls this on eligible renderer, focus, and playback changes.
        public void refresh() {
            if (!closed) {
                host.removeCallbacks(this);
                host.post(this);
            }
        }

        @Override public void run() {
            if (closed) return;
            try {
                if (recipe == null || !InstalledPatches.extensions() || !ActivityTracker.foreground()
                        || !host.hasWindowFocus() || !mount.compatible() || !eligible) {
                    mount.restore();
                    return;
                }
                if (recipe.styleOnly) {
                    // Never query lyrics, playback or timestamps for a presentational recipe.
                    mount.restyle(recipe);
                    return;
                }
                if (recipe.mode != UiSlotContribution.Mode.TIMED) { mount.restore(); return; }
                Esperanto.PlayerState playing = PlayerBridge.lastState();
                if (playing == null) {
                    mount.restore();
                    return;
                }
                JSONObject sample = NativeLyrics.snapshot(host.getContext(), new JSONObject()
                        .put("uri", playing.trackUri).put("trackUid", playing.trackUid));
                if (sample == null || !mount.render(recipe, sample.getString("text"))) {
                    mount.restore();
                    return;
                }
                // A single callback only while a verified replacement is active, never per frame.
                long boundary = sample.optLong("nextStartMs", -1);
                long position = sample.getLong("positionMs");
                long delay = boundary > position ? Math.min(400L, Math.max(75L, boundary - position)) : 400L;
                host.postDelayed(this, delay);
            } catch (Exception e) {
                mount.restore();
            }
        }

        @Override public void onViewAttachedToWindow(View v) { watchFocus(); refresh(); }
        @Override public void onViewDetachedFromWindow(View v) { close(); }

        @Override public void close() {
            if (closed) return;
            closed = true;
            host.removeCallbacks(this);
            store.stopWatchingUiEligibility();
            host.removeOnAttachStateChangeListener(this);
            if (observedTree != null && observedTree.isAlive()) {
                observedTree.removeOnWindowFocusChangeListener(focusChanged);
            }
            mount.close();
        }
    }
}
