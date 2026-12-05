package com.slate.module.combat;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import com.slate.mixin.ISlateMinecraft;
import net.minecraft.client.Minecraft;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.input.Mouse;

import java.util.Random;

public class AutoClickerModule extends Module {
    public final Setting.BoolSetting holdToClick = register(new Setting.BoolSetting(
            "hold", "Hold to Click",
            "Only auto-clicks while physically holding Left Mouse Button.",
            true
    ));

    public final Setting.BoolSetting triggerMode = register(new Setting.BoolSetting(
            "trigger", "Trigger Mode",
            "Only clicks when your crosshair is directly over a valid entity.",
            false
    ).hint("Great for legit-looking combos without air-swinging.", "AimAssist"));

    public final Setting.BoolSetting breakBlocks = register(new Setting.BoolSetting(
            "break_blocks", "Break Blocks",
            "Automatically pauses clicking when looking at a block so you can mine normally.",
            true
    ));

    public final Setting.RangeSetting breakDelay = register(new Setting.RangeSetting(
            "break_delay", "Break Blocks Delay",
            "Delay (ms) before pausing/resuming when switching between blocks and entities.",
            0.0D, 250.0D, 20.0D, 40.0D, 5.0D, "ms"
    ));

    public final Setting.BoolSetting breakWhitelist = register(new Setting.BoolSetting(
            "break_wl", "Break Blocks Whitelist",
            "Only pauses for mining when holding a pickaxe/axe/shears.",
            false
    ));

    public final Setting.RangeSetting cps = register(new Setting.RangeSetting(
            "cps", "CPS",
            "Target minimum and maximum clicks per second.",
            1.0D, 20.0D, 11.0D, 14.5D, 0.5D, ""
    ).hint("10-13.5 CPS with Extra+ is safest on Minemen & Hypixel.", "BlockHit, WTap"));

    public final Setting.ModeSetting randomization = register(new Setting.ModeSetting(
            "rand", "Randomization",
            "Organic click-interval variance to avoid flat-distribution flags.",
            1, "Normal", "Extra", "Extra+"
    ));

    public final Setting.NumberSetting jitter = register(new Setting.NumberSetting(
            "jitter", "Jitter",
            "Subtle mouse micro-movement while clicking.",
            0.0D, 1.5D, 0.0D, 0.1D, ""
    ));

    public final Setting.BoolSetting limitItems = register(new Setting.BoolSetting(
            "limit_items", "Limit Items",
            "Only auto-clicks while holding an item in Allowed Items (or weapons if empty).",
            false
    ));

    public final Setting.ItemListSetting allowedItems = register(new Setting.ItemListSetting(
            "allowed_items", "Allowed Items",
            "Item names or IDs allowed for AutoClicker (e.g. sword, axe, stick).",
            "sword", "axe", "stick"
    ));

    private final Random rng = new Random();
    private long nextClickMs = 0L;
    private long blockLookStartMs = 0L;
    private double cpsWavePhase = 0.0D;

    // Exposed so BlockHit (Auto mode) knows the exact moment AutoClicker fired
    public static long lastAutoClickMs = 0L;

    public AutoClickerModule() {
        super("autoclicker", "AutoClicker", Category.COMBAT,
                "Organic LMB AutoClicker with wave-drifting CPS randomization, Break Blocks delay, Trigger Mode, Jitter, and Allowed Items whitelist.\n\n" +
                "Click the Legit Shield icon for conservative Minemen/Hypixel-safe CPS and Extra+ variance.");
    }

    @Override public boolean hasLegitPreset() { return true; }

    @Override
    protected void applyLegitPreset() {
        holdToClick.set(true);
        triggerMode.set(false);
        breakBlocks.set(true);
        cps.setRange(9.5D, 12.5D);
        randomization.setIndex(2); // Extra+
        jitter.set(0.1D);
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        if (!isEnabled() || mc == null || mc.thePlayer == null || !(mc instanceof ISlateMinecraft)) return;
        if (mc.currentScreen != null) {
            nextClickMs = 0L;
            return;
        }

        if (holdToClick.get() && !Mouse.isButtonDown(0)) {
            nextClickMs = 0L;
            return;
        }

        if (limitItems.get()) {
            boolean ok = allowedItems.size() > 0
                    ? SlateCombatUtil.matchesItemList(mc.thePlayer.getHeldItem(), allowedItems)
                    : SlateCombatUtil.isHoldingWeapon(mc.thePlayer);
            if (!ok) {
                nextClickMs = 0L;
                return;
            }
        }

        if (triggerMode.get()) {
            if (mc.objectMouseOver == null || mc.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY) {
                nextClickMs = 0L;
                return;
            }
        }

        long now = System.currentTimeMillis();
        if (breakBlocks.get() && SlateCombatUtil.isLookingAtBlock(mc)) {
            if (blockLookStartMs == 0L) blockLookStartMs = now;
            if (now - blockLookStartMs >= breakDelay.getLowInt()) {
                nextClickMs = 0L;
                return;
            }
        } else {
            blockLookStartMs = 0L;
        }

        if (nextClickMs == 0L) {
            nextClickMs = now + computeOrganicDelay();
            return;
        }

        if (now >= nextClickMs) {
            ((ISlateMinecraft) mc).slate$clickMouse();
            lastAutoClickMs = now;
            applyJitter(mc);
            nextClickMs = now + computeOrganicDelay();
        }
    }

    private long computeOrganicDelay() {
        cpsWavePhase += 0.35D + rng.nextDouble() * 0.45D;
        double wave = 0.5D + 0.5D * Math.sin(cpsWavePhase);
        double lo = cps.getLow();
        double hi = cps.getHigh();
        double targetCps = lo + (hi - lo) * wave;

        int rMode = randomization.getIndex();
        if (rMode == 0) {
            targetCps += (rng.nextDouble() - 0.5D) * 0.8D;
        } else if (rMode == 1) {
            targetCps += rng.nextGaussian() * 0.9D;
            if (rng.nextInt(14) == 0) targetCps *= 0.78D; // natural micro-pause
        } else {
            targetCps += rng.nextGaussian() * 1.35D;
            if (rng.nextInt(9) == 0) targetCps *= 0.72D;
            else if (rng.nextInt(10) == 0) targetCps *= 1.12D;
        }

        targetCps = Math.max(1.0D, Math.min(22.0D, targetCps));
        return Math.max(40L, Math.round(1000.0D / targetCps));
    }

    private void applyJitter(Minecraft mc) {
        float j = jitter.getFloat();
        if (j <= 0.01F) return;
        float dyaw = SlateCombatUtil.applyGcd(mc, (float) ((rng.nextDouble() - 0.5D) * j * 1.2D));
        float dpitch = SlateCombatUtil.applyGcd(mc, (float) ((rng.nextDouble() - 0.5D) * j * 0.7D));
        mc.thePlayer.rotationYaw += dyaw;
        mc.thePlayer.rotationPitch = Math.max(-90.0F, Math.min(90.0F, mc.thePlayer.rotationPitch + dpitch));
    }
}
