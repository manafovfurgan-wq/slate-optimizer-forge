package com.slate.module.combat;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.Random;

public class InstantWTapModule extends Module {
    public final Setting.NumberSetting chance = register(new Setting.NumberSetting("chance", "Trigger Chance", "Probability of sprint-resetting on hit.", 10.0D, 100.0D, 100.0D, 5.0D, "%"));
    public final Setting.NumberSetting distance = register(new Setting.NumberSetting("dist", "Trigger Distance", "Max distance to target to trigger W-tap.", 2.0D, 5.5D, 3.6D, 0.1D, "m"));
    public final Setting.NumberSetting releaseTicks = register(new Setting.NumberSetting("ticks", "Release Duration", "Ticks W is released (1t = fastest possible).", 1.0D, 4.0D, 1.0D, 1.0D, "t"));
    public final Setting.NumberSetting cooldownMs = register(new Setting.NumberSetting("cd", "Reset Cooldown", "Minimum ms between consecutive resets.", 100.0D, 750.0D, 300.0D, 20.0D, "ms"));
    public final Setting.ModeSetting hitMode = register(new Setting.ModeSetting("hit_mode", "Hit Detection Mode", "Smart HurtTime waits for confirmed enemy hurtTime == 10.", 0, "Smart HurtTime", "On Attack Swing"));
    public final Setting.BoolSetting requireLmb = register(new Setting.BoolSetting("req_lmb", "Require Holding LMB", "Only triggers while actively attacking.", true));
    public final Setting.BoolSetting onlyWhileW = register(new Setting.BoolSetting("only_w", "Only While Holding W", "Never injects forward movement if W is not held.", true));
    public final Setting.BoolSetting ignoreTeammates = register(new Setting.BoolSetting("ignore_teams", "Ignore Teammates", "Prevents triggers near teammates.", true));

    private final Random rng = new Random();
    private int releasingLeft = 0;
    private long lastTriggerMs = 0L;

    public InstantWTapModule() {
        super("instant_wtap", "Instant W-Tap", Category.COMBAT,
                "Ultra-fast W sprint reset while holding forward in melee combat to maximize knockback.\n\n" +
                "Always restores your exact physical W key state on release, GUI open, or module disable so movement never sticks.");
    }

    @Override
    public void onClientTick(Minecraft mc) {
        if (mc == null || mc.thePlayer == null || mc.currentScreen != null) {
            restoreForward(mc);
            return;
        }

        int fwdCode = mc.gameSettings.keyBindForward.getKeyCode();
        if (releasingLeft > 0) {
            releasingLeft--;
            if (releasingLeft == 0) {
                restoreForward(mc);
            } else {
                KeyBinding.setKeyBindState(fwdCode, false);
                mc.thePlayer.setSprinting(false);
            }
            return;
        }

        boolean physW = fwdCode > 0 && Keyboard.isKeyDown(fwdCode);
        if (onlyWhileW.get() && !physW) return;
        if (requireLmb.get() && !Mouse.isButtonDown(0)) return;

        EntityPlayer target = SlateCombatUtil.findClosestEnemy(mc, distance.get(), ignoreTeammates.get(), false);
        if (target == null) return;

        boolean hitConfirmed = (hitMode.getIndex() == 0) ? (target.hurtTime >= 9) : mc.thePlayer.isSwingInProgress;
        long now = System.currentTimeMillis();
        if (!hitConfirmed || now - lastTriggerMs < cooldownMs.getInt()) return;
        if (rng.nextInt(100) >= chance.getInt()) return;

        lastTriggerMs = now;
        releasingLeft = Math.max(1, releaseTicks.getInt());
        KeyBinding.setKeyBindState(fwdCode, false);
        mc.thePlayer.setSprinting(false);
    }

    @Override
    public void onDisable() {
        restoreForward(Minecraft.getMinecraft());
    }

    private void restoreForward(Minecraft mc) {
        releasingLeft = 0;
        if (mc != null && mc.gameSettings != null) {
            int code = mc.gameSettings.keyBindForward.getKeyCode();
            KeyBinding.setKeyBindState(code, code > 0 && Keyboard.isKeyDown(code));
        }
    }
}
