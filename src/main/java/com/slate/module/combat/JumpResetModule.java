package com.slate.module.combat;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.Random;

public class JumpResetModule extends Module {
    public final Setting.ModeSetting triggerMode = register(new Setting.ModeSetting("trigger", "Trigger Mode", "HurtTime Exact (hurtTime == 10) or Damage Tick.", 0, "HurtTime Exact", "Damage Tick"));
    public final Setting.NumberSetting chance = register(new Setting.NumberSetting("chance", "Jump Chance", "Probability of jump-resetting on each hit.", 10.0D, 100.0D, 85.0D, 5.0D, "%"));
    public final Setting.NumberSetting delayMin = register(new Setting.NumberSetting("delay_min", "Delay Min", "Minimum humanized latency in ms.", 0.0D, 120.0D, 0.0D, 5.0D, "ms"));
    public final Setting.NumberSetting delayMax = register(new Setting.NumberSetting("delay_max", "Delay Max", "Maximum humanized latency in ms.", 0.0D, 120.0D, 25.0D, 5.0D, "ms"));
    public final Setting.ModeSetting targetMode = register(new Setting.ModeSetting("target", "Trigger Target", "Players Only or Any Combat Damage.", 0, "Players Only", "Any Damage"));
    public final Setting.NumberSetting checkRange = register(new Setting.NumberSetting("range", "Enemy Check Range", "Max distance to check for an attacker.", 3.0D, 10.0D, 6.0D, 0.5D, "m"));
    public final Setting.BoolSetting requireW = register(new Setting.BoolSetting("req_w", "Require Forward (W)", "Only jump-resets while holding forward.", true));
    public final Setting.BoolSetting requireSprint = register(new Setting.BoolSetting("req_sprint", "Require Sprinting", "Optional sprint requirement.", false));
    public final Setting.BoolSetting requireLmb = register(new Setting.BoolSetting("req_lmb", "Require Holding LMB", "Optional active-combat requirement.", false));
    public final Setting.BoolSetting waterLadderCheck = register(new Setting.BoolSetting("water_check", "Water / Ladder Check", "Never jumps while swimming or climbing.", true));
    public final Setting.BoolSetting sneakCheck = register(new Setting.BoolSetting("sneak_check", "Sneak Check", "Never jumps while sneaking on a bridge edge.", true));

    private final Random rng = new Random();
    private int prevHurtTime = 0;
    private long scheduledJumpMs = 0L;
    private boolean forcedJumpDown = false;

    public JumpResetModule() {
        super("jump_reset", "Jump Reset", Category.COMBAT,
                "Times a natural jump right on incoming hits (native player.hurtTime == 10) to reduce knockback.\n\n" +
                "Includes chance control, humanized ms delay, W/Sprint/LMB filters, and Water/Ladder/Sneak safety guards.");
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

        int ht = mc.thePlayer.hurtTime;
        boolean damaged = (triggerMode.getIndex() == 0) ? (ht == 10) : (ht > prevHurtTime && ht >= 9);
        prevHurtTime = ht;

        if (!damaged || !canJumpSafely(mc)) return;
        if (requireW.get() && !mc.gameSettings.keyBindForward.isKeyDown()) return;
        if (requireSprint.get() && !mc.thePlayer.isSprinting()) return;
        if (requireLmb.get() && !Mouse.isButtonDown(0)) return;
        if (targetMode.getIndex() == 0 && SlateCombatUtil.findClosestEnemy(mc, checkRange.get(), true, false) == null) return;

        if (rng.nextInt(100) < chance.getInt()) {
            int lo = Math.min(delayMin.getInt(), delayMax.getInt());
            int hi = Math.max(delayMin.getInt(), delayMax.getInt());
            int wait = lo + (hi > lo ? rng.nextInt(hi - lo + 1) : 0);
            if (wait <= 10) {
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), true);
                forcedJumpDown = true;
            } else {
                scheduledJumpMs = now + wait;
            }
        }
    }

    private boolean canJumpSafely(Minecraft mc) {
        if (!mc.thePlayer.onGround) return false;
        if (waterLadderCheck.get() && (mc.thePlayer.isInWater() || mc.thePlayer.isInLava() || mc.thePlayer.isOnLadder())) return false;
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
