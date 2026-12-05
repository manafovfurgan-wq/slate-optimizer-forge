package com.slate.module.esp;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import com.slate.ui.SlateRender2D;
import com.slate.ui.SlateRender3D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;

import java.util.ArrayList;
import java.util.List;

public class Esp2DModule extends Module {
    public final Setting.ModeSetting boxStyle = register(new Setting.ModeSetting("style", "Box Style", "Full 2D square or minimal corner brackets.", 0, "Flat Square", "Corner Brackets"));
    public final Setting.ColorSetting boxColor = register(new Setting.ColorSetting("color", "Box Color", "Main 2D box color.", 0x5ED695, 95, false));
    public final Setting.BoolSetting useTeamColor = register(new Setting.BoolSetting("team_col", "Use Team Color", "Colors box by player team.", false));
    public final Setting.NumberSetting thickness = register(new Setting.NumberSetting("thick", "Line Thickness", "Stroke width in px.", 1.0D, 4.0D, 1.5D, 0.5D, "px"));
    public final Setting.BoolSetting darkOutline = register(new Setting.BoolSetting("outline", "Dark Outline", "Crisp 1px dark backing border.", true));
    public final Setting.BoolSetting boxFill = register(new Setting.BoolSetting("fill", "Box Fill", "Optional translucent inner tint.", false));
    public final Setting.NumberSetting fillOpacity = register(new Setting.NumberSetting("fill_op", "Fill Opacity", "Inner fill transparency.", 5.0D, 80.0D, 18.0D, 5.0D, "%"));
    public final Setting.BoolSetting healthBar = register(new Setting.BoolSetting("hp_bar", "2D Health Bar", "Vertical green-to-red health bar beside box.", true));

    public final Setting.BoolSetting throughBlocks = register(new Setting.BoolSetting("thru_blocks", "Through Blocks", "Show 2D boxes through walls and blocks.", true));
    public final Setting.BoolSetting throughEntities = register(new Setting.BoolSetting("thru_ents", "Through Entities", "Show 2D boxes even when another player/mob is in front.", true));
    public final Setting.BoolSetting showInvisibles = register(new Setting.BoolSetting("show_invis", "Show Invisibles", "Include invisible players in 2D ESP.", false));
    public final Setting.BoolSetting hideBots = register(new Setting.BoolSetting("hide_bots", "Hide Bots", "Skip server NPCs and lobby bots via TargetFilter.", true));

    public final Setting.NumberSetting minRange = register(new Setting.NumberSetting("min_r", "Min Range", "Minimum distance.", 0.0D, 24.0D, 0.0D, 1.0D, "m"));
    public final Setting.NumberSetting maxRange = register(new Setting.NumberSetting("max_r", "Max Range", "Maximum distance (lowerable down to 2m).", 2.0D, 160.0D, 72.0D, 2.0D, "m"));

    public final Setting.BoolSetting distanceFade = register(new Setting.BoolSetting("fade_on", "Distance Fade", "Smoothly lowers opacity as players get farther away.", true));
    public final Setting.RangeSetting fadeRange = register(new Setting.RangeSetting("fade_r", "Fade Distance", "Full opacity up to Min, fades out completely by Max.", 2.0D, 160.0D, 24.0D, 72.0D, 2.0D, "m"));

    public final Setting.BoolSetting ignoreTeammates = register(new Setting.BoolSetting("ignore_teams", "Ignore Teammates", "Enemy-only filter.", false));
    public final Setting.BoolSetting preview = addPreviewSetting("Draws a 2D ESP preview on yourself in F5.");

    private static class BoxEntry {
        final float x1, y1, x2, y2, hpPct, fadeAlpha;
        final int rgb;
        BoxEntry(float x1, float y1, float x2, float y2, float hpPct, int rgb, float fadeAlpha) {
            this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2;
            this.hpPct = hpPct; this.rgb = rgb; this.fadeAlpha = fadeAlpha;
        }
    }

    private final List<BoxEntry> cachedBoxes = new ArrayList<BoxEntry>();

    public Esp2DModule() {
        super("esp_2d", "2D Flat ESP", Category.ESP,
                "Projects player 3D bounding boxes cleanly into 2D screen space with Flat Square or Corner Brackets, vertical health bars, occlusion checks, and smooth Distance Fade.");
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        cachedBoxes.clear();
        if ((!isEnabled() && !preview.get()) || mc == null || mc.thePlayer == null || mc.theWorld == null) return;
        SlateRender3D.captureMatrices();

        double minR = minRange.get();
        double maxR = maxRange.get();
        int baseRgb = boxColor.resolveRgb(0.0F);

        for (EntityPlayer p : mc.theWorld.playerEntities) {
            if (p == null || p.isDead) continue;
            boolean isSelf = (p == mc.thePlayer);
            if (isSelf && (!preview.get() || mc.gameSettings.thirdPersonView == 0)) continue;
            if (!isSelf && !isEnabled()) continue;
            if (!isSelf && hideBots.get() && SlateCombatUtil.isBot(mc, p)) continue;
            if (!isSelf && !showInvisibles.get() && p.isInvisible()) continue;
            if (!isSelf && ignoreTeammates.get() && SlateCombatUtil.isTeammate(mc.thePlayer, p)) continue;

            double dist = mc.thePlayer.getDistanceToEntity(p);
            if (!isSelf && (dist < minR || dist > maxR)) continue;
            if (!isSelf && !SlateRender3D.canSeeEntity(mc, p, throughBlocks.get(), throughEntities.get())) continue;

            float fade = isSelf ? 1.0F : SlateRender3D.computeFadeAlpha(dist, distanceFade.get(), fadeRange.getLow(), fadeRange.getHigh());
            if (fade <= 0.02F) continue;

            AxisAlignedBB bb = SlateRender3D.getInterpolatedBB(mc, p, partialTicks);
            float[] rect = SlateRender3D.projectBox2D(mc, bb);
            if (rect == null) continue;

            float hpPct = Math.max(0.0F, Math.min(1.0F, p.getHealth() / Math.max(1.0F, p.getMaxHealth())));
            int rgb = (useTeamColor.get() && !isSelf && SlateCombatUtil.isTeammate(mc.thePlayer, p)) ? 0x38BDF8 : baseRgb;
            cachedBoxes.add(new BoxEntry(rect[0], rect[1], rect[2], rect[3], hpPct, rgb, fade));
        }
    }

    @Override
    public void onRender2D(Minecraft mc, int screenW, int screenH, float partialTicks) {
        if (cachedBoxes.isEmpty()) return;
        float baseA = boxColor.getOpacity() / 100.0F;
        double t = thickness.get();

        for (int i = 0; i < cachedBoxes.size(); i++) {
            BoxEntry b = cachedBoxes.get(i);
            double w = b.x2 - b.x1;
            double h = b.y2 - b.y1;
            if (w < 2.0D || h < 2.0D) continue;

            float a = baseA * b.fadeAlpha;
            if (boxFill.get()) {
                SlateRender2D.drawRect(b.x1, b.y1, w, h, SlateTheme.withAlpha(b.rgb, (fillOpacity.getFloat() / 100.0F) * b.fadeAlpha));
            }

            int col = SlateTheme.withAlpha(b.rgb, a);
            int dark = SlateTheme.withAlpha(0x050608, 0.85F * a);

            if (boxStyle.getIndex() == 0) {
                if (darkOutline.get()) drawRectFrame(b.x1 - 1, b.y1 - 1, w + 2, h + 2, t + 1.2D, dark);
                drawRectFrame(b.x1, b.y1, w, h, t, col);
            } else {
                double len = Math.max(4.0D, Math.min(w, h) * 0.25D);
                drawCorners(b.x1, b.y1, b.x2, b.y2, len, t, col);
            }

            if (healthBar.get()) {
                double bx = b.x1 - 4.5D;
                SlateRender2D.drawRect(bx - 0.5D, b.y1 - 0.5D, 3.0D, h + 1.0D, dark);
                double fillH = h * b.hpPct;
                int hpCol = SlateTheme.lerpRgb(0xEF4444, 0x5ED695, b.hpPct);
                SlateRender2D.drawRect(bx, b.y2 - fillH, 2.0D, fillH, SlateTheme.withAlpha(hpCol, a));
            }
        }
    }

    private static void drawRectFrame(double x, double y, double w, double h, double t, int col) {
        SlateRender2D.drawRect(x, y, w, t, col);
        SlateRender2D.drawRect(x, y + h - t, w, t, col);
        SlateRender2D.drawRect(x, y, t, h, col);
        SlateRender2D.drawRect(x + w - t, y, t, h, col);
    }

    private static void drawCorners(double x1, double y1, double x2, double y2, double l, double t, int col) {
        SlateRender2D.drawRect(x1, y1, l, t, col); SlateRender2D.drawRect(x1, y1, t, l, col);
        SlateRender2D.drawRect(x2 - l, y1, l, t, col); SlateRender2D.drawRect(x2 - t, y1, t, l, col);
        SlateRender2D.drawRect(x1, y2 - t, l, t, col); SlateRender2D.drawRect(x1, y2 - l, t, l, col);
        SlateRender2D.drawRect(x2 - l, y2 - t, l, t, col); SlateRender2D.drawRect(x2 - t, y2 - l, t, l, col);
    }
}
