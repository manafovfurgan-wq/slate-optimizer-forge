package com.slate.module.hud;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateClient;
import com.slate.ui.SlateFontRenderer;
import com.slate.ui.SlateRender2D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Minimalist Vape-style Text GUI overlay:
 * Native Minecraft font with drop shadow, tight stepped translucent strips,
 * slim vertical accent edge bar, muted gray value suffixes, and crisp watermark.
 */
public class ParodyHudModule extends Module {
    public final Setting.BoolSetting minecraftFont = register(new Setting.BoolSetting(
            "mc_font", "Minecraft Font",
            "Uses native Minecraft font with drop shadow so the HUD blends seamlessly in-game.",
            true
    ));

    public final Setting.BoolSetting useActiveModules = register(new Setting.BoolSetting(
            "active_mods", "Active Modules",
            "Displays your currently enabled Slate modules with live suffixes. Turn OFF to show custom Parody Lines.",
            true
    ));

    public final Setting.TextSetting parodyLines = register(new Setting.TextSetting(
            "parody_lines", "Parody Lines",
            "Comma-separated custom entries (use a space for gray suffixes, e.g. WTap 50, JumpReset 80%).",
            "AutoClicker 11-14, JumpReset 80%, WTap 50, NameTags, Hitboxes", 96
    ));

    public final Setting.BoolSetting showWatermark = register(new Setting.BoolSetting(
            "watermark", "Watermark Header",
            "Shows the clean SLATE v1 header directly above the list.",
            true
    ));

    public final Setting.BoolSetting sidebarLine = register(new Setting.BoolSetting(
            "sidebar_line", "Accent Edge Line",
            "Draws a sleek 1.5px vertical accent line beside each HUD row.",
            true
    ));

    public final Setting.BoolSetting showSuffixes = register(new Setting.BoolSetting(
            "suffixes", "Show Suffixes",
            "Shows muted gray mode/value tags next to module names.",
            true
    ));

    public final Setting.BoolSetting rightAlign = register(new Setting.BoolSetting(
            "right_align", "Right Align",
            "OFF = Top-Left (classic Vape layout). ON = Top-Right.",
            false
    ));

    public final Setting.BoolSetting sortByWidth = register(new Setting.BoolSetting(
            "sort_width", "Sort by Width",
            "Sorts entries longest-to-shortest for a crisp stepped staircase silhouette.",
            true
    ));

    public final Setting.BoolSetting syncThemeColor = register(new Setting.BoolSetting(
            "sync_theme", "Sync Theme Color",
            "Automatically matches your GUI Theme accent color slider.",
            true
    ));

    public final Setting.ColorSetting customColor = register(new Setting.ColorSetting(
            "hud_color", "Custom HUD Color",
            "Used when Sync Theme Color is OFF (right-click for Chroma).",
            0x1F9D6B, 100, false
    ));

    public final Setting.BoolSetting verticalGradient = register(new Setting.BoolSetting(
            "v_gradient", "Subtle Wave",
            "Adds a gentle flowing brightness/hue shimmer down the HUD rows.",
            true
    ));

    public final Setting.NumberSetting posX = register(new Setting.NumberSetting(
            "pos_x", "Offset X",
            "Horizontal margin from the aligned screen edge.",
            0.0D, 320.0D, 5.0D, 1.0D, "px"
    ));

    public final Setting.NumberSetting posY = register(new Setting.NumberSetting(
            "pos_y", "Offset Y",
            "Vertical margin from the top of the screen.",
            0.0D, 240.0D, 5.0D, 1.0D, "px"
    ));

    public final Setting.NumberSetting scale = register(new Setting.NumberSetting(
            "scale", "HUD Scale",
            "Text GUI scale multiplier.",
            0.6D, 2.0D, 1.0D, 0.05D, "x"
    ));

    public final Setting.BoolSetting showBackground = register(new Setting.BoolSetting(
            "bg", "Row Backdrop",
            "Draws tight dark translucent strips behind each entry.",
            true
    ));

    public final Setting.NumberSetting bgOpacity = register(new Setting.NumberSetting(
            "bg_alpha", "Backdrop Opacity",
            "Opacity of the dark row strips.",
            0.0D, 85.0D, 42.0D, 2.0D, "%"
    ));

    private static final class HudEntry {
        final String name;
        final String suffix;
        float width;

        HudEntry(String name, String suffix) {
            this.name = name;
            this.suffix = suffix;
        }
    }

    public ParodyHudModule() {
        super("parody_hud", "Parody HUD", Category.HUD,
                "Minimalist Vape-style Text GUI overlay using crisp native Minecraft font, stepped dark strips, a sleek accent edge line, and muted stat suffixes.");
    }

    @Override
    public void onRender2D(Minecraft mc, int screenW, int screenH, float partialTicks) {
        if (!isEnabled() || mc == null || mc.thePlayer == null) return;
        if (mc.gameSettings.showDebugInfo) return;

        List<HudEntry> rows = buildEntries();
        if (rows.isEmpty() && !showWatermark.get()) return;

        boolean useMc = minecraftFont.get();
        FontRenderer mcFont = mc.fontRendererObj;
        SlateFontRenderer customFont = SlateFontRenderer.regular();

        for (int i = 0; i < rows.size(); i++) {
            HudEntry e = rows.get(i);
            e.width = measureEntry(e, useMc, mcFont, customFont);
        }

        if (sortByWidth.get() && rows.size() > 1) {
            Collections.sort(rows, new Comparator<HudEntry>() {
                @Override
                public int compare(HudEntry a, HudEntry b) {
                    return Float.compare(b.width, a.width);
                }
            });
        }

        float s = Math.max(0.5F, scale.getFloat());
        boolean alignRight = rightAlign.get();
        float anchorX = alignRight ? (screenW / s - posX.getFloat()) : posX.getFloat();
        float y = posY.getFloat();

        int baseRgb = syncThemeColor.get()
                ? SlateClient.get().resolveThemeAccentRgb()
                : customColor.resolveRgb(0.0F);
        boolean chromaFlow = (syncThemeColor.get() && SlateClient.get().chromaActiveAccent)
                || (!syncThemeColor.get() && customColor.isChroma());

        GlStateManager.pushMatrix();
        GlStateManager.scale(s, s, 1.0F);

        // Watermark header: "SLATE" + crisp micro "v1" badge
        if (showWatermark.get()) {
            int wmRgb = rowAccent(baseRgb, chromaFlow, 0);
            int wmArgb = SlateTheme.withAlpha(wmRgb, 1.0F);
            int badgeCol = SlateTheme.withAlpha(0xD8DCE4, 0.92F);
            String title = "SLATE";
            String badge = "v1";

            if (useMc) {
                String boldTitle = "\u00A7l" + title;
                int titleW = mcFont.getStringWidth(boldTitle);
                int badgeW = mcFont.getStringWidth(badge);
                float totalW = titleW + 4.0F + badgeW + 2.0F;
                float drawX = alignRight ? (anchorX - totalW) : anchorX;

                mcFont.drawStringWithShadow(boldTitle, drawX, y, wmArgb);

                float bx = drawX + titleW + 3.0F;
                float by = y - 0.5F;
                SlateRender2D.drawRoundedOutline(bx, by, badgeW + 3.0D, 9.0D, 1.5D, 0.5F, SlateTheme.withAlpha(0xFFFFFF, 0.30F));
                mcFont.drawStringWithShadow(badge, bx + 1.8F, y, badgeCol);
                y += 11.0F;
            } else {
                SlateFontRenderer bold = SlateFontRenderer.bold();
                SlateFontRenderer small = SlateFontRenderer.small();
                float titleW = bold.getStringWidth(title);
                float badgeW = small.getStringWidth(badge);
                float totalW = titleW + 4.0F + badgeW + 3.0F;
                float drawX = alignRight ? (anchorX - totalW) : anchorX;

                bold.drawString(title, drawX + 0.5F, y + 0.5F, SlateTheme.withAlpha(0x000000, 0.55F));
                bold.drawString(title, drawX, y, wmArgb);

                float bx = drawX + titleW + 3.0F;
                SlateRender2D.drawRoundedOutline(bx, y, badgeW + 4.0D, 8.5D, 1.5D, 0.5F, SlateTheme.withAlpha(0xFFFFFF, 0.30F));
                small.drawString(badge, bx + 2.0F, small.centerY(y, 8.5F), badgeCol);
                y += bold.getHeight() + 2.5F;
            }
        }

        // Module rows: zero vertical gap for the crisp stepped Vape silhouette
        float rowH = useMc ? 10.5F : (customFont.getHeight() + 2.5F);
        float barW = sidebarLine.get() ? 1.5F : 0.0F;
        float padBarSide = sidebarLine.get() ? 4.0F : 3.0F;
        float padOuterSide = 3.5F;
        int bgArgb = SlateTheme.withAlpha(0x0A0B0E, bgOpacity.getFloat() / 100.0F);
        int suffixArgb = SlateTheme.withAlpha(0xB4BAC6, 0.94F);

        for (int i = 0; i < rows.size(); i++) {
            HudEntry e = rows.get(i);
            int rgb = rowAccent(baseRgb, chromaFlow, i + 1);
            int nameArgb = SlateTheme.withAlpha(rgb, 1.0F);

            float boxW = e.width + padBarSide + padOuterSide + barW;
            float boxX = alignRight ? (anchorX - boxW) : anchorX;

            if (showBackground.get() && bgOpacity.getInt() > 0) {
                SlateRender2D.drawRect(boxX, y, boxW, rowH, bgArgb);
            }

            if (sidebarLine.get()) {
                float lineX = alignRight ? (boxX + boxW - barW) : boxX;
                SlateRender2D.drawRect(lineX, y, barW, rowH, nameArgb);
            }

            float textX = alignRight ? (boxX + padOuterSide) : (boxX + barW + padBarSide);
            if (useMc) {
                float textY = y + (rowH - 8.0F) * 0.5F;
                mcFont.drawStringWithShadow(e.name, textX, textY, nameArgb);
                if (showSuffixes.get() && !e.suffix.isEmpty()) {
                    float sx = textX + mcFont.getStringWidth(e.name) + 3.0F;
                    mcFont.drawStringWithShadow(e.suffix, sx, textY, suffixArgb);
                }
            } else {
                float textY = customFont.centerY(y, rowH);
                customFont.drawString(e.name, textX + 0.5F, textY + 0.5F, SlateTheme.withAlpha(0x000000, 0.50F));
                customFont.drawString(e.name, textX, textY, nameArgb);
                if (showSuffixes.get() && !e.suffix.isEmpty()) {
                    float sx = textX + customFont.getStringWidth(e.name) + 3.0F;
                    customFont.drawString(e.suffix, sx + 0.5F, textY + 0.5F, SlateTheme.withAlpha(0x000000, 0.45F));
                    customFont.drawString(e.suffix, sx, textY, suffixArgb);
                }
            }

            y += rowH;
        }

        GlStateManager.popMatrix();
    }

    private int rowAccent(int baseRgb, boolean chromaFlow, int rowIndex) {
        if (chromaFlow) {
            return SlateTheme.activeAccentRgb(rowIndex * 0.055F);
        }
        if (!verticalGradient.get()) {
            return baseRgb;
        }
        float[] hsb = Color.RGBtoHSB((baseRgb >> 16) & 0xFF, (baseRgb >> 8) & 0xFF, baseRgb & 0xFF, null);
        double t = (System.currentTimeMillis() % 3200L) / 3200.0D;
        float wave = (float) Math.sin((t * Math.PI * 2.0D) - rowIndex * 0.42D);
        // Subtle polished tone wave around the chosen theme color
        float newHue = (hsb[0] + wave * 0.025F + 1.0F) % 1.0F;
        float newBri = Math.max(0.45F, Math.min(1.0F, hsb[2] + wave * 0.11F));
        return Color.HSBtoRGB(newHue, hsb[1], newBri) & 0xFFFFFF;
    }

    private float measureEntry(HudEntry e, boolean useMc, FontRenderer mcFont, SlateFontRenderer customFont) {
        boolean hasSuf = showSuffixes.get() && !e.suffix.isEmpty();
        if (useMc) {
            float w = mcFont.getStringWidth(e.name);
            if (hasSuf) w += 3.0F + mcFont.getStringWidth(e.suffix);
            return w;
        }
        float w = customFont.getStringWidth(e.name);
        if (hasSuf) w += 3.0F + customFont.getStringWidth(e.suffix);
        return w;
    }

    private List<HudEntry> buildEntries() {
        List<HudEntry> list = new ArrayList<HudEntry>();
        if (useActiveModules.get()) {
            List<Module> all = SlateClient.get().getModules();
            for (int i = 0; i < all.size(); i++) {
                Module m = all.get(i);
                if (m == this || !m.isEnabled()) continue;
                list.add(new HudEntry(m.name, extractModuleSuffix(m)));
            }
            return list;
        }

        String raw = parodyLines.get();
        if (raw == null || raw.trim().isEmpty()) return list;
        String[] parts = raw.split(",");
        for (int i = 0; i < parts.length; i++) {
            String item = parts[i].trim();
            if (item.isEmpty()) continue;
            int sp = item.indexOf(' ');
            if (sp > 0 && sp < item.length() - 1) {
                list.add(new HudEntry(item.substring(0, sp), item.substring(sp + 1).trim()));
            } else {
                list.add(new HudEntry(item, ""));
            }
        }
        return list;
    }

    private static String extractModuleSuffix(Module m) {
        List<Setting> sets = m.getSettings();
        for (int i = 0; i < sets.size(); i++) {
            Setting s = sets.get(i);
            if (s instanceof Setting.RangeSetting) {
                Setting.RangeSetting rs = (Setting.RangeSetting) s;
                return rs.formatNum(rs.getLow()) + "-" + rs.formatNum(rs.getHigh());
            }
        }
        for (int i = 0; i < sets.size(); i++) {
            Setting s = sets.get(i);
            if (s instanceof Setting.ModeSetting) {
                return ((Setting.ModeSetting) s).getMode();
            }
        }
        for (int i = 0; i < sets.size(); i++) {
            Setting s = sets.get(i);
            if (s instanceof Setting.NumberSetting) {
                return ((Setting.NumberSetting) s).formatValue();
            }
        }
        return "";
    }
}
