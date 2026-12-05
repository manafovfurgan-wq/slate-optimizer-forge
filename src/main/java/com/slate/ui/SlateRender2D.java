package com.slate.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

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

    /**
     * Frosted graphite glass card: soft elevation shadow + translucent matte charcoal fill + subtle top glass sheen.
     */
    public static void drawFrostedWindowPanel(double x, double y, double w, double h, double radius, float progress, float alpha) {
        drawElevationShadow(x, y, w, h, radius, progress, alpha);
        // Translucent frosted graphite body
        drawRoundedRect(x, y, w, h, radius, SlateTheme.withAlpha(SlateTheme.BG_WINDOW, 0.84F * alpha));
        // Subtle frosted glass sheen on top edge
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
