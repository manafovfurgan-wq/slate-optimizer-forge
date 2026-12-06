package com.slate.ui.widgets;

import com.slate.ui.SlateFontRenderer;
import com.slate.ui.SlateIcons;
import com.slate.ui.SlateIcons.Icon;
import com.slate.ui.SlateMetrics;
import com.slate.ui.SlateMotion;
import com.slate.ui.SlateRender2D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;

import java.awt.Color;
import java.util.List;

/**
 * Stateless draw + hit-test helpers for every Slate v2 control.
 * Pass animation values (0..1) and an overall alpha; the caller owns state.
 * All coordinates are GUI units (1x). Rows are full-bleed: pass the panel's x and width.
 */
public final class SlateWidgets {
    private SlateWidgets() {}

    private static int a(int rgb, float alpha) { return SlateTheme.withAlpha(rgb, alpha); }
    private static int mix(int c1, int c2, float t) { return SlateTheme.lerpRgb(c1, c2, t); }
    public static boolean inside(int mx, int my, double x, double y, double w, double h) {
        return SlateRender2D.isInside(mx, my, x, y, w, h);
    }
    /** Snap to the half-unit grid so edges stay crisp at GUI scale 2. */
    public static double snap(double v) { return Math.round(v * 2.0D) / 2.0D; }

    // ---------------------------------------------------------------- panels

    /** Panel background (S1). Draw first; then header; then rows. */
    public static void panelBody(double x, double y, double w, double h, float alpha) {
        SlateRender2D.drawRoundedRect(x, y, w, h, SlateTheme.CORNER_RADIUS, a(SlateTheme.BG_WINDOW, alpha));
    }

    public static void panelHeader(SlateFontRenderer f, double x, double y, double w, String title,
                                   Icon icon, boolean closeHover, boolean showClose, float alpha) {
        double h = SlateMetrics.HEADER_H;
        int bg = a(SlateTheme.BG_HEADER, alpha);
        SlateRender2D.drawRoundedRect(x, y, w, h, SlateTheme.CORNER_RADIUS, bg);
        SlateRender2D.drawRect(x, y + h - SlateTheme.CORNER_RADIUS, w, SlateTheme.CORNER_RADIUS, bg); // square bottom
        double tx = x + SlateMetrics.PAD_X;
        if (icon != null) {
            SlateIcons.draw(icon, tx + SlateMetrics.ICON * 0.5D, y + h * 0.5D, SlateMetrics.ICON,
                    SlateMetrics.ICON_STROKE, a(SlateTheme.TEXT_PRIMARY, alpha));
            tx += SlateMetrics.ICON + 5.0D;
        }
        f.drawString(title, (float) tx, f.centerY((float) y, (float) h), a(SlateTheme.TEXT_PRIMARY, alpha));
        if (showClose) {
            int c = closeHover ? SlateTheme.CLOSE_RED_HOVER : SlateTheme.TEXT_MUTED;
            SlateIcons.draw(Icon.CLOSE, x + w - SlateMetrics.PAD_X - 3.0D, y + h * 0.5D, 6.0D, 0.55F, a(c, alpha));
        }
    }

    public static boolean hitClose(int mx, int my, double x, double y, double w) {
        return inside(mx, my, x + w - 20.0D, y, 20.0D, SlateMetrics.HEADER_H);
    }

    /** Full-bleed module row. enabled/hover are 0..1 tweens. Height = ROW_H. */
    public static void moduleRow(SlateFontRenderer f, double x, double y, double w, String name,
                                 float enabled, float hover, float alpha) {
        int base = mix(SlateTheme.BG_SURFACE, SlateTheme.BG_HOVER, hover);
        int bg = mix(base, SlateTheme.accent, enabled);
        SlateRender2D.drawRect(x, y, w, SlateMetrics.ROW_H, a(bg, alpha));
        int txt = mix(mix(SlateTheme.TEXT_SECONDARY, SlateTheme.TEXT_HOVER, hover), SlateTheme.onAccent, enabled);
        f.drawString(name, (float) (x + SlateMetrics.PAD_X), f.centerY((float) y, SlateMetrics.ROW_H), a(txt, alpha));
        int dots = mix(SlateTheme.TEXT_MUTED, SlateTheme.onAccent, enabled * 0.8F);
        SlateIcons.draw(Icon.DOTS, x + w - SlateMetrics.PAD_X - 2.0D, y + SlateMetrics.ROW_H * 0.5D, 7.0D, 0.5F, a(dots, alpha));
    }

    /** Hub row: icon, name, active-count pill, window state glyph. */
    public static void hubRow(SlateFontRenderer f, SlateFontRenderer small, double x, double y, double w, String name,
                              int activeCount, boolean windowOpen, float hover, float alpha) {
        float h = SlateMetrics.ROW_H;
        if (hover > 0.01F) SlateRender2D.drawRect(x, y, w, h, a(SlateTheme.BG_HOVER, hover * alpha));
        int col = mix(SlateTheme.TEXT_SECONDARY, SlateTheme.TEXT_PRIMARY, hover);
        SlateIcons.draw(SlateIcons.forCategory(name), x + SlateMetrics.PAD_X + 3.5D, y + h * 0.5D, SlateMetrics.ICON,
                SlateMetrics.ICON_STROKE, a(col, alpha));
        f.drawString(name, (float) (x + SlateMetrics.PAD_X + SlateMetrics.ICON + 5.0D), f.centerY((float) y, h), a(col, alpha));
        double rx = x + w - SlateMetrics.PAD_X - 3.0D;
        if (windowOpen) {
            SlateRender2D.drawRect(rx - 2.5D, y + h * 0.5D - 0.25D, 5.0D, 0.5D, a(SlateTheme.TEXT_MUTED, alpha));
        } else {
            SlateIcons.draw(Icon.CHEVRON_RIGHT, rx, y + h * 0.5D, 5.0D, 0.5F, a(SlateTheme.TEXT_MUTED, alpha));
        }
        if (activeCount > 0) countPill(small, rx - 15.0D, y + h * 0.5D, activeCount, alpha);
    }

    public static void countPill(SlateFontRenderer small, double cx, double cy, int count, float alpha) {
        double d = SlateMetrics.COUNT_PILL;
        SlateRender2D.drawRoundedRect(cx - d * 0.5D, cy - d * 0.5D, d, d, d * 0.5D, a(SlateTheme.accent, alpha));
        String s = String.valueOf(count);
        small.drawCenteredString(s, (float) cx, small.centerY((float) (cy - d * 0.5D), (float) d), a(SlateTheme.onAccent, alpha));
    }

    public static void divider(double x, double y, double w, float alpha) {
        SlateRender2D.drawRect(x, y, w, 0.5D, a(SlateTheme.BORDER_RGB, SlateTheme.HAIRLINE_ALPHA * alpha));
    }

    // ---------------------------------------------------------------- drawer

    /**
     * Draws the recessed drawer background clipped to its animated height and enables a scissor.
     * Returns the visible height. Always pair with endDrawer(). progress = eased 0..1.
     */
    public static double beginDrawer(Minecraft mc, double x, double y, double w, double fullH, float progress, float alpha) {
        double vis = fullH * Math.max(0.0F, Math.min(1.0F, progress));
        SlateRender2D.drawRect(x, y, w, vis, a(SlateTheme.BG_DRAWER, alpha));
        SlateRender2D.enableScissor(mc, x, y, w, vis);
        return vis;
    }

    public static void endDrawer() { SlateRender2D.disableScissor(); }

    /** Bind pill on the left, star / shield / info on the right. Height = TOOLBAR_H. */
    public static void drawerToolbar(SlateFontRenderer small, double x, double y, double w, String bindText,
                                     boolean favorite, boolean legit, float alpha) {
        double h = SlateMetrics.TOOLBAR_H;
        double pw = small.getStringWidth(bindText) + 8.0D;
        double ph = 10.0D;
        SlateRender2D.drawRoundedRect(x, y + (h - ph) * 0.5D, pw, ph, SlateTheme.SMALL_RADIUS, a(SlateTheme.BG_INPUT, alpha));
        small.drawString(bindText, (float) (x + 4.0D), small.centerY((float) (y + (h - ph) * 0.5D), (float) ph),
                a(SlateTheme.TEXT_SECONDARY, alpha));
        double cy = y + h * 0.5D;
        SlateIcons.draw(Icon.INFO, x + w - 4.5D, cy, 6.5D, 0.55F, a(SlateTheme.TEXT_SECONDARY, alpha));
        SlateRender2D.drawShieldIcon(x + w - 14.0D, cy, 6.5D, legit,
                a(legit ? SlateTheme.LEGIT_CYAN : SlateTheme.TEXT_MUTED, alpha));
        SlateRender2D.drawStarIcon(x + w - 23.5D, cy, 3.4D, favorite,
                a(favorite ? SlateTheme.FAVORITE_GOLD : SlateTheme.TEXT_MUTED, alpha));
    }

    public static boolean hitBind(int mx, int my, SlateFontRenderer small, double x, double y, String bindText) {
        return inside(mx, my, x, y, small.getStringWidth(bindText) + 8.0D, SlateMetrics.TOOLBAR_H);
    }
    public static boolean hitInfo(int mx, int my, double x, double y, double w) { return inside(mx, my, x + w - 9.0D, y, 9.0D, SlateMetrics.TOOLBAR_H); }
    public static boolean hitShield(int mx, int my, double x, double y, double w) { return inside(mx, my, x + w - 18.5D, y, 9.0D, SlateMetrics.TOOLBAR_H); }
    public static boolean hitStar(int mx, int my, double x, double y, double w) { return inside(mx, my, x + w - 28.0D, y, 9.0D, SlateMetrics.TOOLBAR_H); }

    public static void resetDefaults(SlateFontRenderer small, double x, double y, double w, boolean hover, float alpha) {
        int c = hover ? SlateTheme.TEXT_SECONDARY : SlateTheme.TEXT_MUTED;
        small.drawCenteredString("Reset Defaults", (float) (x + w * 0.5D), small.centerY((float) y, SlateMetrics.FOOTER_H), a(c, alpha));
    }

    // -------------------------------------------------------------- controls

    private static void label(SlateFontRenderer small, double x, double y, double w, float h, String l, String value, float alpha) {
        small.drawString(l, (float) x, small.centerY((float) y, h), a(SlateTheme.TEXT_SECONDARY, alpha));
        if (value != null && !value.isEmpty()) {
            small.drawString(value, (float) (x + w - small.getStringWidth(value)), small.centerY((float) y, h),
                    a(SlateTheme.TEXT_PRIMARY, alpha));
        }
    }

    /** Pill toggle row. on = 0..1 tween. Height = TOGGLE_ROW_H. */
    public static void toggleRow(SlateFontRenderer small, double x, double y, double w, String l, float on, float alpha) {
        float h = SlateMetrics.TOGGLE_ROW_H;
        label(small, x, y, w, h, l, null, alpha);
        double tw = SlateMetrics.TOGGLE_W, th = SlateMetrics.TOGGLE_H;
        double tx = x + w - tw, ty = y + (h - th) * 0.5D;
        SlateRender2D.drawRoundedRect(tx, ty, tw, th, th * 0.5D, a(mix(SlateTheme.BG_CONTROL, SlateTheme.accent, on), alpha));
        double k = SlateMetrics.TOGGLE_KNOB;
        double kx = tx + 1.25D + (tw - k - 2.5D) * on;
        SlateRender2D.drawCircle(kx + k * 0.5D, ty + th * 0.5D, k * 0.5D,
                a(mix(0x7A7F8A, SlateTheme.onAccent == 0xFFFFFF ? 0xFFFFFF : SlateTheme.onAccent, on), alpha));
    }
    public static boolean hitToggleRow(int mx, int my, double x, double y, double w) { return inside(mx, my, x, y, w, SlateMetrics.TOGGLE_ROW_H); }

    /** Single value slider. pct 0..1. Height = SINGLE_H. */
    public static void singleSlider(SlateFontRenderer small, double x, double y, double w, String l, String value, float pct, float alpha) {
        label(small, x, y, w, 11.0F, l, value, alpha);
        double ry = y + 14.0D;
        SlateRender2D.drawRoundedRect(x, ry, w, SlateMetrics.RAIL_H, 1.0D, a(SlateTheme.BG_CONTROL, alpha));
        SlateRender2D.drawRoundedRect(x, ry, w * pct, SlateMetrics.RAIL_H, 1.0D, a(SlateTheme.accent, alpha));
        SlateRender2D.drawCircle(x + w * pct, ry + 1.0D, SlateMetrics.KNOB * 0.5D, a(0xFFFFFF, alpha));
    }
    public static boolean hitRail(int mx, int my, double x, double y, double w) { return inside(mx, my, x - 3.0D, y + 9.0D, w + 6.0D, 11.0D); }
    public static boolean hitValue(int mx, int my, SlateFontRenderer small, double x, double y, double w, String value) {
        double vw = small.getStringWidth(value);
        return inside(mx, my, x + w - vw - 2.0D, y, vw + 4.0D, 11.0D);
    }
    public static float pctFromMouse(int mx, double x, double w) { return (float) Math.max(0.0D, Math.min(1.0D, (mx - x) / Math.max(1.0D, w))); }

    /** Dual-range slider with inward-facing triangle thumbs. Height = DUAL_H. */
    public static void dualSlider(SlateFontRenderer small, double x, double y, double w, String l, String value,
                                  float lo, float hi, float alpha) {
        label(small, x, y, w, 11.0F, l, value, alpha);
        double cy = y + 15.0D;
        double pad = SlateMetrics.THUMB_W;
        double ix = x + pad, iw = Math.max(4.0D, w - pad * 2.0D);
        double lx = ix + iw * lo, hx = ix + iw * hi;
        SlateRender2D.drawRoundedRect(x, cy - 1.0D, w, SlateMetrics.RAIL_H, 1.0D, a(SlateTheme.BG_CONTROL, alpha));
        if (hx > lx) SlateRender2D.drawRect(lx, cy - 1.0D, hx - lx, SlateMetrics.RAIL_H, a(SlateTheme.accent, alpha));
        int thumb = a(SlateTheme.TEXT_PRIMARY, alpha);
        SlateRender2D.drawTriangleRight(lx, cy, SlateMetrics.THUMB_W, SlateMetrics.THUMB_H, thumb);
        SlateRender2D.drawTriangleLeft(hx, cy, SlateMetrics.THUMB_W, SlateMetrics.THUMB_H, thumb);
    }
    /** Maps mouse X to 0..1 using the same inner padding as dualSlider. */
    public static float dualPctFromMouse(int mx, double x, double w) {
        double pad = SlateMetrics.THUMB_W;
        return (float) Math.max(0.0D, Math.min(1.0D, (mx - (x + pad)) / Math.max(4.0D, w - pad * 2.0D)));
    }
    /** true = drag the low thumb, false = drag the high thumb (whichever is closer). */
    public static boolean closerToLow(float pct, float lo, float hi) { return Math.abs(pct - lo) <= Math.abs(pct - hi); }

    /**
     * Inline colour control: label, % tag, swatch, 18-dash hue bar with pill knob, opacity micro-bar.
     * Height = COLOR_H. tag is "85%", "RGB" or "WHT".
     */
    public static void colorSlider(SlateFontRenderer small, double x, double y, double w, String l, String tag,
                                   int swatchRgb, float hue, float opacity, boolean chroma, float alpha) {
        double hh = 12.0D;
        small.drawString(l, (float) x, small.centerY((float) y, (float) hh), a(SlateTheme.TEXT_SECONDARY, alpha));
        double sx = x + w - SlateMetrics.SWATCH_W;
        SlateRender2D.drawRoundedRect(sx, y + (hh - SlateMetrics.SWATCH_H) * 0.5D, SlateMetrics.SWATCH_W, SlateMetrics.SWATCH_H,
                SlateTheme.SMALL_RADIUS, a(swatchRgb, alpha));
        small.drawString(tag, (float) (sx - 4.0D - small.getStringWidth(tag)), small.centerY((float) y, (float) hh), a(SlateTheme.TEXT_MUTED, alpha));

        int n = SlateMetrics.HUE_SEGMENTS;
        double gap = SlateMetrics.HUE_GAP;
        double seg = (w - gap * (n - 1)) / n;
        double by = y + 15.0D;
        for (int i = 0; i < n; i++) {
            int rgb = Color.HSBtoRGB(i / (float) n, 0.72F, 0.95F) & 0xFFFFFF;
            SlateRender2D.drawRoundedRect(x + i * (seg + gap), by, seg, SlateMetrics.HUE_BAR_H, 0.5D, a(rgb, 0.95F * alpha));
        }
        float kp = chroma ? ((System.currentTimeMillis() % 4000L) / 4000.0F) : Math.max(0.0F, Math.min(1.0F, hue));
        double kx = x + w * kp;
        SlateRender2D.drawRoundedRect(kx - 2.75D, by - 1.5D, 5.5D, SlateMetrics.HUE_BAR_H + 3.0D, 2.75D, a(SlateTheme.BG_DRAWER, alpha));
        SlateRender2D.drawRoundedRect(kx - 2.25D, by - 1.0D, 4.5D, SlateMetrics.HUE_BAR_H + 2.0D, 2.25D, a(0xFFFFFF, alpha));

        double oy = by + SlateMetrics.HUE_BAR_H + 3.0D;
        SlateRender2D.drawRoundedRect(x, oy, w, SlateMetrics.RAIL_H, 1.0D, a(SlateTheme.BG_CONTROL, alpha));
        SlateRender2D.drawRoundedRect(x, oy, w * opacity, SlateMetrics.RAIL_H, 1.0D, a(swatchRgb, alpha));
    }
    public static boolean hitSwatch(int mx, int my, double x, double y, double w) { return inside(mx, my, x + w - 11.0D, y, 11.0D, 12.0D); }
    public static boolean hitHueBar(int mx, int my, double x, double y, double w) { return inside(mx, my, x, y + 12.0D, w, 7.0D); }
    public static boolean hitOpacityBar(int mx, int my, double x, double y, double w) { return inside(mx, my, x, y + 19.0D, w, 7.0D); }

    /** Collapsed dropdown. Height = DROPDOWN_H. Options (when open) are drawn by dropdownOption(). */
    public static void dropdown(SlateFontRenderer small, double x, double y, double w, String l, String value, float alpha) {
        double h = SlateMetrics.DROPDOWN_H;
        SlateRender2D.drawRoundedRect(x, y, w, h, SlateTheme.SMALL_RADIUS, a(SlateTheme.BG_INPUT, alpha));
        small.drawString(l, (float) (x + 5.0D), small.centerY((float) y, (float) h), a(SlateTheme.TEXT_SECONDARY, alpha));
        SlateIcons.draw(Icon.CHEVRON_DOWN, x + w - 8.0D, y + h * 0.5D, 5.0D, 0.5F, a(SlateTheme.TEXT_SECONDARY, alpha));
        small.drawString(value, (float) (x + w - 14.0D - small.getStringWidth(value)), small.centerY((float) y, (float) h),
                a(SlateTheme.TEXT_PRIMARY, alpha));
    }

    public static void dropdownOption(SlateFontRenderer small, double x, double y, double w, String text,
                                      boolean active, boolean hover, float alpha) {
        double h = SlateMetrics.DROPDOWN_OPT_H;
        SlateRender2D.drawRect(x, y, w, h, a(hover ? SlateTheme.BG_INPUT : SlateTheme.BG_SURFACE, alpha));
        small.drawString(text, (float) (x + 5.0D), small.centerY((float) y, (float) h),
                a(active ? SlateTheme.accent : SlateTheme.TEXT_SECONDARY, alpha));
    }

    /** Allowed Items trigger card. Height = CARD_H. */
    public static void allowedItemsCard(SlateFontRenderer small, double x, double y, double w, int count, String preview, boolean hover, float alpha) {
        double h = SlateMetrics.CARD_H;
        SlateRender2D.drawRoundedRect(x, y, w, h, SlateTheme.CORNER_RADIUS, a(hover ? SlateTheme.BG_INPUT : SlateTheme.BG_CARD, alpha));
        SlateRender2D.drawRoundedOutline(x, y, w, h, SlateTheme.CORNER_RADIUS, SlateTheme.BORDER_WIDTH,
                a(SlateTheme.BORDER_RGB, SlateTheme.CARD_BORDER_ALPHA * alpha));
        small.drawString("Allowed Items", (float) (x + 5.0D), (float) (y + 5.0D), a(SlateTheme.TEXT_PRIMARY, alpha));
        String c = String.valueOf(count);
        small.drawString(c, (float) (x + w - 5.0D - small.getStringWidth(c)), (float) (y + 5.0D), a(SlateTheme.accent, alpha));
        small.drawString(small.trimToWidth(preview, (float) (w - 10.0D)), (float) (x + 5.0D), (float) (y + 15.0D), a(SlateTheme.TEXT_MUTED, alpha));
    }

    public static void checkRow(SlateFontRenderer small, double x, double y, double w, String l, boolean checked, float alpha) {
        double h = SlateMetrics.CHECK_ROW_H, b = SlateMetrics.CHECKBOX;
        double by = y + (h - b) * 0.5D;
        SlateRender2D.drawRoundedRect(x, by, b, b, 2.0D, a(checked ? SlateTheme.accent : SlateTheme.BG_CONTROL, alpha));
        if (checked) SlateIcons.draw(Icon.CHECK, x + b * 0.5D, by + b * 0.5D, 5.0D, 0.6F, a(SlateTheme.onAccent, alpha));
        small.drawString(l, (float) (x + b + 4.0D), small.centerY((float) y, (float) h),
                a(checked ? SlateTheme.TEXT_SECONDARY : SlateTheme.TEXT_MUTED, alpha));
    }

    /** Small preset/action button (Combat | ESP | Vis | Clear, Export | Import ...). */
    public static void microButton(SlateFontRenderer small, double x, double y, double w, double h, String text,
                                   int textRgb, boolean hover, float alpha) {
        SlateRender2D.drawRoundedRect(x, y, w, h, SlateTheme.SMALL_RADIUS,
                a(hover ? SlateTheme.BG_CONTROL : SlateTheme.BG_INPUT, alpha));
        small.drawCenteredString(text, (float) (x + w * 0.5D), small.centerY((float) y, (float) h), a(textRgb, alpha));
    }

    // -------------------------------------------------------------- floating

    /** Modal / floating card chrome: body, header, close glyph, hairline under the header. */
    public static void modalFrame(SlateFontRenderer f, double x, double y, double w, double h, String title, boolean closeHover, float alpha) {
        panelBody(x, y, w, h, alpha);
        panelHeader(f, x, y, w, title, null, closeHover, true, alpha);
        divider(x, y + SlateMetrics.HEADER_H, w, alpha);
    }

    public static void inputBox(SlateFontRenderer small, double x, double y, double w, double h, String text,
                                String placeholder, boolean focused, boolean caret, float alpha) {
        SlateRender2D.drawRoundedRect(x, y, w, h, SlateTheme.SMALL_RADIUS, a(SlateTheme.BG_INPUT, alpha));
        if (focused) SlateRender2D.drawRoundedOutline(x, y, w, h, SlateTheme.SMALL_RADIUS, SlateTheme.BORDER_WIDTH, a(SlateTheme.accent, alpha));
        boolean empty = text == null || text.isEmpty();
        String shown = empty ? placeholder : text;
        small.drawString(shown, (float) (x + 5.0D), small.centerY((float) y, (float) h), a(empty ? SlateTheme.TEXT_MUTED : SlateTheme.TEXT_PRIMARY, alpha));
        if (focused && caret) {
            double cx = x + 5.0D + (empty ? 0.0D : small.getStringWidth(text));
            SlateRender2D.drawRect(cx + 0.5D, y + 2.5D, 0.5D, h - 5.0D, a(SlateTheme.TEXT_PRIMARY, alpha));
        }
    }

    /** Whitelist list row: accent dot, name, remove x. Height = MODAL_ROW_H. */
    public static void listRow(SlateFontRenderer small, double x, double y, double w, String name, boolean removeHover, float alpha) {
        double h = SlateMetrics.MODAL_ROW_H;
        SlateRender2D.drawCircle(x + SlateMetrics.PAD_X + 1.5D, y + h * 0.5D, 1.5D, a(SlateTheme.accent, alpha));
        small.drawString(name, (float) (x + SlateMetrics.PAD_X + 8.0D), small.centerY((float) y, (float) h), a(SlateTheme.TEXT_PRIMARY, alpha));
        SlateIcons.draw(Icon.CLOSE, x + w - SlateMetrics.PAD_X - 3.0D, y + h * 0.5D, 6.0D, 0.55F,
                a(removeHover ? SlateTheme.CLOSE_RED_HOVER : SlateTheme.TEXT_MUTED, alpha));
    }

    /** Hover tooltip. Returns its height so the caller can flip it above the cursor near screen edges. */
    public static double tooltip(SlateFontRenderer bold, SlateFontRenderer small, double x, double y, double maxW,
                                 String title, String desc, String tip, float alpha) {
        double pad = 5.0D;
        List<String> lines = small.wrapText(desc, (float) (maxW - pad * 2.0D));
        double lh = small.getHeight() + 1.0D;
        double h = pad * 2.0D + bold.getHeight() + 2.0D + lines.size() * lh + ((tip == null || tip.isEmpty()) ? 0.0D : lh + 2.0D);
        SlateRender2D.drawRoundedRect(x, y, maxW, h, SlateTheme.CORNER_RADIUS, a(SlateTheme.BG_TOOLTIP, 0.98F * alpha));
        SlateRender2D.drawRoundedOutline(x, y, maxW, h, SlateTheme.CORNER_RADIUS, SlateTheme.BORDER_WIDTH, a(SlateTheme.accent, 0.35F * alpha));
        double cy = y + pad;
        bold.drawString(title, (float) (x + pad), (float) cy, a(SlateTheme.TEXT_PRIMARY, alpha));
        cy += bold.getHeight() + 2.0D;
        for (String line : lines) { small.drawString(line, (float) (x + pad), (float) cy, a(SlateTheme.TEXT_SECONDARY, alpha)); cy += lh; }
        if (tip != null && !tip.isEmpty()) small.drawString(tip, (float) (x + pad), (float) (cy + 2.0D), a(SlateTheme.LEGIT_CYAN, alpha));
        return h;
    }

    /** Bottom-middle search bar: placeholder or query, plus a cycling filter pill (All / Mod / Set). */
    public static void searchBar(SlateFontRenderer f, SlateFontRenderer small, double x, double y, double w,
                                 String query, String placeholder, String filter, boolean focused, boolean caret, float alpha) {
        double h = SlateMetrics.SEARCH_H;
        SlateRender2D.drawRoundedRect(x, y, w, h, SlateTheme.CORNER_RADIUS, a(SlateTheme.BG_SEARCH, alpha));
        boolean empty = query == null || query.isEmpty();
        f.drawString(empty ? placeholder : query, (float) (x + 8.0D), f.centerY((float) y, (float) h),
                a(empty ? SlateTheme.TEXT_MUTED : SlateTheme.TEXT_PRIMARY, alpha));
        if (focused && caret) {
            double cx = x + 8.0D + (empty ? 0.0D : f.getStringWidth(query));
            SlateRender2D.drawRect(cx + 0.5D, y + 6.0D, 0.5D, h - 12.0D, a(SlateTheme.TEXT_PRIMARY, alpha));
        }
        double pw = small.getStringWidth(filter) + 10.0D, ph = 12.0D;
        double px = x + w - 4.0D - pw, py = y + (h - ph) * 0.5D;
        SlateRender2D.drawRoundedRect(px, py, pw, ph, SlateTheme.SMALL_RADIUS, a(SlateTheme.BG_CONTROL, alpha));
        small.drawCenteredString(filter, (float) (px + pw * 0.5D), small.centerY((float) py, (float) ph), a(SlateTheme.accent, alpha));
    }
    public static boolean hitFilterPill(int mx, int my, SlateFontRenderer small, double x, double y, double w, String filter) {
        double pw = small.getStringWidth(filter) + 10.0D;
        return inside(mx, my, x + w - 4.0D - pw, y, pw + 4.0D, SlateMetrics.SEARCH_H);
    }

    /** Dim veil behind the whole menu (draw before blur composite / panels). */
    public static void backdropVeil(int screenW, int screenH, float menuProgress) {
        SlateRender2D.drawRect(0, 0, screenW, screenH,
                a(SlateTheme.BACKDROP, SlateTheme.BACKDROP_ALPHA * SlateMotion.easeOutCubic(menuProgress)));
    }
}
