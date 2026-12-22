package com.reachcursor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Reusable Material 3 Expressive UI builders for ReachCursor.
 */
public final class M3Components {

    public interface BoolConsumer {
        void accept(boolean value);
    }

    public interface IntConsumer {
        void accept(int value);
    }

    public interface ValueFormatter {
        String format(int value);
    }

    public static final class StatusBannerHolder {
        public final LinearLayout root;
        public final TextView subtitleView;
        public final M3SwitchView switchView;
        public final View iconCircle;

        StatusBannerHolder(LinearLayout root, TextView subtitleView, M3SwitchView switchView, View iconCircle) {
            this.root = root;
            this.subtitleView = subtitleView;
            this.switchView = switchView;
            this.iconCircle = iconCircle;
        }

        public void setActive(boolean active, MaterialYouTheme theme, float density) {
            root.setBackground(MaterialYouTheme.roundedRect(
                    active ? theme.primaryContainer : theme.surfaceContainerHigh, 28f * density));
            subtitleView.setText(active ? "Active · Zero screen reading" : "Inactive · Tap to enable in Settings");
            subtitleView.setTextColor(MaterialYouTheme.withAlpha(
                    active ? theme.onPrimaryContainer : theme.onSurfaceVariant, 220));
            switchView.setChecked(active);
            iconCircle.setBackground(MaterialYouTheme.roundedRect(
                    active ? theme.primary : theme.outline, 999f * density));
        }
    }

    private M3Components() {}

    public static StatusBannerHolder createStatusBanner(
            Context ctx, MaterialYouTheme theme, float density, Runnable onClick) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(20, density), dp(18, density), dp(20, density), dp(18, density));
        card.setBackground(MaterialYouTheme.roundedRect(theme.primaryContainer, 28f * density));
        card.setClickable(true);
        card.setOnClickListener(v -> onClick.run());

        // Concentric touch-dot status icon circle
        View icon = new View(ctx) {
            private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

            {
                ringPaint.setStyle(Paint.Style.STROKE);
                ringPaint.setStrokeWidth(2f * density);
                ringPaint.setColor(MaterialYouTheme.withAlpha(theme.onPrimary, 125));
                dotPaint.setStyle(Paint.Style.FILL);
                dotPaint.setColor(theme.onPrimary);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                float cx = getWidth() / 2f;
                float cy = getHeight() / 2f;
                canvas.drawCircle(cx, cy, 8f * density, ringPaint);
                canvas.drawCircle(cx, cy, 4f * density, dotPaint);
            }
        };
        icon.setBackground(MaterialYouTheme.roundedRect(theme.primary, 999f * density));
        LinearLayout.LayoutParams icoLp = new LinearLayout.LayoutParams(dp(42, density), dp(42, density));
        icoLp.rightMargin = dp(14, density);
        card.addView(icon, icoLp);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        TextView title = makeText(ctx, "Use ReachCursor", 17f, true, theme.onPrimaryContainer);
        TextView subtitle = makeText(ctx, "Active · Zero screen reading", 13f, false,
                MaterialYouTheme.withAlpha(theme.onPrimaryContainer, 215));
        subtitle.setPadding(0, dp(2, density), 0, 0);
        textCol.addView(title);
        textCol.addView(subtitle);
        card.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        M3SwitchView sw = new M3SwitchView(ctx, theme, true);
        sw.setClickable(false);
        card.addView(sw);

        return new StatusBannerHolder(card, subtitle, sw, icon);
    }

    public static TextView createSectionHeader(Context ctx, MaterialYouTheme theme, float density, String label) {
        TextView tv = makeText(ctx, label, 13f, true, theme.primary);
        tv.setPadding(dp(12, density), dp(14, density), dp(12, density), dp(6, density));
        return tv;
    }

    public static View createSwitchRow(
            Context ctx,
            MaterialYouTheme theme,
            float density,
            int position,
            String title,
            String subtitle,
            boolean initial,
            BoolConsumer onChange) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18, density), dp(14, density), dp(18, density), dp(14, density));
        row.setBackground(MaterialYouTheme.groupedRowBackground(
                theme.surfaceContainer, position, 24f * density, 4f * density));

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.addView(makeText(ctx, title, 15f, true, theme.onSurface));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = makeText(ctx, subtitle, 13f, false, theme.onSurfaceVariant);
            sub.setPadding(0, dp(2, density), dp(12, density), 0);
            textCol.addView(sub);
        }
        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        M3SwitchView sw = new M3SwitchView(ctx, theme, initial);
        sw.setContentDescription(title);
        sw.setOnCheckedChangeListener(onChange::accept);
        row.addView(sw);

        row.setClickable(true);
        row.setOnClickListener(v -> sw.toggle());
        return row;
    }

    public static View createSliderRow(
            Context ctx,
            MaterialYouTheme theme,
            float density,
            int position,
            String title,
            int min,
            int max,
            int initial,
            ValueFormatter formatter,
            IntConsumer onChange) {
        return createSliderRow(ctx, theme, density, position, title, null, min, max, initial, formatter, onChange);
    }

    public static View createSliderRow(
            Context ctx,
            MaterialYouTheme theme,
            float density,
            int position,
            String title,
            String subtitle,
            int min,
            int max,
            int initial,
            ValueFormatter formatter,
            IntConsumer onChange) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(18, density), dp(14, density), dp(18, density), dp(14, density));
        row.setBackground(MaterialYouTheme.groupedRowBackground(
                theme.surfaceContainer, position, 24f * density, 4f * density));

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleView = makeText(ctx, title, 15f, true, theme.onSurface);
        top.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView valPill = makeText(ctx, formatter.format(initial), 11f, true, theme.onSecondaryContainer);
        valPill.setPadding(dp(10, density), dp(3, density), dp(10, density), dp(3, density));
        valPill.setBackground(MaterialYouTheme.roundedRect(theme.secondaryContainer, 999f * density));
        top.addView(valPill);
        row.addView(top);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = makeText(ctx, subtitle, 12f, false, theme.onSurfaceVariant);
            sub.setPadding(0, dp(2, density), 0, 0);
            row.addView(sub);
        }

        M3SliderView slider = new M3SliderView(ctx, theme, min, max, initial);
        slider.setContentDescription(title);
        slider.setOnValueChangeListener((v, fromUser) -> {
            valPill.setText(formatter.format(v));
            if (fromUser) {
                onChange.accept(v);
            }
        });
        LinearLayout.LayoutParams slLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slLp.topMargin = dp(8, density);
        row.addView(slider, slLp);

        return row;
    }

    public static View createSegmentedMode(
            Context ctx,
            MaterialYouTheme theme,
            float density,
            int initialMode,
            IntConsumer onSelect) {
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackground(MaterialYouTheme.outlinedRoundedRect(
                theme.surfaceContainerLow, theme.outline, dp(1, density), 999f * density));
        bar.setClipToOutline(true);

        String[] labels = {"Auto", "Real-Time", "Fixed"};
        TextView[] buttons = new TextView[labels.length];
        final int[] selected = {initialMode};

        Runnable refresh = () -> {
            for (int i = 0; i < buttons.length; i++) {
                boolean isSel = (i == selected[0]);
                buttons[i].setText(isSel ? ("\u2713 " + labels[i]) : labels[i]);
                buttons[i].setTextColor(isSel ? theme.onSecondaryContainer : theme.onSurface);
                buttons[i].setTypeface(Typeface.SANS_SERIF, isSel ? Typeface.BOLD : Typeface.NORMAL);
                buttons[i].setBackgroundColor(isSel ? theme.secondaryContainer : 0x00000000);
            }
        };

        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView btn = new TextView(ctx);
            btn.setGravity(Gravity.CENTER);
            btn.setTextSize(13f);
            btn.setClickable(true);
            btn.setOnClickListener(v -> {
                selected[0] = idx;
                refresh.run();
                onSelect.accept(idx);
            });
            buttons[i] = btn;
            bar.addView(btn, new LinearLayout.LayoutParams(0, dp(40, density), 1f));

            if (i < labels.length - 1) {
                View divider = new View(ctx);
                divider.setBackgroundColor(theme.outline);
                bar.addView(divider, new LinearLayout.LayoutParams(dp(1, density), ViewGroup.LayoutParams.MATCH_PARENT));
            }
        }
        refresh.run();
        return bar;
    }

    public static TextView makeText(Context ctx, String text, float sp, boolean bold, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.SANS_SERIF, bold ? Typeface.BOLD : Typeface.NORMAL);
        return tv;
    }

    public static int dp(float dp, float density) {
        return Math.round(dp * density);
    }
}
