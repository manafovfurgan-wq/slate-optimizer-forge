package com.slate.mixin;

import com.slate.core.Module;
import com.slate.core.SlateClient;
import com.slate.module.visuals.CustomHitColorModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.FloatBuffer;

@Mixin(RendererLivingEntity.class)
public abstract class MixinRendererLivingEntity {
    @Shadow protected FloatBuffer brightnessBuffer;

    @Inject(
            method = "setBrightness",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/GlStateManager;glTexEnv(IILjava/nio/FloatBuffer;)V",
                    shift = At.Shift.BEFORE
            )
    )
    private void slate$customHitColor(EntityLivingBase entity, float partialTicks, boolean combineTextures, CallbackInfoReturnable<Boolean> cir) {
        if (entity == null || (entity.hurtTime <= 0 && entity.deathTime <= 0)) return;
        Module m = SlateClient.get().getModuleById("custom_hit_color");
        if (!(m instanceof CustomHitColorModule) || !m.isEnabled()) return;

        CustomHitColorModule mod = (CustomHitColorModule) m;
        if (!mod.includeSelf.get() && entity == Minecraft.getMinecraft().thePlayer) return;

        int rgb = mod.hitColor.resolveRgb(0.0F);
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        float a = mod.hitColor.getOpacity() / 100.0F;

        this.brightnessBuffer.put(0, r);
        this.brightnessBuffer.put(1, g);
        this.brightnessBuffer.put(2, b);
        this.brightnessBuffer.put(3, a);
    }
}
