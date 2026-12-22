package com.reachcursor;

import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.WindowManager;

public final class OverlayParams {

    private OverlayParams() {}

    private static WindowManager.LayoutParams base(int width, int height, int flags) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                width,
                height,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        lp.setFitInsetsTypes(0);
        return lp;
    }

    public static WindowManager.LayoutParams forTrigger(int x, int y, int width, int height) {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        WindowManager.LayoutParams lp = base(width, height, flags);
        lp.x = x;
        lp.y = y;
        lp.setTitle("ReachCursorTrigger");
        return lp;
    }

    public static WindowManager.LayoutParams forTracker(int x, int y, int sizePx) {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                | WindowManager.LayoutParams.FLAG_SPLIT_TOUCH;
        WindowManager.LayoutParams lp = base(sizePx, sizePx, flags);
        lp.x = x;
        lp.y = y;
        lp.setTitle("ReachCursorTracker");
        return lp;
    }

    public static WindowManager.LayoutParams forCursorOverlay() {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        WindowManager.LayoutParams lp = base(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                flags);
        lp.x = 0;
        lp.y = 0;
        lp.setTitle("ReachCursorPointer");
        return lp;
    }
}
