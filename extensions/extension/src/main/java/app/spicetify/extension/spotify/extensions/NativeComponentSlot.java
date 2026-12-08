package app.spicetify.extension.spotify.extensions;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import app.spicetify.extension.spotify.addons.UiSlotContribution;

/** An actual loader-owned component. The only callbacks offered to data recipes come from the host. */
final class NativeComponentSlot {
    private NativeComponentSlot() {}

    static View render(Context context, UiSlotContribution recipe, boolean large, Runnable showOriginal) {
        return render(context, recipe, large, showOriginal, null);
    }

    static View render(Context context, UiSlotContribution recipe, boolean large, Runnable showOriginal,
                       View.OnClickListener openFullscreen) {
        UiSlotContribution.Layout data = recipe.layout;
        boolean replace = recipe.mode == UiSlotContribution.Mode.REPLACE;
        int background = Color.parseColor(data.background);
        if (data.overlay != null) {
            background = tint(background, Color.parseColor(data.overlay.color), data.overlay.opacity);
        }
        int foreground = readable(Color.parseColor(data.foreground), background);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                large && replace ? ViewGroup.LayoutParams.MATCH_PARENT : ViewGroup.LayoutParams.WRAP_CONTENT));
        root.setGravity(large && replace ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        int padding = dp(context, large && replace ? 24 : 16);
        root.setPadding(padding, padding, padding, padding);
        root.setMinimumHeight(dp(context, replace && !large ? 128 : 0));
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(background);
        if (!large || !replace) surface.setCornerRadius(dp(context, 14));
        root.setBackground(surface);

        Typeface family = "serif".equals(data.font) ? Typeface.SERIF
                : "mono".equals(data.font) ? Typeface.MONOSPACE : Typeface.SANS_SERIF;
        TextView title = new TextView(context);
        title.setText(recipe.title);
        title.setTextSize(data.titleSp);
        title.setTextColor(foreground);
        title.setTypeface(family, Typeface.BOLD);
        title.setMaxLines(3);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        TextView body = new TextView(context);
        body.setText(data.body);
        body.setTextSize(14);
        body.setTextColor(foreground);
        body.setTypeface(family);
        body.setMaxLines("body".equals(data.scroll) ? 12 : 4);
        body.setLineSpacing(dp(context, 2), 1f);

        Button toggle = data.control == null ? null : createToggle(context, body, family, foreground, background, data);
        View content;
        if (data.tree != null) {
            content = buildTree(context, data.tree, title, body, toggle, large);
        } else {
            LinearLayout flat = new LinearLayout(context);
            boolean row = "row".equals(data.direction)
                    && context.getResources().getConfiguration().fontScale <= 1.3f;
            flat.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
            flat.setGravity(Gravity.CENTER_VERTICAL);
            if (row) {
                LinearLayout.LayoutParams first = new LinearLayout.LayoutParams(0, -2, 1);
                first.setMarginEnd(dp(context, 12));
                flat.addView(title, first);
                flat.addView(body, new LinearLayout.LayoutParams(0, -2, 1));
            } else {
                if (large && replace) {
                    title.setGravity(Gravity.CENTER);
                    body.setGravity(Gravity.CENTER);
                }
                flat.addView(title, new LinearLayout.LayoutParams(-1, -2));
                LinearLayout.LayoutParams description = new LinearLayout.LayoutParams(-1, -2);
                description.topMargin = dp(context, 6);
                flat.addView(body, description);
            }
            content = flat;
        }
        if (large && replace && "body".equals(data.scroll)) {
            ScrollView scroll = new ScrollView(context);
            scroll.setFillViewport(true);
            scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
            root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        } else {
            root.addView(content, new LinearLayout.LayoutParams(-1, -2));
        }
        if (data.tree == null && toggle != null) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
            params.topMargin = dp(context, 8);
            root.addView(toggle, params);
        }
        if (replace) {
            Button restore = new Button(context);
            restore.setText("Show Spotify's original");
            restore.setTypeface(family, Typeface.BOLD);
            restore.setAllCaps(false);
            restore.setTextColor(background);
            restore.setBackgroundTintList(ColorStateList.valueOf(foreground));
            restore.setOnClickListener(v -> showOriginal.run());
            LinearLayout.LayoutParams action = new LinearLayout.LayoutParams(-2, -2);
            action.topMargin = dp(context, 12);
            action.gravity = large ? Gravity.CENTER_HORIZONTAL : Gravity.START;
            if (!large && openFullscreen != null) {
                Button open = new Button(context);
                open.setAllCaps(false);
                open.setText("Open fullscreen lyrics");
                open.setTypeface(family, Typeface.BOLD);
                open.setTextColor(background);
                open.setBackgroundTintList(ColorStateList.valueOf(foreground));
                open.setOnClickListener(openFullscreen);
                LinearLayout.LayoutParams primary = new LinearLayout.LayoutParams(-2, -2);
                primary.topMargin = dp(context, 8);
                root.addView(open, primary);
            }
            root.addView(restore, action);
        }

        // Animate only arrival of the new content; stock restoration is never animated or deferred.
        if (recipe.transitionMs > 0 && !"none".equals(data.animation)
                && Build.VERSION.SDK_INT >= 26 && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            root.setAlpha(.25f);
            if ("rise".equals(data.animation)) root.setTranslationY(dp(context, 6));
            root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) {
                    android.animation.TimeInterpolator curve =
                            "linear".equals(data.easing) ? new android.view.animation.LinearInterpolator()
                            : "decelerate".equals(data.easing) ? new android.view.animation.DecelerateInterpolator()
                            : new android.view.animation.AccelerateDecelerateInterpolator();
                    view.animate().alpha(1f).translationY(0f).setInterpolator(curve)
                            .setDuration(recipe.transitionMs).start();
                }
                @Override public void onViewDetachedFromWindow(View view) {
                    view.animate().cancel();
                    view.setAlpha(1f);
                    view.setTranslationY(0f);
                    view.removeOnAttachStateChangeListener(this);
                }
            });
        }
        return root;
    }

    // A declarative toggle updates only its mounted host view, not preferences or playback.
    private static Button createToggle(Context context, TextView body, Typeface family,
                                       int foreground, int background, UiSlotContribution.Layout layout) {
        UiSlotContribution.Control control = layout.control;
        Button toggle = new Button(context);
        toggle.setAllCaps(false);
        toggle.setTypeface(family, Typeface.BOLD);
        toggle.setText(control.label);
        toggle.setTextColor(background);
        toggle.setBackgroundTintList(ColorStateList.valueOf(foreground));
        boolean longPress = "longPress".equals(control.gesture);
        if (longPress && Build.VERSION.SDK_INT >= 26) toggle.setTooltipText("Touch and hold to toggle");
        Runnable update = () -> {
            boolean active = !toggle.isSelected();
            toggle.setSelected(active);
            toggle.setText(active ? control.activeLabel : control.label);
            body.setText(active ? control.activeBody : layout.body);
        };
        if (longPress) {
            toggle.setFocusable(true);
            toggle.setOnLongClickListener(v -> { update.run(); return true; });
        } else {
            toggle.setOnClickListener(v -> update.run());
        }
        return toggle;
    }

    private static View buildTree(Context context, UiSlotContribution.Node node, TextView title,
                                  TextView body, Button toggle, boolean large) {
        if ("title".equals(node.kind)) return title;
        if ("body".equals(node.kind)) return body;
        if ("control".equals(node.kind)) return toggle;
        LinearLayout root = new LinearLayout(context);
        // The inline surface can occupy only one pane even on a wide device.
        boolean row = "row".equals(node.kind) && large
                && context.getResources().getConfiguration().screenWidthDp >= 360
                && context.getResources().getConfiguration().fontScale <= 1.3f;
        root.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        int align = "center".equals(node.align) ? Gravity.CENTER_HORIZONTAL
                : "end".equals(node.align) ? Gravity.END : Gravity.START;
        root.setGravity(align | Gravity.CENTER_VERTICAL);
        int gap = dp(context, node.gap);
        for (int i = 0; i < node.children.size(); i++) {
            View child = buildTree(context, node.children.get(i), title, body, toggle, large);
            LinearLayout.LayoutParams params;
            if (row) {
                params = new LinearLayout.LayoutParams(0, -2, 1f);
                if (i > 0) params.setMarginStart(gap);
            } else {
                params = new LinearLayout.LayoutParams(child instanceof Button ? -2 : -1, -2);
                params.topMargin = i == 0 ? 0 : gap;
                params.gravity = align;
            }
            if (child instanceof TextView && !(child instanceof Button)) {
                ((TextView) child).setGravity(align | Gravity.CENTER_VERTICAL);
            }
            root.addView(child, params);
        }
        return root;
    }

    private static int tint(int background, int overlay, int percent) {
        int stock = 100 - percent;
        return Color.rgb((Color.red(background) * stock + Color.red(overlay) * percent + 50) / 100,
                (Color.green(background) * stock + Color.green(overlay) * percent + 50) / 100,
                (Color.blue(background) * stock + Color.blue(overlay) * percent + 50) / 100);
    }

    private static int dp(Context context, int value) {
        return Math.round(context.getResources().getDisplayMetrics().density * value);
    }

    private static int readable(int foreground, int background) {
        double bg = luminance(background), fg = luminance(foreground);
        if ((Math.max(bg, fg) + .05) / (Math.min(bg, fg) + .05) >= 4.5) return foreground;
        return bg >= .179 ? Color.BLACK : Color.WHITE;
    }

    private static double luminance(int color) {
        return .2126 * srgb(Color.red(color)) + .7152 * srgb(Color.green(color)) + .0722 * srgb(Color.blue(color));
    }

    private static double srgb(int value) {
        double x = value / 255.0;
        return x <= .04045 ? x / 12.92 : Math.pow((x + .055) / 1.055, 2.4);
    }
}
