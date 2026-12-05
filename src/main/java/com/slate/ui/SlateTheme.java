package com.slate.ui;

import com.slate.core.SlateClient;

public class SlateTheme {
    // Monochrome Graphite Palette (no harsh pure black or blinding pure white)
    public static final int BG_WINDOW        = 0x16171A;
    public static final int BG_HEADER        = 0x1B1D21;
    public static final int BG_SURFACE       = 0x1E2025;
    public static final int BG_HOVER         = 0x262930;
    public static final int BG_CONTROL       = 0x2A2D35;
    public static final int BG_SEARCH        = 0x181A1E;
    public static final int BG_DRAWER        = 0x131417;

    // Text Hierarchy
    public static final int TEXT_PRIMARY     = 0xE2E5EA;
    public static final int TEXT_SECONDARY   = 0xA0A6B1;
    public static final int TEXT_MUTED       = 0x6F7580;

    // Selective Functional Accents (only where meaningful)
    public static final int ACTIVE_GREEN     = 0x5ED695; // Subtle light green for ON state
    public static final int ACTIVE_GREEN_BG  = 0x203329; // Subtle dark-green row tint
    public static final int CLOSE_RED_HOVER  = 0xD95353; // Muted red for X close hover
    public static final int BORDER_RGB       = 0xFFFFFF; // Used with low alpha (0.18 resting, 0.42 glint)

    // Geometry (balanced sleek corners: ~9px scaled = ~18px at 2x GUI scale)
    public static final double CORNER_RADIUS = 9.0D;
    public static final double SMALL_RADIUS  = 5.0D;
    public static final float BORDER_WIDTH   = 1.25F;

    public static int withAlpha(int rgb, float alpha01) {
        int a = Math.max(0, Math.min(255, Math.round(alpha01 * 255.0F)));
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    public static int windowBg(float animAlpha) {
        return withAlpha(BG_WINDOW, SlateClient.get().uiOpacity * animAlpha);
    }

    public static int headerBg(float animAlpha) {
        return withAlpha(BG_HEADER, Math.min(1.0F, (SlateClient.get().uiOpacity + 0.03F)) * animAlpha);
    }

    /**
     * Border glint from DOC-03: peaks at 0.42 alpha around progress 0.2, settles to 0.18.
     */
    public static int borderGlint(float progress, float animAlpha) {
        float peak = (float) Math.exp(-Math.pow((progress - 0.22F) / 0.18F, 2.0D));
        float baseAlpha = 0.14F + 0.24F * peak;
        return withAlpha(BORDER_RGB, baseAlpha * animAlpha);
    }

    public static int lerpRgb(int c1, int c2, float t) {
        float k = Math.max(0.0F, Math.min(1.0F, t));
        int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = Math.round(r1 + (r2 - r1) * k);
        int g = Math.round(g1 + (g2 - g1) * k);
        int b = Math.round(b1 + (b2 - b1) * k);
        return (r << 16) | (g << 8) | b;
    }
}
