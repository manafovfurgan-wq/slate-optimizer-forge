package com.slate.mixin;

import com.slate.core.Module;
import com.slate.core.SlateClient;
import com.slate.module.animations.HeadPositionFixModule;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityPlayer.class)
public class MixinEntityPlayer {
    @Inject(method = "getEyeHeight", at = @At("RETURN"), cancellable = true)
    private void slate$smoothEyeHeight(CallbackInfoReturnable<Float> cir) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || (Object) this != mc.thePlayer) return;

        Module m = SlateClient.get().getModuleById("head_pos_fix");
        if (m instanceof HeadPositionFixModule && m.isEnabled()) {
            cir.setReturnValue(((HeadPositionFixModule) m).computeSmoothEyeHeight(cir.getReturnValue()));
        }
    }
}
