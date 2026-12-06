package com.slate.ui;

import com.slate.core.Category;

/**
 * Floating ClickGUI window model powered by SlateMotion.Tween (short ease-out, zero overshoot).
 */
public class SlateWindow {
    public enum Kind {
        MASTER_HUB,
        CATEGORY,
        PROFILES,
        MACROS,
        UI_THEME,
        CREDITS
    }

    public final String id;
    public final String title;
    public final Kind kind;
    public final Category category;

    public float x;
    public float y;
    public float width;
    public float maxHeight;
    public float lastRenderedHeight = 120.0F;

    public boolean open;
    public boolean manuallyPositioned = false;
    public float scrollOffset = 0.0F;
    public float maxScroll = 0.0F;

    public final SlateMotion.Tween openT;
    public final SlateMotion.Tween xT;
    public final SlateMotion.Tween yT;

    public SlateWindow(String id, String title, Kind kind, Category category,
                       float x, float y, float width, float maxHeight, boolean open) {
        this.id = id;
        this.title = title;
        this.kind = kind;
        this.category = category;
        this.x = x;
        this.y = y;
        this.width = width;
        this.maxHeight = maxHeight;
        this.open = open;
        this.openT = new SlateMotion.Tween(open ? 1.0F : 0.0F);
        this.xT = new SlateMotion.Tween(x);
        this.yT = new SlateMotion.Tween(y);
    }

    public void setOpen(boolean state) {
        this.open = state;
        this.openT.to(state ? 1.0F : 0.0F, state ? SlateMotion.WINDOW_OPEN_MS : SlateMotion.WINDOW_CLOSE_MS);
    }

    public void snapPosition(float nx, float ny) {
        this.x = nx;
        this.y = ny;
        this.xT.snap(nx);
        this.yT.snap(ny);
    }

    public void glideTo(float tx, float ty) {
        this.xT.to(tx, SlateMotion.WINDOW_OPEN_MS);
        this.yT.to(ty, SlateMotion.WINDOW_OPEN_MS);
    }

    public void clampToScreen(int screenW, int screenH) {
        if (x < 4.0F) x = 4.0F;
        if (y < 4.0F) y = 4.0F;
        if (x + width > screenW - 4.0F) x = Math.max(4.0F, screenW - width - 4.0F);
        if (y + SlateMetrics.HEADER_H + 8.0F > screenH - 4.0F) {
            y = Math.max(4.0F, screenH - SlateMetrics.HEADER_H - 12.0F);
        }
    }
}
