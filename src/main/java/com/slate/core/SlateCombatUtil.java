package com.slate.core;

import com.slate.module.utility.TargetFilterModule;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;

public class SlateCombatUtil {

    public static boolean isHoldingWeapon(EntityPlayer player) {
        if (player == null) return false;
        ItemStack stack = player.getHeldItem();
        if (stack == null || stack.getItem() == null) return false;
        return stack.getItem() instanceof ItemSword
                || stack.getItem() instanceof ItemAxe
                || stack.getItem() == Items.stick;
    }

    public static boolean isHoldingBlock(EntityPlayer player) {
        if (player == null) return false;
        ItemStack stack = player.getHeldItem();
        return stack != null && stack.getItem() instanceof ItemBlock;
    }

    public static boolean isLookingAtBlock(Minecraft mc) {
        return mc != null && mc.objectMouseOver != null
                && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK;
    }

    public static boolean matchesItemList(ItemStack stack, Setting.ItemListSetting list) {
        if (stack == null || stack.getItem() == null || list == null) return false;
        Item item = stack.getItem();
        int id = Item.getIdFromItem(item);
        ResourceLocation reg = (ResourceLocation) Item.itemRegistry.getNameForObject(item);
        String regStr = (reg != null) ? reg.toString() : "";
        return list.matches(stack.getDisplayName(), regStr, id);
    }

    public static boolean isTeammate(EntityPlayer self, EntityLivingBase target) {
        if (self == null || target == null) return false;
        Module tf = SlateClient.get().getModuleById("target_filter");
        if (tf instanceof TargetFilterModule && tf.isEnabled()) {
            return ((TargetFilterModule) tf).isTeammate(self, target);
        }
        if (self.isOnSameTeam(target)) return true;
        String myName = self.getDisplayName() != null ? self.getDisplayName().getFormattedText() : "";
        String tName = target.getDisplayName() != null ? target.getDisplayName().getFormattedText() : "";
        if (myName.length() >= 2 && tName.length() >= 2 && myName.charAt(0) == '\u00A7' && tName.charAt(0) == '\u00A7') {
            return myName.charAt(1) == tName.charAt(1);
        }
        return false;
    }

    public static boolean isBot(Minecraft mc, EntityPlayer p) {
        Module tf = SlateClient.get().getModuleById("target_filter");
        if (tf instanceof TargetFilterModule && tf.isEnabled()) {
            return ((TargetFilterModule) tf).isBot(mc, p);
        }
        return false;
    }

    public static EntityPlayer findClosestEnemy(Minecraft mc, double maxRange, boolean ignoreTeams, boolean ignoreInvis) {
        if (mc == null || mc.thePlayer == null || mc.theWorld == null) return null;
        EntityPlayer best = null;
        double bestDistSq = maxRange * maxRange;
        for (EntityPlayer p : mc.theWorld.playerEntities) {
            if (p == null || p == mc.thePlayer || p.isDead || p.getHealth() <= 0.0F) continue;
            if (isBot(mc, p)) continue;
            if (ignoreTeams && isTeammate(mc.thePlayer, p)) continue;
            if (ignoreInvis && p.isInvisible()) continue;
            double dSq = mc.thePlayer.getDistanceSqToEntity(p);
            if (dSq <= bestDistSq) {
                bestDistSq = dSq;
                best = p;
            }
        }
        return best;
    }

    /**
     * Quantizes a rotation delta onto Minecraft 1.8.9's exact mouse sensitivity grid (GCD).
     * Eliminates robotic sub-pixel jitter and aligns turns with your real mouse sensitivity.
     */
    public static float applyGcd(Minecraft mc, float rawDelta) {
        if (mc == null || mc.gameSettings == null) return rawDelta;
        float f = mc.gameSettings.mouseSensitivity * 0.6F + 0.2F;
        float gcd = f * f * f * 1.2F;
        if (gcd < 0.0001F) return rawDelta;
        return Math.round(rawDelta / gcd) * gcd;
    }
}
