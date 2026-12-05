package com.slate.module.hud;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateClient;
import com.slate.ui.SlateFontRenderer;
import com.slate.ui.SlateRender2D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Clean Vape-style flowing gradient HUD displaying custom parody lines or active Slate modules.
 */
public class ParodyHudModule extends Module {
    public final Setting.ModeSetting contentMode = register(new Setting.ModeSetting(
            "content", "Content Mode",
            "Show editable Parody Lines or currently enabled Slate modules.",
            0, "Parody Lines", "Active Modules"
    ));

    public final Setting.TextSetting parodyLines = register(new Setting.TextSetting(
            "lines", "Parody Lines",
            "Comma-separated custom lines (editable and clearable).",
            "WorseHitreg,SkillToggled,UnsafeWalk,MissAssist,AntiCombo", 120
    ));

    public final Setting.BoolSetting watermark = register(new Setting.BoolSetting(
            "watermark", "Watermark Header",
            "Shows a gradient Slate.gg header above the list.",
            true
    ));

    public final Setting.BoolSetting sortByWidth = register(new Setting.BoolSetting(
            "sort_width", "Sort by Text Width",
            "Orders lines longest-to-shortest for a classic staircase HUD.",
            true
    ));

    public final Setting.ModeSetting alignment = register(new Setting.ModeSetting(
            "align", "Alignment",
            "Aligns HUD lines to the Right or Left edge.",
            0, "Right", "Left"
    ));

    public final Setting.NumberSetting posX = register(new Setting.NumberSetting(
            "pos_x", "Position X",
            "Horizontal offset from the chosen edge (in scaled px).",
            4.0D, 400.0D, 8.0D, 2.0D, "px"
    ));

    public final Setting.NumberSetting posY = register(new Setting.NumberSetting(
            "pos_y", "Position Y",
            "Vertical offset from the top of the screen (in scaled px).",
            4.0D, 300.0D, 10.0D, 2.0D, "px"
    ));

    public final Setting.NumberSetting scale = register(new Setting.NumberSetting(
            "scale", "Scale",
            "HUD size multiplier.",
            0.6D, 1.8D, 1.0D, 0.1D, "x"
    ));

    public final Setting.NumberSetting gradientSpeed = register(new Setting.NumberSetting(
            "grad_spd", "Gradient Speed",
            "Flowing color wave speed.",
            0.2D, 3.0D, 1.0D, 0.1D, "x"
    ));

    public final Setting.BoolSetting background = register(new Setting.BoolSetting(
            "bg", "Background",
            "Draws a subtle dark pill behind each HUD line.",
            true
    ));

    public final Setting.NumberSetting bgOpacity = register(new Setting.NumberSetting(
            "bg_op", "Background Opacity",
            "Backdrop transparency for each HUD line.",
            5.0D, 85.0D, 28.0D, 5.0D, "%"
    ));

    public final Setting.BoolSetting preview = addPreviewSetting("Shows sample Parody HUD lines even when no entries are active.");

    public ParodyHudModule() {
        super("parody_hud", "Parody HUD", Category.HUD,
                "Minimalist flowing-gradient HUD list supporting custom parody lines or active Slate modules with width sorting and Left/Right alignment.");
    }

    @Override
    public void onRender2D(Minecraft mc, int screenW, int screenH, float partialTicks) {
        if (!isEnabled() && !preview.get()) return;
        if (mc == null || mc.thePlayer == null) return;

        final SlateFontRenderer font = SlateFontRenderer.regular();
        List<String> lines = new ArrayList<String>();

        if (contentMode.getIndex() == 0) {
            String raw = parodyLines.get();
            if (raw != null && !raw.trim().isEmpty()) {
                String[] parts = raw.split(",");
                for (String part : parts) {
                    String trimmed = part.trim();
                    if (!trimmed.isEmpty()) lines.add(trimmed);
                }
            }
            if (lines.isEmpty() && preview.get()) {
                lines.add("WorseHitreg");
                lines.add("SkillToggled");
            }
        } else {
            List<Module> all = SlateClient.get().getModules();
            for (int i = 0; i < all.size(); i++) {
                Module m = all.get(i);
                if (m.isEnabled() && m != this) lines.add(m.name);
            }
            if (lines.isEmpty() && preview.get()) {
                lines.add("AimAssist");
                lines.add("2D Flat ESP");
            }
        }

        if (lines.isEmpty() && !watermark.get()) return;

        if (sortByWidth.get()) {
            Collections.sort(lines, new Comparator<String>() {
                @Override
                public int compare(String a, String b) {
                    return Float.compare(font.getStringWidth(b), font.getStringWidth(a));
                }
            });
        }

        float sc = scale.getFloat();
        float xOff = posX.getFloat();
        float yOff = posY.getFloat();
        boolean rightAligned = (alignment.getIndex() == 0);
        double periodMs = Math.max(1200.0D, 4500.0D / Math.max(0.2F, gradientSpeed.getFloat()));
        float basePhase = (float) ((System.currentTimeMillis() % (long) periodMs) / periodMs);

        GlStateManager.pushMatrix();
        GlStateManager.scale(sc, sc, 1.0F);
        float scaledW = screenW / sc;

        float curY = yOff;
        float rowH = 13.0F;
        int idx = 0;

        if (watermark.get()) {
            String wm = SlateClient.CLIENT_NAME;
            float ww = font.getStringWidth(wm);
            float wx = rightAligned ? (scaledW - xOff - ww - 6.0F) : xOff;
            int wCol = sampleWaveColor(basePhase, 0.0F);
            if (background.get()) {
                SlateRender2D.drawRoundedRect(wx, curY, ww + 6.0D, rowH, 3.0D,
                        SlateTheme.withAlpha(0x101216, (bgOpacity.getFloat() / 100.0F)));
            }
            font.drawString(wm, wx + 3.0F, font.centerY(curY, rowH), SlateTheme.withAlpha(wCol, 0.98F));
            curY += rowH + 1.5F;
        }

        for (int i = 0; i < lines.size(); i++) {
            String text = lines.get(i);
            float tw = font.getStringWidth(text);
            float lx = rightAligned ? (scaledW - xOff - tw - 6.0F) : xOff;
            int col = sampleWaveColor(basePhase, (idx++) * 0.09F);

            if (background.get()) {
                SlateRender2D.drawRoundedRect(lx, curY, tw + 6.0D, rowH, 3.0D,
                        SlateTheme.withAlpha(0x101216, (bgOpacity.getFloat() / 100.0F)));
            }
            font.drawString(text, lx + 3.0F, font.centerY(curY, rowH), SlateTheme.withAlpha(col, 0.96F));
            curY += rowH + 1.0F;
        }

        GlStateManager.popMatrix();
    }

    private static int sampleWaveColor(float basePhase, float offset) {
        float h = (basePhase + offset) % 1.0F;
        if (h < 0.0F) h += 1.0F;
        return Color.HSBtoRGB(h, 0.68F, 0.98F) & 0xFFFFFF;
    }
}
