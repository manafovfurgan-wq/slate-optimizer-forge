package com.slate.ui;

import com.slate.core.SlateClient;

import java.awt.Color;

/**
 * Slate UI v2 tokens. Flat, quiet, one accent.
 * All sizes are GUI units (1x). The Figma design is at 2x, so divide design px by 2.
 * Old constant/method names are kept so existing code keeps compiling.
 */
public class SlateTheme {
    // ---- Surfaces (4 + hairline) ----
    public static final int BG_DRAWER   = 0x0E0F12; // S0: recessed settings drawer
    public static final int BG_WINDOW   = 0x141518; // S1: panel body
    public static final int BG_SURFACE  = 0x141518; // S1: disabled module row
    public static final int BG_HEADER   = 0x1C1E23; // S2: panel header
    public static final int BG_HOVER    = 0x1C1E23; // S2: hovered row
    public static final int BG_INPUT    = 0x1C1E23; // S2: inputs, dropdown boxes, bind pill
    public static final int BG_CONTROL  = 0x272A32; // S3: rails, inactive toggle track
    public static final int BG_SEARCH   = 0x141518;
    public static final int BG_CARD     = 0x181A1F; // whitelist card
    public static final int BG_TOOLTIP  = 0x101216;
    public static final int BACKDROP    = 0x08090C; // dim veil colour, drawn at 0.40 alpha
    public static final float BACKDROP_ALPHA = 0.40F;

    // ---- Text ----
    public static final int TEXT_PRIMARY   = 0xF2F4F8;
    public static final int TEXT_SECONDARY = 0x9CA1AC;
    public static final int TEXT_MUTED     = 0x646974;
    public static final int TEXT_HOVER     = 0xE2E5EA; // module name while hovered

    // ---- Accent ----
    public static final int ACCENT_EMERALD = 0x1F9D6B;
    public static final int ACCENT_MONO    = 0xF0F2F5;
    public static final int ACTIVE_GREEN   = ACCENT_EMERALD; // legacy alias
    public static final int ACTIVE_GREEN_BG = 0x203329;      // legacy
    public static int accent = ACCENT_EMERALD;
    public static int onAccent = 0xFFFFFF;                   // text/knob colour on accent fills
    public static boolean autoOnAccent = false;              // true = pick white/dark by contrast

    // ---- Semantic micro-accents (icons only) ----
    public static final int FAVORITE_GOLD   = 0xEAB308;
    public static final int LEGIT_CYAN      = 0x38BDF8;
    public static final int CLOSE_RED_HOVER = 0xE05252;
    public static final int BORDER_RGB      = 0xFFFFFF;
    public static final float HAIRLINE_ALPHA = 0.06F;
    public static final float CARD_BORDER_ALPHA = 0.08F;

    // ---- Geometry (1x) ----
    public static final double CORNER_RADIUS = 3.0D; // panels, modals, tooltips, search
    public static final double SMALL_RADIUS  = 2.0D; // inputs, dropdowns, pills, swatches
    public static final float BORDER_WIDTH   = 0.5F; // hairlines (1px at 2x)

    public static void applyEmerald() { accent = ACCENT_EMERALD; onAccent = 0xFFFFFF; }
    public static void applyMonochrome() { accent = ACCENT_MONO; onAccent = 0x121316; }

    public static void setAccent(int rgb) {
        accent = rgb & 0xFFFFFF;
        onAccent = autoOnAccent ? readableOn(accent) : 0xFFFFFF;
    }

    /** White or near-black, whichever has more contrast on the given background. */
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

    /** Single flat accent. Chroma only when the user explicitly enables it (off by default). */
    public static int activeAccentRgb(float phaseOffset) {
        SlateClient c = SlateClient.get();
        if (!c.chromaActiveAccent) return accent;
        double periodMs = Math.max(1200.0D, 4200.0D / Math.max(0.25F, c.chromaSpeed));
        float hue = (float) (((System.currentTimeMillis() % (long) periodMs) / periodMs + phaseOffset) % 1.0D);
        if (hue < 0.0F) hue += 1.0F;
        return Color.HSBtoRGB(hue, 0.72F, 0.96F) & 0xFFFFFF;
    }

    /** Legacy tinted row wash. v2 uses a full accent fill instead; kept for old callers. */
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

    /** v2 has no animated border glint. Fully transparent so old outline calls draw nothing. */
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
