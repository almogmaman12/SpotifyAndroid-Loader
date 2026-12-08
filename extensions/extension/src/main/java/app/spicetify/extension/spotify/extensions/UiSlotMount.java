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
        if (candidate == null || text == null || text.length() == 0 || !compatible()) {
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
