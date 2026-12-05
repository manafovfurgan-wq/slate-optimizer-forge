package com.slate.mixin;

import com.slate.SlateMod;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MixinMinecraft implements ISlateMinecraft {
    @Shadow private int leftClickCounter;
    @Shadow private int rightClickDelayTimer;

    @Shadow protected abstract void clickMouse();
    @Shadow protected abstract void rightClickMouse();

    @Inject(method = "startGame", at = @At("TAIL"))
    private void slate$onStartGame(CallbackInfo ci) {
        SlateMod.mixinVerified = true;
        System.out.println("[SlateOptimizer] Mixin hooks verified on 1.8.9 Forge!");
    }

    @Override public int slate$getLeftClickCounter() { return this.leftClickCounter; }
    @Override public void slate$setLeftClickCounter(int value) { this.leftClickCounter = value; }
    @Override public int slate$getRightClickDelayTimer() { return this.rightClickDelayTimer; }
    @Override public void slate$setRightClickDelayTimer(int value) { this.rightClickDelayTimer = value; }
    @Override public void slate$clickMouse() { this.clickMouse(); }
    @Override public void slate$rightClickMouse() { this.rightClickMouse(); }
}
