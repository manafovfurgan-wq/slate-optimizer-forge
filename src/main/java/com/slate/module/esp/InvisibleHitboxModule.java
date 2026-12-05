package com.slate.module.esp;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.ui.SlateRender3D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;

public class InvisibleHitboxModule extends Module {
    public final Setting.ColorSetting color = register(new Setting.ColorSetting("col", "Color", "Wireframe color for invisible targets.", 0xF472B6, 90, false));
    public final Setting.NumberSetting width = register(new Setting.NumberSetting("w", "Line Width", "Stroke thickness.", 1.0D, 6.0D, 2.2D, 0.2D, "px"));
    public final Setting.BoolSetting fill = register(new Setting.BoolSetting("fill", "Inner Fill", "Subtle translucent inner box.", true));
    public final Setting.NumberSetting fillOpacity = register(new Setting.NumberSetting("fill_op", "Fill Opacity", "Inner fill transparency.", 5.0D, 80.0D, 16.0D, 2.0D, "%"));
    public final Setting.BoolSetting throughWalls = register(new Setting.BoolSetting("walls", "Through Walls", "Show invisible hitboxes through walls.", false));
    public final Setting.NumberSetting range = register(new Setting.NumberSetting("range", "Render Range", "Distance cutoff.", 4.0D, 128.0D, 56.0D, 4.0D, "m"));
    public final Setting.BoolSetting playersOnly = register(new Setting.BoolSetting("players", "Players Only", "Ignores invisible armor stands/holograms.", true));

    public InvisibleHitboxModule() {
        super("invis_hitbox", "Invisible Hitbox", Category.ESP,
                "Highlights invisible players with a crisp 3D wireframe and translucent inner fill while ignoring server holograms.");
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        if (!isEnabled() || mc == null || mc.thePlayer == null || mc.theWorld == null) return;
        double maxR = range.get();

        SlateRender3D.begin3D(throughWalls.get(), width.getFloat());
        for (Entity e : mc.theWorld.loadedEntityList) {
            if (e == null || e == mc.thePlayer || e.isDead || !e.isInvisible()) continue;
            if (playersOnly.get() && !(e instanceof EntityPlayer)) continue;
            if (!playersOnly.get() && !(e instanceof EntityLivingBase)) continue;
            if (mc.thePlayer.getDistanceToEntity(e) > maxR) continue;

            AxisAlignedBB bb = SlateRender3D.getInterpolatedBB(mc, e, partialTicks);
            if (fill.get()) {
                SlateRender3D.drawBoxFilled(bb, SlateTheme.withAlpha(color.resolveRgb(0.0F), fillOpacity.getFloat() / 100.0F));
            }
            SlateRender3D.drawBoxOutline(bb, color.resolveArgb(0.0F));
        }
        SlateRender3D.end3D(throughWalls.get());
    }
}
