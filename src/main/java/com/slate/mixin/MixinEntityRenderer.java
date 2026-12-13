package com.slate.mixin;

import com.slate.core.Module;
import com.slate.core.SlateClient;
import com.slate.module.utility.ReachModule;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer implements ISlateEntityRenderer {
    @Shadow protected abstract void loadShader(ResourceLocation resourceLocationIn);

    @Override
    public void slate$loadShader(ResourceLocation location) {
        this.loadShader(location);
    }

    /**
     * Vanilla hardcodes 6.0 as the creative entity-pick distance inside getMouseOver.
     * Replaced with the Reach value only when "Affect Entities" is on.
     */
    @ModifyConstant(method = "getMouseOver", constant = @Constant(doubleValue = 6.0D))
    private double slate$entityReachCreative(double original) {
        return slate$entityReach(original);
    }

    /**
     * Vanilla hardcodes 3.0 as the survival entity-pick distance inside getMouseOver.
     */
    @ModifyConstant(method = "getMouseOver", constant = @Constant(doubleValue = 3.0D))
    private double slate$entityReachSurvival(double original) {
        return slate$entityReach(original);
    }

    private static double slate$entityReach(double original) {
        Module m = SlateClient.get().getModuleById("reach");
        if (m instanceof ReachModule && m.isEnabled() && ((ReachModule) m).shouldAffectEntities()) {
            return ((ReachModule) m).getReach();
        }
        return original;
    }
}
