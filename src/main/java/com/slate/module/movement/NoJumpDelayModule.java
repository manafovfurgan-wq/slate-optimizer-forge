package com.slate.module.movement;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.mixin.ISlateLivingBase;
import net.minecraft.client.Minecraft;

public class NoJumpDelayModule extends Module {
    public final Setting.NumberSetting cap = register(new Setting.NumberSetting("cap", "Jump Cooldown Cap", "Caps jumpTicks in ticks (0t = instant continuous jumping).", 0.0D, 10.0D, 0.0D, 1.0D, "t"));
    public final Setting.BoolSetting pauseInWater = register(new Setting.BoolSetting("water", "Pause in Water", "Preserves normal vanilla swimming rhythm while submerged.", true));

    public NoJumpDelayModule() {
        super("no_jump_delay", "NoJumpDelay", Category.MOVEMENT,
                "Directly caps EntityLivingBase.jumpTicks via Mixin so holding Space triggers instant continuous sprint-jumping.");
    }

    @Override
    public void onClientTick(Minecraft mc) {
        if (mc == null || mc.thePlayer == null || !(mc.thePlayer instanceof ISlateLivingBase)) return;
        if (pauseInWater.get() && (mc.thePlayer.isInWater() || mc.thePlayer.isInLava())) return;
        ISlateLivingBase living = (ISlateLivingBase) mc.thePlayer;
        int limit = cap.getInt();
        if (living.slate$getJumpTicks() > limit) {
            living.slate$setJumpTicks(limit);
        }
    }
}
