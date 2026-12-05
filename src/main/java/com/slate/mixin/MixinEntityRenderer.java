package com.slate.mixin;

import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer implements ISlateEntityRenderer {
    @Shadow protected abstract void loadShader(ResourceLocation resourceLocationIn);

    @Override
    public void slate$loadShader(ResourceLocation location) {
        this.loadShader(location);
    }
}
