package app.spicetify.extension.spotify.settings;

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.app.AlertDialog;

/** Local design preview. Only original sample text; no Spotify playback or track data. */
final class LyricsAppearancePreview {
    private static final long[] START_MS = {0L, 1_700L, 3_650L};
    private static final long END_MS = 5_700L;
    private static final String[] SAMPLE = {
        "A quiet spark in the dark",
        "Soft colors follow the beat",
        "The room makes space for the sound",
    };

    private LyricsAppearancePreview() {}

    static int lineAt(long elapsedMs) {
        if (elapsedMs < 0 || elapsedMs >= END_MS) return -1;
        for (int i = START_MS.length - 1; i >= 0; i--) {
            if (elapsedMs >= START_MS[i]) return i;
        }
        return -1;
    }

    static void show(Context context) {
        ScrollView scroll = new ScrollView(context);
        LinearLayout root = SpotifyStyle.column(context);
        int pad = AddonUi.dp(context, 16);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        LinearLayout preview = AddonUi.hero(root, "Lyrics panel preview",
                "Sample lyrics only. This preview does not read Spotify or change its lyrics screen.");
        TextView state = AddonUi.body(context, "Ready to preview");
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        preview.addView(state);
        AddonUi.space(preview, 8);
        TextView[] lines = new TextView[SAMPLE.length];
        for (int i = 0; i < SAMPLE.length; i++) {
            TextView line = AddonUi.title(context, SAMPLE[i], 20);
            line.setPadding(AddonUi.dp(context, 8), AddonUi.dp(context, 9),
                    AddonUi.dp(context, 8), AddonUi.dp(context, 9));
            preview.addView(line);
            lines[i] = line;
        }
        Button play = AddonUi.primary(root, "Play sample", null);
        AlertDialog dialog = new AlertDialog.Builder(context).setView(scroll)
                .setNegativeButton("Close", null).create();

        class Playback implements Runnable {
            long started;
            int current = -1;
            boolean playing;

            void render(int active) {
                for (int i = 0; i < lines.length; i++) {
                    TextView line = lines[i];
                    boolean selected = i == active;
                    line.animate().cancel();
                    line.setSelected(selected);
                    line.setBackground(selected
                            ? AddonUi.rounded(context, SpotifyStyle.field(), 12) : null);
                    float alpha = selected || active < 0 ? 1f : .64f;
                    line.setTranslationY(0f);
                    if (playing && ValueAnimator.areAnimatorsEnabled()) {
                        if (selected) line.setTranslationY(AddonUi.dp(context, 7));
                        line.animate().alpha(alpha).translationY(0f).setDuration(180).start();
                    } else {
                        line.setAlpha(alpha);
                    }
                }
            }

            void stop() {
                playing = false;
                root.removeCallbacks(this);
                for (TextView line : lines) line.animate().cancel();
            }

            void start() {
                stop();
                started = SystemClock.uptimeMillis();
                current = -1;
                playing = true;
                state.setText("Sample playing");
                play.setText("Replay sample");
                run();
            }

            @Override public void run() {
                if (!playing || !dialog.isShowing()) {
                    stop();
                    return;
                }
                long elapsed = SystemClock.uptimeMillis() - started;
                int next = lineAt(elapsed);
                if (next < 0) {
                    stop();
                    render(-1);
                    state.setText("Sample complete");
                    return;
                }
                if (next != current) {
                    current = next;
                    render(next);
                }
                long nextBoundary = next + 1 < START_MS.length ? START_MS[next + 1] : END_MS;
                root.postDelayed(this, Math.max(1L, nextBoundary - elapsed));
            }
        }
        Playback playback = new Playback();
        play.setOnClickListener(v -> playback.start());
        dialog.setOnDismissListener(d -> playback.stop());
        dialog.show();
    }
}
