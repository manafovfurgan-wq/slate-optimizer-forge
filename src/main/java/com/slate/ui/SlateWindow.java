package com.slate.ui;

import com.slate.core.Category;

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
    public final Category category; // non-null only for CATEGORY windows

    public float x;
    public float y;
    public float width;
    public float maxHeight;
    public float lastRenderedHeight = 160.0F;

    public boolean open;
    public float scrollOffset = 0.0F;
    public float maxScroll = 0.0F;

    public final SpringAnim openSpring;

    public SlateWindow(String id, String title, Kind kind, Category category, float x, float y, float width, float maxHeight, boolean open) {
        this.id = id;
        this.title = title;
        this.kind = kind;
        this.category = category;
        this.x = x;
        this.y = y;
        this.width = width;
        this.maxHeight = maxHeight;
        this.open = open;
        this.openSpring = new SpringAnim(open ? 0.0F : 0.0F);
        this.openSpring.setTarget(open ? 1.0F : 0.0F);
    }

    public void setOpen(boolean state) {
        this.open = state;
        this.openSpring.setTarget(state ? 1.0F : 0.0F);
    }

    public void clampToScreen(int screenW, int screenH) {
        if (x < 6.0F) x = 6.0F;
        if (y < 6.0F) y = 6.0F;
        if (x + width > screenW - 6.0F) x = Math.max(6.0F, screenW - width - 6.0F);
        if (y + 30.0F > screenH - 6.0F) y = Math.max(6.0F, screenH - 36.0F);
    }
}
