package com.slate.module.esp;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.ui.SlateRender3D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;

import java.util.HashMap;
import java.util.Map;

public class HitboxesModule extends Module {
    public final Setting.BoolSetting wireframeOn = register(new Setting.BoolSetting("wire_on", "3D Wireframe ON", "Master switch for 3D bounding box.", true));
    public final Setting.ColorSetting hitboxColor = register(new Setting.ColorSetting("hb_col", "Hitbox Color", "3D wireframe color.", 0xFFFFFF, 85, false));
    public final Setting.NumberSetting hitboxWidth = register(new Setting.NumberSetting("hb_w", "Hitbox Width", "3D line width.", 1.0D, 6.0D, 1.8D, 0.2D, "px"));
    public final Setting.BoolSetting throughBlocks = register(new Setting.BoolSetting("hb_walls", "Through Blocks", "Show 3D hitboxes through walls.", false));
    public final Setting.BoolSetting throughEntities = register(new Setting.BoolSetting("hb_ents", "Through Entities", "Show 3D hitboxes when blocked by another entity.", true));
    public final Setting.NumberSetting hitboxRange = register(new Setting.NumberSetting("hb_r", "Hitbox Range", "Distance cutoff.", 2.0D, 128.0D, 48.0D, 2.0D, "m"));
    public final Setting.BoolSetting eyeLine = register(new Setting.BoolSetting("eye", "Eye-Level Line", "Thin red ring at entity eye height.", true));

    public final Setting.BoolSetting squareOn = register(new Setting.BoolSetting("sq_on", "Sweeping Square ON", "Oscillating horizontal square.", true));
    public final Setting.ColorSetting squareColor = register(new Setting.ColorSetting("sq_col", "Square Color", "Sweeping square color.", 0x5ED695, 90, true));
    public final Setting.NumberSetting squareWidth = register(new Setting.NumberSetting("sq_w", "Square Width", "Line width.", 1.0D, 6.0D, 2.4D, 0.2D, "px"));
    public final Setting.NumberSetting squareSpeed = register(new Setting.NumberSetting("sq_spd", "Square Speed", "Oscillation speed.", 0.25D, 3.0D, 1.15D, 0.05D, "x"));
    public final Setting.NumberSetting squareRange = register(new Setting.NumberSetting("sq_r", "Square Range", "Distance cutoff.", 2.0D, 128.0D, 32.0D, 2.0D, "m"));

    public final Setting.BoolSetting distanceFade = register(new Setting.BoolSetting("fade_on", "Distance Fade", "Smoothly fades opacity at longer distances.", true));
    public final Setting.RangeSetting fadeRange = register(new Setting.RangeSetting("fade_r", "Fade Distance", "Full opacity up to Min, fades out by Max.", 2.0D, 128.0D, 18.0D, 48.0D, 2.0D, "m"));

    public final Setting.BoolSetting easeIn = register(new Setting.BoolSetting("ease", "Proximity Ease-In", "Smooth scale/fade when entering range.", true));
    public final Setting.NumberSetting easeMs = register(new Setting.NumberSetting("ease_ms", "Ease Duration", "Ease-in duration in ms.", 80.0D, 1000.0D, 280.0D, 20.0D, "ms"));
    public final Setting.BoolSetting preview = addPreviewSetting("Shows 3D Hitbox & Sweeping Square on yourself in F5.");

    private final Map<Integer, Long> entryTimes = new HashMap<Integer, Long>();

    public HitboxesModule() {
        super("hitboxes", "Hitboxes", Category.ESP,
                "Draws crisp 3D player wireframes, eye-height rings, and an animated vertical Sweeping Square with occlusion checks and Distance Fade.");
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        if ((!isEnabled() && !preview.get()) || mc == null || mc.thePlayer == null || mc.theWorld == null) return;
        long now = System.currentTimeMillis();
        double phase = (now / 1000.0D) * squareSpeed.get() * Math.PI;
        double sweep01 = 0.5D + 0.5D * Math.sin(phase);

        for (EntityPlayer p : mc.theWorld.playerEntities) {
            if (p == null || p.isDead) continue;
            boolean isSelf = (p == mc.thePlayer);
            if (isSelf && (!preview.get() || mc.gameSettings.thirdPersonView == 0)) continue;
            if (!isSelf && !isEnabled()) continue;
            if (!isSelf && !SlateRender3D.canSeeEntity(mc, p, throughBlocks.get(), throughEntities.get())) continue;

            double dist = mc.thePlayer.getDistanceToEntity(p);
            float fade = isSelf ? 1.0F : SlateRender3D.computeFadeAlpha(dist, distanceFade.get(), fadeRange.getLow(), fadeRange.getHigh());
            if (fade <= 0.02F) continue;

            AxisAlignedBB bb = SlateRender3D.getInterpolatedBB(mc, p, partialTicks);

            if (wireframeOn.get() && (isSelf || dist <= hitboxRange.get())) {
                SlateRender3D.begin3D(throughBlocks.get(), hitboxWidth.getFloat());
                int hbCol = SlateTheme.withAlpha(hitboxColor.resolveRgb(0.0F), (hitboxColor.getOpacity() / 100.0F) * fade);
                SlateRender3D.drawBoxOutline(bb, hbCol);
                if (eyeLine.get()) {
                    double ey = bb.minY + p.getEyeHeight();
                    SlateRender3D.drawHorizontalSquare(bb.minX, bb.maxX, ey, bb.minZ, bb.maxZ, SlateTheme.withAlpha(0xEF4444, 0.85F * fade));
                }
                SlateRender3D.end3D(throughBlocks.get());
            }

            if (squareOn.get() && (isSelf || dist <= squareRange.get())) {
                Long start = entryTimes.get(p.getEntityId());
                if (start == null) {
                    start = Long.valueOf(now);
                    entryTimes.put(p.getEntityId(), start);
                }
                float k = easeIn.get() ? Math.min(1.0F, (now - start.longValue()) / Math.max(1.0F, easeMs.getFloat())) : 1.0F;
                double sqY = bb.minY + (bb.maxY - bb.minY) * sweep01;
                double cx = (bb.minX + bb.maxX) * 0.5D;
                double cz = (bb.minZ + bb.maxZ) * 0.5D;
                double hx = (bb.maxX - bb.minX) * 0.52D * (0.4D + 0.6D * k);
                double hz = (bb.maxZ - bb.minZ) * 0.52D * (0.4D + 0.6D * k);

                SlateRender3D.begin3D(throughBlocks.get(), squareWidth.getFloat());
                int sqCol = SlateTheme.withAlpha(squareColor.resolveRgb(0.1F), (squareColor.getOpacity() / 100.0F) * k * fade);
                SlateRender3D.drawHorizontalSquare(cx - hx, cx + hx, sqY, cz - hz, cz + hz, sqCol);
                SlateRender3D.end3D(throughBlocks.get());
            } else {
                entryTimes.remove(p.getEntityId());
            }
        }
    }
}
