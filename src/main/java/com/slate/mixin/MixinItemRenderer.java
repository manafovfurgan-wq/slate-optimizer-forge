package com.slate.mixin;

import com.slate.core.Module;
import com.slate.core.SlateClient;
import com.slate.module.visuals.NoFireOverlayModule;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public class MixinItemRenderer {
    @Unique
    private boolean slate$pushedFireMatrix = false;

    @Inject(method = "renderFireInFirstPerson", at = @At("HEAD"), cancellable = true)
    private void slate$onRenderFireHead(float partialTicks, CallbackInfo ci) {
        slate$pushedFireMatrix = false;
        Module m = SlateClient.get().getModuleById("no_fire_overlay");
        if (!(m instanceof NoFireOverlayModule) || !m.isEnabled()) return;

        NoFireOverlayModule mod = (NoFireOverlayModule) m;
        if (mod.hideCompletely.get()) {
            ci.cancel();
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, -mod.lowerOffset.getFloat(), 0.0F);
        slate$pushedFireMatrix = true;
    }

    @Inject(method = "renderFireInFirstPerson", at = @At("RETURN"))
    private void slate$onRenderFireReturn(float partialTicks, CallbackInfo ci) {
        if (slate$pushedFireMatrix) {
            GlStateManager.popMatrix();
            slate$pushedFireMatrix = false;
        }
    }
}
