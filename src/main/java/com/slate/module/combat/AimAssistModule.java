package com.slate.module.combat;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import com.slate.core.SlateCombatUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Mouse;

public class AimAssistModule extends Module {
    public final Setting.ModeSetting mode = register(new Setting.ModeSetting(
            "mode", "Mode",
            "Adaptive eases smoothly as crosshair nears target; Linear turns at a constant rate.",
            0, "Adaptive", "Linear"
    ).hint("Adaptive feels most natural and avoids sudden snaps.", "AutoClicker, WTap"));

    public final Setting.BoolSetting requireMouseDown = register(new Setting.BoolSetting(
            "req_lmb", "Require Mouse Down",
            "Only assists aim while holding Left Click.",
            true
    ));

    public final Setting.BoolSetting strafeIncrease = register(new Setting.BoolSetting(
            "strafe_inc", "Strafe Increase",
            "Slightly boosts horizontal tracking while strafing A/D.",
            false
    ));

    public final Setting.BoolSetting checkBlockBreak = register(new Setting.BoolSetting(
            "break_pause", "Check Block Break",
            "Pauses AimAssist while mining a block or bed.",
            true
    ));

    public final Setting.BoolSetting aimVertically = register(new Setting.BoolSetting(
            "aim_vert", "Aim Vertically",
            "Enables vertical pitch assistance in addition to horizontal yaw.",
            false
    ));

    public final Setting.NumberSetting hSpeed = register(new Setting.NumberSetting(
            "h_speed", "Horizontal Speed",
            "Smooth yaw tracking speed.",
            1.0D, 100.0D, 24.0D, 1.0D, ""
    ).hint("14-26 is ideal for Legit/Hypixel; higher feels snappier.", "TargetFilter"));

    public final Setting.NumberSetting vSpeed = register(new Setting.NumberSetting(
            "v_speed", "Vertical Speed",
            "Pitch tracking speed when Aim Vertically is ON.",
            1.0D, 100.0D, 12.0D, 1.0D, ""
    ));

    public final Setting.NumberSetting maxAngle = register(new Setting.NumberSetting(
            "max_angle", "Max Angle",
            "FOV cone around crosshair where AimAssist activates.",
            10.0D, 180.0D, 90.0D, 5.0D, "deg"
    ));

    public final Setting.NumberSetting distance = register(new Setting.NumberSetting(
            "distance", "Distance",
            "Maximum enemy tracking distance.",
            2.0D, 6.5D, 4.2D, 0.1D, "m"
    ));

    public final Setting.NumberSetting deadzone = register(new Setting.NumberSetting(
            "deadzone", "Deadzone",
            "Stops turning once crosshair is inside target center.",
            0.0D, 5.0D, 1.4D, 0.1D, "deg"
    ));

    public final Setting.BoolSetting limitItems = register(new Setting.BoolSetting(
            "limit_items", "Limit to Items",
            "Only tracks when holding an Allowed Item (or weapons if empty).",
            true
    ));

    public final Setting.ItemListSetting allowedItems = register(new Setting.ItemListSetting(
            "allowed_items", "Allowed Items",
            "Items that allow AimAssist to activate.",
            "sword", "axe", "stick"
    ));

    public final Setting.ModeSetting targetArea = register(new Setting.ModeSetting(
            "target_area", "Target Area",
            "Which point on the enemy hitbox to aim toward.",
            1, "Center", "Nearest Edge", "Multipoint", "Head"
    ));

    public final Setting.ModeSetting targetMode = register(new Setting.ModeSetting(
            "target_mode", "Target Mode",
            "Priority rule when multiple enemies are in range.",
            0, "Yaw", "Closest", "Health"
    ));

    public final Setting.BoolSetting ignoreTeammates = register(new Setting.BoolSetting("ignore_teams", "Ignore Teammates", "Skips teammates via TargetFilter.", true));
    public final Setting.BoolSetting ignoreInvisibles = register(new Setting.BoolSetting("ignore_invis", "Ignore Invisibles", "Skips invisible players.", true));

    private long lastFrameNanos = 0L;

    // Leftover rotation smaller than one sensitivity step, carried into the next frame so slow tracking never rounds to zero.
    private float yawCarry = 0.0F;
    private float pitchCarry = 0.0F;

    public AimAssistModule() {
        super("aim_assist", "AimAssist", Category.COMBAT,
                "Smooth sensitivity-quantized (GCD) aim assistance that respects your exact Minecraft mouse sensitivity.\n\n" +
                "Supports Adaptive/Linear curves, Strafe Increase, Vertical toggle, Target Area (Center/Nearest Edge/Multipoint/Head), and TargetFilter AntiBot.");
    }

    @Override public boolean hasLegitPreset() { return true; }

    @Override
    protected void applyLegitPreset() {
        mode.setIndex(0); // Adaptive
        requireMouseDown.set(true);
        strafeIncrease.set(false);
        checkBlockBreak.set(true);
        aimVertically.set(false);
        hSpeed.set(18.0D);
        maxAngle.set(75.0D);
        distance.set(3.8D);
        deadzone.set(1.8D);
        targetArea.setIndex(1); // Nearest Edge
    }

    @Override
    public void onDisable() {
        resetCarry();
    }

    private void resetCarry() {
        yawCarry = 0.0F;
        pitchCarry = 0.0F;
    }

    /** Applies a step on the sensitivity grid and remembers what was left over. */
    private float stepWithCarry(Minecraft mc, float raw, boolean yawAxis) {
        float carry = yawAxis ? yawCarry : pitchCarry;
        if (carry != 0.0F && Math.signum(carry) != Math.signum(raw)) carry = 0.0F;

        float total = raw + carry;
        float applied = SlateCombatUtil.applyGcd(mc, total);
        float left = total - applied;

        float gcd = SlateCombatUtil.getGcdStep(mc);
        if (gcd > 0.0F) left = Math.max(-gcd, Math.min(gcd, left));

        if (yawAxis) yawCarry = left;
        else pitchCarry = left;
        return applied;
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        long now = System.nanoTime();
        float dt = (lastFrameNanos == 0L) ? 0.016F : Math.min(0.05F, (now - lastFrameNanos) / 1_000_000_000.0F);
        lastFrameNanos = now;

        if (!isEnabled() || mc == null || mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null) {
            resetCarry();
            return;
        }
        if (requireMouseDown.get() && !Mouse.isButtonDown(0)) {
            resetCarry();
            return;
        }
        if (checkBlockBreak.get() && Mouse.isButtonDown(0) && SlateCombatUtil.isLookingAtBlock(mc)) {
            resetCarry();
            return;
        }

        if (limitItems.get()) {
            boolean ok = allowedItems.size() > 0
                    ? SlateCombatUtil.matchesItemList(mc.thePlayer.getHeldItem(), allowedItems)
                    : SlateCombatUtil.isHoldingWeapon(mc.thePlayer);
            if (!ok) {
                resetCarry();
                return;
            }
        }

        double eyeX = mc.thePlayer.posX;
        double eyeY = mc.thePlayer.posY + mc.thePlayer.getEyeHeight();
        double eyeZ = mc.thePlayer.posZ;
        double maxR = distance.get();
        double fovLimit = maxAngle.get();

        float bestYawDiff = 0.0F;
        float bestPitchDiff = 0.0F;
        double bestScore = Double.MAX_VALUE;
        boolean found = false;

        for (EntityPlayer p : mc.theWorld.playerEntities) {
            if (p == null || p == mc.thePlayer || p.isDead || p.getHealth() <= 0.0F) continue;
            if (SlateCombatUtil.isBot(mc, p)) continue;
            if (ignoreTeammates.get() && SlateCombatUtil.isTeammate(mc.thePlayer, p)) continue;
            if (ignoreInvisibles.get() && p.isInvisible()) continue;

            double dist = mc.thePlayer.getDistanceToEntity(p);
            if (dist > maxR || dist < 0.25D) continue;

            AxisAlignedBB bb = p.getEntityBoundingBox();
            double tx = p.posX;
            double ty = bb.minY + (bb.maxY - bb.minY) * 0.62D;
            double tz = p.posZ;

            int area = targetArea.getIndex();
            if (area == 1 || area == 2) {
                tx = Math.max(bb.minX + 0.08D, Math.min(bb.maxX - 0.08D, eyeX));
                tz = Math.max(bb.minZ + 0.08D, Math.min(bb.maxZ - 0.08D, eyeZ));
                if (area == 2) ty = Math.max(bb.minY + 0.25D, Math.min(bb.maxY - 0.15D, eyeY));
            } else if (area == 3) {
                ty = bb.maxY - 0.18D;
            }

            double dx = tx - eyeX;
            double dy = ty - eyeY;
            double dz = tz - eyeZ;
            double horiz = Math.sqrt(dx * dx + dz * dz);

            float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
            float targetPitch = (float) (-Math.toDegrees(Math.atan2(dy, horiz)));

            float yawDiff = MathHelper.wrapAngleTo180_float(targetYaw - mc.thePlayer.rotationYaw);
            float pitchDiff = targetPitch - mc.thePlayer.rotationPitch;
            double absAngle = Math.abs(yawDiff);
            if (absAngle > fovLimit) continue;

            double score = (targetMode.getIndex() == 0) ? absAngle
                    : (targetMode.getIndex() == 1 ? dist : p.getHealth());
            if (score < bestScore) {
                bestScore = score;
                bestYawDiff = yawDiff;
                bestPitchDiff = pitchDiff;
                found = true;
            }
        }

        if (!found) {
            resetCarry();
            return;
        }

        float strafeMult = (strafeIncrease.get() && Math.abs(mc.thePlayer.moveStrafing) > 0.05F) ? 1.25F : 1.0F;
        float dzDeg = deadzone.getFloat();

        float yawStep = 0.0F;
        float pitchStep = 0.0F;

        if (Math.abs(bestYawDiff) > dzDeg) {
            float maxStep = hSpeed.getFloat() * 3.8F * strafeMult * dt;
            float rawStep = (mode.getIndex() == 0)
                    ? bestYawDiff * Math.min(1.0F, (hSpeed.getFloat() * 0.22F) * strafeMult * dt)
                    : Math.signum(bestYawDiff) * maxStep;
            rawStep = Math.max(-maxStep, Math.min(maxStep, rawStep));
            yawStep = stepWithCarry(mc, rawStep, true);
        } else {
            yawCarry = 0.0F;
        }

        if (aimVertically.get() && Math.abs(bestPitchDiff) > dzDeg) {
            float maxV = vSpeed.getFloat() * 2.8F * dt;
            float rawV = (mode.getIndex() == 0)
                    ? bestPitchDiff * Math.min(1.0F, (vSpeed.getFloat() * 0.18F) * dt)
                    : Math.signum(bestPitchDiff) * maxV;
            rawV = Math.max(-maxV, Math.min(maxV, rawV));
            pitchStep = stepWithCarry(mc, rawV, false);
        } else {
            pitchCarry = 0.0F;
        }

        if (yawStep != 0.0F || pitchStep != 0.0F) {
            SlateCombatUtil.addRotation(mc.thePlayer, yawStep, pitchStep);
        }
    }
}
