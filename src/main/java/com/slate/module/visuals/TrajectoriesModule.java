package com.slate.module.visuals;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.ui.SlateRender2D;
import com.slate.ui.SlateRender3D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemEgg;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSnowball;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

public class TrajectoriesModule extends Module {
    public final Setting.ColorSetting lineColor = register(new Setting.ColorSetting(
            "color", "Arc Color",
            "Color and opacity of the predicted projectile path.",
            0x38BDF8, 85, false
    ));

    public final Setting.NumberSetting lineWidth = register(new Setting.NumberSetting(
            "width", "Line Width",
            "Thickness of the 3D trajectory line.",
            1.0D, 4.0D, 2.0D, 0.2D, "px"
    ));

    public final Setting.BoolSetting showImpactBox = register(new Setting.BoolSetting(
            "impact", "Landing Highlight",
            "Draws a small 3D marker box where the projectile will land.",
            true
    ));

    public final Setting.BoolSetting bows = register(new Setting.BoolSetting("bows", "Bows", "Preview arrow arc when holding or charging a bow.", true));
    public final Setting.BoolSetting pearls = register(new Setting.BoolSetting("pearls", "Ender Pearls", "Preview Ender Pearl landing spot.", true));
    public final Setting.BoolSetting throwables = register(new Setting.BoolSetting("throwables", "Snowballs / Eggs / Potions", "Preview snowballs, eggs, and splash potions.", true));

    public TrajectoriesModule() {
        super("trajectories", "Trajectories", Category.VISUALS,
                "Draws a clean 3D preview arc and landing marker for held Bows, Ender Pearls, Snowballs, Eggs, and Splash Potions.");
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        if (!isEnabled() || mc == null || mc.thePlayer == null || mc.theWorld == null) return;
        ItemStack stack = mc.thePlayer.getHeldItem();
        if (stack == null || stack.getItem() == null) return;

        Item item = stack.getItem();
        boolean isBow = (item instanceof ItemBow);
        boolean isPearl = (item instanceof ItemEnderPearl);
        boolean isPotion = (item instanceof ItemPotion) && ItemPotion.isSplash(stack.getMetadata());
        boolean isSnowEgg = (item instanceof ItemSnowball) || (item instanceof ItemEgg);

        if (isBow && !bows.get()) return;
        if (isPearl && !pearls.get()) return;
        if ((isPotion || isSnowEgg) && !throwables.get()) return;
        if (!isBow && !isPearl && !isPotion && !isSnowEgg) return;

        float power = 1.5F;
        double gravity = 0.03D;
        double drag = 0.99D;

        if (isBow) {
            int useCount = mc.thePlayer.getItemInUseCount();
            if (useCount > 0) {
                float charge = (item.getMaxItemUseDuration(stack) - useCount) / 20.0F;
                charge = (charge * charge + charge * 2.0F) / 3.0F;
                if (charge > 1.0F) charge = 1.0F;
                power = Math.max(0.1F, charge) * 3.0F;
            } else {
                power = 3.0F; // Preview full-charge arc when holding bow
            }
            gravity = 0.05D;
        } else if (isPotion) {
            power = 0.5F;
            gravity = 0.05D;
        }

        double viewerX = mc.getRenderManager().viewerPosX;
        double viewerY = mc.getRenderManager().viewerPosY;
        double viewerZ = mc.getRenderManager().viewerPosZ;

        float yaw = mc.thePlayer.rotationYaw;
        float pitch = mc.thePlayer.rotationPitch;
        float yawRad = (float) Math.toRadians(yaw);
        float pitchRad = (float) Math.toRadians(pitch);

        double posX = SlateRender3D.interp(mc.thePlayer.lastTickPosX, mc.thePlayer.posX, partialTicks) - MathHelper.cos(yawRad) * 0.16D;
        double posY = SlateRender3D.interp(mc.thePlayer.lastTickPosY, mc.thePlayer.posY, partialTicks) + mc.thePlayer.getEyeHeight() - 0.10D;
        double posZ = SlateRender3D.interp(mc.thePlayer.lastTickPosZ, mc.thePlayer.posZ, partialTicks) - MathHelper.sin(yawRad) * 0.16D;

        double motX = -MathHelper.sin(yawRad) * MathHelper.cos(pitchRad);
        double motY = -MathHelper.sin(pitchRad + (isPotion ? (float) Math.toRadians(-20.0F) : 0.0F));
        double motZ = MathHelper.cos(yawRad) * MathHelper.cos(pitchRad);

        double len = Math.sqrt(motX * motX + motY * motY + motZ * motZ);
        if (len < 0.0001D) return;
        motX = (motX / len) * power;
        motY = (motY / len) * power;
        motZ = (motZ / len) * power;

        List<Vec3> points = new ArrayList<Vec3>(64);
        Vec3 impact = null;

        for (int step = 0; step < 120; step++) {
            Vec3 cur = new Vec3(posX, posY, posZ);
            points.add(cur);
            Vec3 next = new Vec3(posX + motX, posY + motY, posZ + motZ);

            MovingObjectPosition hit = mc.theWorld.rayTraceBlocks(cur, next, false, true, false);
            if (hit != null && hit.hitVec != null) {
                points.add(hit.hitVec);
                impact = hit.hitVec;
                break;
            }

            posX += motX;
            posY += motY;
            posZ += motZ;
            motX *= drag;
            motY = motY * drag - gravity;
            motZ *= drag;

            if (posY < 0.0D) break;
        }

        if (points.size() < 2) return;

        SlateRender3D.begin3D(false, lineWidth.getFloat());
        int argb = lineColor.resolveArgb(0.0F);
        SlateRender2D.setColor(argb);
        GL11.glBegin(GL11.GL_LINE_STRIP);
        for (int i = 0; i < points.size(); i++) {
            Vec3 v = points.get(i);
            GL11.glVertex3d(v.xCoord - viewerX, v.yCoord - viewerY, v.zCoord - viewerZ);
        }
        GL11.glEnd();

        if (showImpactBox.get() && impact != null) {
            double ix = impact.xCoord - viewerX;
            double iy = impact.yCoord - viewerY;
            double iz = impact.zCoord - viewerZ;
            AxisAlignedBB marker = new AxisAlignedBB(ix - 0.14D, iy - 0.14D, iz - 0.14D, ix + 0.14D, iy + 0.14D, iz + 0.14D);
            SlateRender3D.drawBoxFilled(marker, SlateTheme.withAlpha(lineColor.resolveRgb(0.0F), 0.28F));
            SlateRender3D.drawBoxOutline(marker, argb);
        }
        SlateRender3D.end3D(false);
    }
}
