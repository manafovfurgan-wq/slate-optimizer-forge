package com.slate.mixin;

import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(EntityLivingBase.class)
public class MixinEntityLivingBase implements ISlateLivingBase {
    @Shadow private int jumpTicks;

    @Override public int slate$getJumpTicks() { return this.jumpTicks; }
    @Override public void slate$setJumpTicks(int value) { this.jumpTicks = value; }
}
