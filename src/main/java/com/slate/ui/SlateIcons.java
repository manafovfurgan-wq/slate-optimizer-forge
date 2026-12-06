package com.slate.ui;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/**
 * Thin monochrome line icons drawn with GL lines on a 24x24 grid (1.25px stroke at 2x).
 * No textures needed. All icons are original geometry.
 */
public final class SlateIcons {
    private SlateIcons() {}

    public enum Icon {
        COMBAT, MOVEMENT, ESP, VISUALS, ANIMATIONS, UTILITY, HUD,
        CLOSE, CHEVRON_RIGHT, CHEVRON_DOWN, CHECK, INFO, DOTS, PLUS
    }

    public static Icon forCategory(String name) {
        String n = name == null ? "" : name.toLowerCase();
        if (n.equals("combat")) return Icon.COMBAT;
        if (n.equals("movement")) return Icon.MOVEMENT;
        if (n.equals("esp")) return Icon.ESP;
        if (n.equals("visuals")) return Icon.VISUALS;
        if (n.equals("animations")) return Icon.ANIMATIONS;
        if (n.equals("utility")) return Icon.UTILITY;
        return Icon.HUD;
    }

    /** cx, cy = centre; size = box edge in GUI units; stroke = line width in pixels. */
    public static void draw(Icon icon, double cx, double cy, double size, float stroke, int argb) {
        if (((argb >>> 24) & 0xFF) <= 1) return;
        double s = size / 24.0D;
        switch (icon) {
            case COMBAT:
                circle(cx, cy, 6, s, stroke, argb);
                lines(cx, cy, s, stroke, argb, 12, 2, 12, 6, 12, 18, 12, 22, 2, 12, 6, 12, 18, 12, 22, 12);
                break;
            case MOVEMENT:
                lines(cx, cy, s, stroke, argb, 4, 12, 20, 12);
                strip(cx, cy, s, stroke, argb, false, 14, 6, 20, 12, 14, 18);
                break;
            case ESP: {
                double[] top = quad(2, 12, 12, 0, 22, 12);
                double[] bot = quad(22, 12, 12, 24, 2, 12);
                double[] eye = new double[top.length + bot.length];
                System.arraycopy(top, 0, eye, 0, top.length);
                System.arraycopy(bot, 0, eye, top.length, bot.length);
                strip(cx, cy, s, stroke, argb, true, eye);
                circle(cx, cy, 3, s, stroke, argb);
                break;
            }
            case VISUALS:
                strip(cx, cy, s, stroke, argb, true, 12, 3, 21, 12, 12, 21, 3, 12);
                break;
            case ANIMATIONS: {
                double[] w = new double[2 * 17];
                for (int i = 0; i < 17; i++) {
                    double x = 3 + i * (18.0D / 16.0D);
                    w[i * 2] = x;
                    w[i * 2 + 1] = 12 - 3.2D * Math.sin((x - 3) / 18.0D * Math.PI * 4.0D);
                }
                strip(cx, cy, s, stroke, argb, false, w);
                break;
            }
            case UTILITY:
                lines(cx, cy, s, stroke, argb, 4, 7, 13, 7, 17, 7, 20, 7, 4, 17, 7, 17, 11, 17, 20, 17);
                circle(cx, cy, 15, 7, 2, s, stroke, argb);
                circle(cx, cy, 9, 17, 2, s, stroke, argb);
                break;
            case HUD:
                lines(cx, cy, s, stroke, argb, 4, 6, 20, 6, 4, 12, 14, 12, 4, 18, 10, 18);
                break;
            case CLOSE:
                lines(cx, cy, s, stroke, argb, 6, 6, 18, 18, 18, 6, 6, 18);
                break;
            case CHEVRON_RIGHT:
                strip(cx, cy, s, stroke, argb, false, 9, 5, 16, 12, 9, 19);
                break;
            case CHEVRON_DOWN:
                strip(cx, cy, s, stroke, argb, false, 5, 9, 12, 16, 19, 9);
                break;
            case CHECK:
                strip(cx, cy, s, stroke, argb, false, 5, 12, 10, 17, 19, 7);
                break;
            case INFO:
                circle(cx, cy, 9, s, stroke, argb);
                lines(cx, cy, s, stroke, argb, 12, 11, 12, 17);
                SlateRender2D.drawCircle(cx, cy + (7.5D - 12.0D) * s, Math.max(0.5D, 1.1D * s), argb);
                break;
            case DOTS:
                for (int i = 0; i < 3; i++) {
                    SlateRender2D.drawCircle(cx + (5 + i * 7 - 12) * s, cy, Math.max(0.5D, 1.9D * s), argb);
                }
                break;
            case PLUS:
                lines(cx, cy, s, stroke, argb, 12, 5, 12, 19, 5, 12, 19, 12);
                break;
            default:
                break;
        }
    }

    // ---- primitives ----
    private static void begin(float stroke, int argb) {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        SlateRender2D.setColor(argb);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(Math.max(1.0F, stroke * 2.0F)); // GL width is in framebuffer px; 2x scale assumed
    }

    private static void end() {
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableTexture2D();
    }

    private static void lines(double ox, double oy, double s, float stroke, int argb, double... p) {
        begin(stroke, argb);
        GL11.glBegin(GL11.GL_LINES);
        for (int i = 0; i + 1 < p.length; i += 2) GL11.glVertex2d(ox + (p[i] - 12) * s, oy + (p[i + 1] - 12) * s);
        GL11.glEnd();
        end();
    }

    private static void strip(double ox, double oy, double s, float stroke, int argb, boolean loop, double... p) {
        begin(stroke, argb);
        GL11.glBegin(loop ? GL11.GL_LINE_LOOP : GL11.GL_LINE_STRIP);
        for (int i = 0; i + 1 < p.length; i += 2) GL11.glVertex2d(ox + (p[i] - 12) * s, oy + (p[i + 1] - 12) * s);
        GL11.glEnd();
        end();
    }

    private static void circle(double ox, double oy, double r, double s, float stroke, int argb) {
        circle(ox, oy, 12, 12, r, s, stroke, argb);
    }

    private static void circle(double ox, double oy, double gx, double gy, double r, double s, float stroke, int argb) {
        begin(stroke, argb);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < 28; i++) {
            double a = i * Math.PI * 2.0D / 28.0D;
            GL11.glVertex2d(ox + (gx - 12 + Math.cos(a) * r) * s, oy + (gy - 12 + Math.sin(a) * r) * s);
        }
        GL11.glEnd();
        end();
    }

    private static double[] quad(double x0, double y0, double cx, double cy, double x1, double y1) {
        int n = 10;
        double[] out = new double[n * 2];
        for (int i = 0; i < n; i++) {
            double t = i / (double) n;
            double u = 1.0D - t;
            out[i * 2] = u * u * x0 + 2 * u * t * cx + t * t * x1;
            out[i * 2 + 1] = u * u * y0 + 2 * u * t * cy + t * t * y1;
        }
        return out;
    }
}
