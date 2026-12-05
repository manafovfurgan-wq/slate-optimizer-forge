package com.slate.module.combat;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.input.Keyboard;

import java.util.Random;

public class InstantWTapModule extends Module {
    public final Setting.NumberSetting chance = register(new Setting.NumberSetting(
            "chance", "Chance",
            "Probability of W-tapping on a qualifying melee hit.",
            10.0D, 100.0D, 90.0D, 5.0D, "%"
    ).hint("80-95% feels natural in 1v1s.", "AimAssist, HitSelect"));

    public final Setting.RangeSetting releaseDelay = register(new Setting.RangeSetting(
            "rel_delay", "Release Delay",
            "Delay (ms) after landing a hit before releasing W.",
            0.0D, 150.0D, 15.0D, 35.0D, 5.0D, "ms"
    ).hint("15 <-> 35ms lets your hit register before resetting sprint.", "AutoClicker"));

    public final Setting.RangeSetting repressDelay = register(new Setting.RangeSetting(
            "rep_delay", "Re-press Delay",
            "How long (ms) W stays released before resuming forward.",
            25.0D, 200.0D, 55.0D, 90.0D, 5.0D, "ms"
    ).hint("55 <-> 90ms guarantees a full server-side sprint reset.", "Jump Reset"));

    public final Setting.BoolSetting selectHits = register(new Setting.BoolSetting(
            "select_hits", "Select Hits",
            "Only W-taps when the enemy is vulnerable (hurtTime <= 2) so you don't slow down mid-combo.",
            true
    ));

    public final Setting.BoolSetting ignoreTeammates = register(new Setting.BoolSetting(
            "ignore_teams", "Ignore Teammates",
            "Never triggers on teammates.",
            true
    ));

    private final Random rng = new Random();
    private int state = 0; // 0 = idle, 1 = waiting to release, 2 = W released waiting to re-press
    private long stateTimeMs = 0L;
    private long nextHoldMs = 60L;

    public InstantWTapModule() {
        super("instant_wtap", "WTap", Category.COMBAT,
                "Automates 1.8.9 W-tapping directly on your real melee hits with configurable Release Delay and Re-press Delay.\n\n" +
                "- Select Hits: Only triggers when the target is vulnerable so you close distance cleanly.\n" +
                "- Never touches W inside inventories or menus.");
    }

    @Override public boolean hasLegitPreset() { return true; }

    @Override
    protected void applyLegitPreset() {
        chance.set(80.0D);
        releaseDelay.setRange(20.0D, 45.0D);
        repressDelay.setRange(60.0D, 95.0D);
        selectHits.set(true);
    }

    public void onPlayerAttack(Minecraft mc, Entity target) {
        if (!isEnabled() || mc == null || mc.thePlayer == null || mc.currentScreen != null) return;
        if (!(target instanceof EntityLivingBase) || state != 0) return;

        EntityLivingBase living = (EntityLivingBase) target;
        if (ignoreTeammates.get() && SlateCombatUtil.isTeammate(mc.thePlayer, living)) return;
        if (target instanceof EntityPlayer && SlateCombatUtil.isBot(mc, (EntityPlayer) target)) return;
        if (selectHits.get() && living.hurtTime > 2) return;

        int fwdCode = mc.gameSettings.keyBindForward.getKeyCode();
        if (fwdCode <= 0 || !Keyboard.isKeyDown(fwdCode)) return;
        if (rng.nextInt(100) >= chance.getInt()) return;

        long now = System.currentTimeMillis();
        long relWait = Math.round(releaseDelay.randomBetween(rng));
        nextHoldMs = Math.round(repressDelay.randomBetween(rng));

        if (relWait <= 5L) {
            KeyBinding.setKeyBindState(fwdCode, false);
            mc.thePlayer.setSprinting(false);
            state = 2;
            stateTimeMs = now + nextHoldMs;
        } else {
            state = 1;
            stateTimeMs = now + relWait;
        }
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        if (!isEnabled() || mc == null || mc.thePlayer == null) return;
        if (state == 0) return;

        // If any menu opened mid-WTap, cancel immediately without forcing W down!
        if (mc.currentScreen != null) {
            state = 0;
            return;
        }

        long now = System.currentTimeMillis();
        int fwdCode = mc.gameSettings.keyBindForward.getKeyCode();

        if (state == 1 && now >= stateTimeMs) {
            KeyBinding.setKeyBindState(fwdCode, false);
            mc.thePlayer.setSprinting(false);
            state = 2;
            stateTimeMs = now + nextHoldMs;
        } else if (state == 2) {
            if (now >= stateTimeMs) {
                state = 0;
                KeyBinding.setKeyBindState(fwdCode, fwdCode > 0 && Keyboard.isKeyDown(fwdCode));
            } else {
                KeyBinding.setKeyBindState(fwdCode, false);
            }
        }
    }

    @Override
    public void onDisable() {
        if (state != 0) {
            state = 0;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.gameSettings != null && mc.currentScreen == null) {
                int code = mc.gameSettings.keyBindForward.getKeyCode();
                KeyBinding.setKeyBindState(code, code > 0 && Keyboard.isKeyDown(code));
            }
        }
    }
}
