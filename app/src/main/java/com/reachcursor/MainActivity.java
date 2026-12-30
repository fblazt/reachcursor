package com.reachcursor;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Native Material You (Material 3 Expressive) ReachCursor home & settings UI.
 * Implements the Home & Playground and Pointer & Gestures settings tabs,
 * with live side edge guides scoped exclusively to ReachCursor itself.
 */
public final class MainActivity extends Activity {

    private static final String TAG = "ReachCursor";
    private static final String STATE_ACTIVE_TAB = "active_tab";
    private static final int TAB_HOME = 0;
    private static final int TAB_SETTINGS = 1;

    private Prefs prefs;
    private MaterialYouTheme theme;
    private float density;

    private int activeTab = TAB_HOME;
    private FrameLayout contentHost;
    private EdgeGuideView edgeGuideView;
    private M3Components.StatusBannerHolder statusBanner;

    private View homeTabView;
    private View settingsTabView;
    private FrameLayout navHomePill;
    private ImageView navHomeIcon;
    private TextView navHomeLabel;
    private FrameLayout navSettingsPill;
    private ImageView navSettingsIcon;
    private TextView navSettingsLabel;

    private TextView mockWifiStatus;
    private TextView mockNotifStatus;
    private TextView playgroundFeedback;
    private View mockWifiTile;

    private int wifiTapCount = 0;
    private boolean wifiOn = true;
    private int notifTapCount = 0;

    private final SharedPreferences.OnSharedPreferenceChangeListener prefListener =
            (sp, key) -> refreshEdgeGuides();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getInt(STATE_ACTIVE_TAB, TAB_HOME);
        }
        prefs = new Prefs(this);
        theme = MaterialYouTheme.from(this);
        density = getResources().getDisplayMetrics().density;
        Log.i(TAG, "Theme loaded " + theme.debugSummary());

        FrameLayout outerRoot = new FrameLayout(this);
        outerRoot.setBackgroundColor(theme.surface);

        LinearLayout mainColumn = new LinearLayout(this);
        mainColumn.setOrientation(LinearLayout.VERTICAL);

        contentHost = new FrameLayout(this);
        mainColumn.addView(contentHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View bottomNav = buildBottomNavBar();
        mainColumn.addView(bottomNav, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        outerRoot.addView(mainColumn, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Edge zone guide pills rendered ONLY inside ReachCursor itself
        edgeGuideView = new EdgeGuideView(this, theme);
        outerRoot.addView(edgeGuideView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        outerRoot.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets sys = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            contentHost.setPadding(sys.left, sys.top, sys.right, 0);
            bottomNav.setPadding(sys.left, 0, sys.right, sys.bottom);
            return insets;
        });

        homeTabView = buildHomeTab();
        settingsTabView = buildSettingsTab();
        contentHost.addView(homeTabView);
        contentHost.addView(settingsTabView);

        setContentView(outerRoot);
        applySystemBarAppearance();
        selectTab(activeTab);
        refreshServiceStatus();
        refreshEdgeGuides();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_ACTIVE_TAB, activeTab);
    }

    @Override
    protected void onStart() {
        super.onStart();
        prefs.registerListener(prefListener);
    }

    @Override
    protected void onResume() {
        super.onResume();
        MaterialYouTheme latest = MaterialYouTheme.from(this);
        if (!theme.samePalette(latest)) {
            recreate();
            return;
        }
        refreshServiceStatus();
        refreshEdgeGuides();
    }

    @Override
    protected void onStop() {
        prefs.unregisterListener(prefListener);
        super.onStop();
    }

    private void applySystemBarAppearance() {
        WindowInsetsController controller = getWindow().getInsetsController();
        if (controller != null) {
            int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            controller.setSystemBarsAppearance(theme.isDark ? 0 : mask, mask);
        }
    }

    private View buildHomeTab() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(12), dp(16), dp(24));
        scroll.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Large Material 3 Top App Bar (zero eyebrow/API badges)
        TextView appTitle = M3Components.makeText(this, "ReachCursor", 28f, true, theme.onSurface);
        TextView appSubtitle = M3Components.makeText(
                this, "One-hand pointer & real-time hold", 13f, false, theme.onSurfaceVariant);
        appSubtitle.setPadding(0, dp(2), 0, dp(14));
        col.addView(appTitle);
        col.addView(appSubtitle);

        // Master Accessibility Status Banner
        statusBanner = M3Components.createStatusBanner(this, theme, density,
                () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        LinearLayout.LayoutParams bannerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bannerLp.bottomMargin = dp(14);
        col.addView(statusBanner.root, bannerLp);

        // Top-Target Playground Card
        col.addView(buildPlaygroundCard());

        // Quick Toggles Expressive Stack
        col.addView(M3Components.createSectionHeader(this, theme, density, "Quick toggles"));
        LinearLayout stack = makeStack();
        stack.addView(M3Components.createSwitchRow(
                this, theme, density, MaterialYouTheme.POS_TOP,
                "Top-edge shade dwell",
                "Hold pointer at top edge for Notifications or Quick Settings",
                prefs.isTopEdgeDwellEnabled(),
                prefs::setTopEdgeDwellEnabled));
        addStackSpacer(stack);
        stack.addView(M3Components.createSwitchRow(
                this, theme, density, MaterialYouTheme.POS_BOTTOM,
                "Edge zone guides",
                "Preview left and right swipe zones inside ReachCursor",
                prefs.isEdgeHintEnabled(),
                enabled -> {
                    prefs.setEdgeHintEnabled(enabled);
                    refreshEdgeGuides();
                }));
        col.addView(stack);

        return scroll;
    }

    private View buildPlaygroundCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setBackground(MaterialYouTheme.outlinedRoundedRect(
                theme.surfaceContainerLow, theme.outlineVariant, dp(1), 28f * density));

        TextView heading = M3Components.makeText(this, "Top-Target Playground", 13f, true, theme.primary);
        heading.setPadding(dp(2), 0, dp(2), dp(10));
        card.addView(heading);

        LinearLayout tileRow = new LinearLayout(this);
        tileRow.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(tileRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Mock Wi-Fi Tile
        LinearLayout wifi = new LinearLayout(this);
        wifi.setOrientation(LinearLayout.VERTICAL);
        wifi.setGravity(Gravity.CENTER_VERTICAL);
        wifi.setPadding(dp(14), dp(12), dp(14), dp(12));
        wifi.setBackground(MaterialYouTheme.rippleRoundedRect(
                theme.primaryContainer, theme.onPrimaryContainer, 24f * density));
        wifi.setContentDescription("mock_wifi_tile");
        wifi.setClickable(true);
        wifi.addView(M3Components.makeText(this, "Mock Wi-Fi", 14f, true, theme.onPrimaryContainer));
        mockWifiStatus = M3Components.makeText(this, "On · Tap or hold", 12f, false,
                MaterialYouTheme.withAlpha(theme.onPrimaryContainer, 200));
        mockWifiStatus.setPadding(0, dp(2), 0, 0);
        wifi.addView(mockWifiStatus);
        attachMockTouchHandler(wifi, true);
        mockWifiTile = wifi;

        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(0, dp(78), 1f);
        wLp.rightMargin = dp(6);
        tileRow.addView(wifi, wLp);

        // Mock Notification Card
        LinearLayout notif = new LinearLayout(this);
        notif.setOrientation(LinearLayout.VERTICAL);
        notif.setGravity(Gravity.CENTER_VERTICAL);
        notif.setPadding(dp(14), dp(12), dp(14), dp(12));
        notif.setBackground(MaterialYouTheme.rippleRoundedRect(
                theme.surfaceContainerHigh, theme.onSurface, 24f * density));
        notif.setContentDescription("mock_notif_tile");
        notif.setClickable(true);
        notif.addView(M3Components.makeText(this, "Notification", 14f, true, theme.onSurface));
        mockNotifStatus = M3Components.makeText(this, "Hold to mute", 12f, false, theme.onSurfaceVariant);
        mockNotifStatus.setPadding(0, dp(2), 0, 0);
        notif.addView(mockNotifStatus);
        attachMockTouchHandler(notif, false);

        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(0, dp(78), 1f);
        nLp.leftMargin = dp(6);
        tileRow.addView(notif, nLp);

        playgroundFeedback = M3Components.makeText(
                this, "Ready · Swipe inward from an edge to test", 12f, false, theme.onSurfaceVariant);
        playgroundFeedback.setPadding(dp(12), dp(9), dp(12), dp(9));
        playgroundFeedback.setBackground(MaterialYouTheme.roundedRect(theme.surfaceContainer, 16f * density));
        LinearLayout.LayoutParams fbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fbLp.topMargin = dp(10);
        card.addView(playgroundFeedback, fbLp);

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
                    v.setAlpha(0.84f);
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
                            mockWifiStatus.setText("Hold active · " + dur + " ms");
                            mockWifiTile.setBackground(MaterialYouTheme.outlinedRoundedRect(
                                    theme.primaryContainer, theme.tertiary, dp(2), 24f * density));
                            playgroundFeedback.setBackground(
                                    MaterialYouTheme.roundedRect(theme.tertiaryContainer, 16f * density));
                            playgroundFeedback.setTextColor(theme.onTertiaryContainer);
                            playgroundFeedback.setText("Wi-Fi tile held " + dur + " ms · Network picker opened");
                            Log.i(TAG, "MockWifiTile " + msg);
                        } else {
                            String msg = "NOTIF HOLD " + dur + "ms (Mute/Channel Controls)";
                            mockNotifStatus.setText("Held · " + dur + " ms");
                            playgroundFeedback.setBackground(
                                    MaterialYouTheme.roundedRect(theme.tertiaryContainer, 16f * density));
                            playgroundFeedback.setTextColor(theme.onTertiaryContainer);
                            playgroundFeedback.setText("Notification held " + dur + " ms · Channel controls opened");
                            Log.i(TAG, "MockNotifTile " + msg);
                        }
                    } else {
                        if (isWifi) {
                            wifiTapCount++;
                            wifiOn = !wifiOn;
                            String msg = "TAP #" + wifiTapCount + " (" + (wifiOn ? "ON" : "OFF") + ")";
                            mockWifiStatus.setText((wifiOn ? "On" : "Off") + " · Tap #" + wifiTapCount);
                            mockWifiTile.setBackground(MaterialYouTheme.rippleRoundedRect(
                                    wifiOn ? theme.primaryContainer : theme.surfaceContainerHigh,
                                    wifiOn ? theme.onPrimaryContainer : theme.onSurface,
                                    24f * density));
                            playgroundFeedback.setBackground(
                                    MaterialYouTheme.roundedRect(theme.secondaryContainer, 16f * density));
                            playgroundFeedback.setTextColor(theme.onSecondaryContainer);
                            playgroundFeedback.setText("Mock Wi-Fi " + msg);
                            Log.i(TAG, "MockWifiTile " + msg);
                        } else {
                            notifTapCount++;
                            String msg = "TAP #" + notifTapCount + " (Opened)";
                            mockNotifStatus.setText("Tapped #" + notifTapCount);
                            playgroundFeedback.setBackground(
                                    MaterialYouTheme.roundedRect(theme.secondaryContainer, 16f * density));
                            playgroundFeedback.setTextColor(theme.onSecondaryContainer);
                            playgroundFeedback.setText("Notification " + msg);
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

    private View buildSettingsTab() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(12), dp(16), dp(24));
        scroll.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView header = M3Components.makeText(this, "Pointer & gestures", 24f, true, theme.onSurface);
        header.setPadding(dp(4), dp(4), dp(4), dp(6));
        col.addView(header);

        // Group 1: Edge triggers
        col.addView(M3Components.createSectionHeader(this, theme, density, "Edge triggers"));
        LinearLayout g1 = makeStack();
        g1.addView(M3Components.createSwitchRow(
                this, theme, density, MaterialYouTheme.POS_TOP,
                "Left edge trigger", "Swipe inward from the bottom-left edge",
                prefs.isLeftEdgeEnabled(),
                v -> {
                    prefs.setLeftEdgeEnabled(v);
                    refreshEdgeGuides();
                }));
        addStackSpacer(g1);
        g1.addView(M3Components.createSwitchRow(
                this, theme, density, MaterialYouTheme.POS_MIDDLE,
                "Right edge trigger", "Swipe inward from the bottom-right edge",
                prefs.isRightEdgeEnabled(),
                v -> {
                    prefs.setRightEdgeEnabled(v);
                    refreshEdgeGuides();
                }));
        addStackSpacer(g1);
        g1.addView(M3Components.createSliderRow(
                this, theme, density, MaterialYouTheme.POS_MIDDLE,
                "Trigger zone height",
                "Keep compact to avoid gesture-back conflicts",
                Prefs.MIN_TRIGGER_HEIGHT_DP, Prefs.MAX_TRIGGER_HEIGHT_DP, prefs.getTriggerHeightDp(),
                v -> v + " dp",
                v -> {
                    prefs.setTriggerHeightDp(v);
                    refreshEdgeGuides();
                }));
        addStackSpacer(g1);
        g1.addView(M3Components.createSliderRow(
                this, theme, density, MaterialYouTheme.POS_BOTTOM,
                "Bottom edge offset",
                "Distance above the bottom navigation bar",
                20, 160, prefs.getBottomOffsetDp(),
                v -> v + " dp",
                v -> {
                    prefs.setBottomOffsetDp(v);
                    refreshEdgeGuides();
                }));
        col.addView(g1);

        // Group 2: Pointer & feel
        col.addView(M3Components.createSectionHeader(this, theme, density, "Pointer & feel"));
        LinearLayout g2 = makeStack();
        g2.addView(M3Components.createSliderRow(
                this, theme, density, MaterialYouTheme.POS_TOP,
                "Cursor speed multiplier",
                "How fast the pointer moves relative to your thumb",
                10, 30, Math.round(prefs.getSpeedMultiplier() * 10f),
                v -> String.format("%.1f\u00D7", v / 10f),
                v -> prefs.setSpeedMultiplier(v / 10f)));
        addStackSpacer(g2);
        g2.addView(M3Components.createSliderRow(
                this, theme, density, MaterialYouTheme.POS_MIDDLE,
                "Auto-hide after lift",
                "Countdown starts only after your finger lifts",
                10, 80, Math.round(prefs.getAutoHideMs() / 100f),
                v -> String.format("%.1f s", v / 10f),
                v -> prefs.setAutoHideMs(v * 100)));
        addStackSpacer(g2);
        g2.addView(M3Components.createSliderRow(
                this, theme, density, MaterialYouTheme.POS_BOTTOM,
                "Top-edge dwell delay",
                "Pause at top edge for Notifications or Quick Settings",
                Prefs.MIN_TOP_DWELL_DURATION_MS / 50,
                Prefs.MAX_TOP_DWELL_DURATION_MS / 50,
                Math.round(prefs.getTopDwellDurationMs() / 50f),
                v -> (v * 50) + " ms",
                v -> prefs.setTopDwellDurationMs(v * 50)));
        col.addView(g2);

        // Group 3: Hold & drag
        col.addView(M3Components.createSectionHeader(this, theme, density, "Hold & drag"));
        LinearLayout g3 = makeStack();
        LinearLayout segWrap = new LinearLayout(this);
        segWrap.setOrientation(LinearLayout.VERTICAL);
        segWrap.setPadding(dp(18), dp(14), dp(18), dp(14));
        segWrap.setBackground(MaterialYouTheme.groupedRowBackground(
                theme.surfaceContainer, MaterialYouTheme.POS_TOP, 24f * density, 4f * density));
        segWrap.addView(M3Components.makeText(this, "Hold mode", 15f, true, theme.onSurface));
        TextView modeSub = M3Components.makeText(
                this,
                "Auto uses real-time hold on Android 16+ with fixed fallback",
                12f,
                false,
                theme.onSurfaceVariant);
        modeSub.setPadding(0, dp(2), 0, dp(10));
        segWrap.addView(modeSub);
        segWrap.addView(M3Components.createSegmentedMode(this, theme, density, prefs.getHoldMode(),
                prefs::setHoldMode), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        g3.addView(segWrap);
        addStackSpacer(g3);
        g3.addView(M3Components.createSliderRow(
                this, theme, density, MaterialYouTheme.POS_MIDDLE,
                "Hold trigger delay",
                "How long to hold the tracker before pressing",
                150, 600, prefs.getHoldDelayMs(),
                v -> v + " ms",
                prefs::setHoldDelayMs));
        addStackSpacer(g3);
        g3.addView(M3Components.createSliderRow(
                this, theme, density, MaterialYouTheme.POS_BOTTOM,
                "Fixed long-press fallback",
                "Press duration used in Fixed mode or on Android 14–15",
                400, 1200, prefs.getFixedLongPressMs(),
                v -> v + " ms",
                prefs::setFixedLongPressMs));
        col.addView(g3);

        return scroll;
    }

    private View buildBottomNavBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(theme.surfaceContainer);

        LinearLayout homeItem = makeNavItem("Home", true);
        homeItem.setContentDescription("nav_home");
        homeItem.setOnClickListener(v -> selectTab(TAB_HOME));
        bar.addView(homeItem, new LinearLayout.LayoutParams(0, dp(80), 1f));

        LinearLayout settingsItem = makeNavItem("Settings", false);
        settingsItem.setContentDescription("nav_settings");
        settingsItem.setOnClickListener(v -> selectTab(TAB_SETTINGS));
        bar.addView(settingsItem, new LinearLayout.LayoutParams(0, dp(80), 1f));

        return bar;
    }

    private LinearLayout makeNavItem(String label, boolean isHome) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(0, dp(12), 0, dp(14));
        item.setClickable(true);

        FrameLayout pill = new FrameLayout(this);
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(dp(64), dp(32));
        pillLp.gravity = Gravity.CENTER_HORIZONTAL;

        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        pill.addView(icon, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        item.addView(pill, pillLp);

        TextView txt = M3Components.makeText(this, label, 12f, true, theme.onSurface);
        txt.setGravity(Gravity.CENTER);
        txt.setIncludeFontPadding(false);
        LinearLayout.LayoutParams txtLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        txtLp.gravity = Gravity.CENTER_HORIZONTAL;
        txtLp.topMargin = dp(4);
        item.addView(txt, txtLp);

        if (isHome) {
            navHomePill = pill;
            navHomeIcon = icon;
            navHomeLabel = txt;
        } else {
            navSettingsPill = pill;
            navSettingsIcon = icon;
            navSettingsLabel = txt;
        }
        return item;
    }

    private void selectTab(int tab) {
        activeTab = tab;
        boolean home = (tab == TAB_HOME);
        homeTabView.setVisibility(home ? View.VISIBLE : View.GONE);
        settingsTabView.setVisibility(home ? View.GONE : View.VISIBLE);

        navHomePill.setBackground(home
                ? MaterialYouTheme.roundedRect(theme.secondaryContainer, 999f * density) : null);
        navHomeIcon.setImageResource(home
                ? R.drawable.ic_nav_home_filled : R.drawable.ic_nav_home_outlined);
        navHomeIcon.setImageTintList(ColorStateList.valueOf(
                home ? theme.onSecondaryContainer : theme.onSurfaceVariant));
        navHomeLabel.setTextColor(home ? theme.onSurface : theme.onSurfaceVariant);
        navHomeLabel.setTypeface(Typeface.SANS_SERIF, home ? Typeface.BOLD : Typeface.NORMAL);

        navSettingsPill.setBackground(!home
                ? MaterialYouTheme.roundedRect(theme.secondaryContainer, 999f * density) : null);
        navSettingsIcon.setImageResource(!home
                ? R.drawable.ic_nav_settings_filled : R.drawable.ic_nav_settings_outlined);
        navSettingsIcon.setImageTintList(ColorStateList.valueOf(
                !home ? theme.onSecondaryContainer : theme.onSurfaceVariant));
        navSettingsLabel.setTextColor(!home ? theme.onSurface : theme.onSurfaceVariant);
        navSettingsLabel.setTypeface(Typeface.SANS_SERIF, !home ? Typeface.BOLD : Typeface.NORMAL);

        refreshEdgeGuides();
    }

    private void refreshServiceStatus() {
        if (statusBanner == null) {
            return;
        }
        boolean enabled = ReachCursorService.sRunning || isAccessibilityEnabledInSettings();
        statusBanner.setActive(enabled, theme, density);
    }

    private void refreshEdgeGuides() {
        if (edgeGuideView != null) {
            edgeGuideView.updateFromPrefs(prefs, activeTab == TAB_SETTINGS, theme);
        }
    }

    private boolean isAccessibilityEnabledInSettings() {
        String enabled = Settings.Secure.getString(
                getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return enabled != null && enabled.contains(getPackageName() + "/" + ReachCursorService.class.getName());
    }

    private LinearLayout makeStack() {
        LinearLayout stack = new LinearLayout(this);
        stack.setOrientation(LinearLayout.VERTICAL);
        return stack;
    }

    private void addStackSpacer(LinearLayout stack) {
        View spacer = new View(this);
        stack.addView(spacer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));
    }

    private int dp(float dp) {
        return Math.round(dp * density);
    }
}
