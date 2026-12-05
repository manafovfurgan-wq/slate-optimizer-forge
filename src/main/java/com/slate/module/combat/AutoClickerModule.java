package com.slate.module.combat;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import com.slate.core.SlateInput;
import com.slate.mixin.ISlateMinecraft;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Mouse;

import java.util.Random;

public class AutoClickerModule extends Module {
    public final Setting.BoolSetting lmbEnabled = register(new Setting.BoolSetting("lmb_on", "LMB Enabled", "Master toggle for Left Mouse AutoClicker.", true));
    public final Setting.ModeSetting lmbActivation = register(new Setting.ModeSetting("lmb_act", "LMB Activation", "Hold LMB or Always.", 0, "Hold LMB", "Always"));
    public final Setting.NumberSetting lmbMinCps = register(new Setting.NumberSetting("lmb_min", "LMB Min CPS", "Minimum left clicks per second.", 1.0D, 20.0D, 11.0D, 0.5D, "cps"));
    public final Setting.NumberSetting lmbMaxCps = register(new Setting.NumberSetting("lmb_max", "LMB Max CPS", "Maximum left clicks per second.", 1.0D, 20.0D, 15.0D, 0.5D, "cps"));
    public final Setting.ModeSetting lmbRandom = register(new Setting.ModeSetting("lmb_rand", "LMB Randomization", "Normal, Extra, or Butterfly Burst.", 1, "Normal", "Extra", "Butterfly Burst"));
    public final Setting.NumberSetting lmbJitter = register(new Setting.NumberSetting("lmb_jitter", "LMB Jitter", "Subtle crosshair micro-movement while clicking.", 0.0D, 1.5D, 0.0D, 0.1D, ""));
    public final Setting.BoolSetting lmbBreakBlocks = register(new Setting.BoolSetting("lmb_break", "LMB Break Blocks", "Pauses LMB clicking when mining a block/bed.", true));
    public final Setting.BoolSetting lmbWeaponsOnly = register(new Setting.BoolSetting("lmb_weapons", "LMB Weapons Only", "Only clicks when holding a weapon.", false));
    public final Setting.NumberSetting lmbBlockhitChance = register(new Setting.NumberSetting("lmb_bh", "LMB Blockhit Chance", "Optional sword block-tap chance on click.", 0.0D, 100.0D, 0.0D, 5.0D, "%"));

    public final Setting.BoolSetting rmbEnabled = register(new Setting.BoolSetting("rmb_on", "RMB Enabled", "Master toggle for Right Mouse AutoClicker.", false));
    public final Setting.ModeSetting rmbActivation = register(new Setting.ModeSetting("rmb_act", "RMB Activation", "Hold RMB or Hold Custom Key.", 0, "Hold RMB", "Hold Custom Key"));
    public final Setting.KeybindSetting rmbKey = register(new Setting.KeybindSetting("rmb_key", "RMB Custom Key", "Used when RMB Activation is Hold Custom Key.", 0));
    public final Setting.NumberSetting rmbMinCps = register(new Setting.NumberSetting("rmb_min", "RMB Min CPS", "Minimum right clicks per second.", 1.0D, 20.0D, 12.0D, 0.5D, "cps"));
    public final Setting.NumberSetting rmbMaxCps = register(new Setting.NumberSetting("rmb_max", "RMB Max CPS", "Maximum right clicks per second.", 1.0D, 20.0D, 16.0D, 0.5D, "cps"));
    public final Setting.BoolSetting rmbBlocksOnly = register(new Setting.BoolSetting("rmb_blocks", "RMB Blocks Only", "Only auto-right-clicks while holding blocks.", true));
    public final Setting.BoolSetting disableInMenus = register(new Setting.BoolSetting("menu_guard", "Disable in Menus", "Hard pause whenever any GUI/inventory/chat is open.", true));

    private final Random rng = new Random();
    private long nextLmbMs = 0L;
    private long nextRmbMs = 0L;

    public AutoClickerModule() {
        super("autoclicker", "AutoClicker", Category.COMBAT,
                "Independent Left & Right Mouse AutoClicker invoking Minecraft's native clickMouse() and rightClickMouse() via Mixin.\n\n" +
                "Features humanized CPS randomization, Break Blocks mining pause, optional Jitter, Blockhit chance, and RMB Blocks Only.");
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        if (!isEnabled() || mc == null || mc.thePlayer == null || !(mc instanceof ISlateMinecraft)) return;
        if (disableInMenus.get() && mc.currentScreen != null) {
            nextLmbMs = 0L;
            nextRmbMs = 0L;
            return;
        }

        ISlateMinecraft access = (ISlateMinecraft) mc;
        long now = System.currentTimeMillis();

        if (lmbEnabled.get()) {
            boolean active = (lmbActivation.getIndex() == 1) || Mouse.isButtonDown(0);
            if (!active || (lmbWeaponsOnly.get() && !SlateCombatUtil.isHoldingWeapon(mc.thePlayer))
                    || (lmbBreakBlocks.get() && SlateCombatUtil.isLookingAtBlock(mc))) {
                nextLmbMs = 0L;
            } else if (nextLmbMs == 0L) {
                nextLmbMs = now + nextDelay(lmbMinCps.get(), lmbMaxCps.get(), lmbRandom.getIndex());
            } else if (now >= nextLmbMs) {
                access.slate$clickMouse();
                applyJitter(mc);
                if (lmbBlockhitChance.getInt() > 0 && SlateCombatUtil.isHoldingWeapon(mc.thePlayer)
                        && rng.nextInt(100) < lmbBlockhitChance.getInt()) {
                    access.slate$rightClickMouse();
                }
                nextLmbMs = now + nextDelay(lmbMinCps.get(), lmbMaxCps.get(), lmbRandom.getIndex());
            }
        }

        if (rmbEnabled.get()) {
            boolean active = (rmbActivation.getIndex() == 0)
                    ? Mouse.isButtonDown(1)
                    : SlateInput.isBindDown(rmbKey.getKeyCode());
            if (!active || (rmbBlocksOnly.get() && !SlateCombatUtil.isHoldingBlock(mc.thePlayer))) {
                nextRmbMs = 0L;
            } else if (nextRmbMs == 0L) {
                nextRmbMs = now + nextDelay(rmbMinCps.get(), rmbMaxCps.get(), 1);
            } else if (now >= nextRmbMs) {
                access.slate$rightClickMouse();
                nextRmbMs = now + nextDelay(rmbMinCps.get(), rmbMaxCps.get(), 1);
            }
        }
    }

    private long nextDelay(double minV, double maxV, int randMode) {
        double lo = Math.min(minV, maxV);
        double hi = Math.max(minV, maxV);
        double cps = lo + rng.nextDouble() * Math.max(0.05D, hi - lo);
        if (randMode == 1) {
            cps += rng.nextGaussian() * 0.6D;
            if (rng.nextInt(14) == 0) cps *= 0.80D;
        } else if (randMode == 2) {
            if (rng.nextInt(4) == 0) cps *= 1.15D;
        }
        cps = Math.max(1.0D, Math.min(22.0D, cps));
        return Math.max(38L, Math.round(1000.0D / cps));
    }

    private void applyJitter(Minecraft mc) {
        float j = lmbJitter.getFloat();
        if (j <= 0.01F) return;
        mc.thePlayer.rotationYaw += (float) ((rng.nextDouble() - 0.5D) * j * 1.3D);
        mc.thePlayer.rotationPitch = Math.max(-90.0F, Math.min(90.0F,
                mc.thePlayer.rotationPitch + (float) ((rng.nextDouble() - 0.5D) * j * 0.8D)));
    }
}
