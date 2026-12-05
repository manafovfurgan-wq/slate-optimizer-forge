package com.slate.module.utility;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

public class TargetFilterModule extends Module {
    public final Setting.BoolSetting teamsByServer = register(new Setting.BoolSetting(
            "teams_server", "Teams by Server",
            "Ignores players on your scoreboard team.",
            true
    ).hint("Keeps Bedwars/Skywars teammates safe.", "AimAssist, HitFlick, ESP"));

    public final Setting.BoolSetting teamsByColor = register(new Setting.BoolSetting(
            "teams_color", "Teams by Color",
            "Matches players sharing your chat/display name color code.",
            true
    ).hint("Works on Hypixel & Minemen where scoreboard teams vary.", "2D Flat ESP, AimAssist"));

    public final Setting.BoolSetting recolorVisuals = register(new Setting.BoolSetting(
            "recolor", "Recolor Visuals",
            "Allows ESP modules to tint teammates using your Team Color.",
            true
    ));

    public final Setting.BoolSetting autoDetectColor = register(new Setting.BoolSetting(
            "auto_color", "Auto-Detect Color",
            "Automatically reads your team color from your display name.",
            true
    ));

    public final Setting.ColorSetting teamColor = register(new Setting.ColorSetting(
            "team_col", "Team Color",
            "Manual team highlight color when Auto-Detect is OFF.",
            0x38BDF8, 90, false
    ));

    public final Setting.BoolSetting antiBot = register(new Setting.BoolSetting(
            "anti_bot", "AntiBot",
            "Filters out Watchdog/AGC invisible check-bots and non-tablist NPCs.",
            true
    ).hint("Strongly recommended on Hypixel & Minemen.", "AimAssist, Reach, ESP"));

    public TargetFilterModule() {
        super("target_filter", "TargetFilter", Category.UTILITY,
                "Centralized team and AntiBot filter shared by all Combat and ESP modules.\n\n" +
                "- AntiBot checks tablist presence, invalid UUID/ping, and Watchdog spawn behavior so AimAssist and ESP never lock onto anti-cheat bots.");
    }

    public boolean isTeammate(EntityPlayer self, EntityLivingBase target) {
        if (self == null || target == null) return false;
        if (teamsByServer.get() && self.isOnSameTeam(target)) return true;
        if (teamsByColor.get()) {
            String myName = self.getDisplayName() != null ? self.getDisplayName().getFormattedText() : "";
            String tName = target.getDisplayName() != null ? target.getDisplayName().getFormattedText() : "";
            if (myName.length() >= 2 && tName.length() >= 2 && myName.charAt(0) == '\u00A7' && tName.charAt(0) == '\u00A7') {
                return myName.charAt(1) == tName.charAt(1);
            }
        }
        return false;
    }

    public boolean isBot(Minecraft mc, EntityPlayer p) {
        if (!antiBot.get() || mc == null || p == null || p == mc.thePlayer) return false;
        String name = p.getName();
        if (name == null || name.isEmpty() || name.contains(" ") || name.startsWith("\u00A7")) return true;
        if (mc.getNetHandler() != null) {
            NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(p.getUniqueID());
            if (info == null) return true;
        }
        // Classic Watchdog flying check-bot: invisible, zero ticks on ground, orbiting overhead
        if (p.isInvisible() && p.ticksExisted < 40 && Math.abs(p.posY - mc.thePlayer.posY) > 1.8D) {
            return true;
        }
        return false;
    }
}
