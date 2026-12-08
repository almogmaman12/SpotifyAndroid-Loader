package app.spicetify.extension.spotify.extensions;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import app.spicetify.extension.spotify.addons.AddonStore;
import app.spicetify.extension.spotify.addons.UiSlotContribution;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Objects;

/**
 * Visual-only adapter for the exact Spotify Compose ABI addressed by the bytecode patch.
 * The modifier changes paint, not layout, accessibility, input, or any lyric state.
 */
public final class NativeComposeSlotStyle {
    private static final String TAG = "LoaderLyricsUi";
    private static Context application;
    private static Adapter adapter;
    private static boolean incompatible;

    private NativeComposeSlotStyle() {}

    static void install(Context context) {
        application = context.getApplicationContext();
    }

    public static Object inline(Object modifier) {
        return style(modifier, false);
    }

    public static Object fullscreen(Object modifier) {
        return style(modifier, true);
    }

    private static Object style(Object modifier, boolean fullscreen) {
        if (modifier == null || application == null || incompatible || Looper.myLooper() != Looper.getMainLooper()) {
            return modifier;
        }
        try {
            if (adapter == null) adapter = new Adapter(modifier.getClass().getClassLoader(), application);
            // This reads a Compose snapshot within the renderer's restart group. Updating the
            // snapshot removes the border from an already-composed surface when eligibility changes.
            return adapter.apply(modifier, fullscreen);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            incompatible = true;
            if (adapter != null) adapter.store.stopWatchingUiEligibility();
            Log.d(TAG, "Compose style ABI unavailable; retaining stock");
            return modifier;
        }
    }

    static UiSlotContribution winningRecipe(AddonStore store, List<AddonStore.Entry> installed, String slot) {
        UiSlotContribution winner = null;
        for (AddonStore.Entry entry : installed) {
            for (UiSlotContribution recipe : entry.addon.uiSlots) {
                if (!slot.equals(recipe.slot) || !store.isCurrent(entry)) continue;
                if (winner != null) return null;
                winner = recipe;
            }
        }
        return winner;
    }

    static String eligibleAppearance(AddonStore store, List<AddonStore.Entry> installed, String slot) {
        UiSlotContribution recipe = winningRecipe(store, installed, slot);
        return recipe != null && recipe.mode == UiSlotContribution.Mode.STYLE ? recipe.appearance : null;
    }

    private static final class Adapter {
        private final AddonStore store;
        private final Handler main = new Handler(Looper.getMainLooper());
        private final Method then, get, set;
        private final Object inlineState, fullscreenState, subtle, focus;
        private final Runnable changed = this::update;
        private String inlineValue, fullscreenValue;
        private boolean inlineStyled, fullscreenStyled;

        Adapter(ClassLoader loader, Context context) throws ReflectiveOperationException {
            Class<?> modifier = loader.loadClass("p.xzo0");
            Class<?> state = loader.loadClass("p.hku0");
            Class<?> policy = loader.loadClass("p.wmd1");
            Class<?> shape = loader.loadClass("p.fga1");
            Class<?> brush = loader.loadClass("androidx.compose.ui.graphics.Brush");
            Class<?> border = loader.loadClass("p.o9c");
            if (!modifier.isAssignableFrom(border)) throw new NoSuchMethodException();
            then = modifier.getMethod("then", modifier);
            get = state.getMethod("getValue");
            set = state.getMethod("setValue", Object.class);
            Object equalityPolicy = loader.loadClass("p.rf11").getField("e").get(null);
            Constructor<?> newState = state.getConstructor(Object.class, policy);
            store = new AddonStore(context);
            List<AddonStore.Entry> entries = store.list();
            inlineValue = eligibleAppearance(store, entries, UiSlotContribution.INLINE_LYRICS);
            fullscreenValue = eligibleAppearance(store, entries, UiSlotContribution.FULLSCREEN_LYRICS);
            inlineState = newState.newInstance(inlineValue, equalityPolicy);
            fullscreenState = newState.newInstance(fullscreenValue, equalityPolicy);

            Object rectangle = loader.loadClass("p.l4n1").getField("b").get(null);
            Constructor<?> solid = loader.loadClass("p.vwd1").getConstructor(long.class);
            Constructor<?> newBorder = border.getConstructor(float.class, brush, shape);
            subtle = newBorder.newInstance(3f, solid.newInstance(0xFF50E3C200000000L), rectangle);
            focus = newBorder.newInstance(5f, solid.newInstance(0xFFED9BFF00000000L), rectangle);
            store.watchUiEligibility(() -> {
                main.removeCallbacks(changed);
                main.post(changed);
            });
            // Catch changes that arrived before the listener was added.
            main.post(changed);
        }

        private void update() {
            try {
                List<AddonStore.Entry> entries = store.list();
                String inline = eligibleAppearance(store, entries, UiSlotContribution.INLINE_LYRICS);
                String fullscreen = eligibleAppearance(store, entries, UiSlotContribution.FULLSCREEN_LYRICS);
                if (!Objects.equals(inline, inlineValue)) {
                    set.invoke(inlineState, inline);
                    inlineValue = inline;
                }
                if (!Objects.equals(fullscreen, fullscreenValue)) {
                    set.invoke(fullscreenState, fullscreen);
                    fullscreenValue = fullscreen;
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                incompatible = true;
                store.stopWatchingUiEligibility();
                // Reset both snapshots independently to preserve stock on partial update failure.
                try { set.invoke(inlineState, new Object[]{null}); } catch (Exception ignoredInline) { }
                try { set.invoke(fullscreenState, new Object[]{null}); } catch (Exception ignoredFullscreen) { }
            }
        }

        private Object apply(Object modifier, boolean fullscreen) throws ReflectiveOperationException {
            Object style = get.invoke(fullscreen ? fullscreenState : inlineState);
            if (style == null) {
                if (fullscreen ? fullscreenStyled : inlineStyled) {
                    Log.d(TAG, fullscreen ? "fullscreen style removed" : "inline style removed");
                    if (fullscreen) fullscreenStyled = false;
                    else inlineStyled = false;
                }
                return modifier;
            }
            // Prepend so the border draws around, not inside, the stock padding and clipping.
            Object decorated = then.invoke("focus".equals(style) ? focus : subtle, modifier);
            if (!(fullscreen ? fullscreenStyled : inlineStyled)) {
                Log.d(TAG, fullscreen ? "fullscreen style composed" : "inline style composed");
                if (fullscreen) fullscreenStyled = true;
                else inlineStyled = true;
            }
            return decorated;
        }
    }
}
