package com.ricardosaraujo.parkedvideodiagnostic;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.VideoView;

import java.util.Locale;

/**
 * Honest parked-video diagnostic.
 *
 * Declared in the manifest as android:appCategory="video" with a
 * CAR_LAUNCHER entry and deliberately WITHOUT distractionOptimized,
 * so a car system should refuse or suspend it while driving.
 * It also pauses itself in onPause() and on window-focus loss.
 * Playback never starts automatically: the user must press Play.
 */
public class MainActivity extends Activity {
    // "Big Buck Bunny" (Blender Foundation), licensed CC BY 3.0.
    // Streamed as a legal, publicly licensed test video; not bundled.
    private static final String TEST_VIDEO_URL =
            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4";

    private VideoView video;
    private TextView status;
    private Button playPause;
    private int savedPositionMs = 0;
    private boolean prepared = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            savedPositionMs = savedInstanceState.getInt("positionMs", 0);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(12, 14, 18));
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);

        TextView title = text("Parked Video Diagnostic", 24, Color.WHITE);
        root.addView(title);
        TextView warning = text(
                "PARKED USE ONLY. Declared appCategory=video, CAR_LAUNCHER, "
                        + "not distraction-optimized. The car system should block "
                        + "this while driving; this app never tries to bypass that.",
                15, Color.rgb(255, 205, 92));
        root.addView(warning);
        root.addView(text(diagnostics(), 13, Color.rgb(178, 190, 205)));

        video = new VideoView(this);
        video.setBackgroundColor(Color.BLACK);
        LinearLayout.LayoutParams videoParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        videoParams.topMargin = dp(10);
        videoParams.bottomMargin = dp(10);
        root.addView(video, videoParams);

        MediaController controller = new MediaController(this);
        controller.setAnchorView(video);
        video.setMediaController(controller);
        video.setVideoURI(Uri.parse(TEST_VIDEO_URL));
        video.setOnPreparedListener(mp -> {
            prepared = true;
            if (savedPositionMs > 0) video.seekTo(savedPositionMs);
            setStatus("Ready: " + mp.getVideoWidth() + "x" + mp.getVideoHeight()
                    + ", duration " + formatTime(mp.getDuration())
                    + ". Press Play (parked only).");
        });
        video.setOnCompletionListener(mp -> {
            savedPositionMs = 0;
            playPause.setText("Play");
            setStatus("Playback finished.");
        });
        video.setOnErrorListener((mp, what, extra) -> {
            setStatus("Video error (what=" + what + ", extra=" + extra
                    + "). Check the network connection and press Play to retry.");
            playPause.setText("Play");
            return true;
        });

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER);
        playPause = button("Play", v -> togglePlay());
        controls.addView(playPause, weightParams());
        controls.addView(button("-10s", v -> seekBy(-10_000)), weightParams());
        controls.addView(button("+10s", v -> seekBy(10_000)), weightParams());
        controls.addView(button("Restart", v -> {
            savedPositionMs = 0;
            video.seekTo(0);
            setStatus("Back to the start. Press Play.");
        }), weightParams());
        root.addView(controls);

        status = text("Loading the CC-BY test video...", 14, Color.WHITE);
        root.addView(status);
        root.addView(text(
                "Test video: Big Buck Bunny, (c) Blender Foundation, "
                        + "licensed under Creative Commons Attribution 3.0 "
                        + "(creativecommons.org/licenses/by/3.0).",
                12, Color.rgb(150, 160, 175)));

        setContentView(root);
    }

    private void togglePlay() {
        if (video.isPlaying()) {
            pausePlayback("Paused by user at " + formatTime(video.getCurrentPosition()) + ".");
        } else {
            video.start();
            playPause.setText("Pause");
            setStatus(prepared ? "Playing (parked only)." : "Buffering...");
        }
    }

    private void seekBy(int deltaMs) {
        int target = Math.max(0, video.getCurrentPosition() + deltaMs);
        int duration = video.getDuration();
        if (duration > 0) target = Math.min(target, duration);
        video.seekTo(target);
        savedPositionMs = target;
        setStatus("Position " + formatTime(target) + ".");
    }

    private void pausePlayback(String message) {
        if (video != null && video.isPlaying()) {
            savedPositionMs = video.getCurrentPosition();
            video.pause();
        }
        if (playPause != null) playPause.setText("Play");
        setStatus(message);
    }

    @Override
    protected void onPause() {
        // A UX-restriction / driving state typically pauses the activity;
        // playback stops here and never resumes on its own.
        pausePlayback("Paused because the app left the foreground "
                + "(for example, driving restrictions). Press Play when parked.");
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus) pausePlayback("Paused: window lost focus.");
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("positionMs",
                video == null ? savedPositionMs : video.getCurrentPosition());
    }

    private String diagnostics() {
        ApplicationInfo info = getApplicationInfo();
        String category = info.category == ApplicationInfo.CATEGORY_VIDEO
                ? "video (" + info.category + ")" : String.valueOf(info.category);
        boolean automotive = getPackageManager()
                .hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE);
        UiModeManager uiMode = (UiModeManager) getSystemService(UI_MODE_SERVICE);
        boolean carMode = uiMode != null
                && uiMode.getCurrentModeType() == Configuration.UI_MODE_TYPE_CAR;
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        return "package=" + getPackageName()
                + "\nappCategory=" + category
                + "  FEATURE_AUTOMOTIVE=" + automotive
                + "  UI_MODE_TYPE_CAR=" + carMode
                + "\ndevice=" + Build.MANUFACTURER + " " + Build.MODEL
                + " (" + Build.DEVICE + "), Android SDK " + Build.VERSION.SDK_INT
                + "\ndisplay=" + metrics.widthPixels + "x" + metrics.heightPixels
                + " @" + String.format(Locale.US, "%.2f", metrics.density) + "x";
    }

    private void setStatus(String message) {
        if (status != null) status.setText(message);
    }

    private static String formatTime(int ms) {
        int totalSeconds = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    private TextView text(String value, int sp, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setPadding(0, dp(4), 0, dp(4));
        return view;
    }

    private Button button(String label, android.view.View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(16);
        button.setOnClickListener(listener);
        return button;
    }

    private LinearLayout.LayoutParams weightParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(dp(4), 0, dp(4), 0);
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
