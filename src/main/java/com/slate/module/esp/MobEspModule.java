package com.slate.module.esp;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.ui.SlateRender3D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.util.AxisAlignedBB;

public class MobEspModule extends Module {
    public final Setting.BoolSetting hostiles = register(new Setting.BoolSetting("hostile", "Hostile Mobs", "Highlights Silverfish, Iron Golems, Zombies, etc.", true));
    public final Setting.BoolSetting passives = register(new Setting.BoolSetting("passive", "Passive Mobs", "Highlights animals and villagers.", false));
    public final Setting.ColorSetting hostileColor = register(new Setting.ColorSetting("h_col", "Hostile Color", "Color for hostile mobs & Bedwars golems.", 0xEF4444, 90, false));
    public final Setting.ColorSetting passiveColor = register(new Setting.ColorSetting("p_col", "Passive Color", "Color for passive mobs.", 0x5ED695, 85, false));
    public final Setting.BoolSetting throughBlocks = register(new Setting.BoolSetting("walls", "Through Blocks", "Show mobs through walls/blocks.", false));
    public final Setting.BoolSetting throughEntities = register(new Setting.BoolSetting("ents", "Through Entities", "Show mobs behind other entities.", true));
    public final Setting.NumberSetting range = register(new Setting.NumberSetting("range", "Render Range", "Max render distance.", 4.0D, 128.0D, 48.0D, 4.0D, "m"));
    public final Setting.BoolSetting distanceFade = register(new Setting.BoolSetting("fade_on", "Distance Fade", "Smoothly fades opacity at longer distances.", true));
    public final Setting.RangeSetting fadeRange = register(new Setting.RangeSetting("fade_r", "Fade Distance", "Full opacity up to Min, fades out by Max.", 4.0D, 128.0D, 20.0D, 48.0D, 4.0D, "m"));

    public MobEspModule() {
        super("mob_esp", "Mob ESP", Category.ESP,
                "Highlights hostile mobs (including Bedwars Dream Defender Iron Golems and Bed Bug Silverfish) and optional passive mobs with occlusion and Distance Fade.");
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        if (!isEnabled() || mc == null || mc.thePlayer == null || mc.theWorld == null) return;
        double maxR = range.get();

        SlateRender3D.begin3D(throughBlocks.get(), 1.8F);
        for (Entity e : mc.theWorld.loadedEntityList) {
            if (!(e instanceof EntityLivingBase) || e.isDead) continue;
            double dist = mc.thePlayer.getDistanceToEntity(e);
            if (dist > maxR) continue;
            if (!SlateRender3D.canSeeEntity(mc, e, throughBlocks.get(), throughEntities.get())) continue;

            float fade = SlateRender3D.computeFadeAlpha(dist, distanceFade.get(), fadeRange.getLow(), fadeRange.getHigh());
            if (fade <= 0.02F) continue;

            boolean isHostile = (e instanceof EntityMob) || (e instanceof EntityGolem);
            boolean isPassive = (e instanceof EntityAnimal) || (e instanceof EntityVillager);
            if (isHostile && hostiles.get()) {
                AxisAlignedBB bb = SlateRender3D.getInterpolatedBB(mc, e, partialTicks);
                SlateRender3D.drawBoxOutline(bb, SlateTheme.withAlpha(hostileColor.resolveRgb(0.0F), (hostileColor.getOpacity() / 100.0F) * fade));
            } else if (isPassive && passives.get()) {
                AxisAlignedBB bb = SlateRender3D.getInterpolatedBB(mc, e, partialTicks);
                SlateRender3D.drawBoxOutline(bb, SlateTheme.withAlpha(passiveColor.resolveRgb(0.0F), (passiveColor.getOpacity() / 100.0F) * fade));
            }
        }
        SlateRender3D.end3D(throughBlocks.get());
    }
}
