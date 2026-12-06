package com.slate.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Crisp 2x supersampled font atlas renderer for Slate UI v2.
 * Loads bundled Inter TTF fonts from /assets/slate/fonts/ when present, with clean system fallbacks,
 * and snaps glyph draw positions to the 0.5-unit grid for sharpness at GUI scale 2.
 */
public class SlateFontRenderer {
    private static SlateFontRenderer REGULAR;
    private static SlateFontRenderer BOLD;
    private static SlateFontRenderer SMALL;

    private static final int ATLAS_SIZE = 512;
    private static final int FIRST_CHAR = 32;
    private static final int CHAR_COUNT = 96;

    private final int[] charX = new int[CHAR_COUNT];
    private final int[] charY = new int[CHAR_COUNT];
    private final int[] charW = new int[CHAR_COUNT];
    private final int[] charH = new int[CHAR_COUNT];
    private float lineHeight = 9.0F;
    private DynamicTexture texture;
    private boolean ready = false;

    public static SlateFontRenderer regular() {
        if (REGULAR == null) REGULAR = new SlateFontRenderer(resolveFont("Inter-Regular.ttf", Font.PLAIN, 10.5F));
        return REGULAR;
    }

    public static SlateFontRenderer bold() {
        if (BOLD == null) BOLD = new SlateFontRenderer(resolveFont("Inter-Medium.ttf", Font.BOLD, 11.0F));
        return BOLD;
    }

    public static SlateFontRenderer small() {
        if (SMALL == null) SMALL = new SlateFontRenderer(resolveFont("Inter-Regular.ttf", Font.PLAIN, 8.8F));
        return SMALL;
    }

    private static Font resolveFont(String bundledFile, int fallbackStyle, float guiPt) {
        float px2x = guiPt * 2.0F;
        Font bundled = loadBundled(bundledFile, Font.PLAIN, px2x);
        if (bundled != null) return bundled;
        return pickCleanSystemFont(fallbackStyle, Math.round(px2x));
    }

    private static Font loadBundled(String file, int style, float sizePx) {
        InputStream in = null;
        try {
            in = SlateFontRenderer.class.getResourceAsStream("/assets/slate/fonts/" + file);
            if (in == null) return null;
            return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(style, sizePx);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (in != null) {
                try { in.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static Font pickCleanSystemFont(int style, int sizePx) {
        String[] preferred = new String[]{"Inter", "Segoe UI", "SF Pro Text", "Roboto", "Arial", "SansSerif"};
        try {
            Set<String> available = new HashSet<String>(Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()
            ));
            for (String name : preferred) {
                if (available.contains(name)) {
                    return new Font(name, style, sizePx);
                }
            }
        } catch (Throwable ignored) {}
        return new Font("SansSerif", style, sizePx);
    }

    private SlateFontRenderer(Font font) {
        try {
            BufferedImage img = new BufferedImage(ATLAS_SIZE, ATLAS_SIZE, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setFont(font);
            g.setColor(new Color(255, 255, 255, 0));
            g.fillRect(0, 0, ATLAS_SIZE, ATLAS_SIZE);
            g.setColor(Color.WHITE);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            FontMetrics fm = g.getFontMetrics();
            int ascent = fm.getAscent();
            int cellH = fm.getHeight();
            int rowH = cellH + 4;
            this.lineHeight = cellH * 0.5F;

            int x = 4;
            int y = 4;
            for (int i = 0; i < CHAR_COUNT; i++) {
                char c = (char) (FIRST_CHAR + i);
                int w = Math.max(2, fm.charWidth(c));
                if (x + w + 6 >= ATLAS_SIZE) {
                    x = 4;
                    y += rowH;
                }
                charX[i] = x;
                charY[i] = y;
                charW[i] = w;
                charH[i] = cellH;
                g.drawString(String.valueOf(c), x, y + ascent);
                x += w + 6;
            }
            g.dispose();

            this.texture = new DynamicTexture(img);
            GlStateManager.bindTexture(texture.getGlTextureId());
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            this.ready = true;
        } catch (Throwable t) {
            this.ready = false;
        }
    }

    public float getHeight() {
        return ready ? lineHeight : 9.0F;
    }

    public float centerY(float boxY, float boxH) {
        return Math.round((boxY + (boxH - getHeight()) * 0.5F) * 2.0F) * 0.5F;
    }

    public float getStringWidth(String text) {
        if (text == null || text.isEmpty()) return 0.0F;
        if (!ready) return Minecraft.getMinecraft().fontRendererObj.getStringWidth(text);

        float width = 0.0F;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00A7' && i + 1 < text.length()) {
                i++;
                continue;
            }
            int idx = c - FIRST_CHAR;
            if (idx >= 0 && idx < CHAR_COUNT) width += charW[idx] * 0.5F;
            else width += 3.5F;
        }
        return width;
    }

    public void drawString(String text, float x, float y, int argb) {
        if (text == null || text.isEmpty()) return;
        int alpha = (argb >>> 24) & 0xFF;
        if (alpha <= 3) return;

        float sx = Math.round(x * 2.0F) * 0.5F;
        float sy = Math.round(y * 2.0F) * 0.5F;

        if (!ready) {
            Minecraft.getMinecraft().fontRendererObj.drawString(text, (int) sx, (int) sy, argb);
            return;
        }

        float r = ((argb >> 16) & 0xFF) / 255.0F;
        float g = ((argb >> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;
        float a = alpha / 255.0F;

        GlStateManager.pushMatrix();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.bindTexture(texture.getGlTextureId());
        GlStateManager.color(r, g, b, a);

        float curX = sx;
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00A7' && i + 1 < text.length()) {
                i++;
                continue;
            }
            int idx = c - FIRST_CHAR;
            if (idx < 0 || idx >= CHAR_COUNT) {
                curX += 3.5F;
                continue;
            }
            float gw = charW[idx] * 0.5F;
            float gh = charH[idx] * 0.5F;
            float u1 = charX[idx] / (float) ATLAS_SIZE;
            float v1 = charY[idx] / (float) ATLAS_SIZE;
            float u2 = (charX[idx] + charW[idx]) / (float) ATLAS_SIZE;
            float v2 = (charY[idx] + charH[idx]) / (float) ATLAS_SIZE;

            GL11.glTexCoord2f(u1, v1); GL11.glVertex2f(curX, sy);
            GL11.glTexCoord2f(u1, v2); GL11.glVertex2f(curX, sy + gh);
            GL11.glTexCoord2f(u2, v2); GL11.glVertex2f(curX + gw, sy + gh);
            GL11.glTexCoord2f(u2, v1); GL11.glVertex2f(curX + gw, sy);
            curX += gw;
        }
        GL11.glEnd();

        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }

    public void drawCenteredString(String text, float cx, float y, int argb) {
        drawString(text, cx - getStringWidth(text) * 0.5F, y, argb);
    }

    public String trimToWidth(String text, float maxWidth) {
        if (text == null || getStringWidth(text) <= maxWidth) return text;
        StringBuilder sb = new StringBuilder();
        float ellipsisW = getStringWidth("...");
        for (int i = 0; i < text.length(); i++) {
            sb.append(text.charAt(i));
            if (getStringWidth(sb.toString()) + ellipsisW > maxWidth) {
                if (sb.length() > 1) sb.setLength(sb.length() - 1);
                break;
            }
        }
        return sb.toString() + "...";
    }

    public List<String> wrapText(String text, float maxWidth) {
        List<String> lines = new ArrayList<String>();
        if (text == null || text.isEmpty()) return lines;
        String[] paragraphs = text.split("\n");
        for (String para : paragraphs) {
            if (para.trim().isEmpty()) {
                lines.add("");
                continue;
            }
            String[] words = para.split(" ");
            StringBuilder current = new StringBuilder();
            for (String word : words) {
                String test = (current.length() == 0) ? word : (current + " " + word);
                if (getStringWidth(test) > maxWidth && current.length() > 0) {
                    lines.add(current.toString());
                    current.setLength(0);
                    current.append(word);
                } else {
                    current.setLength(0);
                    current.append(test);
                }
            }
            if (current.length() > 0) lines.add(current.toString());
        }
        return lines;
    }
}
