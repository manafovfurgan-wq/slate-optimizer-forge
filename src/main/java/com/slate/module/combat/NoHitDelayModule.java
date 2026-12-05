package com.slate.module.combat;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import com.slate.mixin.ISlateMinecraft;
import net.minecraft.client.Minecraft;

public class NoHitDelayModule extends Module {
    public final Setting.NumberSetting hitDelayCap = register(new Setting.NumberSetting("cap", "Hit Delay Cap", "Max post-miss attack cooldown in ticks (0t = removed).", 0.0D, 10.0D, 0.0D, 1.0D, "t"));
    public final Setting.BoolSetting weaponsOnly = register(new Setting.BoolSetting("weapons", "Weapons Only", "Only apply when holding a weapon.", false));

    public NoHitDelayModule() {
        super("no_hit_delay", "NoHitDelay", Category.COMBAT,
                "Directly caps Minecraft 1.8.9's leftClickCounter via Mixin (0t removes the 10-tick post-miss attack penalty for 1.7-style instant recovery).");
    }

    @Override
    public void onClientTick(Minecraft mc) {
        if (mc == null || mc.thePlayer == null || !(mc instanceof ISlateMinecraft)) return;
        if (weaponsOnly.get() && !SlateCombatUtil.isHoldingWeapon(mc.thePlayer)) return;
        ISlateMinecraft access = (ISlateMinecraft) mc;
        int cap = hitDelayCap.getInt();
        if (access.slate$getLeftClickCounter() > cap) {
            access.slate$setLeftClickCounter(cap);
        }
    }
}
