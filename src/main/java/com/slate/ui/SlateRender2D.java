package com.slate.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

public class SlateRender2D {

    public static void setColor(int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255.0F;
        float r = ((argb >> 16) & 0xFF) / 255.0F;
        float g = ((argb >> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;
        GlStateManager.color(r, g, b, a);
    }

    public static void drawRect(double x, double y, double w, double h, int argb) {
        if (w <= 0.0D || h <= 0.0D || ((argb >>> 24) & 0xFF) <= 1) return;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        setColor(argb);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2d(x, y);
        GL11.glVertex2d(x, y + h);
        GL11.glVertex2d(x + w, y + h);
        GL11.glVertex2d(x + w, y);
        GL11.glEnd();
        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    public static void drawRoundedRect(double x, double y, double w, double h, double radius, int argb) {
        if (w <= 0.0D || h <= 0.0D || ((argb >>> 24) & 0xFF) <= 1) return;
        double r = Math.max(0.0D, Math.min(radius, Math.min(w, h) * 0.5D));
        if (r <= 0.4D) {
            drawRect(x, y, w, h, argb);
            return;
        }

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        setColor(argb);

        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2d(x + w * 0.5D, y + h * 0.5D);
        emitRoundedPerimeter(x, y, w, h, r, 10);
        GL11.glVertex2d(x + w - r, y);
        GL11.glEnd();

        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    public static void drawRoundedOutline(double x, double y, double w, double h, double radius, float lineWidth, int argb) {
        if (w <= 0.0D || h <= 0.0D || ((argb >>> 24) & 0xFF) <= 1) return;
        double r = Math.max(0.0D, Math.min(radius, Math.min(w, h) * 0.5D));

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(lineWidth);
        setColor(argb);

        GL11.glBegin(GL11.GL_LINE_LOOP);
        emitRoundedPerimeter(x, y, w, h, r, 10);
        GL11.glEnd();

        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(1.0F);
        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    public static void drawCircle(double cx, double cy, double radius, int argb) {
        if (radius <= 0.2D || ((argb >>> 24) & 0xFF) <= 1) return;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        setColor(argb);

        int segments = 20;
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2d(cx, cy);
        for (int i = 0; i <= segments; i++) {
            double a = (Math.PI * 2.0D * i) / segments;
            GL11.glVertex2d(cx + Math.cos(a) * radius, cy + Math.sin(a) * radius);
        }
        GL11.glEnd();

        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    /**
     * Soft radial glow that smoothly follows beneath the mouse pointer inside ClickGUI.
     */
    public static void drawCursorGlow(double cx, double cy, double radius, int rgb, float maxAlpha) {
        if (radius <= 1.0D || maxAlpha <= 0.01F) return;
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, 1, 0);

        int segments = 32;
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glColor4f(r, g, b, maxAlpha);
        GL11.glVertex2d(cx, cy);
        GL11.glColor4f(r, g, b, 0.0F);
        for (int i = 0; i <= segments; i++) {
            double a = (Math.PI * 2.0D * i) / segments;
            GL11.glVertex2d(cx + Math.cos(a) * radius, cy + Math.sin(a) * radius);
        }
        GL11.glEnd();

        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    /**
     * Inward-pointing right triangle (>) for the left thumb of a dual-range slider.
     */
    public static void drawTriangleRight(double tipX, double centerY, double width, double height, int argb) {
        if (((argb >>> 24) & 0xFF) <= 1) return;
        double halfH = height * 0.5D;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        setColor(argb);
        GL11.glBegin(GL11.GL_TRIANGLES);
        GL11.glVertex2d(tipX - width, centerY - halfH);
        GL11.glVertex2d(tipX - width, centerY + halfH);
        GL11.glVertex2d(tipX, centerY);
        GL11.glEnd();
        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    /**
     * Inward-pointing left triangle (<) for the right thumb of a dual-range slider.
     */
    public static void drawTriangleLeft(double tipX, double centerY, double width, double height, int argb) {
        if (((argb >>> 24) & 0xFF) <= 1) return;
        double halfH = height * 0.5D;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        setColor(argb);
        GL11.glBegin(GL11.GL_TRIANGLES);
        GL11.glVertex2d(tipX + width, centerY - halfH);
        GL11.glVertex2d(tipX, centerY);
        GL11.glVertex2d(tipX + width, centerY + halfH);
        GL11.glEnd();
        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    /**
     * Vape-style dual-range slider: ------>------<---
     * lowPct & highPct are normalized in [0.0, 1.0].
     */
    public static void drawDualRangeSlider(double x, double centerY, double w, double lowPct, double highPct, int accentRgb, float alpha) {
        double lo = Math.max(0.0D, Math.min(1.0D, lowPct));
        double hi = Math.max(lo, Math.min(1.0D, highPct));

        double pad = 4.0D;
        double innerX = x + pad;
        double innerW = Math.max(4.0D, w - pad * 2.0D);
        double loX = innerX + innerW * lo;
        double hiX = innerX + innerW * hi;

        // Background track
        drawRoundedRect(x, centerY - 1.25D, w, 2.5D, 1.25D, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        // Highlighted span between thumbs
        if (hiX > loX + 0.5D) {
            drawRect(loX, centerY - 1.25D, hiX - loX, 2.5D, SlateTheme.withAlpha(accentRgb, alpha));
        }

        int thumbCol = SlateTheme.withAlpha(accentRgb, alpha);
        drawTriangleRight(loX, centerY, 4.2D, 7.2D, thumbCol);
        drawTriangleLeft(hiX, centerY, 4.2D, 7.2D, thumbCol);
    }

    /**
     * Inline horizontal dashed/segmented rainbow hue slider (replaces popup color pickers).
     */
    public static void drawRainbowHueSlider(double x, double centerY, double w, double barH,
                                            float selectedHue, boolean isWhite, boolean isChroma, float alpha) {
        int dashes = 18;
        double gap = 1.2D;
        double segW = Math.max(1.5D, (w - gap * (dashes - 1)) / dashes);

        for (int i = 0; i < dashes; i++) {
            float hue = i / (float) dashes;
            int rgb = Color.HSBtoRGB(hue, 0.85F, 0.96F) & 0xFFFFFF;
            double sx = x + i * (segW + gap);
            drawRoundedRect(sx, centerY - barH * 0.5D, segW, barH, 1.0D, SlateTheme.withAlpha(rgb, 0.92F * alpha));
        }

        // Thumb knob
        float knobPos = isChroma ? (((System.currentTimeMillis() % 4000L) / 4000.0F)) : Math.max(0.0F, Math.min(1.0F, selectedHue));
        double kx = x + knobPos * w;
        int fillRgb = isWhite ? 0xFFFFFF : (Color.HSBtoRGB(knobPos, 0.85F, 0.98F) & 0xFFFFFF);
        drawCircle(kx, centerY, 4.0D, SlateTheme.withAlpha(0xF0F2F6, alpha));
        drawCircle(kx, centerY, 2.6D, SlateTheme.withAlpha(fillRgb, alpha));
    }

    /**
     * Minimal 5-point favorite star icon for pinning modules.
     */
    public static void drawStarIcon(double cx, double cy, double outerR, boolean filled, int argb) {
        if (((argb >>> 24) & 0xFF) <= 1) return;
        double innerR = outerR * 0.45D;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        setColor(argb);

        if (filled) {
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            GL11.glVertex2d(cx, cy);
            for (int i = 0; i <= 10; i++) {
                double r = (i % 2 == 0) ? outerR : innerR;
                double a = -Math.PI * 0.5D + (i * Math.PI / 5.0D);
                GL11.glVertex2d(cx + Math.cos(a) * r, cy + Math.sin(a) * r);
            }
            GL11.glEnd();
        } else {
            GL11.glEnable(GL11.GL_LINE_SMOOTH);
            GL11.glLineWidth(1.0F);
            GL11.glBegin(GL11.GL_LINE_LOOP);
            for (int i = 0; i < 10; i++) {
                double r = (i % 2 == 0) ? outerR : innerR;
                double a = -Math.PI * 0.5D + (i * Math.PI / 5.0D);
                GL11.glVertex2d(cx + Math.cos(a) * r, cy + Math.sin(a) * r);
            }
            GL11.glEnd();
            GL11.glDisable(GL11.GL_LINE_SMOOTH);
        }

        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    /**
     * Minimal shield icon for each module's 1-click Legit Mode switch.
     */
    public static void drawShieldIcon(double cx, double cy, double size, boolean filled, int argb) {
        if (((argb >>> 24) & 0xFF) <= 1) return;
        double hw = size * 0.44D;
        double hh = size * 0.52D;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        setColor(argb);

        GL11.glLineWidth(1.1F);
        GL11.glBegin(filled ? GL11.GL_POLYGON : GL11.GL_LINE_LOOP);
        GL11.glVertex2d(cx, cy - hh);
        GL11.glVertex2d(cx + hw, cy - hh * 0.55D);
        GL11.glVertex2d(cx + hw * 0.82D, cy + hh * 0.35D);
        GL11.glVertex2d(cx, cy + hh);
        GL11.glVertex2d(cx - hw * 0.82D, cy + hh * 0.35D);
        GL11.glVertex2d(cx - hw, cy - hh * 0.55D);
        GL11.glEnd();

        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    /**
     * Frosted graphite glass card: soft elevation shadow + translucent matte charcoal fill + subtle top glass sheen.
     */
    public static void drawFrostedWindowPanel(double x, double y, double w, double h, double radius, float progress, float alpha) {
        drawElevationShadow(x, y, w, h, radius, progress, alpha);
        drawRoundedRect(x, y, w, h, radius, SlateTheme.withAlpha(SlateTheme.BG_WINDOW, 0.84F * alpha));
        drawRoundedRect(x + 1, y + 1, w - 2, Math.min(24.0D, h - 2), Math.max(2.0D, radius - 1.0D),
                SlateTheme.withAlpha(0xFFFFFF, 0.045F * alpha));
    }

    public static void drawElevationShadow(double x, double y, double w, double h, double radius, float progress, float alphaScale) {
        if (progress <= 0.02F || alphaScale <= 0.02F) return;
        double spread = 4.0D + 10.0D * progress;
        float maxAlpha = 0.34F * progress * alphaScale;
        int layers = 4;
        for (int i = layers; i >= 1; i--) {
            double pad = (spread * i) / layers;
            float layerAlpha = (maxAlpha / (layers * 0.85F)) * (1.0F - (i - 1) / (float) (layers + 1));
            drawRoundedRect(x - pad, y - pad * 0.45D, w + pad * 2.0D, h + pad * 1.75D, radius + pad * 0.35D,
                    SlateTheme.withAlpha(0x050608, layerAlpha));
        }
    }

    private static void emitRoundedPerimeter(double x, double y, double w, double h, double r, int segments) {
        emitArc(x + w - r, y + r, r, -Math.PI * 0.5D, 0.0D, segments);
        emitArc(x + w - r, y + h - r, r, 0.0D, Math.PI * 0.5D, segments);
        emitArc(x + r, y + h - r, r, Math.PI * 0.5D, Math.PI, segments);
        emitArc(x + r, y + r, r, Math.PI, Math.PI * 1.5D, segments);
    }

    private static void emitArc(double cx, double cy, double r, double startAngle, double endAngle, int segments) {
        for (int i = 0; i <= segments; i++) {
            double a = startAngle + (endAngle - startAngle) * (i / (double) segments);
            GL11.glVertex2d(cx + Math.cos(a) * r, cy + Math.sin(a) * r);
        }
    }

    public static void enableScissor(Minecraft mc, double x, double y, double w, double h) {
        ScaledResolution sr = new ScaledResolution(mc);
        int sf = sr.getScaleFactor();
        int sx = Math.max(0, (int) Math.floor(x * sf));
        int sw = Math.max(0, (int) Math.ceil(w * sf));
        int sh = Math.max(0, (int) Math.ceil(h * sf));
        int sy = Math.max(0, mc.displayHeight - (int) Math.ceil((y + h) * sf));
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(sx, sy, sw, sh);
    }

    public static void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    public static boolean isInside(int mx, int my, double x, double y, double w, double h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
