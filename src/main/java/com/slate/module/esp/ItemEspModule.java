package com.slate.module.esp;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import com.slate.ui.SlateFontRenderer;
import com.slate.ui.SlateRender2D;
import com.slate.ui.SlateRender3D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;

import java.util.ArrayList;
import java.util.List;

public class ItemEspModule extends Module {
    public final Setting.ModeSetting style = register(new Setting.ModeSetting("style", "Render Style", "3D Box or Text Label Only.", 0, "3D Box", "Text Only"));
    public final Setting.NumberSetting scale = register(new Setting.NumberSetting("scale", "Scale", "Text label scale multiplier.", 0.6D, 1.8D, 1.0D, 0.1D, "x"));
    public final Setting.BoolSetting showNames = register(new Setting.BoolSetting("names", "Show Names & Count", "Displays e.g. Diamond x4.", true));
    public final Setting.BoolSetting whitelistOnly = register(new Setting.BoolSetting("wl_only", "Whitelist Only", "Only render dropped items listed in Allowed Items.", false));
    public final Setting.ItemListSetting allowedItems = register(new Setting.ItemListSetting("allowed", "Allowed Items", "Item names or numeric IDs (e.g. emerald, diamond, 144).", "emerald", "diamond", "gold", "iron"));
    public final Setting.BoolSetting highlightValuables = register(new Setting.BoolSetting("valuables", "Highlight Valuables", "Auto-colors Diamond, Emerald, Gold, Iron.", true));
    public final Setting.ColorSetting defaultColor = register(new Setting.ColorSetting("col", "Default Color", "Color for standard dropped items.", 0xFACC15, 85, false));
    public final Setting.BoolSetting throughBlocks = register(new Setting.BoolSetting("walls", "Through Blocks", "See dropped resources through walls/blocks.", true));
    public final Setting.BoolSetting throughEntities = register(new Setting.BoolSetting("ents", "Through Entities", "See dropped resources behind other players/mobs.", true));
    public final Setting.NumberSetting range = register(new Setting.NumberSetting("range", "Render Range", "Max detection distance.", 4.0D, 96.0D, 48.0D, 4.0D, "m"));
    public final Setting.BoolSetting distanceFade = register(new Setting.BoolSetting("fade_on", "Distance Fade", "Smoothly lowers opacity at longer distances.", true));
    public final Setting.RangeSetting fadeRange = register(new Setting.RangeSetting("fade_r", "Fade Distance", "Full opacity up to Min, fades out by Max.", 4.0D, 96.0D, 20.0D, 48.0D, 4.0D, "m"));

    private static class ItemTag {
        final float sx, sy, fadeAlpha;
        final String label;
        final int rgb;
        ItemTag(float sx, float sy, String label, int rgb, float fadeAlpha) {
            this.sx = sx; this.sy = sy; this.label = label; this.rgb = rgb; this.fadeAlpha = fadeAlpha;
        }
    }

    private final List<ItemTag> labels = new ArrayList<ItemTag>();

    public ItemEspModule() {
        super("item_esp", "Item ESP", Category.ESP,
                "Highlights dropped items with 3D boxes, Whitelist Only filtering (Allowed Items), proper Through Blocks / Through Entities occlusion, and Distance Fade.");
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        labels.clear();
        if (!isEnabled() || mc == null || mc.thePlayer == null || mc.theWorld == null) return;
        SlateRender3D.captureMatrices();
        double maxR = range.get();

        if (style.getIndex() == 0) SlateRender3D.begin3D(throughBlocks.get(), 1.6F);
        for (Entity e : mc.theWorld.loadedEntityList) {
            if (!(e instanceof EntityItem) || e.isDead) continue;
            double dist = mc.thePlayer.getDistanceToEntity(e);
            if (dist > maxR) continue;

            ItemStack stack = ((EntityItem) e).getEntityItem();
            if (stack == null || stack.getItem() == null) continue;
            if (whitelistOnly.get() && !SlateCombatUtil.matchesItemList(stack, allowedItems)) continue;
            if (!SlateRender3D.canSeeEntity(mc, e, throughBlocks.get(), throughEntities.get())) continue;

            float fade = SlateRender3D.computeFadeAlpha(dist, distanceFade.get(), fadeRange.getLow(), fadeRange.getHigh());
            if (fade <= 0.02F) continue;

            int rgb = pickItemRgb(stack.getItem());
            AxisAlignedBB bb = SlateRender3D.getInterpolatedBB(mc, e, partialTicks).expand(0.08D, 0.08D, 0.08D);
            if (style.getIndex() == 0) {
                SlateRender3D.drawBoxOutline(bb, SlateTheme.withAlpha(rgb, (defaultColor.getOpacity() / 100.0F) * fade));
            }
            if (showNames.get()) {
                float[] pos = SlateRender3D.project2D(mc, (bb.minX + bb.maxX) * 0.5D, bb.maxY + 0.18D, (bb.minZ + bb.maxZ) * 0.5D);
                if (pos != null) {
                    String txt = stack.getDisplayName() + (stack.stackSize > 1 ? (" x" + stack.stackSize) : "");
                    labels.add(new ItemTag(pos[0], pos[1], txt, rgb, fade));
                }
            }
        }
        if (style.getIndex() == 0) SlateRender3D.end3D(throughBlocks.get());
    }

    @Override
    public void onRender2D(Minecraft mc, int screenW, int screenH, float partialTicks) {
        if (labels.isEmpty()) return;
        SlateFontRenderer font = SlateFontRenderer.small();
        float sc = scale.getFloat();

        for (int i = 0; i < labels.size(); i++) {
            ItemTag t = labels.get(i);
            float tw = font.getStringWidth(t.label) + 8.0F;
            GlStateManager.pushMatrix();
            GlStateManager.translate(t.sx, t.sy, 0.0F);
            GlStateManager.scale(sc, sc, 1.0F);
            SlateRender2D.drawRoundedRect(-tw * 0.5F, -11.0F, tw, 11.0D, 3.0D, SlateTheme.withAlpha(0x101216, 0.68F * t.fadeAlpha));
            font.drawCenteredString(t.label, 0.0F, font.centerY(-11.0F, 11.0F), SlateTheme.withAlpha(t.rgb, 0.96F * t.fadeAlpha));
            GlStateManager.popMatrix();
        }
    }

    private int pickItemRgb(Item item) {
        if (!highlightValuables.get()) return defaultColor.resolveRgb(0.0F);
        if (item == Items.diamond) return 0x38BDF8;
        if (item == Items.emerald) return 0x5ED695;
        if (item == Items.gold_ingot) return 0xFACC15;
        if (item == Items.iron_ingot) return 0xE2E5EA;
        return defaultColor.resolveRgb(0.0F);
    }
}
