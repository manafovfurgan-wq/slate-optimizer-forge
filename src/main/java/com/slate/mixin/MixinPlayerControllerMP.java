package com.slate.mixin;

import com.slate.core.Module;
import com.slate.core.SlateClient;
import com.slate.module.utility.ReachModule;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerControllerMP.class)
public class MixinPlayerControllerMP {
    @Inject(method = "getBlockReachDistance", at = @At("HEAD"), cancellable = true)
    private void slate$overrideReach(CallbackInfoReturnable<Float> cir) {
        Module m = SlateClient.get().getModuleById("reach");
        if (m instanceof ReachModule && m.isEnabled()) {
            cir.setReturnValue(((ReachModule) m).getReachFloat());
        }
    }
}
