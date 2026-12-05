package com.slate.module.movement;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import com.slate.core.SlateInput;
import com.slate.mixin.ISlateMinecraft;
import com.slate.ui.SlateFontRenderer;
import com.slate.ui.SlateRender2D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;

public class GodPlaceModule extends Module {
    public final Setting.ModeSetting mode = register(new Setting.ModeSetting(
            "mode", "GodPlace Mode",
            "Strict Face-Lock locks to your initial block face (pauses if you look away, resumes on return). Unrestricted places on any face freely.",
            0, "Strict Face-Lock", "Unrestricted"
    ).hint("Use Strict Face-Lock for Godbridge / Diagonal bridging.", "FastPlace"));

    public final Setting.KeybindSetting holdKey = register(new Setting.KeybindSetting(
            "hold_key", "Hold Keybind",
            "Single-press-and-hold key to activate GodPlace (default MMB).",
            SlateInput.encodeMouseButton(2)
    ));

    public final Setting.BoolSetting blocksOnly = register(new Setting.BoolSetting(
            "blocks_only", "Blocks Only",
            "Only places when holding placeable blocks.",
            true
    ));

    public final Setting.NumberSetting placeIntervalMs = register(new Setting.NumberSetting(
            "interval", "Place Interval",
            "Minimum milliseconds between placements (50ms = 20 CPS / 1 per tick).",
            35.0D, 120.0D, 50.0D, 5.0D, "ms"
    ).hint("50ms = smooth 1-block-per-tick bridging without spam flags.", "RightClicker"));

    public final Setting.BoolSetting faceLockHud = register(new Setting.BoolSetting(
            "face_lock", "Face-Lock Indicator",
            "Shows a compact FACE / LOCKED pill beneath your crosshair.",
            true
    ));

    public final Setting.ColorSetting indColor = register(new Setting.ColorSetting(
            "ind_color", "Indicator Color",
            "Accent color for the Face-Lock crosshair pill.",
            0x5ED695, 90, false
    ));

    public final Setting.NumberSetting indOffsetY = register(new Setting.NumberSetting(
            "ind_y", "Indicator Offset Y",
            "Vertical distance below crosshair.",
            8.0D, 42.0D, 14.0D, 1.0D, "px"
    ));

    public final Setting.BoolSetting preview = addPreviewSetting("Shows the Face-Lock indicator beneath your crosshair.");

    private EnumFacing lockedFace = null;
    private boolean holdingNow = false;
    private long lastPlaceMs = 0L;

    public GodPlaceModule() {
        super("god_place", "GodPlace", Category.MOVEMENT,
                "Reliable 2-mode bridging assistant with single-press-and-hold activation.\n\n" +
                "- Strict Face-Lock: Captures the exact face (NORTH/SOUTH/EAST/WEST/UP/DOWN) when you press your hold key. Looking away pauses placement safely; looking back immediately resumes.\n" +
                "- Unrestricted: Smoothly places on any targeted block face without face restrictions.");
    }

    @Override public boolean hasLegitPreset() { return true; }

    @Override
    protected void applyLegitPreset() {
        mode.setIndex(0);
        blocksOnly.set(true);
        placeIntervalMs.set(60.0D);
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        if (!isEnabled() || mc == null || mc.thePlayer == null || mc.currentScreen != null || !(mc instanceof ISlateMinecraft)) {
            lockedFace = null;
            holdingNow = false;
            return;
        }

        boolean held = SlateInput.isBindDown(holdKey.getKeyCode());
        if (!held) {
            lockedFace = null;
            holdingNow = false;
            return;
        }

        holdingNow = true;
        if (blocksOnly.get() && !SlateCombatUtil.isHoldingBlock(mc.thePlayer)) return;
        if (mc.objectMouseOver == null || mc.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return;

        EnumFacing currentFace = mc.objectMouseOver.sideHit;
        if (currentFace == null) return;

        // Mode 0: Strict Face-Lock
        if (mode.getIndex() == 0) {
            if (lockedFace == null) {
                lockedFace = currentFace;
            } else if (currentFace != lockedFace) {
                return; // Paused while looking away; resumes automatically when looking back
            }
        }

        long now = System.currentTimeMillis();
        if (now - lastPlaceMs >= placeIntervalMs.getInt()) {
            ISlateMinecraft access = (ISlateMinecraft) mc;
            access.slate$setRightClickDelayTimer(0);
            access.slate$rightClickMouse();
            lastPlaceMs = now;
        }
    }

    @Override
    public void onDisable() {
        lockedFace = null;
        holdingNow = false;
    }

    @Override
    public void onRender2D(Minecraft mc, int screenW, int screenH, float partialTicks) {
        boolean showPrev = preview.get();
        if (!showPrev && (!isEnabled() || !faceLockHud.get())) return;
        if (mc == null || mc.thePlayer == null) return;

        boolean validHit = SlateCombatUtil.isLookingAtBlock(mc)
                && (!blocksOnly.get() || SlateCombatUtil.isHoldingBlock(mc.thePlayer));
        if (!showPrev && !validHit && !holdingNow) return;

        String faceName = (lockedFace != null) ? lockedFace.getName().toUpperCase()
                : ((validHit && mc.objectMouseOver.sideHit != null) ? mc.objectMouseOver.sideHit.getName().toUpperCase() : "SIDE");
        String text = holdingNow ? ((mode.getIndex() == 0 ? "LOCKED  " : "FREE  ") + faceName) : ("FACE  " + faceName);

        SlateFontRenderer font = SlateFontRenderer.small();
        float tw = font.getStringWidth(text) + 14.0F;
        double x = (screenW - tw) * 0.5D;
        double y = (screenH * 0.5D) + indOffsetY.get();

        int accent = indColor.resolveRgb(0.0F);
        float a = indColor.getOpacity() / 100.0F;
        SlateRender2D.drawRoundedRect(x, y, tw, 13.0D, 4.0D, SlateTheme.withAlpha(SlateTheme.BG_WINDOW, 0.84F * a));
        SlateRender2D.drawRoundedOutline(x, y, tw, 13.0D, 4.0D, 1.0F,
                SlateTheme.withAlpha(holdingNow ? accent : SlateTheme.BORDER_RGB, (holdingNow ? 0.85F : 0.25F) * a));
        font.drawCenteredString(text, screenW * 0.5F, font.centerY((float) y, 13.0F),
                SlateTheme.withAlpha(holdingNow ? accent : SlateTheme.TEXT_PRIMARY, a));
    }
}
