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
    public final Setting.NumberSetting hSpeed = register(new Setting.NumberSetting("h_speed", "Horizontal Speed", "Smooth yaw tracking speed.", 1.0D, 100.0D, 38.0D, 1.0D, ""));
    public final Setting.NumberSetting vSpeed = register(new Setting.NumberSetting("v_speed", "Vertical Speed", "Optional pitch tracking speed (0 = horizontal only).", 0.0D, 100.0D, 0.0D, 1.0D, ""));
    public final Setting.NumberSetting range = register(new Setting.NumberSetting("range", "Target Range", "Max engagement distance.", 2.5D, 6.5D, 4.2D, 0.1D, "m"));
    public final Setting.NumberSetting maxFov = register(new Setting.NumberSetting("fov", "Max FOV Angle", "Cone around crosshair where tracking activates.", 10.0D, 180.0D, 75.0D, 5.0D, "deg"));
    public final Setting.NumberSetting deadzone = register(new Setting.NumberSetting("deadzone", "Deadzone", "Stops tracking once crosshair is inside target center.", 0.0D, 5.0D, 1.2D, 0.1D, "deg"));
    public final Setting.ModeSetting aimPoint = register(new Setting.ModeSetting("aim_point", "Aim Point", "Center, Nearest Edge, or Multipoint.", 1, "Center", "Nearest Edge", "Multipoint"));
    public final Setting.ModeSetting priority = register(new Setting.ModeSetting("priority", "Target Priority", "How AimAssist picks between enemies.", 0, "Closest Angle", "Closest Distance", "Lowest Health"));
    public final Setting.BoolSetting holdLmb = register(new Setting.BoolSetting("hold_lmb", "Hold LMB Only", "Only guides aim while holding Left Click.", true));
    public final Setting.BoolSetting weaponsOnly = register(new Setting.BoolSetting("weapons", "Weapons Only", "Restricts tracking to swords, axes, and sticks.", true));
    public final Setting.BoolSetting breakBlocksPause = register(new Setting.BoolSetting("break_pause", "Break Blocks Pause", "Pauses AimAssist while mining a block.", true));
    public final Setting.BoolSetting ignoreTeammates = register(new Setting.BoolSetting("ignore_teams", "Ignore Teammates", "Skips players on your team.", true));
    public final Setting.BoolSetting ignoreInvisibles = register(new Setting.BoolSetting("ignore_invis", "Ignore Invisibles", "Skips invisible players.", true));

    private long lastFrameNanos = 0L;

    public AimAssistModule() {
        super("aim_assist", "AimAssist", Category.COMBAT,
                "Frame-delta smooth horizontal/vertical tracking built on native 1.8.9 Forge player rotations.\n\n" +
                "Supports Nearest-Edge hitbox targeting, configurable Deadzone, FOV cone, Break-Blocks pause, and Team/Weapon filters.");
    }

    @Override
    public void onRender3D(Minecraft mc, float partialTicks) {
        long now = System.nanoTime();
        float dt = (lastFrameNanos == 0L) ? 0.016F : Math.min(0.05F, (now - lastFrameNanos) / 1_000_000_000.0F);
        lastFrameNanos = now;

        if (!isEnabled() || mc == null || mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null) return;
        if (holdLmb.get() && !Mouse.isButtonDown(0)) return;
        if (weaponsOnly.get() && !SlateCombatUtil.isHoldingWeapon(mc.thePlayer)) return;
        if (breakBlocksPause.get() && Mouse.isButtonDown(0) && SlateCombatUtil.isLookingAtBlock(mc)) return;

        double eyeX = mc.thePlayer.posX;
        double eyeY = mc.thePlayer.posY + mc.thePlayer.getEyeHeight();
        double eyeZ = mc.thePlayer.posZ;
        double maxR = range.get();
        double fovLimit = maxFov.get();

        float bestYawDiff = 0.0F;
        float bestPitchDiff = 0.0F;
        double bestScore = Double.MAX_VALUE;
        boolean found = false;

        for (EntityPlayer p : mc.theWorld.playerEntities) {
            if (p == null || p == mc.thePlayer || p.isDead || p.getHealth() <= 0.0F) continue;
            if (ignoreTeammates.get() && SlateCombatUtil.isTeammate(mc.thePlayer, p)) continue;
            if (ignoreInvisibles.get() && p.isInvisible()) continue;

            double dist = mc.thePlayer.getDistanceToEntity(p);
            if (dist > maxR || dist < 0.2D) continue;

            AxisAlignedBB bb = p.getEntityBoundingBox();
            double tx = p.posX;
            double ty = bb.minY + (bb.maxY - bb.minY) * 0.65D;
            double tz = p.posZ;

            if (aimPoint.getIndex() == 1 || aimPoint.getIndex() == 2) {
                tx = Math.max(bb.minX + 0.08D, Math.min(bb.maxX - 0.08D, eyeX));
                tz = Math.max(bb.minZ + 0.08D, Math.min(bb.maxZ - 0.08D, eyeZ));
                if (aimPoint.getIndex() == 2) {
                    ty = Math.max(bb.minY + 0.25D, Math.min(bb.maxY - 0.15D, eyeY));
                }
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

            double score = (priority.getIndex() == 0) ? absAngle
                    : (priority.getIndex() == 1 ? dist : p.getHealth());
            if (score < bestScore) {
                bestScore = score;
                bestYawDiff = yawDiff;
                bestPitchDiff = pitchDiff;
                found = true;
            }
        }

        if (!found) return;

        float dzDeg = deadzone.getFloat();
        if (Math.abs(bestYawDiff) > dzDeg) {
            float maxStep = hSpeed.getFloat() * 4.5F * dt;
            float step = Math.max(-maxStep, Math.min(maxStep, bestYawDiff * Math.min(1.0F, 9.0F * dt)));
            mc.thePlayer.rotationYaw += step;
        }
        if (vSpeed.getFloat() > 0.5F && Math.abs(bestPitchDiff) > dzDeg) {
            float maxV = vSpeed.getFloat() * 3.2F * dt;
            float vStep = Math.max(-maxV, Math.min(maxV, bestPitchDiff * Math.min(1.0F, 7.0F * dt)));
            mc.thePlayer.rotationPitch = Math.max(-90.0F, Math.min(90.0F, mc.thePlayer.rotationPitch + vStep));
        }
    }
}
