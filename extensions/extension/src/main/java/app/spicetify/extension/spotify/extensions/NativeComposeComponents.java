package app.spicetify.extension.spotify.extensions;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import app.spicetify.extension.spotify.addons.AddonStore;
import app.spicetify.extension.spotify.addons.UiSlotContribution;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Objects;

/** Exact native Compose bridge. Only the typed slot adapters in the patch can request composition. */
public final class NativeComposeComponents {
    private static final String TAG = "LoaderComponentUi";
    private static final Descriptor INLINE = new Descriptor(UiSlotContribution.INLINE_LYRICS, false, 0x56AC6431);
    private static final Descriptor FULLSCREEN = new Descriptor(UiSlotContribution.FULLSCREEN_LYRICS, true, 0x56AC6432);
    private static Context application;
    private static Adapter adapter;
    private static boolean incompatible;

    private NativeComposeComponents() {}

    static void install(Context context) { application = context.getApplicationContext(); }

    /** True means a real native replacement was composed; the bytecode entry skips its stock body. */
    public static boolean inline(Object composer, Object stockModifier, Object nativeOpen) {
        return compose(INLINE, composer, stockModifier, false, nativeOpen);
    }
    public static boolean fullscreen(Object composer, Object stockModifier) { return compose(FULLSCREEN, composer, stockModifier, false, null); }
    public static void inlineInsert(Object composer, Object modifier) { compose(INLINE, composer, modifier, true, null); }

    private static boolean compose(Descriptor descriptor, Object composer, Object modifier, boolean insert, Object nativeOpen) {
        if (incompatible || application == null || composer == null || modifier == null
                || Looper.myLooper() != Looper.getMainLooper()) return false;
        try {
            if (adapter == null) adapter = new Adapter(composer.getClass().getClassLoader(), application);
            return adapter.compose(descriptor, composer, modifier, insert, nativeOpen);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            incompatible = true;
            if (adapter != null) adapter.store.stopWatchingUiEligibility();
            Log.d(TAG, "Host component ABI unavailable; using stock");
            return false;
        }
    }

    private static final class Descriptor {
        final String id;
        final boolean large;
        final int group;
        Descriptor(String id, boolean large, int group) {
            this.id = id; this.large = large; this.group = group;
        }
    }

    private static final class Mount {
        final UiSlotContribution recipe;
        final String key;
        Object factory;
        WeakReference<Object> nativeOpen;
        int generation;
        Mount(UiSlotContribution recipe) {
            this.recipe = recipe;
            UiSlotContribution.Layout l = recipe.layout;
            key = recipe.mode + "\0" + recipe.title + "\0" + recipe.appearance + "\0" + recipe.transitionMs
                    + "\0" + l.direction + "\0" + l.font + "\0" + l.foreground + "\0" + l.background
                    + "\0" + l.body + "\0" + l.titleSp + "\0" + l.animation + "\0" + l.presentationKey()
                    + (l.control == null ? "" : "\0" + l.control.label + "\0" + l.control.activeLabel
                        + "\0" + l.control.activeBody + "\0" + l.control.gesture);
        }
    }

    private static final class Slot {
        final Descriptor descriptor;
        final Object state;
        Mount active;
        String suppression;
        String logged;
        Slot(Descriptor descriptor, Object state) { this.descriptor = descriptor; this.state = state; }
    }

    private static final class Adapter {
        final AddonStore store;
        private final Handler main = new Handler(Looper.getMainLooper());
        private final Method get, set, begin, end, androidView, fillWidth, fillSize;
        private final Class<?> function, composerImpl, modifierType;
        private final Slot inline, fullscreen;
        private final Runnable refresh = this::refreshFromStore;

        Adapter(ClassLoader loader, Context context) throws ReflectiveOperationException {
            modifierType = loader.loadClass("p.xzo0");
            composerImpl = loader.loadClass("p.sw50");
            Class<?> composer = loader.loadClass("p.nvk");
            function = loader.loadClass("p.en50");
            Class<?> state = loader.loadClass("p.hku0");
            Class<?> policy = loader.loadClass("p.wmd1");
            get = state.getMethod("getValue");
            set = state.getMethod("setValue", Object.class);
            Object equalityPolicy = loader.loadClass("p.rf11").getField("e").get(null);
            Constructor<?> mutable = state.getConstructor(Object.class, policy);
            begin = composerImpl.getMethod("i0", int.class);
            end = composerImpl.getMethod("u");
            androidView = loader.loadClass("p.ns5").getMethod("a", function, modifierType, function, composer, int.class, int.class);
            Class<?> sizing = loader.loadClass("p.mtc1");
            fillWidth = sizing.getMethod("g", modifierType);
            fillSize = sizing.getMethod("e", modifierType);
            inline = new Slot(INLINE, mutable.newInstance(null, equalityPolicy));
            fullscreen = new Slot(FULLSCREEN, mutable.newInstance(null, equalityPolicy));
            store = new AddonStore(context);
            refreshFromStore();
            if (!incompatible) store.watchUiEligibility(() -> {
                // Same-turn when possible; never wait for a repatch or poll the app.
                if (Looper.myLooper() == Looper.getMainLooper()) refresh.run();
                else { main.removeCallbacks(refresh); main.post(refresh); }
            });
        }

        private void refreshFromStore() {
            try {
                List<AddonStore.Entry> entries = store.list();
                refreshSlot(inline, entries);
                refreshSlot(fullscreen, entries);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                failClosed();
            }
        }

        private void failClosed() {
            incompatible = true;
            store.stopWatchingUiEligibility();
            try { set.invoke(inline.state, new Object[]{null}); } catch (Exception ignored) { }
            try { set.invoke(fullscreen.state, new Object[]{null}); } catch (Exception ignored) { }
        }

        private void refreshSlot(Slot slot, List<AddonStore.Entry> entries) throws ReflectiveOperationException {
            UiSlotContribution eligible = NativeComposeSlotStyle.winningRecipe(store, entries, slot.descriptor.id);
            Mount next = eligible != null && eligible.layout != null ? new Mount(eligible) : null;
            if (!Objects.equals(next == null ? null : next.key, slot.active == null ? null : slot.active.key)) {
                slot.active = next;
                slot.suppression = null;
                set.invoke(slot.state, next);
            }
        }

        private void suppress(Slot slot, Mount mount) {
            if (slot.active != mount) return;
            slot.suppression = mount.key;
            try { set.invoke(slot.state, new Object[]{null}); }
            catch (ReflectiveOperationException | RuntimeException ignored) { failClosed(); }
        }

        private Object factory(Slot slot, Mount mount) {
            WeakReference<Object> navigation = mount.nativeOpen;
            return Proxy.newProxyInstance(function.getClassLoader(), new Class<?>[]{function}, (proxy, method, args) -> {
                if (method.getDeclaringClass() == Object.class) {
                    if ("equals".equals(method.getName())) return proxy == args[0];
                    if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
                    return "Loader host component factory";
                }
                if (!"invoke".equals(method.getName()) || !(args[0] instanceof Context))
                    throw new IllegalArgumentException("Unexpected native host callback");
                Context host = (Context) args[0];
                try {
                    return NativeComponentSlot.render(host, mount.recipe, slot.descriptor.large,
                            () -> suppress(slot, mount), navigation == null ? null
                                    : view -> openFullscreen(slot, mount, navigation, view));
                }
                catch (RuntimeException | LinkageError ignored) {
                    Log.d(TAG, "Component creation failed; restoring stock");
                    main.post(() -> suppress(slot, mount));
                    return new View(host);
                }
            });
        }

        private void openFullscreen(Slot slot, Mount mount, WeakReference<Object> navigation, View button) {
            if (slot.active != mount || mount.nativeOpen != navigation || Objects.equals(slot.suppression, mount.key)
                    || !button.isAttachedToWindow() || !button.hasWindowFocus()) return;
            Object callback = navigation.get();
            if (!function.isInstance(callback)) { suppress(slot, mount); return; }
            try {
                // Delegate to the existing inline click dispatcher with Spotify's exact fullscreen action.
                Class<?> action = function.getClassLoader().loadClass("p.rkh0");
                java.lang.reflect.Field singleton = action.getDeclaredField("a");
                singleton.setAccessible(true);
                Object value = singleton.get(null);
                if (!action.isInstance(value)) { suppress(slot, mount); return; }
                function.getMethod("invoke", Object.class).invoke(callback, value);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                Log.d(TAG, "Inline navigation unavailable; restoring stock");
                suppress(slot, mount);
            }
        }

        boolean compose(Descriptor descriptor, Object composer, Object stockModifier, boolean insert, Object nativeOpen)
                throws ReflectiveOperationException {
            if (!composerImpl.isInstance(composer) || !modifierType.isInstance(stockModifier)) return false;
            Slot slot = descriptor == INLINE ? inline : fullscreen;
            // Read from the original component's restart scope before entering any alternative groups.
            Mount mount = (Mount) get.invoke(slot.state);
            boolean unavailable = mount == null || Objects.equals(slot.suppression, mount.key);
            if (unavailable || (mount.recipe.mode == UiSlotContribution.Mode.INSERT) != insert) {
                if (unavailable && slot.logged != null) {
                    Log.d(TAG, descriptor.large ? "fullscreen stock restored" : "inline stock restored");
                    slot.logged = null;
                }
                // Identical group on the stock branch, so toggling can add/remove the same native child.
                begin.invoke(composer, insert ? descriptor.group + 2 : descriptor.group);
                end.invoke(composer);
                return false;
            }
            boolean replace = !insert;
            Object nextOpen = descriptor == INLINE && replace && function.isInstance(nativeOpen) ? nativeOpen : null;
            if ((mount.nativeOpen != null) != (nextOpen != null)
                    || (mount.nativeOpen != null && mount.nativeOpen.get() != nextOpen)) {
                mount.nativeOpen = nextOpen == null ? null : new WeakReference<>(nextOpen);
                mount.factory = null;
                mount.generation++;
            }
            if (mount.factory == null) mount.factory = factory(slot, mount);
            Object fill = (descriptor.large && replace ? fillSize : fillWidth).invoke(null, stockModifier);
            begin.invoke(composer, insert ? descriptor.group + 2 : descriptor.group);
            try {
                begin.invoke(composer, 31 * mount.key.hashCode() + mount.generation);
                try {
                    // This is Spotify's standard Compose AndroidView interop, with its default update callback.
                    androidView.invoke(null, mount.factory, fill, null, composer, 0, 4);
                } finally { end.invoke(composer); }
            } finally { end.invoke(composer); }
            if (!mount.key.equals(slot.logged)) {
                Log.d(TAG, (descriptor.large ? "fullscreen " : "inline ") + (replace ? "native component replaced" : "native element inserted"));
                slot.logged = mount.key;
            }
            return replace;
        }
    }
}
