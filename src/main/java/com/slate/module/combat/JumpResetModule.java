package com.slate.module.combat;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Keyboard;

import java.util.Random;

public class JumpResetModule extends Module {
    public final Setting.NumberSetting chance = register(new Setting.NumberSetting(
            "chance", "Chance",
            "Percentage chance to attempt a jump-reset when taking knockback.",
            10.0D, 100.0D, 85.0D, 5.0D, "%"
    ).hint("70-85% reduces KB strongly while staying natural.", "WTap, AimAssist"));

    public final Setting.RangeSetting accuracy = register(new Setting.RangeSetting(
            "accuracy", "Accuracy",
            "Timing accuracy window. Lower values occasionally mistime jumps slightly like a real player.",
            10.0D, 100.0D, 55.0D, 85.0D, 5.0D, "%"
    ).hint("45 <-> 75 is ideal for Minemen/Hypixel longevity.", "AutoClicker"));

    public final Setting.BoolSetting onlyTargeting = register(new Setting.BoolSetting(
            "only_target", "Only When Targeting",
            "Only activates when the opponent hitting you is near your crosshair.",
            true
    ));

    public final Setting.BoolSetting waterCheck = register(new Setting.BoolSetting(
            "water_check", "Water Check",
            "Disables jump-resets while in water, lava, or ladders.",
            true
    ));

    public final Setting.BoolSetting sneakCheck = register(new Setting.BoolSetting(
            "sneak_check", "Sneak Check",
            "Never jumps while sneaking on a bridge edge.",
            true
    ));

    private final Random rng = new Random();
    private long scheduledJumpMs = 0L;
    private boolean forcedJumpDown = false;

    public JumpResetModule() {
        super("jump_reset", "Jump Reset", Category.COMBAT,
                "Reduces incoming knockback by timing a natural jump right as you get hit (player.hurtTime == 10).\n\n" +
                "- Accuracy: Controls how often the jump is frame-perfect versus slightly delayed for human-like consistency.");
    }

    @Override public boolean hasLegitPreset() { return true; }

    @Override
    protected void applyLegitPreset() {
        chance.set(75.0D);
        accuracy.setRange(45.0D, 75.0D);
        onlyTargeting.set(true);
        waterCheck.set(true);
        sneakCheck.set(true);
    }

    @Override
    public void onClientTick(Minecraft mc) {
        if (mc == null || mc.thePlayer == null || mc.currentScreen != null) {
            releaseJump(mc);
            return;
        }
        if (forcedJumpDown) releaseJump(mc);

        long now = System.currentTimeMillis();
        if (scheduledJumpMs > 0L && now >= scheduledJumpMs) {
            scheduledJumpMs = 0L;
            if (canJumpSafely(mc)) {
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), true);
                forcedJumpDown = true;
            }
            return;
        }

        if (mc.thePlayer.hurtTime != 10 || !canJumpSafely(mc)) return;

        EntityPlayer attacker = SlateCombatUtil.findClosestEnemy(mc, 6.0D, true, false);
        if (attacker == null) return;

        if (onlyTargeting.get()) {
            double dx = attacker.posX - mc.thePlayer.posX;
            double dz = attacker.posZ - mc.thePlayer.posZ;
            float yawTo = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
            if (Math.abs(MathHelper.wrapAngleTo180_float(yawTo - mc.thePlayer.rotationYaw)) > 50.0F) {
                return;
            }
        }

        if (rng.nextInt(100) >= chance.getInt()) return;

        double accRoll = accuracy.randomBetween(rng);
        boolean perfect = rng.nextDouble() * 100.0D < accRoll;
        if (perfect) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), true);
            forcedJumpDown = true;
        } else {
            // Purposely mistime by 1-2 ticks for natural human variance
            scheduledJumpMs = now + 50L + rng.nextInt(65);
        }
    }

    private boolean canJumpSafely(Minecraft mc) {
        if (!mc.thePlayer.onGround) return false;
        if (waterCheck.get() && (mc.thePlayer.isInWater() || mc.thePlayer.isInLava() || mc.thePlayer.isOnLadder())) return false;
        if (sneakCheck.get() && mc.thePlayer.isSneaking()) return false;
        return true;
    }

    @Override
    public void onDisable() {
        scheduledJumpMs = 0L;
        releaseJump(Minecraft.getMinecraft());
    }

    private void releaseJump(Minecraft mc) {
        if (!forcedJumpDown || mc == null || mc.gameSettings == null) return;
        forcedJumpDown = false;
        int code = mc.gameSettings.keyBindJump.getKeyCode();
        KeyBinding.setKeyBindState(code, code > 0 && Keyboard.isKeyDown(code));
    }
}
