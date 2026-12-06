package com.slate.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

/**
 * Low-level 2D OpenGL rendering primitives for Slate UI v2.
 * Includes an intersecting scissor stack so animated drawers clip cleanly inside scrolled panels.
 */
public class SlateRender2D {
    private static final int[][] SCISSOR_STACK = new int[16][4];
    private static int scissorDepth = 0;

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
        GL11.glLineWidth(Math.max(1.0F, lineWidth * 2.0F));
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
     * Inward-pointing right triangle (>) for the low thumb of a dual-range slider.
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
     * Inward-pointing left triangle (<) for the high thumb of a dual-range slider.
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
     * 5-point favorite star icon used inside the drawer toolbar.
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
            GL11.glLineWidth(1.1F);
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

        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(1.15F);
        GL11.glBegin(filled ? GL11.GL_POLYGON : GL11.GL_LINE_LOOP);
        GL11.glVertex2d(cx, cy - hh);
        GL11.glVertex2d(cx + hw, cy - hh * 0.55D);
        GL11.glVertex2d(cx + hw * 0.82D, cy + hh * 0.35D);
        GL11.glVertex2d(cx, cy + hh);
        GL11.glVertex2d(cx - hw * 0.82D, cy + hh * 0.35D);
        GL11.glVertex2d(cx - hw, cy - hh * 0.55D);
        GL11.glEnd();
        GL11.glDisable(GL11.GL_LINE_SMOOTH);

        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    // Legacy compatibility wrappers (kept so external HUD/module callers stay compiling)
    public static void drawCursorGlow(double cx, double cy, double radius, int rgb, float maxAlpha) {
        // Intentionally disabled in UI v2 flat aesthetic
    }

    public static void drawFrostedWindowPanel(double x, double y, double w, double h, double radius, float progress, float alpha) {
        drawRoundedRect(x, y, w, h, radius, SlateTheme.withAlpha(SlateTheme.BG_WINDOW, alpha));
    }

    public static void drawElevationShadow(double x, double y, double w, double h, double radius, float progress, float alphaScale) {
        // Intentionally disabled in UI v2 flat aesthetic
    }

    public static void drawDualRangeSlider(double x, double centerY, double w, double lowPct, double highPct, int accentRgb, float alpha) {
        double lo = Math.max(0.0D, Math.min(1.0D, lowPct));
        double hi = Math.max(lo, Math.min(1.0D, highPct));
        double pad = 4.0D;
        double innerX = x + pad;
        double innerW = Math.max(4.0D, w - pad * 2.0D);
        double loX = innerX + innerW * lo;
        double hiX = innerX + innerW * hi;
        drawRoundedRect(x, centerY - 1.0D, w, 2.0D, 1.0D, SlateTheme.withAlpha(SlateTheme.BG_CONTROL, alpha));
        if (hiX > loX + 0.5D) drawRect(loX, centerY - 1.0D, hiX - loX, 2.0D, SlateTheme.withAlpha(accentRgb, alpha));
        int thumbCol = SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, alpha);
        drawTriangleRight(loX, centerY, 4.0D, 6.0D, thumbCol);
        drawTriangleLeft(hiX, centerY, 4.0D, 6.0D, thumbCol);
    }

    public static void drawRainbowHueSlider(double x, double centerY, double w, double barH,
                                            float selectedHue, boolean isWhite, boolean isChroma, float alpha) {
        int dashes = SlateMetrics.HUE_SEGMENTS;
        double gap = SlateMetrics.HUE_GAP;
        double segW = Math.max(1.0D, (w - gap * (dashes - 1)) / dashes);
        for (int i = 0; i < dashes; i++) {
            int rgb = Color.HSBtoRGB(i / (float) dashes, 0.72F, 0.95F) & 0xFFFFFF;
            drawRoundedRect(x + i * (segW + gap), centerY - barH * 0.5D, segW, barH, 0.5D, SlateTheme.withAlpha(rgb, 0.95F * alpha));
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

    /**
     * Pushes an intersected hardware scissor rectangle onto the stack.
     * Allows nested clipping (e.g. an animating drawer inside a scrollable category panel).
     */
    public static void enableScissor(Minecraft mc, double x, double y, double w, double h) {
        if (mc == null) return;
        ScaledResolution sr = new ScaledResolution(mc);
        int sf = Math.max(1, sr.getScaleFactor());
        int sx = Math.max(0, (int) Math.floor(x * sf));
        int sw = Math.max(0, (int) Math.ceil(w * sf));
        int sh = Math.max(0, (int) Math.ceil(h * sf));
        int sy = Math.max(0, mc.displayHeight - (int) Math.ceil((y + h) * sf));

        if (scissorDepth > 0) {
            int[] parent = SCISSOR_STACK[scissorDepth - 1];
            int x1 = Math.max(sx, parent[0]);
            int y1 = Math.max(sy, parent[1]);
            int x2 = Math.min(sx + sw, parent[0] + parent[2]);
            int y2 = Math.min(sy + sh, parent[1] + parent[3]);
            sx = x1;
            sy = y1;
            sw = Math.max(0, x2 - x1);
            sh = Math.max(0, y2 - y1);
        }

        if (scissorDepth < SCISSOR_STACK.length) {
            SCISSOR_STACK[scissorDepth][0] = sx;
            SCISSOR_STACK[scissorDepth][1] = sy;
            SCISSOR_STACK[scissorDepth][2] = sw;
            SCISSOR_STACK[scissorDepth][3] = sh;
            scissorDepth++;
        }

        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(sx, sy, sw, sh);
    }

    /**
     * Pops the current scissor rectangle and restores the parent region if nested.
     */
    public static void disableScissor() {
        if (scissorDepth > 0) {
            scissorDepth--;
        }
        if (scissorDepth > 0) {
            int[] parent = SCISSOR_STACK[scissorDepth - 1];
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(parent[0], parent[1], parent[2], parent[3]);
        } else {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
    }

    /** Clears any lingering scissor state safely at frame boundaries. */
    public static void resetScissor() {
        scissorDepth = 0;
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    public static boolean isInside(int mx, int my, double x, double y, double w, double h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
