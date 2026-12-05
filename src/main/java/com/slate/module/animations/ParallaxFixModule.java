package com.slate.module.animations;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import net.minecraft.client.Minecraft;

public class ParallaxFixModule extends Module {
    public final Setting.NumberSetting swayStrength = register(new Setting.NumberSetting(
            "sway", "Hand Sway",
            "0% = zero first-person hand lag (snappy lock to crosshair), 100% = vanilla 1.8.9 sway.",
            0.0D, 100.0D, 0.0D, 5.0D, "%"
    ).hint("0% removes the rubber-band weapon lag during fast flicks.", "1.7 Head Position Fix"));

    public ParallaxFixModule() {
        super("parallax_fix", "Parallax Fix", Category.ANIMATIONS,
                "Eliminates or reduces 1.8.9's first-person hand/weapon rotation lag (renderArmYaw/Pitch drift) so your held item stays crisply aligned with camera turns.");
    }

    @Override
    public void onClientTick(Minecraft mc) {
        if (mc == null || mc.thePlayer == null) return;
        float keep = swayStrength.getFloat() / 100.0F;
        float yaw = mc.thePlayer.rotationYaw;
        float pitch = mc.thePlayer.rotationPitch;

        mc.thePlayer.renderArmYaw = yaw + (mc.thePlayer.renderArmYaw - yaw) * keep;
        mc.thePlayer.prevRenderArmYaw = yaw + (mc.thePlayer.prevRenderArmYaw - yaw) * keep;
        mc.thePlayer.renderArmPitch = pitch + (mc.thePlayer.renderArmPitch - pitch) * keep;
        mc.thePlayer.prevRenderArmPitch = pitch + (mc.thePlayer.prevRenderArmPitch - pitch) * keep;
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        if (!isEnabled() || mc == null || mc.thePlayer == null) return;
        if (swayStrength.getInt() <= 1) {
            mc.thePlayer.renderArmYaw = mc.thePlayer.rotationYaw;
            mc.thePlayer.prevRenderArmYaw = mc.thePlayer.prevRotationYaw;
            mc.thePlayer.renderArmPitch = mc.thePlayer.rotationPitch;
            mc.thePlayer.prevRenderArmPitch = mc.thePlayer.prevRotationPitch;
        }
    }
}
