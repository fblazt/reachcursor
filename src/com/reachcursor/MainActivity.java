package com.reachcursor;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

public final class MainActivity extends Activity {

    private static final String TAG = "ReachCursor";

    private Prefs prefs;
    private float density;
    private TextView statusBadge;
    private TextView mockWifiStatus;
    private TextView mockNotifStatus;
    private TextView eventLogText;

    private int wifiTapCount = 0;
    private boolean wifiOn = true;
    private int notifTapCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        density = getResources().getDisplayMetrics().density;

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF0F141B);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(24));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets sys = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(dp(16) + sys.left, dp(16) + sys.top, dp(16) + sys.right, dp(24) + sys.bottom);
            return insets;
        });

        // 1. Top Interactive Mock Targets (reachable via one-handed cursor!)
        root.addView(buildMockTestCard());

        // 2. Accessibility Service Status Card
        root.addView(buildStatusCard());

        // 3. Settings Card
        root.addView(buildSettingsCard());

        setContentView(scroll);
        refreshServiceStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshServiceStatus();
    }

    private View buildMockTestCard() {
        LinearLayout card = makeCard();

        TextView header = makeSectionTitle("Top Target Test Deck (API " + Build.VERSION.SDK_INT + ")");
        card.addView(header);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(10);
        card.addView(row, rowLp);

        // Mock Wi-Fi Tile
        LinearLayout wifiTile = makeInteractiveTile(0xFF1E3A5F);
        wifiTile.setContentDescription("mock_wifi_tile");
        TextView wifiTitle = makeLabel("Mock Wi-Fi Tile", 15, true, 0xFFEEF3F8);
        mockWifiStatus = makeLabel("ON · Tap or Hold", 12, false, 0xFF80CBC4);
        wifiTile.addView(wifiTitle);
        wifiTile.addView(mockWifiStatus);
        attachMockTouchHandler(wifiTile, true);

        LinearLayout.LayoutParams tileLp1 = new LinearLayout.LayoutParams(0, dp(88), 1f);
        tileLp1.rightMargin = dp(8);
        row.addView(wifiTile, tileLp1);

        // Mock Notification Row
        LinearLayout notifTile = makeInteractiveTile(0xFF28243D);
        notifTile.setContentDescription("mock_notif_tile");
        TextView notifTitle = makeLabel("Mock Notification", 15, true, 0xFFEEF3F8);
        mockNotifStatus = makeLabel("Ready · Hold to Mute", 12, false, 0xFFFFCC80);
        notifTile.addView(notifTitle);
        notifTile.addView(mockNotifStatus);
        attachMockTouchHandler(notifTile, false);

        LinearLayout.LayoutParams tileLp2 = new LinearLayout.LayoutParams(0, dp(88), 1f);
        tileLp2.leftMargin = dp(8);
        row.addView(notifTile, tileLp2);

        eventLogText = makeLabel("Last event: none", 12, false, 0xFF9BA9B9);
        LinearLayout.LayoutParams logLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        logLp.topMargin = dp(10);
        card.addView(eventLogText, logLp);

        return card;
    }

    private void attachMockTouchHandler(View tile, boolean isWifi) {
        final float[] downXY = new float[2];
        final long[] downTime = new long[1];
        final float[] maxDrag = new float[1];

        tile.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downXY[0] = event.getRawX();
                    downXY[1] = event.getRawY();
                    downTime[0] = SystemClock.uptimeMillis();
                    maxDrag[0] = 0f;
                    v.setAlpha(0.8f);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dist = CursorMath.distance(downXY[0], downXY[1], event.getRawX(), event.getRawY());
                    if (dist > maxDrag[0]) {
                        maxDrag[0] = dist;
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    v.setAlpha(1f);
                    long dur = SystemClock.uptimeMillis() - downTime[0];
                    if (dur >= 350L) {
                        if (isWifi) {
                            String msg = "HOLD " + dur + "ms (Wi-Fi Picker Opened!)";
                            if (maxDrag[0] > 18f) {
                                msg += " DRAG=" + Math.round(maxDrag[0]) + "px";
                            }
                            mockWifiStatus.setText(msg);
                            eventLogText.setText("Last event: WIFI_" + msg);
                            Log.i(TAG, "MockWifiTile " + msg);
                        } else {
                            String msg = "NOTIF HOLD " + dur + "ms (Mute/Channel Controls)";
                            mockNotifStatus.setText(msg);
                            eventLogText.setText("Last event: " + msg);
                            Log.i(TAG, "MockNotifTile " + msg);
                        }
                    } else {
                        if (isWifi) {
                            wifiTapCount++;
                            wifiOn = !wifiOn;
                            String msg = "TAP #" + wifiTapCount + " (" + (wifiOn ? "ON" : "OFF") + ")";
                            mockWifiStatus.setText(msg);
                            eventLogText.setText("Last event: WIFI_" + msg);
                            Log.i(TAG, "MockWifiTile " + msg);
                        } else {
                            notifTapCount++;
                            String msg = "TAP #" + notifTapCount + " (Opened)";
                            mockNotifStatus.setText(msg);
                            eventLogText.setText("Last event: NOTIF_" + msg);
                            Log.i(TAG, "MockNotifTile " + msg);
                        }
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    v.setAlpha(1f);
                    return true;
                default:
                    return false;
            }
        });
    }

    private View buildStatusCard() {
        LinearLayout card = makeCard();
        card.addView(makeSectionTitle("Accessibility Service"));

        statusBadge = makeLabel("Checking...", 14, true, 0xFFFFB300);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        card.addView(statusBadge, lp);

        Button btn = new Button(this);
        btn.setText("Open Accessibility Settings");
        btn.setAllCaps(false);
        btn.setTextColor(0xFF0F141B);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF00BFA5);
        bg.setCornerRadius(dp(10));
        btn.setBackground(bg);
        btn.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        btnLp.topMargin = dp(10);
        card.addView(btn, btnLp);
        return card;
    }

    private View buildSettingsCard() {
        LinearLayout card = makeCard();
        card.addView(makeSectionTitle("Pointer & Gesture Settings"));

        addSwitchRow(card, "Left Edge Trigger", prefs.isLeftEdgeEnabled(), prefs::setLeftEdgeEnabled);
        addSwitchRow(card, "Right Edge Trigger", prefs.isRightEdgeEnabled(), prefs::setRightEdgeEnabled);
        addSwitchRow(card, "Edge Hint Pill (4 dp)", prefs.isEdgeHintEnabled(), prefs::setEdgeHintEnabled);
        addSwitchRow(card, "Top Edge Dwell (Shade / QS)", prefs.isTopEdgeDwellEnabled(), prefs::setTopEdgeDwellEnabled);

        // Hold Mode Selector
        TextView modeLabel = makeLabel("Hold Mode", 13, true, 0xFF9BA9B9);
        LinearLayout.LayoutParams mlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlLp.topMargin = dp(12);
        card.addView(modeLabel, mlLp);

        RadioGroup modeGroup = new RadioGroup(this);
        modeGroup.setOrientation(RadioGroup.HORIZONTAL);
        String[] modeNames = {"Auto (API 36+)", "Real-Time", "Fixed"};
        int currentMode = prefs.getHoldMode();
        for (int i = 0; i < modeNames.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(1000 + i);
            rb.setText(modeNames[i]);
            rb.setTextColor(0xFFEEF3F8);
            rb.setTextSize(12f);
            modeGroup.addView(rb);
            if (i == currentMode) {
                rb.setChecked(true);
            }
        }
        modeGroup.setOnCheckedChangeListener((g, checkedId) -> prefs.setHoldMode(checkedId - 1000));
        card.addView(modeGroup);

        addSeekRow(card, "Edge Bottom Offset", prefs.getBottomOffsetDp(), 20, 160, " dp",
                prefs::setBottomOffsetDp);
        addSeekRow(card, "Cursor Speed", Math.round(prefs.getSpeedMultiplier() * 10f), 10, 30, "x/10",
                v -> prefs.setSpeedMultiplier(v / 10f));
        addSeekRow(card, "Hold Trigger Delay", prefs.getHoldDelayMs(), 150, 600, " ms",
                prefs::setHoldDelayMs);
        addSeekRow(card, "Fixed Long Press Duration", prefs.getFixedLongPressMs(), 400, 1200, " ms",
                prefs::setFixedLongPressMs);
        addSeekRow(card, "Auto-Hide Timeout", prefs.getAutoHideMs(), 1500, 8000, " ms",
                prefs::setAutoHideMs);

        return card;
    }

    private void refreshServiceStatus() {
        boolean enabled = ReachCursorService.sRunning || isAccessibilityEnabledInSettings();
        if (enabled) {
            statusBadge.setText("Status: ACTIVE (ReachCursor One-Hand Pointer)");
            statusBadge.setTextColor(0xFF00E676);
        } else {
            statusBadge.setText("Status: INACTIVE — Enable in Accessibility Settings");
            statusBadge.setTextColor(0xFFFFB300);
        }
    }

    private boolean isAccessibilityEnabledInSettings() {
        String enabled = Settings.Secure.getString(
                getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return enabled != null && enabled.contains(getPackageName() + "/" + ReachCursorService.class.getName());
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF18212C);
        bg.setCornerRadius(dp(14));
        card.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);
        return card;
    }

    private LinearLayout makeInteractiveTile(int color) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), 0x44FFFFFF);
        tile.setBackground(bg);
        tile.setClickable(true);
        return tile;
    }

    private TextView makeSectionTitle(String text) {
        return makeLabel(text, 16, true, 0xFFEEF3F8);
    }

    private TextView makeLabel(String text, float sp, boolean bold, int color) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) {
            tv.getPaint().setFakeBoldText(true);
        }
        return tv;
    }

    private interface BoolConsumer {
        void accept(boolean value);
    }

    private interface IntConsumer {
        void accept(int value);
    }

    private void addSwitchRow(LinearLayout parent, String title, boolean initial, BoolConsumer onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);

        TextView label = makeLabel(title, 14, false, 0xFFEEF3F8);
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener((btn, checked) -> onChange.accept(checked));
        row.addView(sw);
        parent.addView(row, lp);
    }

    private void addSeekRow(
            LinearLayout parent,
            String title,
            int initial,
            int min,
            int max,
            String suffix,
            IntConsumer onChange) {
        TextView label = makeLabel(formatSeekLabel(title, initial, suffix), 13, false, 0xFF9BA9B9);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lLp.topMargin = dp(10);
        parent.addView(label, lLp);

        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(CursorMath.clampInt(initial - min, 0, max - min));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int val = min + progress;
                label.setText(formatSeekLabel(title, val, suffix));
                if (fromUser) {
                    onChange.accept(val);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        parent.addView(sb);
    }

    private String formatSeekLabel(String title, int val, String suffix) {
        if ("x/10".equals(suffix)) {
            return title + ": " + String.format("%.1fx", val / 10f);
        }
        return title + ": " + val + suffix;
    }

    private int dp(float dp) {
        return Math.round(dp * density);
    }
}
