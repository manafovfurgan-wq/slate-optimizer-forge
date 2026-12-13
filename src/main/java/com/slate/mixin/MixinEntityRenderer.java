package com.slate.mixin;

import com.slate.core.Module;
import com.slate.core.SlateClient;
import com.slate.module.utility.ReachModule;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer implements ISlateEntityRenderer {
    @Shadow protected abstract void loadShader(ResourceLocation resourceLocationIn);

    @Override
    public void slate$loadShader(ResourceLocation location) {
        this.loadShader(location);
    }

    /**
     * Forces vanilla's "extended reach" branch inside getMouseOver while entity reach is active.
     * That branch uses its own fixed entity distance (replaced below), independent of block reach,
     * so entity reach works the same in every game mode without touching block reach.
     */
    @Redirect(method = "getMouseOver",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/PlayerControllerMP;extendedReach()Z"))
    private boolean slate$forceExtendedReach(PlayerControllerMP controller) {
        if (slate$entityReachActive()) return true;
        return controller.extendedReach();
    }

    /**
     * The extended-reach branch hardcodes 6.0 as the entity distance. Replace it with the slider value.
     */
    @ModifyConstant(method = "getMouseOver", constant = @Constant(doubleValue = 6.0D))
    private double slate$entityReachDistance(double original) {
        if (slate$entityReachActive()) {
            Module m = SlateClient.get().getModuleById("reach");
            return ((ReachModule) m).getReach();
        }
        return original;
    }

    private static boolean slate$entityReachActive() {
        Module m = SlateClient.get().getModuleById("reach");
        return m instanceof ReachModule && m.isEnabled() && ((ReachModule) m).shouldAffectEntities();
    }
}
