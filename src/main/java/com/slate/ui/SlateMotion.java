package com.slate.ui;

import com.slate.core.SlateClient;

/**
 * Motion language: short, ease-out, no overshoot, no staggered cascades.
 * Durations are milliseconds. Honors SlateClient.animationSpeedMode (0 snappy, 1 smooth, 2 instant).
 */
public final class SlateMotion {
    private SlateMotion() {}

    public static final float HOVER_MS = 80.0F;       // row hover fill, text colour
    public static final float TOGGLE_MS = 120.0F;     // module enable fill, pill toggle knob + track
    public static final float DRAWER_MS = 120.0F;     // drawer expand/collapse (height)
    public static final float DROPDOWN_MS = 100.0F;
    public static final float WINDOW_OPEN_MS = 140.0F;  // fade 0->1, slide up 4px
    public static final float WINDOW_CLOSE_MS = 100.0F;
    public static final float MENU_FADE_MS = 140.0F;    // dim veil + blur in
    public static final float TOOLTIP_DELAY_MS = 350.0F;
    public static final float TOOLTIP_FADE_MS = 100.0F;
    public static final float POPOVER_MS = 120.0F;      // search results, modals
    public static final float TOAST_MS = 2000.0F;

    public static float easeOutCubic(float t) {
        float k = 1.0F - Math.max(0.0F, Math.min(1.0F, t));
        return 1.0F - k * k * k;
    }

    public static float easeInOutCubic(float t) {
        float k = Math.max(0.0F, Math.min(1.0F, t));
        return k < 0.5F ? 4.0F * k * k * k : 1.0F - (float) Math.pow(-2.0F * k + 2.0F, 3.0D) / 2.0F;
    }

    /** Fixed-duration eased tween. Retargeting mid-flight restarts from the current value. */
    public static final class Tween {
        private float from, to, value, elapsedMs, durationMs = 1.0F;

        public Tween(float initial) { from = to = value = initial; elapsedMs = durationMs; }

        public float get() { return value; }
        public float target() { return to; }
        public boolean isDone() { return elapsedMs >= durationMs; }

        public void snap(float v) { from = to = value = v; elapsedMs = durationMs; }

        public void to(float target, float ms) {
            if (target == to) return;
            from = value;
            to = target;
            elapsedMs = 0.0F;
            durationMs = Math.max(1.0F, ms);
        }

        public float update(float dtSec) {
            int mode = SlateClient.get().animationSpeedMode;
            if (mode == 2) { snap(to); return value; }
            float scale = (mode == 0) ? 0.72F : 1.0F;
            elapsedMs = Math.min(durationMs, elapsedMs + dtSec * 1000.0F / scale);
            float t = elapsedMs / durationMs;
            value = from + (to - from) * easeOutCubic(t);
            if (t >= 1.0F) value = to;
            return value;
        }
    }
}
