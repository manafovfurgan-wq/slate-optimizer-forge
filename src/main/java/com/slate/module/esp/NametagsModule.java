package com.slate.module.esp;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.ui.SlateFontRenderer;
import com.slate.ui.SlateRender2D;
import com.slate.ui.SlateRender3D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;

import java.util.ArrayList;
import java.util.List;

public class NametagsModule extends Module {
    public final Setting.BoolSetting hideVanilla = register(new Setting.BoolSetting("hide_van", "Hide Vanilla Names", "Cancels vanilla nametag rendering.", true));
    public final Setting.BoolSetting throughWalls = register(new Setting.BoolSetting("walls", "Through Blocks/Entities", "Always renders tags visibly through walls.", true));
    public final Setting.BoolSetting showHealth = register(new Setting.BoolSetting("hp", "Show Health", "Exact HP readout next to name.", true));
    public final Setting.BoolSetting showDistance = register(new Setting.BoolSetting("dist", "Show Distance", "Distance in meters beside tag.", true));
    public final Setting.BoolSetting showSneaking = register(new Setting.BoolSetting("sneak", "Show Sneaking Players", "Keeps crouched players' tags bright.", true));
    public final Setting.BoolSetting tntFuse = register(new Setting.BoolSetting("tnt", "TNT Fuse Countdown", "Shows live countdown on primed TNT.", true));
    public final Setting.NumberSetting bgOpacity = register(new Setting.NumberSetting("bg_op", "Background Opacity", "Pill backdrop opacity.", 10.0D, 100.0D, 62.0D, 4.0D, "%"));
    public final Setting.NumberSetting renderRange = register(new Setting.NumberSetting("range", "Render Range", "Maximum distance.", 8.0D, 160.0D, 64.0D, 4.0D, "m"));
    public final Setting.BoolSetting ignoreInvis = register(new Setting.BoolSetting("invis", "Ignore Invisibles", "Hides tags on invisible players.", true));
    public final Setting.BoolSetting preview = addPreviewSetting("Shows Nametag preview above yourself in F5.");

    private static class TagEntry {
        final float sx, sy;
        final String text;
        final int accentRgb;
        TagEntry(float sx, float sy, String text, int accentRgb) {
            this.sx = sx; this.sy = sy; this.text = text; this.accentRgb = accentRgb;
        }
    }

    private final List<TagEntry> tags = new ArrayList<TagEntry>();

    public NametagsModule() {
        super("nametags", "Nametags ESP", Category.ESP,
                "Clean pill nametags visible through blocks and entities, with exact HP, distance, sneak visibility, and primed TNT fuse countdowns.");
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        tags.clear();
        if ((!isEnabled() && !preview.get()) || mc == null || mc.thePlayer == null || mc.theWorld == null) return;
        SlateRender3D.captureMatrices();

        double maxR = renderRange.get();
        for (EntityPlayer p : mc.theWorld.playerEntities) {
            if (p == null || p.isDead) continue;
            boolean isSelf = (p == mc.thePlayer);
            if (isSelf && (!preview.get() || mc.gameSettings.thirdPersonView == 0)) continue;
            if (!isSelf && !isEnabled()) continue;
            if (!isSelf && ignoreInvis.get() && p.isInvisible()) continue;
            if (!isSelf && !showSneaking.get() && p.isSneaking()) continue;

            double dist = mc.thePlayer.getDistanceToEntity(p);
            if (!isSelf && dist > maxR) continue;
            if (!throughWalls.get() && !mc.thePlayer.canEntityBeSeen(p)) continue;

            AxisAlignedBB bb = SlateRender3D.getInterpolatedBB(mc, p, partialTicks);
            float[] pos = SlateRender3D.project2D(mc, (bb.minX + bb.maxX) * 0.5D, bb.maxY + 0.35D, (bb.minZ + bb.maxZ) * 0.5D);
            if (pos == null) continue;

            StringBuilder sb = new StringBuilder(p.getName());
            if (showHealth.get()) {
                float hp = p.getHealth() + p.getAbsorptionAmount();
                sb.append("  ").append(String.format("%.1f", hp)).append(" HP");
            }
            if (showDistance.get() && !isSelf) {
                sb.append("  ").append((int) dist).append("m");
            }
            float hpPct = Math.max(0.0F, Math.min(1.0F, p.getHealth() / Math.max(1.0F, p.getMaxHealth())));
            tags.add(new TagEntry(pos[0], pos[1], sb.toString(), SlateTheme.lerpRgb(0xEF4444, 0x5ED695, hpPct)));
        }

        if (isEnabled() && tntFuse.get()) {
            for (Entity e : mc.theWorld.loadedEntityList) {
                if (!(e instanceof EntityTNTPrimed)) continue;
                if (mc.thePlayer.getDistanceToEntity(e) > maxR) continue;
                AxisAlignedBB bb = SlateRender3D.getInterpolatedBB(mc, e, partialTicks);
                float[] pos = SlateRender3D.project2D(mc, (bb.minX + bb.maxX) * 0.5D, bb.maxY + 0.4D, (bb.minZ + bb.maxZ) * 0.5D);
                if (pos == null) continue;
                float sec = Math.max(0.0F, ((EntityTNTPrimed) e).fuse / 20.0F);
                tags.add(new TagEntry(pos[0], pos[1], String.format("TNT %.1fs", sec), 0xEF4444));
            }
        }
    }

    @Override
    public void onRender2D(Minecraft mc, int screenW, int screenH, float partialTicks) {
        if (tags.isEmpty()) return;
        SlateFontRenderer font = SlateFontRenderer.small();
        float bgA = bgOpacity.getFloat() / 100.0F;

        for (int i = 0; i < tags.size(); i++) {
            TagEntry t = tags.get(i);
            float tw = font.getStringWidth(t.text) + 10.0F;
            float th = 13.0F;
            float x = t.sx - tw * 0.5F;
            float y = t.sy - th;
            SlateRender2D.drawRoundedRect(x, y, tw, th, 4.0D, SlateTheme.withAlpha(0x101216, bgA));
            SlateRender2D.drawRoundedOutline(x, y, tw, th, 4.0D, 0.9F, SlateTheme.withAlpha(t.accentRgb, 0.55F));
            font.drawCenteredString(t.text, t.sx, font.centerY(y, th), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, 0.96F));
        }
    }
}
