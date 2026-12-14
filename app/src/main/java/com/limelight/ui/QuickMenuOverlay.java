package com.limelight.ui;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.LinearInterpolator;
import android.view.animation.RotateAnimation;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import com.limelight.R;

import com.limelight.nvstream.NvConnection;
import com.limelight.nvstream.input.KeyboardPacket;
import com.limelight.nvstream.jni.MoonBridge;
import com.limelight.preferences.PreferenceConfiguration;

public class QuickMenuOverlay {

    public interface Callbacks {
        void onTouchModeChanged(PreferenceConfiguration.TouchMode newMode);
        void onWindowsTouchKeyboardChanged(boolean enabled);
        void onWindowsDisplayScaleChanged(int scalePercent);
        void onLiveBitrateChanged(int bitrateKbps);
        void onRestartStreaming();
        void onQuitStreaming();
        void onToggleKeyboard();
        void onToggleVirtualController();
        boolean isVirtualControllerVisible();
        void onSyncClipboardToHost();
        void onSyncClipboardFromHost();
    }

    private final Activity activity;
    private final FrameLayout rootContainer;
    private final NvConnection conn;
    private final PreferenceConfiguration prefConfig;
    private final Callbacks callbacks;

    private View topPill;
    private LinearLayout poorConnectionIsland;
    private FrameLayout overlayBackdrop;
    private LinearLayout mainBarContainer;
    private LinearLayout shortcutsPanel;
    private LinearLayout settingsPanel;
    private TextView[] touchModeButtons = new TextView[3];
    private TextView virtualControllerLabel;
    private TextView statsStatusView;
    private TextView statsBodyView;
    private TextView bitrateHintView;
    private boolean isPoorConnection = false;
    private boolean adaptiveBitrateEnabled = false;
    private int liveBitrateKbps = 20000;
    private int pendingLiveBitrateKbps = 0;
    private int adaptiveGoodTicks = 0;
    private int adaptiveCooldownTicks = 0;
    private long baselineRttMs = 0;
    private final Handler statsHandler = new Handler(Looper.getMainLooper());
    private final Runnable bitrateDebounceRunnable = new Runnable() {
        @Override
        public void run() {
            if (pendingLiveBitrateKbps >= 500) {
                callbacks.onLiveBitrateChanged(pendingLiveBitrateKbps);
            }
        }
    };
    private final Runnable adaptiveTickRunnable = new Runnable() {
        @Override
        public void run() {
            runAdaptiveBitrateTick();
            statsHandler.postDelayed(this, 1000);
        }
    };
    private final Runnable statsUpdater = new Runnable() {
        @Override
        public void run() {
            if (overlayBackdrop != null && overlayBackdrop.getVisibility() == View.VISIBLE) {
                refreshStats();
                statsHandler.postDelayed(this, 1000);
            }
        }
    };
    private FrameLayout restartOverlay;
    private ImageView restartFrameImage;
    private ImageView restartSpinnerIcon;
    private TextView restartLabel;

    public QuickMenuOverlay(Activity activity, FrameLayout rootContainer,
                            NvConnection conn, PreferenceConfiguration prefConfig,
                            Callbacks callbacks) {
        this.activity = activity;
        this.rootContainer = rootContainer;
        this.conn = conn;
        this.prefConfig = prefConfig;
        this.callbacks = callbacks;
        buildViews();
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value,
                activity.getResources().getDisplayMetrics());
    }

    private GradientDrawable roundedBg(int fillColor, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) {
            d.setStroke(dp(strokeDp), strokeColor);
        }
        return d;
    }

    private void buildViews() {
        // 1. Always-visible top-center circular button with Orcraft ring icon
        ImageView pill = new ImageView(activity);
        pill.setImageResource(R.drawable.ic_orcraft_ring);
        pill.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pill.setPadding(dp(8), dp(8), dp(8), dp(8));
        pill.setBackground(roundedBg(0xCC111626, 20, 0x66FFFFFF, 1));
        FrameLayout.LayoutParams pillParams = new FrameLayout.LayoutParams(dp(40), dp(40));
        pillParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        pillParams.topMargin = dp(8);
        pill.setLayoutParams(pillParams);
        pill.setOnClickListener(v -> showMenu());
        topPill = pill;
        rootContainer.addView(topPill);

        // 1b. Dynamic Island poor-connection pill at top-center
        poorConnectionIsland = new LinearLayout(activity);
        poorConnectionIsland.setOrientation(LinearLayout.HORIZONTAL);
        poorConnectionIsland.setGravity(Gravity.CENTER_VERTICAL);
        poorConnectionIsland.setPadding(dp(14), dp(8), dp(14), dp(8));
        poorConnectionIsland.setBackground(roundedBg(0xF5050608, 20, 0x88EF4444, 1));
        poorConnectionIsland.setElevation(dp(8));
        poorConnectionIsland.setVisibility(View.GONE);
        poorConnectionIsland.setOnClickListener(v -> showMenu());

        View perfGaugeView = new View(activity) {
            private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override
            protected void onDraw(android.graphics.Canvas canvas) {
                float w = getWidth();
                float h = getHeight();
                p.setColor(0xFFEF4444);
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(dp(2));
                p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                android.graphics.RectF oval = new android.graphics.RectF(dp(2), dp(3), w - dp(2), h - dp(1));
                canvas.drawArc(oval, 150, 240, false, p);
                canvas.drawLine(w * 0.5f, h * 0.62f, w * 0.74f, h * 0.36f, p);
                p.setStyle(android.graphics.Paint.Style.FILL);
                canvas.drawCircle(w * 0.5f, h * 0.62f, dp(2), p);
            }
        };
        LinearLayout.LayoutParams gaugeLp = new LinearLayout.LayoutParams(dp(20), dp(20));
        gaugeLp.rightMargin = dp(8);
        perfGaugeView.setLayoutParams(gaugeLp);
        poorConnectionIsland.addView(perfGaugeView);

        TextView poorText = new TextView(activity);
        poorText.setText("Mauvaise connexion");
        poorText.setTextColor(Color.WHITE);
        poorText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        poorText.setTypeface(Typeface.DEFAULT_BOLD);
        poorConnectionIsland.addView(poorText);

        View redDot = new View(activity);
        redDot.setBackground(roundedBg(0xFFEF4444, 4, 0, 0));
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(7), dp(7));
        dotLp.leftMargin = dp(8);
        redDot.setLayoutParams(dotLp);
        poorConnectionIsland.addView(redDot);

        FrameLayout.LayoutParams islandParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        islandParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        islandParams.topMargin = dp(54);
        poorConnectionIsland.setLayoutParams(islandParams);
        rootContainer.addView(poorConnectionIsland);

        SharedPreferences initPrefs = PreferenceManager.getDefaultSharedPreferences(activity);
        adaptiveBitrateEnabled = initPrefs.getBoolean("orcraft_adaptive_bitrate", false);
        liveBitrateKbps = prefConfig.bitrate;
        if (adaptiveBitrateEnabled) {
            statsHandler.postDelayed(adaptiveTickRunnable, 2000);
        }

        // 2. Full-screen translucent overlay (hidden initially)
        overlayBackdrop = new FrameLayout(activity);
        overlayBackdrop.setBackgroundColor(0x99070A14);
        overlayBackdrop.setVisibility(View.GONE);
        overlayBackdrop.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlayBackdrop.setOnClickListener(v -> hideMenu());

        // Top-center close button
        ImageView closePill = new ImageView(activity);
        closePill.setImageResource(R.drawable.ic_qm_close);
        closePill.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        closePill.setPadding(dp(10), dp(6), dp(10), dp(6));
        closePill.setBackground(roundedBg(0xEE1A2036, 16, 0x886366F1, 1));
        FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(dp(46), dp(32));
        closeParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        closeParams.topMargin = dp(10);
        closePill.setLayoutParams(closeParams);
        closePill.setOnClickListener(v -> hideMenu());
        overlayBackdrop.addView(closePill);

        // Top-right touch mode pill: Trackpad | Souris | Tactile
        LinearLayout touchPill = new LinearLayout(activity);
        touchPill.setOrientation(LinearLayout.HORIZONTAL);
        touchPill.setPadding(dp(4), dp(4), dp(4), dp(4));
        touchPill.setBackground(roundedBg(0xEE111626, 20, 0x44FFFFFF, 1));
        FrameLayout.LayoutParams touchPillParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        touchPillParams.gravity = Gravity.TOP | Gravity.END;
        touchPillParams.topMargin = dp(10);
        touchPillParams.rightMargin = dp(14);
        touchPill.setLayoutParams(touchPillParams);
        touchPill.setOnClickListener(v -> {}); // consume clicks

        String[] labels = new String[] { "Trackpad", "Souris", "Tactile" };
        PreferenceConfiguration.TouchMode[] modes = new PreferenceConfiguration.TouchMode[] {
                PreferenceConfiguration.TouchMode.TRACKPAD,
                PreferenceConfiguration.TouchMode.DIRECT_MOUSE,
                PreferenceConfiguration.TouchMode.NATIVE_TOUCH
        };
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView btn = new TextView(activity);
            btn.setText(labels[i]);
            btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            btn.setTypeface(Typeface.DEFAULT_BOLD);
            btn.setPadding(dp(12), dp(6), dp(12), dp(6));
            btn.setGravity(Gravity.CENTER);
            btn.setOnClickListener(v -> {
                prefConfig.touchMode = modes[idx];
                saveTouchModePref(modes[idx]);
                updateTouchPillSelection();
                callbacks.onTouchModeChanged(modes[idx]);
            });
            touchModeButtons[i] = btn;
            touchPill.addView(btn);
        }
        updateTouchPillSelection();
        overlayBackdrop.addView(touchPill);

        // Top-left live Usage Stats card
        LinearLayout statsCard = new LinearLayout(activity);
        statsCard.setOrientation(LinearLayout.VERTICAL);
        statsCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        statsCard.setBackground(roundedBg(0xEE111626, 12, 0x38FFFFFF, 1));
        FrameLayout.LayoutParams statsParams = new FrameLayout.LayoutParams(
                dp(195), ViewGroup.LayoutParams.WRAP_CONTENT);
        statsParams.gravity = Gravity.TOP | Gravity.START;
        statsParams.topMargin = dp(10);
        statsParams.leftMargin = dp(14);
        statsCard.setLayoutParams(statsParams);
        statsCard.setOnClickListener(v -> {});

        TextView statsTitle = new TextView(activity);
        statsTitle.setText("Usage stats");
        statsTitle.setTextColor(Color.WHITE);
        statsTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        statsTitle.setTypeface(Typeface.DEFAULT_BOLD);
        statsCard.addView(statsTitle);

        statsStatusView = new TextView(activity);
        statsStatusView.setText("● Great");
        statsStatusView.setTextColor(0xFF4ADE80);
        statsStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statsStatusView.setTypeface(Typeface.DEFAULT_BOLD);
        statsStatusView.setPadding(0, dp(3), 0, dp(4));
        statsCard.addView(statsStatusView);

        statsBodyView = new TextView(activity);
        statsBodyView.setTextColor(0xFFDCE4F2);
        statsBodyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        statsCard.addView(statsBodyView);

        overlayBackdrop.addView(statsCard);

        // Center sub-panels: Shortcuts & Settings (hidden unless opened)
        shortcutsPanel = buildShortcutsPanel();
        overlayBackdrop.addView(shortcutsPanel);

        settingsPanel = buildSettingsPanel();
        overlayBackdrop.addView(settingsPanel);

        // Bottom action bar (responsive HorizontalScrollView so it never clips on small phones)
        android.widget.HorizontalScrollView barScroll = new android.widget.HorizontalScrollView(activity);
        barScroll.setHorizontalScrollBarEnabled(false);
        FrameLayout.LayoutParams scrollParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scrollParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        scrollParams.bottomMargin = dp(16);
        scrollParams.leftMargin = dp(12);
        scrollParams.rightMargin = dp(12);
        barScroll.setLayoutParams(scrollParams);

        mainBarContainer = new LinearLayout(activity);
        mainBarContainer.setOrientation(LinearLayout.HORIZONTAL);
        mainBarContainer.setGravity(Gravity.CENTER);
        mainBarContainer.setPadding(dp(10), dp(10), dp(10), dp(10));
        mainBarContainer.setBackground(roundedBg(0xEE111626, 16, 0x33FFFFFF, 1));
        mainBarContainer.setOnClickListener(v -> {}); // consume clicks

        mainBarContainer.addView(makeActionButton(R.drawable.ic_qm_home, "Home", v -> {
            hideMenu();
            callbacks.onQuitStreaming();
        }));
        mainBarContainer.addView(makeActionButton(R.drawable.ic_qm_settings, "Settings", v -> toggleSubPanel(settingsPanel)));
        mainBarContainer.addView(makeActionButton(R.drawable.ic_qm_restart, "Restart", v -> {
            hideMenu();
            callbacks.onRestartStreaming();
        }));
        mainBarContainer.addView(makeActionButton(R.drawable.ic_qm_keyboard, "Keyboard", v -> {
            hideMenu();
            callbacks.onToggleKeyboard();
        }));
        mainBarContainer.addView(makeActionButton(R.drawable.ic_qm_shortcuts, "Shortcuts", v -> toggleSubPanel(shortcutsPanel)));
        LinearLayout vcBtn = makeActionButton(R.drawable.ic_qm_controller, "Controller", v -> {
            callbacks.onToggleVirtualController();
            updateVirtualControllerState();
        });
        virtualControllerLabel = (TextView) vcBtn.getChildAt(1);
        mainBarContainer.addView(vcBtn);

        barScroll.addView(mainBarContainer);
        overlayBackdrop.addView(barScroll);
        rootContainer.addView(overlayBackdrop);
    }

    private LinearLayout makeActionButton(int iconResId, String label, View.OnClickListener listener) {
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(14), dp(6), dp(14), dp(6));

        ImageView iconIv = new ImageView(activity);
        iconIv.setImageResource(iconResId);
        iconIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(24), dp(24));
        iconLp.bottomMargin = dp(4);
        iconIv.setLayoutParams(iconLp);

        TextView labelTv = new TextView(activity);
        labelTv.setText(label);
        labelTv.setTextColor(0xFFE2E8F0);
        labelTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        labelTv.setGravity(Gravity.CENTER);

        col.addView(iconIv);
        col.addView(labelTv);
        col.setOnClickListener(listener);
        return col;
    }

    private LinearLayout buildShortcutsPanel() {
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(14));
        panel.setBackground(roundedBg(0xF5111626, 14, 0x44FFFFFF, 1));
        panel.setVisibility(View.GONE);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER;
        panel.setLayoutParams(params);
        panel.setOnClickListener(v -> {});

        TextView title = new TextView(activity);
        title.setText("Shortcuts Windows");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(10));
        panel.addView(title);

        Object[][] shortcuts = new Object[][] {
                { "Win", (short) 0x5B, (byte) 0 },
                { "Alt + Tab", (short) 0x09, (byte) KeyboardPacket.MODIFIER_ALT },
                { "Ctrl + Alt + Del", (short) 0x2E, (byte) (KeyboardPacket.MODIFIER_CTRL | KeyboardPacket.MODIFIER_ALT) },
                { "Alt + F4", (short) 0x73, (byte) KeyboardPacket.MODIFIER_ALT },
                { "Win + D", (short) 0x44, (byte) KeyboardPacket.MODIFIER_META },
                { "Ctrl + Shift + Esc", (short) 0x1B, (byte) (KeyboardPacket.MODIFIER_CTRL | KeyboardPacket.MODIFIER_SHIFT) },
                { "Win + Tab", (short) 0x09, (byte) KeyboardPacket.MODIFIER_META },
                { "Win + L", (short) 0x4C, (byte) KeyboardPacket.MODIFIER_META },
                { "Ctrl + C", (short) 0x43, (byte) KeyboardPacket.MODIFIER_CTRL },
                { "Ctrl + V", (short) 0x56, (byte) KeyboardPacket.MODIFIER_CTRL },
                { "Win + E", (short) 0x45, (byte) KeyboardPacket.MODIFIER_META },
                { "Esc", (short) 0x1B, (byte) 0 },
        };

        LinearLayout row = null;
        for (int i = 0; i < shortcuts.length; i++) {
            if (i % 4 == 0) {
                row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                panel.addView(row);
            }
            final String name = (String) shortcuts[i][0];
            final short vk = (short) shortcuts[i][1];
            final byte mod = (byte) shortcuts[i][2];

            TextView btn = new TextView(activity);
            btn.setText(name);
            btn.setTextColor(Color.WHITE);
            btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            btn.setGravity(Gravity.CENTER);
            btn.setPadding(dp(10), dp(9), dp(10), dp(9));
            btn.setBackground(roundedBg(0xFF1E2640, 8, 0x33FFFFFF, 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            btn.setLayoutParams(lp);
            btn.setOnClickListener(v -> {
                if (conn != null) {
                    conn.sendKeyboardInput(vk, KeyboardPacket.KEY_DOWN, mod, (byte) 0);
                    conn.sendKeyboardInput(vk, KeyboardPacket.KEY_UP, mod, (byte) 0);
                }
                hideMenu();
            });
            row.addView(btn);
        }

        // Bidirectional Clipboard Sync row
        LinearLayout clipRow = new LinearLayout(activity);
        clipRow.setOrientation(LinearLayout.HORIZONTAL);
        clipRow.setPadding(0, dp(8), 0, 0);

        TextView sendClipBtn = new TextView(activity);
        sendClipBtn.setText("Presse-papiers → PC");
        sendClipBtn.setTextColor(Color.WHITE);
        sendClipBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sendClipBtn.setGravity(Gravity.CENTER);
        sendClipBtn.setPadding(dp(12), dp(9), dp(12), dp(9));
        sendClipBtn.setBackground(roundedBg(0xFF2B3556, 8, 0x55F59E0B, 1));
        LinearLayout.LayoutParams clp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp1.setMargins(dp(4), dp(2), dp(4), dp(2));
        sendClipBtn.setLayoutParams(clp1);
        sendClipBtn.setOnClickListener(v -> {
            callbacks.onSyncClipboardToHost();
            hideMenu();
        });
        clipRow.addView(sendClipBtn);

        TextView recvClipBtn = new TextView(activity);
        recvClipBtn.setText("PC → Appareil");
        recvClipBtn.setTextColor(Color.WHITE);
        recvClipBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        recvClipBtn.setGravity(Gravity.CENTER);
        recvClipBtn.setPadding(dp(12), dp(9), dp(12), dp(9));
        recvClipBtn.setBackground(roundedBg(0xFF2B3556, 8, 0x55F59E0B, 1));
        LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp2.setMargins(dp(4), dp(2), dp(4), dp(2));
        recvClipBtn.setLayoutParams(clp2);
        recvClipBtn.setOnClickListener(v -> {
            callbacks.onSyncClipboardFromHost();
            hideMenu();
        });
        clipRow.addView(recvClipBtn);
        panel.addView(clipRow);

        return panel;
    }

    private LinearLayout buildSettingsPanel() {
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(14), dp(18), dp(14));
        panel.setBackground(roundedBg(0xF5111626, 14, 0x44FFFFFF, 1));
        panel.setVisibility(View.GONE);
        int screenW = activity.getResources().getDisplayMetrics().widthPixels;
        int panelW = Math.min(dp(340), (int) (screenW * 0.90f));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                panelW, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER;
        panel.setLayoutParams(params);
        panel.setOnClickListener(v -> {});

        TextView title = new TextView(activity);
        title.setText("Network & Bitrate");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        panel.addView(title);

        final TextView bitrateVal = new TextView(activity);
        bitrateVal.setText(String.format("%.1f Mbps", prefConfig.bitrate / 1000.0f));
        bitrateVal.setTextColor(0xFF818CF8);
        bitrateVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        bitrateVal.setPadding(0, dp(8), 0, dp(4));
        panel.addView(bitrateVal);

        SeekBar seekBar = new SeekBar(activity);
        seekBar.setMax(149); // 1 to 150 Mbps
        seekBar.setProgress(Math.max(0, Math.min(149, (prefConfig.bitrate / 1000) - 1)));
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int kbps = (progress + 1) * 1000;
                bitrateVal.setText(String.format("%.1f Mbps", kbps / 1000.0f));
                if (fromUser) {
                    prefConfig.bitrate = kbps;
                    liveBitrateKbps = kbps;
                    SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
                    prefs.edit().putInt("seekbar_bitrate_kbps", kbps).apply();
                    pendingLiveBitrateKbps = kbps;
                    statsHandler.removeCallbacks(bitrateDebounceRunnable);
                    statsHandler.postDelayed(bitrateDebounceRunnable, 150);
                    updateBitrateHintText();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        panel.addView(seekBar);

        bitrateHintView = new TextView(activity);
        bitrateHintView.setText("Appliqué en direct sans redémarrer le stream.");
        bitrateHintView.setTextColor(0xFF94A3B8);
        bitrateHintView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        bitrateHintView.setPadding(0, dp(6), 0, dp(10));
        panel.addView(bitrateHintView);

        LinearLayout adaptiveRow = new LinearLayout(activity);
        adaptiveRow.setOrientation(LinearLayout.HORIZONTAL);
        adaptiveRow.setGravity(Gravity.CENTER_VERTICAL);
        adaptiveRow.setPadding(0, 0, 0, dp(10));

        TextView adaptiveLabel = new TextView(activity);
        adaptiveLabel.setText("Bitrate adaptatif (auto réseau)");
        adaptiveLabel.setTextColor(Color.WHITE);
        adaptiveLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        adaptiveLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        adaptiveRow.addView(adaptiveLabel);

        Switch adaptiveSwitch = new Switch(activity);
        adaptiveSwitch.setChecked(adaptiveBitrateEnabled);
        adaptiveSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            adaptiveBitrateEnabled = isChecked;
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
            prefs.edit().putBoolean("orcraft_adaptive_bitrate", isChecked).apply();
            adaptiveGoodTicks = 0;
            adaptiveCooldownTicks = 0;
            statsHandler.removeCallbacks(adaptiveTickRunnable);
            if (isChecked) {
                liveBitrateKbps = prefConfig.bitrate;
                statsHandler.postDelayed(adaptiveTickRunnable, 1500);
            } else {
                liveBitrateKbps = prefConfig.bitrate;
                callbacks.onLiveBitrateChanged(liveBitrateKbps);
            }
            updateBitrateHintText();
        });
        adaptiveRow.addView(adaptiveSwitch);
        panel.addView(adaptiveRow);

        LinearLayout kbRow = new LinearLayout(activity);
        kbRow.setOrientation(LinearLayout.HORIZONTAL);
        kbRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView kbLabel = new TextView(activity);
        kbLabel.setText("Clavier visuel Windows (tactile)");
        kbLabel.setTextColor(Color.WHITE);
        kbLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        kbLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        kbRow.addView(kbLabel);

        Switch kbSwitch = new Switch(activity);
        kbSwitch.setChecked(prefConfig.windowsTouchKeyboard);
        kbSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefConfig.windowsTouchKeyboard = isChecked;
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
            prefs.edit().putBoolean("checkbox_windows_touch_keyboard", isChecked).apply();
            callbacks.onWindowsTouchKeyboardChanged(isChecked);
        });
        kbRow.addView(kbSwitch);
        panel.addView(kbRow);

        LinearLayout scaleRow = new LinearLayout(activity);
        scaleRow.setOrientation(LinearLayout.HORIZONTAL);
        scaleRow.setGravity(Gravity.CENTER_VERTICAL);
        scaleRow.setPadding(0, dp(10), 0, 0);

        TextView scaleLabel = new TextView(activity);
        scaleLabel.setText("Échelle Windows");
        scaleLabel.setTextColor(Color.WHITE);
        scaleLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        scaleLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        scaleRow.addView(scaleLabel);

        final int[] scaleValues = new int[]{0, 100, 125, 150, 175, 200, 225, 250, 300};
        final String[] scaleLabels = new String[]{"Auto", "100%", "125%", "150%", "175%", "200%", "225%", "250%", "300%"};

        TextView scaleBtn = new TextView(activity);
        scaleBtn.setText(prefConfig.windowsDisplayScale >= 100 ? (prefConfig.windowsDisplayScale + "% ▾") : "Auto ▾");
        scaleBtn.setTextColor(Color.WHITE);
        scaleBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        scaleBtn.setTypeface(null, Typeface.BOLD);
        scaleBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        scaleBtn.setBackground(makeRoundedBg(0x33FFFFFF, dp(8), 0x44FFFFFF, dp(1)));
        scaleBtn.setOnClickListener(v -> {
            new android.app.AlertDialog.Builder(activity)
                    .setTitle("Mise à l'échelle Windows")
                    .setItems(scaleLabels, (dialog, which) -> {
                        int chosen = scaleValues[which];
                        prefConfig.windowsDisplayScale = chosen;
                        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
                        prefs.edit().putString("list_windows_display_scale", String.valueOf(chosen)).apply();
                        scaleBtn.setText(chosen >= 100 ? (chosen + "% ▾") : "Auto ▾");
                        callbacks.onWindowsDisplayScaleChanged(chosen);
                    })
                    .show();
        });
        scaleRow.addView(scaleBtn);
        panel.addView(scaleRow);

        return panel;
    }

    private void toggleSubPanel(View target) {
        boolean show = target.getVisibility() != View.VISIBLE;
        shortcutsPanel.setVisibility(View.GONE);
        settingsPanel.setVisibility(View.GONE);
        if (show) {
            target.setVisibility(View.VISIBLE);
        }
    }

    private void updateTouchPillSelection() {
        int active = 0;
        if (prefConfig.touchMode == PreferenceConfiguration.TouchMode.DIRECT_MOUSE) {
            active = 1;
        } else if (prefConfig.touchMode == PreferenceConfiguration.TouchMode.NATIVE_TOUCH) {
            active = 2;
        }
        for (int i = 0; i < 3; i++) {
            if (i == active) {
                touchModeButtons[i].setBackground(roundedBg(0xFF6366F1, 14, 0, 0));
                touchModeButtons[i].setTextColor(Color.WHITE);
            } else {
                touchModeButtons[i].setBackground(null);
                touchModeButtons[i].setTextColor(0xFFCBD5E1);
            }
        }
    }

    private void saveTouchModePref(PreferenceConfiguration.TouchMode mode) {
        String val = "trackpad";
        if (mode == PreferenceConfiguration.TouchMode.DIRECT_MOUSE) {
            val = "direct_mouse";
        } else if (mode == PreferenceConfiguration.TouchMode.NATIVE_TOUCH) {
            val = "native_touch";
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        prefs.edit().putString("touch_mode", val).apply();
    }

    private void updateVirtualControllerState() {
        if (virtualControllerLabel != null) {
            virtualControllerLabel.setTextColor(
                    callbacks.isVirtualControllerVisible() ? 0xFF818CF8 : 0xFFE2E8F0);
        }
    }

    private void refreshStats() {
        if (statsStatusView == null || statsBodyView == null) {
            return;
        }
        long rttInfo = MoonBridge.getEstimatedRttInfo();
        boolean hasRtt = rttInfo >= 0;
        int rtt = hasRtt ? (int)(rttInfo >> 32) : 0;
        int variance = hasRtt ? (int)(rttInfo & 0xFFFFFFFFL) : 0;

        if (hasRtt && rtt >= 80) {
            statsStatusView.setText("● Poor");
            statsStatusView.setTextColor(0xFFF87171);
        } else if (hasRtt && rtt >= 40) {
            statsStatusView.setText("● Good");
            statsStatusView.setTextColor(0xFFFACC15);
        } else {
            statsStatusView.setText("● Great");
            statsStatusView.setTextColor(0xFF4ADE80);
        }

        String rttStr = hasRtt ? (rtt + " ms (±" + variance + ")") : "-- ms";
        statsBodyView.setText(String.format("Res: %dx%d @ %d FPS\nBitrate: %.1f Mbps\nLatency: %s",
                prefConfig.width, prefConfig.height, prefConfig.fps,
                prefConfig.bitrate / 1000.0f, rttStr));
    }

    public void showMenu() {
        updateTouchPillSelection();
        updateVirtualControllerState();
        refreshStats();
        shortcutsPanel.setVisibility(View.GONE);
        settingsPanel.setVisibility(View.GONE);
        overlayBackdrop.setVisibility(View.VISIBLE);
        topPill.setVisibility(View.GONE);
        statsHandler.removeCallbacks(statsUpdater);
        statsHandler.postDelayed(statsUpdater, 1000);
    }

    public void hideMenu() {
        statsHandler.removeCallbacks(statsUpdater);
        overlayBackdrop.setVisibility(View.GONE);
        shortcutsPanel.setVisibility(View.GONE);
        settingsPanel.setVisibility(View.GONE);
        topPill.setVisibility(View.VISIBLE);
    }

    public static Bitmap blurBitmap(Bitmap src) {
        if (src == null || src.getWidth() <= 0 || src.getHeight() <= 0) {
            return null;
        }
        int smallW = Math.max(1, src.getWidth() / 16);
        int smallH = Math.max(1, src.getHeight() / 16);
        Bitmap small = Bitmap.createScaledBitmap(src, smallW, smallH, true);
        return Bitmap.createScaledBitmap(small, src.getWidth(), src.getHeight(), true);
    }

    public void setPoorConnection(boolean poor) {
        isPoorConnection = poor;
        if (poorConnectionIsland == null) return;
        if (poor) {
            if (poorConnectionIsland.getVisibility() != View.VISIBLE) {
                poorConnectionIsland.setAlpha(0f);
                poorConnectionIsland.setVisibility(View.VISIBLE);
                poorConnectionIsland.animate().alpha(1f).setDuration(200).start();
            }
        } else {
            if (poorConnectionIsland.getVisibility() == View.VISIBLE) {
                poorConnectionIsland.animate().alpha(0f).setDuration(200).withEndAction(() -> {
                    if (!isPoorConnection && poorConnectionIsland != null) {
                        poorConnectionIsland.setVisibility(View.GONE);
                    }
                }).start();
            }
        }
    }

    private void updateBitrateHintText() {
        if (bitrateHintView == null) return;
        if (adaptiveBitrateEnabled && liveBitrateKbps != prefConfig.bitrate) {
            bitrateHintView.setText(String.format("Appliqué en direct • Bitrate actif : %.1f Mbps", liveBitrateKbps / 1000.0f));
            bitrateHintView.setTextColor(0xFFFBBF24);
        } else {
            bitrateHintView.setText("Appliqué en direct sans redémarrer le stream.");
            bitrateHintView.setTextColor(0xFF94A3B8);
        }
    }

    private void runAdaptiveBitrateTick() {
        if (!adaptiveBitrateEnabled) return;
        if (liveBitrateKbps <= 0) liveBitrateKbps = prefConfig.bitrate;
        if (adaptiveCooldownTicks > 0) adaptiveCooldownTicks--;

        long rttInfo = MoonBridge.getEstimatedRttInfo();
        long rtt = (rttInfo != -1) ? (rttInfo >> 32) : -1;
        long variance = (rttInfo != -1) ? (rttInfo & 0xFFFFFFFFL) : 0;
        if (rtt > 0) {
            if (baselineRttMs <= 0) {
                baselineRttMs = rtt;
            } else if (!isPoorConnection && variance < 15) {
                baselineRttMs = (long) (baselineRttMs * 0.92 + rtt * 0.08);
            }
        }

        int targetKbps = prefConfig.bitrate;
        int minKbps = Math.max(2000, targetKbps / 5);
        boolean rttSpike = (baselineRttMs > 0 && rtt > baselineRttMs + 45 && variance > 12);
        boolean degraded = isPoorConnection || rttSpike;

        if (degraded) {
            adaptiveGoodTicks = 0;
            if (adaptiveCooldownTicks == 0 && liveBitrateKbps > minKbps) {
                int nextKbps = Math.max(minKbps, ((int) (liveBitrateKbps * 0.80f) / 500) * 500);
                if (nextKbps != liveBitrateKbps) {
                    liveBitrateKbps = nextKbps;
                    adaptiveCooldownTicks = 2;
                    callbacks.onLiveBitrateChanged(liveBitrateKbps);
                    updateBitrateHintText();
                }
            }
        } else {
            adaptiveGoodTicks++;
            if (adaptiveGoodTicks >= 6 && adaptiveCooldownTicks == 0 && liveBitrateKbps < targetKbps) {
                int nextKbps = Math.min(targetKbps, Math.max(liveBitrateKbps + 1000, ((int) (liveBitrateKbps * 1.12f) / 500) * 500));
                if (nextKbps != liveBitrateKbps) {
                    liveBitrateKbps = nextKbps;
                    adaptiveCooldownTicks = 3;
                    callbacks.onLiveBitrateChanged(liveBitrateKbps);
                    updateBitrateHintText();
                }
            }
        }
    }

    public void showRestartingOverlay(Bitmap blurredFrame) {
        showTransitionOverlay(blurredFrame, "Redémarrage du streaming...");
    }

    public void showConnectingOverlay(String message) {
        showTransitionOverlay(null, message != null ? message : "Connexion au streaming...");
    }

    private void showTransitionOverlay(Bitmap blurredFrame, String message) {
        if (restartOverlay == null) {
            restartOverlay = new FrameLayout(activity);
            restartOverlay.setBackgroundColor(0xFF090D1A);
            restartOverlay.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            restartOverlay.setOnClickListener(v -> {});

            restartFrameImage = new ImageView(activity);
            restartFrameImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
            restartFrameImage.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            restartOverlay.addView(restartFrameImage);

            View scrim = new View(activity);
            scrim.setBackgroundColor(0x88070A14);
            scrim.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            restartOverlay.addView(scrim);

            LinearLayout centerBox = new LinearLayout(activity);
            centerBox.setOrientation(LinearLayout.VERTICAL);
            centerBox.setGravity(Gravity.CENTER);
            FrameLayout.LayoutParams centerLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            centerLp.gravity = Gravity.CENTER;
            centerBox.setLayoutParams(centerLp);

            FrameLayout badge = new FrameLayout(activity);
            badge.setBackground(roundedBg(0xCC151B2E, 36, 0x44FFFFFF, 1));
            LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(dp(72), dp(72));
            badgeLp.bottomMargin = dp(18);
            badge.setLayoutParams(badgeLp);

            restartSpinnerIcon = new ImageView(activity);
            restartSpinnerIcon.setImageResource(R.drawable.ic_qm_restart);
            FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(dp(36), dp(36));
            iconLp.gravity = Gravity.CENTER;
            restartSpinnerIcon.setLayoutParams(iconLp);
            badge.addView(restartSpinnerIcon);

            restartLabel = new TextView(activity);
            restartLabel.setTextColor(Color.WHITE);
            restartLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            restartLabel.setTypeface(Typeface.DEFAULT_BOLD);
            restartLabel.setGravity(Gravity.CENTER);

            centerBox.addView(badge);
            centerBox.addView(restartLabel);
            restartOverlay.addView(centerBox);
            rootContainer.addView(restartOverlay);
        }

        if (blurredFrame != null) {
            restartFrameImage.setImageBitmap(blurredFrame);
            restartFrameImage.setVisibility(View.VISIBLE);
        } else {
            restartFrameImage.setImageDrawable(null);
            restartFrameImage.setVisibility(View.GONE);
        }
        restartLabel.setText(message);
        overlayBackdrop.setVisibility(View.GONE);
        topPill.setVisibility(View.GONE);
        restartOverlay.setVisibility(View.VISIBLE);

        RotateAnimation spin = new RotateAnimation(
                0f, 360f,
                Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f);
        spin.setDuration(1100);
        spin.setRepeatCount(Animation.INFINITE);
        spin.setInterpolator(new LinearInterpolator());
        restartSpinnerIcon.startAnimation(spin);
    }

    public void hideRestartingOverlay() {
        if (restartOverlay != null) {
            if (restartSpinnerIcon != null) {
                restartSpinnerIcon.clearAnimation();
            }
            restartOverlay.setVisibility(View.GONE);
            topPill.setVisibility(View.VISIBLE);
        }
    }
}
