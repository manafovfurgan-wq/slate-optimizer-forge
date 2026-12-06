package com.slate.ui;

import com.slate.core.SlateClient;

import java.awt.Color;

/**
 * Slate UI v2 tokens. Flat, quiet, one accent.
 * All sizes are GUI units (1x). The Figma design is at 2x, so divide design px by 2.
 */
public class SlateTheme {
    // ---- Surfaces (4 + hairline) ----
    public static final int BG_DRAWER   = 0x0E0F12;
    public static final int BG_WINDOW   = 0x141518;
    public static final int BG_SURFACE  = 0x141518;
    public static final int BG_HEADER   = 0x1C1E23;
    public static final int BG_HOVER    = 0x1C1E23;
    public static final int BG_INPUT    = 0x1C1E23;
    public static final int BG_CONTROL  = 0x272A32;
    public static final int BG_SEARCH   = 0x141518;
    public static final int BG_CARD     = 0x181A1F;
    public static final int BG_TOOLTIP  = 0x101216;
    public static final int BACKDROP    = 0x08090C;
    public static final float BACKDROP_ALPHA = 0.40F;

    // ---- Text ----
    public static final int TEXT_PRIMARY   = 0xF2F4F8;
    public static final int TEXT_SECONDARY = 0x9CA1AC;
    public static final int TEXT_MUTED     = 0x646974;
    public static final int TEXT_HOVER     = 0xE2E5EA;

    // ---- Accent ----
    public static final int ACCENT_EMERALD = 0x1F9D6B;
    public static final int ACCENT_MONO    = 0xF0F2F5;
    public static final int ACTIVE_GREEN   = ACCENT_EMERALD;
    public static final int ACTIVE_GREEN_BG = 0x203329;
    public static int accent = ACCENT_EMERALD;
    public static int onAccent = 0xFFFFFF;
    public static boolean autoOnAccent = true;

    // ---- Semantic micro-accents (icons only) ----
    public static final int FAVORITE_GOLD   = 0xEAB308;
    public static final int LEGIT_CYAN      = 0x38BDF8;
    public static final int CLOSE_RED_HOVER = 0xE05252;
    public static final int BORDER_RGB      = 0xFFFFFF;
    public static final float HAIRLINE_ALPHA = 0.06F;
    public static final float CARD_BORDER_ALPHA = 0.08F;

    // ---- Geometry (1x) ----
    public static final double CORNER_RADIUS = 3.0D;
    public static final double SMALL_RADIUS  = 2.0D;
    public static final float BORDER_WIDTH   = 0.5F;

    public static void syncFromClient() {
        SlateClient c = SlateClient.get();
        accent = c.resolveThemeAccentRgb();
        if (c.themeMonochrome && !c.chromaActiveAccent) {
            onAccent = 0x121316;
        } else {
            onAccent = autoOnAccent ? readableOn(accent) : 0xFFFFFF;
        }
    }

    public static void applyEmerald() {
        SlateClient c = SlateClient.get();
        c.themeHue = 0.434F;
        c.themeSaturation = 0.80F;
        c.themeBrightness = 0.62F;
        c.themeMonochrome = false;
        c.chromaActiveAccent = false;
        accent = ACCENT_EMERALD;
        onAccent = 0xFFFFFF;
    }

    public static void applyMonochrome() {
        SlateClient c = SlateClient.get();
        c.themeMonochrome = true;
        c.chromaActiveAccent = false;
        accent = ACCENT_MONO;
        onAccent = 0x121316;
    }

    public static void setAccent(int rgb) {
        accent = rgb & 0xFFFFFF;
        onAccent = autoOnAccent ? readableOn(accent) : 0xFFFFFF;
    }

    public static int readableOn(int bgRgb) {
        double l = luminance(bgRgb);
        double cw = 1.05D / (l + 0.05D);
        double cd = (l + 0.05D) / (luminance(0x121316) + 0.05D);
        return cw >= cd ? 0xFFFFFF : 0x121316;
    }

    private static double luminance(int rgb) {
        double r = lin(((rgb >> 16) & 0xFF) / 255.0D);
        double g = lin(((rgb >> 8) & 0xFF) / 255.0D);
        double b = lin((rgb & 0xFF) / 255.0D);
        return 0.2126D * r + 0.7152D * g + 0.0722D * b;
    }

    private static double lin(double c) {
        return c <= 0.03928D ? c / 12.92D : Math.pow((c + 0.055D) / 1.055D, 2.4D);
    }

    public static int activeAccentRgb(float phaseOffset) {
        SlateClient c = SlateClient.get();
        if (!c.chromaActiveAccent) return c.resolveThemeAccentRgb();
        double periodMs = Math.max(1200.0D, 4200.0D / Math.max(0.25F, c.chromaSpeed));
        float hue = (float) (((System.currentTimeMillis() % (long) periodMs) / periodMs + phaseOffset) % 1.0D);
        if (hue < 0.0F) hue += 1.0F;
        return Color.HSBtoRGB(hue, 0.78F, 0.94F) & 0xFFFFFF;
    }

    public static int activeRowTintRgb(float phaseOffset) {
        return lerpRgb(BG_SURFACE, activeAccentRgb(phaseOffset), 0.22F);
    }

    public static int withAlpha(int rgb, float alpha01) {
        int a = Math.max(0, Math.min(255, Math.round(alpha01 * 255.0F)));
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    public static int windowBg(float animAlpha) {
        return withAlpha(BG_WINDOW, SlateClient.get().uiOpacity * animAlpha);
    }

    public static int headerBg(float animAlpha) {
        return withAlpha(BG_HEADER, SlateClient.get().uiOpacity * animAlpha);
    }

    public static int borderGlint(float progress, float animAlpha) {
        return withAlpha(BORDER_RGB, 0.0F);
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
