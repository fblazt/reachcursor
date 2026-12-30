package com.reachcursor.ui

import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reachcursor.CursorMath
import com.reachcursor.Prefs
import com.reachcursor.PrefsSnapshot
import com.reachcursor.R
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

private const val TAG = "ReachCursor"
private const val TAB_HOME = 0
private const val TAB_SETTINGS = 1

private enum class RowPosition { TOP, MIDDLE, BOTTOM }

private fun groupedShape(position: RowPosition): RoundedCornerShape = when (position) {
    RowPosition.TOP -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    RowPosition.MIDDLE -> RoundedCornerShape(4.dp)
    RowPosition.BOTTOM -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
}

@Composable
fun ReachCursorApp(
    prefsState: PrefsSnapshot,
    serviceActive: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onLeftEdgeChange: (Boolean) -> Unit,
    onRightEdgeChange: (Boolean) -> Unit,
    onEdgeHintChange: (Boolean) -> Unit,
    onTopEdgeDwellChange: (Boolean) -> Unit,
    onTriggerHeightChange: (Int) -> Unit,
    onBottomOffsetChange: (Int) -> Unit,
    onSpeedMultiplierChange: (Float) -> Unit,
    onAutoHideMsChange: (Int) -> Unit,
    onTopDwellDurationMsChange: (Int) -> Unit,
    onHoldModeChange: (Int) -> Unit,
    onHoldDelayMsChange: (Int) -> Unit,
    onFixedLongPressMsChange: (Int) -> Unit,
) {
    var activeTab by rememberSaveable { mutableIntStateOf(TAB_HOME) }
    val layoutDirection = LocalLayoutDirection.current

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    NavigationBarItem(
                        selected = activeTab == TAB_HOME,
                        onClick = { activeTab = TAB_HOME },
                        icon = {
                            Icon(
                                painter = painterResource(
                                    if (activeTab == TAB_HOME) R.drawable.ic_nav_home_filled
                                    else R.drawable.ic_nav_home_outlined,
                                ),
                                contentDescription = null,
                            )
                        },
                        label = { Text("Home") },
                        modifier = Modifier.semantics { contentDescription = "nav_home" },
                    )
                    NavigationBarItem(
                        selected = activeTab == TAB_SETTINGS,
                        onClick = { activeTab = TAB_SETTINGS },
                        icon = {
                            Icon(
                                painter = painterResource(
                                    if (activeTab == TAB_SETTINGS) R.drawable.ic_nav_settings_filled
                                    else R.drawable.ic_nav_settings_outlined,
                                ),
                                contentDescription = null,
                            )
                        },
                        label = { Text("Settings") },
                        modifier = Modifier.semantics { contentDescription = "nav_settings" },
                    )
                }
            },
        ) { innerPadding ->
            val contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                top = innerPadding.calculateTopPadding() + 12.dp,
                end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
            )

            if (activeTab == TAB_HOME) {
                HomeContent(
                    contentPadding = contentPadding,
                    innerPadding = innerPadding,
                    prefsState = prefsState,
                    serviceActive = serviceActive,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onTopEdgeDwellChange = onTopEdgeDwellChange,
                    onEdgeHintChange = onEdgeHintChange,
                )
            } else {
                SettingsContent(
                    contentPadding = contentPadding,
                    innerPadding = innerPadding,
                    prefsState = prefsState,
                    onLeftEdgeChange = onLeftEdgeChange,
                    onRightEdgeChange = onRightEdgeChange,
                    onTriggerHeightChange = onTriggerHeightChange,
                    onBottomOffsetChange = onBottomOffsetChange,
                    onSpeedMultiplierChange = onSpeedMultiplierChange,
                    onAutoHideMsChange = onAutoHideMsChange,
                    onTopDwellDurationMsChange = onTopDwellDurationMsChange,
                    onHoldModeChange = onHoldModeChange,
                    onHoldDelayMsChange = onHoldDelayMsChange,
                    onFixedLongPressMsChange = onFixedLongPressMsChange,
                )
            }
        }

        // In-app-only edge zone preview pills matching live TriggerView bounds
        if (prefsState.edgeHintEnabled) {
            EdgeGuideOverlay(
                leftEnabled = prefsState.leftEdgeEnabled,
                rightEnabled = prefsState.rightEdgeEnabled,
                triggerHeightDp = prefsState.triggerHeightDp,
                bottomOffsetDp = prefsState.bottomOffsetDp,
                emphasized = activeTab == TAB_SETTINGS,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun HomeContent(
    contentPadding: PaddingValues,
    innerPadding: PaddingValues,
    prefsState: PrefsSnapshot,
    serviceActive: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onTopEdgeDwellChange: (Boolean) -> Unit,
    onEdgeHintChange: (Boolean) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .consumeWindowInsets(innerPadding),
        contentPadding = contentPadding,
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 14.dp)) {
                Text(
                    text = "ReachCursor",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "One-hand pointer & real-time hold",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        item {
            StatusBannerCard(
                active = serviceActive,
                onClick = onOpenAccessibilitySettings,
                modifier = Modifier.padding(bottom = 14.dp),
            )
        }

        item {
            PlaygroundCard()
        }

        item {
            SectionHeader("Quick toggles")
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SwitchPreferenceRow(
                    position = RowPosition.TOP,
                    title = "Top-edge shade dwell",
                    subtitle = "Hold pointer at top edge for Notifications or Quick Settings",
                    checked = prefsState.topEdgeDwellEnabled,
                    onCheckedChange = onTopEdgeDwellChange,
                )
                SwitchPreferenceRow(
                    position = RowPosition.BOTTOM,
                    title = "Edge zone guides",
                    subtitle = "Preview left and right swipe zones inside ReachCursor",
                    checked = prefsState.edgeHintEnabled,
                    onCheckedChange = onEdgeHintChange,
                )
            }
        }
    }
}

@Composable
private fun SettingsContent(
    contentPadding: PaddingValues,
    innerPadding: PaddingValues,
    prefsState: PrefsSnapshot,
    onLeftEdgeChange: (Boolean) -> Unit,
    onRightEdgeChange: (Boolean) -> Unit,
    onTriggerHeightChange: (Int) -> Unit,
    onBottomOffsetChange: (Int) -> Unit,
    onSpeedMultiplierChange: (Float) -> Unit,
    onAutoHideMsChange: (Int) -> Unit,
    onTopDwellDurationMsChange: (Int) -> Unit,
    onHoldModeChange: (Int) -> Unit,
    onHoldDelayMsChange: (Int) -> Unit,
    onFixedLongPressMsChange: (Int) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .consumeWindowInsets(innerPadding),
        contentPadding = contentPadding,
    ) {
        item {
            Text(
                text = "Pointer & gestures",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp, end = 4.dp, bottom = 6.dp),
            )
        }

        item { SectionHeader("Edge triggers") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SwitchPreferenceRow(
                    position = RowPosition.TOP,
                    title = "Left edge trigger",
                    subtitle = "Swipe inward from the bottom-left edge",
                    checked = prefsState.leftEdgeEnabled,
                    onCheckedChange = onLeftEdgeChange,
                )
                SwitchPreferenceRow(
                    position = RowPosition.MIDDLE,
                    title = "Right edge trigger",
                    subtitle = "Swipe inward from the bottom-right edge",
                    checked = prefsState.rightEdgeEnabled,
                    onCheckedChange = onRightEdgeChange,
                )
                SliderPreferenceRow(
                    position = RowPosition.MIDDLE,
                    title = "Trigger zone height",
                    subtitle = "Keep compact to avoid gesture-back conflicts",
                    valueText = "${prefsState.triggerHeightDp} dp",
                    value = prefsState.triggerHeightDp.toFloat(),
                    valueRange = Prefs.MIN_TRIGGER_HEIGHT_DP.toFloat()..Prefs.MAX_TRIGGER_HEIGHT_DP.toFloat(),
                    onValueChange = { onTriggerHeightChange(it.roundToInt()) },
                )
                SliderPreferenceRow(
                    position = RowPosition.BOTTOM,
                    title = "Bottom edge offset",
                    subtitle = "Distance above the bottom navigation bar",
                    valueText = "${prefsState.bottomOffsetDp} dp",
                    value = prefsState.bottomOffsetDp.toFloat(),
                    valueRange = Prefs.MIN_BOTTOM_OFFSET_DP.toFloat()..Prefs.MAX_BOTTOM_OFFSET_DP.toFloat(),
                    onValueChange = { onBottomOffsetChange(it.roundToInt()) },
                )
            }
        }

        item { SectionHeader("Pointer & feel") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val speedTenths = (prefsState.speedMultiplier * 10f).roundToInt()
                SliderPreferenceRow(
                    position = RowPosition.TOP,
                    title = "Cursor speed multiplier",
                    subtitle = "How fast the pointer moves relative to your thumb",
                    valueText = String.format(Locale.US, "%.1f\u00D7", speedTenths / 10f),
                    value = speedTenths.toFloat(),
                    valueRange = 10f..30f,
                    onValueChange = { onSpeedMultiplierChange(it.roundToInt() / 10f) },
                )
                val autoHideTenths = (prefsState.autoHideMs / 100f).roundToInt()
                SliderPreferenceRow(
                    position = RowPosition.MIDDLE,
                    title = "Auto-hide after lift",
                    subtitle = "Countdown starts only after your finger lifts",
                    valueText = String.format(Locale.US, "%.1f s", autoHideTenths / 10f),
                    value = autoHideTenths.toFloat(),
                    valueRange = 10f..80f,
                    onValueChange = { onAutoHideMsChange(it.roundToInt() * 100) },
                )
                val dwellSteps = (prefsState.topDwellDurationMs / 50f).roundToInt()
                SliderPreferenceRow(
                    position = RowPosition.BOTTOM,
                    title = "Top-edge dwell delay",
                    subtitle = "Pause at top edge for Notifications or Quick Settings",
                    valueText = "${dwellSteps * 50} ms",
                    value = dwellSteps.toFloat(),
                    valueRange = (Prefs.MIN_TOP_DWELL_DURATION_MS / 50).toFloat()..(Prefs.MAX_TOP_DWELL_DURATION_MS / 50).toFloat(),
                    onValueChange = { onTopDwellDurationMsChange(it.roundToInt() * 50) },
                )
            }
        }

        item { SectionHeader("Hold & drag") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(
                    shape = groupedShape(RowPosition.TOP),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text(
                            text = "Hold mode",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Auto uses real-time hold on Android 16+ with fixed fallback",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                        )
                        ConnectedHoldModeSelector(
                            selectedMode = prefsState.holdMode,
                            onSelectMode = onHoldModeChange,
                        )
                    }
                }
                SliderPreferenceRow(
                    position = RowPosition.MIDDLE,
                    title = "Hold trigger delay",
                    subtitle = "How long to hold the tracker before pressing",
                    valueText = "${prefsState.holdDelayMs} ms",
                    value = prefsState.holdDelayMs.toFloat(),
                    valueRange = Prefs.MIN_HOLD_DELAY_MS.toFloat()..Prefs.MAX_HOLD_DELAY_MS.toFloat(),
                    onValueChange = { onHoldDelayMsChange(it.roundToInt()) },
                )
                SliderPreferenceRow(
                    position = RowPosition.BOTTOM,
                    title = "Fixed long-press fallback",
                    subtitle = "Press duration used in Fixed mode or on Android 14–15",
                    valueText = "${prefsState.fixedLongPressMs} ms",
                    value = prefsState.fixedLongPressMs.toFloat(),
                    valueRange = Prefs.MIN_FIXED_LONG_PRESS_MS.toFloat()..Prefs.MAX_FIXED_LONG_PRESS_MS.toFloat(),
                    onValueChange = { onFixedLongPressMsChange(it.roundToInt()) },
                )
            }
        }
    }
}

@Composable
private fun StatusBannerCard(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (active) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val titleColor = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subtitleColor = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.86f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val iconBg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val iconFg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.surface

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = containerColor,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconBg),
            ) {
                Canvas(modifier = Modifier.size(22.dp)) {
                    drawCircle(
                        color = iconFg.copy(alpha = 0.5f),
                        radius = 8.dp.toPx(),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawCircle(
                        color = iconFg,
                        radius = 4.dp.toPx(),
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Use ReachCursor",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                )
                Text(
                    text = if (active) "Active · Zero screen reading" else "Inactive · Tap to enable in Settings",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = subtitleColor,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Switch(
                checked = active,
                onCheckedChange = null,
                thumbContent = if (active) {
                    { SwitchCheckIcon() }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun PlaygroundCard() {
    var wifiOn by remember { mutableStateOf(true) }
    var wifiTapCount by remember { mutableIntStateOf(0) }
    var wifiHeld by remember { mutableStateOf(false) }
    var wifiStatus by remember { mutableStateOf("On · Tap or hold") }

    var notifTapCount by remember { mutableIntStateOf(0) }
    var notifStatus by remember { mutableStateOf("Hold to mute") }

    var feedbackText by remember { mutableStateOf("Ready · Swipe inward from an edge to test") }
    var feedbackTone by remember { mutableIntStateOf(0) } // 0=neutral, 1=tap, 2=hold

    var wifiPressed by remember { mutableStateOf(false) }
    var notifPressed by remember { mutableStateOf(false) }

    OutlinedCard(
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = androidx.compose.material3.CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Top-Target Playground",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 10.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (wifiOn || wifiHeld) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = if (wifiHeld) BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary) else null,
                    modifier = Modifier
                        .weight(1f)
                        .height(78.dp)
                        .alpha(if (wifiPressed) 0.84f else 1f)
                        .semantics { contentDescription = "mock_wifi_tile" }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downTime = SystemClock.uptimeMillis()
                                val downPos = down.position
                                var maxDrag = 0f
                                wifiPressed = true
                                var cancelled = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        if (change == null) cancelled = true
                                        break
                                    }
                                    val dist = CursorMath.distance(
                                        downPos.x,
                                        downPos.y,
                                        change.position.x,
                                        change.position.y,
                                    )
                                    if (dist > maxDrag) maxDrag = dist
                                }
                                wifiPressed = false
                                if (!cancelled) {
                                    val dur = SystemClock.uptimeMillis() - downTime
                                    if (dur >= 350L) {
                                        wifiHeld = true
                                        wifiStatus = "Hold active · $dur ms"
                                        feedbackTone = 2
                                        feedbackText = "Wi-Fi tile held $dur ms · Network picker opened"
                                        val dragSuffix = if (maxDrag > 18f) " DRAG=${maxDrag.roundToInt()}px" else ""
                                        Log.i(TAG, "MockWifiTile HOLD ${dur}ms (Wi-Fi Picker Opened!)$dragSuffix")
                                    } else {
                                        wifiHeld = false
                                        wifiTapCount++
                                        wifiOn = !wifiOn
                                        val stateLabel = if (wifiOn) "ON" else "OFF"
                                        wifiStatus = "${if (wifiOn) "On" else "Off"} · Tap #$wifiTapCount"
                                        feedbackTone = 1
                                        feedbackText = "Mock Wi-Fi TAP #$wifiTapCount ($stateLabel)"
                                        Log.i(TAG, "MockWifiTile TAP #$wifiTapCount ($stateLabel)")
                                    }
                                }
                            }
                        },
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = "Mock Wi-Fi",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = wifiStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .weight(1f)
                        .height(78.dp)
                        .alpha(if (notifPressed) 0.84f else 1f)
                        .semantics { contentDescription = "mock_notif_tile" }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downTime = SystemClock.uptimeMillis()
                                notifPressed = true
                                var cancelled = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        if (change == null) cancelled = true
                                        break
                                    }
                                }
                                notifPressed = false
                                if (!cancelled) {
                                    val dur = SystemClock.uptimeMillis() - downTime
                                    if (dur >= 350L) {
                                        notifStatus = "Held · $dur ms"
                                        feedbackTone = 2
                                        feedbackText = "Notification held $dur ms · Channel controls opened"
                                        Log.i(TAG, "MockNotifTile NOTIF HOLD ${dur}ms (Mute/Channel Controls)")
                                    } else {
                                        notifTapCount++
                                        notifStatus = "Tapped #$notifTapCount"
                                        feedbackTone = 1
                                        feedbackText = "Notification TAP #$notifTapCount (Opened)"
                                        Log.i(TAG, "MockNotifTile TAP #$notifTapCount (Opened)")
                                    }
                                }
                            }
                        },
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = "Notification",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = notifStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            val fbBg = when (feedbackTone) {
                1 -> MaterialTheme.colorScheme.secondaryContainer
                2 -> MaterialTheme.colorScheme.tertiaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainer
            }
            val fbFg = when (feedbackTone) {
                1 -> MaterialTheme.colorScheme.onSecondaryContainer
                2 -> MaterialTheme.colorScheme.onTertiaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = fbBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            ) {
                Text(
                    text = feedbackText,
                    style = MaterialTheme.typography.bodySmall,
                    color = fbFg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 12.dp, top = 14.dp, end = 12.dp, bottom = 6.dp),
    )
}

@Composable
private fun SwitchPreferenceRow(
    position: RowPosition,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        shape = groupedShape(position),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                thumbContent = if (checked) {
                    { SwitchCheckIcon() }
                } else {
                    null
                },
                modifier = Modifier.semantics { contentDescription = title },
            )
        }
    }
}

@Composable
private fun SliderPreferenceRow(
    position: RowPosition,
    title: String,
    subtitle: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Surface(
        shape = groupedShape(position),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .semantics { contentDescription = title },
            )
        }
    }
}

/**
 * Borderless Material 3 Expressive Connected Button Group with spring-animated
 * corner radius morphing (8dp inner corners -> 20dp full pill when selected).
 */
@Composable
private fun ConnectedHoldModeSelector(
    selectedMode: Int,
    onSelectMode: (Int) -> Unit,
) {
    val labels = listOf("Auto", "Real-Time", "Fixed")
    val shapeSpring = spring<androidx.compose.ui.unit.Dp>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = selectedMode == index
            val startTarget = if (selected || index == 0) 20.dp else 8.dp
            val endTarget = if (selected || index == labels.lastIndex) 20.dp else 8.dp
            val startRadius by animateDpAsState(targetValue = startTarget, animationSpec = shapeSpring, label = "startR")
            val endRadius by animateDpAsState(targetValue = endTarget, animationSpec = shapeSpring, label = "endR")
            val bgColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                label = "btnBg",
            )
            val fgColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                label = "btnFg",
            )
            val shape = RoundedCornerShape(
                topStart = startRadius,
                bottomStart = startRadius,
                topEnd = endRadius,
                bottomEnd = endRadius,
            )

            Surface(
                shape = shape,
                color = bgColor,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(shape)
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSelectMode(index) },
                    ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = fgColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SwitchCheckIcon() {
    val tint = MaterialTheme.colorScheme.primary
    Canvas(modifier = Modifier.size(14.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.18f, size.height * 0.52f)
            lineTo(size.width * 0.41f, size.height * 0.75f)
            lineTo(size.width * 0.84f, size.height * 0.27f)
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@Composable
private fun EdgeGuideOverlay(
    leftEnabled: Boolean,
    rightEnabled: Boolean,
    triggerHeightDp: Int,
    bottomOffsetDp: Int,
    emphasized: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val bounds = CursorMath.computeTriggerBounds(
            h.roundToInt(),
            triggerHeightDp.dp.toPx().roundToInt(),
            bottomOffsetDp.dp.toPx().roundToInt(),
        )
        val marginV = min(4.dp.toPx(), bounds[1] * 0.1f)
        val top = bounds[0] + marginV
        val pillH = (bounds[1] - 2f * marginV).coerceAtLeast(0f)
        val pillW = (if (emphasized) 5.dp else 4.dp).toPx()
        val corner = CornerRadius(pillW / 2f, pillW / 2f)
        val pillColor = color.copy(alpha = if (emphasized) 0.86f else 0.47f)

        if (leftEnabled) {
            drawRoundRect(
                color = pillColor,
                topLeft = Offset(0f, top),
                size = Size(pillW, pillH),
                cornerRadius = corner,
            )
        }
        if (rightEnabled) {
            drawRoundRect(
                color = pillColor,
                topLeft = Offset(w - pillW, top),
                size = Size(pillW, pillH),
                cornerRadius = corner,
            )
        }
    }
}
