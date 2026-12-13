package com.slate.mixin;

import com.slate.core.Module;
import com.slate.core.SlateClient;
import com.slate.module.utility.ReachModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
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

    /**
     * Vanilla limits how far an entity can be picked to the distance of the block ray's result. When nothing
     * solid was hit, that result is a "miss" marker sitting at the end of BLOCK reach, so entity reach could never
     * exceed block reach (about 5.0) even with a bigger slider value.
     *
     * When the block ray missed, this extends the limit out to the entity reach, but only as far as the first
     * solid block, so you still cannot hit entities through walls. If a real block was hit, vanilla behavior is kept.
     */
    @Redirect(method = "getMouseOver",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Vec3;distanceTo(Lnet/minecraft/util/Vec3;)D", ordinal = 0))
    private double slate$entityPickLimit(Vec3 hitVec, Vec3 eyePos) {
        double vanilla = hitVec.distanceTo(eyePos);
        if (!slate$entityReachActive()) return vanilla;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null) return vanilla;

        MovingObjectPosition blockResult = mc.objectMouseOver;
        if (blockResult == null || blockResult.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            return vanilla; // a real block is in the way, so vanilla's limit is correct
        }

        double reach = ((ReachModule) SlateClient.get().getModuleById("reach")).getReach();
        if (vanilla >= reach) return vanilla;

        Vec3 dir = hitVec.subtract(eyePos);
        double len = dir.lengthVector();
        if (len < 1.0E-4D) return vanilla;

        Vec3 end = eyePos.addVector(dir.xCoord / len * reach, dir.yCoord / len * reach, dir.zCoord / len * reach);
        MovingObjectPosition wall = mc.theWorld.rayTraceBlocks(eyePos, end, false, false, false);
        return (wall == null) ? reach : wall.hitVec.distanceTo(eyePos);
    }

    private static boolean slate$entityReachActive() {
        Module m = SlateClient.get().getModuleById("reach");
        return m instanceof ReachModule && m.isEnabled() && ((ReachModule) m).shouldAffectEntities();
    }
}
