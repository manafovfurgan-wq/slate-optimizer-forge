package com.slate.mixin;

import com.slate.SlateMod;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MixinMinecraft {
    @Inject(method = "startGame", at = @At("TAIL"))
    private void slate$onStartGame(CallbackInfo ci) {
        SlateMod.mixinVerified = true;
        System.out.println("[SlateOptimizer] Mixin hook verified on Minecraft.startGame!");
    }
}
