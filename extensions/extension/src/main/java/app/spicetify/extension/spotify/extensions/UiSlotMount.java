package app.spicetify.extension.spotify.extensions;

import android.animation.ValueAnimator;
import android.graphics.Typeface;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import app.spicetify.extension.spotify.addons.UiSlotContribution;

/** A reversible, host-owned view overlay. Never removes or reparents the stock view. */
final class UiSlotMount implements AutoCloseable {
    private final FrameLayout host;
    private final View original;
    private TextView replacement;
    private int originalVisibility;
    private boolean ownsVisibility;
    private boolean closed;
    private UiSlotContribution recipe;
    private android.graphics.drawable.GradientDrawable decoration;
    private ValueAnimator decorationAnimator;
    private final View.OnLayoutChangeListener overlaySize =
            (v, l, t, r, b, oldL, oldT, oldR, oldB) -> resizeDecoration();

    UiSlotMount(FrameLayout host, View original) {
        this.host = host;
        this.original = original;
    }

    boolean compatible() {
        return !closed && host.isAttachedToWindow() && host.isShown()
                && original.getParent() == host
                && host.getChildCount() == (replacement == null ? 1 : 2)
                && (replacement == null || replacement.getParent() == host)
                && (ownsVisibility ? original.getVisibility() == View.INVISIBLE
                    : original.getVisibility() == View.VISIBLE);
    }

    boolean render(UiSlotContribution candidate, CharSequence text) {
        if (candidate == null || candidate.mode != UiSlotContribution.Mode.TIMED || text == null || text.length() == 0 || !compatible()) {
            restore();
            return false;
        }
        try {
            if (replacement == null || recipe != candidate) {
                restore();
                if (!compatible()) return false;
                recipe = candidate;
                TextView label = new TextView(host.getContext());
                label.setTextSize("focus".equals(recipe.appearance) ? 24 : 18);
                label.setTypeface(Typeface.DEFAULT, "focus".equals(recipe.appearance)
                        ? Typeface.BOLD : Typeface.NORMAL);
                label.setTextColor(android.graphics.Color.WHITE);
                label.setBackgroundColor(0xff242424);
                int p = Math.round(16 * host.getResources().getDisplayMetrics().density);
                label.setPadding(p, p, p, p);
                label.setText(text);
                replacement = label;
                host.addView(label, new FrameLayout.LayoutParams(-1, -1));
                originalVisibility = original.getVisibility();
                ownsVisibility = true;
                original.setVisibility(View.INVISIBLE);
                animate();
            } else if (!text.toString().contentEquals(replacement.getText())) {
                replacement.setText(text);
                animate();
            }
            return true;
        } catch (RuntimeException e) {
            restore();
            return false;
        }
    }

    boolean restyle(UiSlotContribution candidate) {
        if (candidate == null || !candidate.styleOnly || !compatible()) {
            restore();
            return false;
        }
        if (decoration != null && recipe == candidate) return true;
        restore();
        if (!compatible() || host.getWidth() <= 0 || host.getHeight() <= 0) return false;
        try {
            recipe = candidate;
            decoration = new android.graphics.drawable.GradientDrawable();
            decoration.setColor(android.graphics.Color.TRANSPARENT);
            boolean focus = "focus".equals(candidate.appearance);
            decoration.setCornerRadius(dp(focus ? 14 : 8));
            decoration.setStroke(dp(focus ? 3 : 1), focus ? 0xff59e3aa : 0xffb1bdba);
            resizeDecoration();
            host.getOverlay().add(decoration);
            host.addOnLayoutChangeListener(overlaySize);
            if (candidate.transitionMs > 0 && android.os.Build.VERSION.SDK_INT >= 26
                    && ValueAnimator.areAnimatorsEnabled()) {
                final android.graphics.drawable.GradientDrawable current = decoration;
                current.setAlpha(0);
                decorationAnimator = ValueAnimator.ofInt(0, 255);
                decorationAnimator.setDuration(candidate.transitionMs);
                decorationAnimator.addUpdateListener(a -> {
                    if (decoration == current) current.setAlpha((Integer) a.getAnimatedValue());
                });
                decorationAnimator.start();
            }
            return true;
        } catch (RuntimeException e) {
            restore();
            return false;
        }
    }

    private int dp(int value) {
        return Math.max(1, Math.round(value * host.getResources().getDisplayMetrics().density));
    }

    private void resizeDecoration() {
        if (decoration != null) decoration.setBounds(0, 0, host.getWidth(), host.getHeight());
    }

    boolean hasDecoration() { return decoration != null; }

    private void animate() {
        replacement.animate().cancel();
        if (recipe.transitionMs > 0 && android.os.Build.VERSION.SDK_INT >= 26 && ValueAnimator.areAnimatorsEnabled()) {
            replacement.setAlpha(.74f);
            replacement.animate().alpha(1f).setDuration(recipe.transitionMs).start();
        } else {
            replacement.setAlpha(1f);
        }
    }

    void restore() {
        if (decorationAnimator != null) {
            decorationAnimator.cancel();
            decorationAnimator = null;
        }
        if (decoration != null) {
            host.getOverlay().remove(decoration);
            host.removeOnLayoutChangeListener(overlaySize);
            decoration = null;
        }
        try {
            if (replacement != null) {
                replacement.animate().cancel();
                replacement.setText(null);
                if (replacement.getParent() == host) host.removeView(replacement);
            }
        } finally {
            replacement = null;
            recipe = null;
            if (ownsVisibility && original.getParent() == host
                    && original.getVisibility() == View.INVISIBLE) {
                original.setVisibility(originalVisibility);
            }
            ownsVisibility = false;
        }
    }

    @Override public void close() {
        closed = true;
        restore();
    }
}
