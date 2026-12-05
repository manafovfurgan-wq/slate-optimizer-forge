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
    public final Setting.BoolSetting throughWalls = register(new Setting.BoolSetting("walls", "Through Walls", "Show mobs through blocks.", false));
    public final Setting.NumberSetting range = register(new Setting.NumberSetting("range", "Render Range", "Max render distance.", 4.0D, 128.0D, 48.0D, 4.0D, "m"));

    public MobEspModule() {
        super("mob_esp", "Mob ESP", Category.ESP,
                "Highlights hostile mobs (including Bedwars Dream Defender Iron Golems and Bed Bug Silverfish) and optional passive mobs.");
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        if (!isEnabled() || mc == null || mc.thePlayer == null || mc.theWorld == null) return;
        double maxR = range.get();

        SlateRender3D.begin3D(throughWalls.get(), 1.8F);
        for (Entity e : mc.theWorld.loadedEntityList) {
            if (!(e instanceof EntityLivingBase) || e.isDead) continue;
            if (mc.thePlayer.getDistanceToEntity(e) > maxR) continue;

            boolean isHostile = (e instanceof EntityMob) || (e instanceof EntityGolem);
            boolean isPassive = (e instanceof EntityAnimal) || (e instanceof EntityVillager);
            if (isHostile && hostiles.get()) {
                AxisAlignedBB bb = SlateRender3D.getInterpolatedBB(mc, e, partialTicks);
                SlateRender3D.drawBoxOutline(bb, hostileColor.resolveArgb(0.0F));
            } else if (isPassive && passives.get()) {
                AxisAlignedBB bb = SlateRender3D.getInterpolatedBB(mc, e, partialTicks);
                SlateRender3D.drawBoxOutline(bb, passiveColor.resolveArgb(0.0F));
            }
        }
        SlateRender3D.end3D(throughWalls.get());
    }
}
