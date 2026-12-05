package com.slate.module.utility;

import com.slate.core.Category;
import com.slate.core.Module;
import com.slate.core.Setting;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client-side privacy nicker: replaces your username locally across chat messages
 * and optionally anonymizes other players without touching network packets.
 */
public class LocalNickerModule extends Module {
    public final Setting.TextSetting spoofedName = register(new Setting.TextSetting(
            "nick_name", "Spoofed Name",
            "Local replacement name (0-16 chars). Backspace clears completely to empty without locking.",
            "SlatePlayer", 16
    ).hint("Clear to empty to disable replacement without turning off the module.", "Parody HUD"));

    public final Setting.BoolSetting applyToChat = register(new Setting.BoolSetting(
            "chat", "Apply to Chat",
            "Replaces your real username inside incoming chat messages locally.",
            true
    ));

    public final Setting.BoolSetting wordBoundary = register(new Setting.BoolSetting(
            "word_guard", "Word-Boundary Guard",
            "Only replaces standalone occurrences of your name rather than substrings inside unrelated words.",
            true
    ));

    public final Setting.BoolSetting hideOtherPlayers = register(new Setting.BoolSetting(
            "hide_others", "Hide Other Players",
            "Replaces other player names in chat with deterministic Player_N aliases.",
            false
    ));

    private static final String[] SAMPLE_NICKS = new String[]{
            "SlatePlayer", "Vexel", "Kairo", "Nori", "Taro", "Sable", "Cinder", "Lyra"
    };

    private final Map<String, String> playerAliases = new HashMap<String, String>();
    private final Random rng = new Random();
    private int aliasCounter = 1;

    public LocalNickerModule() {
        super("local_nicker", "Local Nicker", Category.UTILITY,
                "Client-side username privacy tool that rewrites your name locally in chat and can anonymize other players.\n\n" +
                "- Spoofed Name supports backspacing all the way to empty (\"\") cleanly.");
    }

    public void randomizeNick() {
        String pick = SAMPLE_NICKS[rng.nextInt(SAMPLE_NICKS.length)];
        int suffix = 10 + rng.nextInt(89);
        String candidate = pick + suffix;
        spoofedName.set(candidate.substring(0, Math.min(16, candidate.length())));
    }

    public void resetAliases() {
        playerAliases.clear();
        aliasCounter = 1;
    }

    public void clearAliases() {
        resetAliases();
    }

    public String rewriteText(String input) {
        return sanitizeText(input);
    }

    public String sanitizeText(String input) {
        if (!isEnabled() || input == null || input.isEmpty()) return input;
        Minecraft mc = Minecraft.getMinecraft();
        String result = input;

        String fake = spoofedName.get();
        if (fake != null && !fake.isEmpty() && mc != null && mc.thePlayer != null) {
            String real = mc.thePlayer.getName();
            if (real != null && !real.isEmpty()) {
                result = replaceToken(result, real, fake, wordBoundary.get());
            }
        }

        if (hideOtherPlayers.get() && mc != null && mc.theWorld != null) {
            String selfName = (mc.thePlayer != null) ? mc.thePlayer.getName() : "";
            for (int i = 0; i < mc.theWorld.playerEntities.size(); i++) {
                String other = mc.theWorld.playerEntities.get(i).getName();
                if (other == null || other.isEmpty() || other.equalsIgnoreCase(selfName)) continue;
                String alias = playerAliases.get(other);
                if (alias == null) {
                    alias = "Player_" + (aliasCounter++);
                    playerAliases.put(other, alias);
                }
                result = replaceToken(result, other, alias, wordBoundary.get());
            }
        }

        return result;
    }

    private static String replaceToken(String text, String target, String replacement, boolean boundary) {
        if (!boundary) {
            return text.replace(target, replacement);
        }
        String quoted = Pattern.quote(target);
        Pattern p = Pattern.compile("(?<![A-Za-z0-9_])" + quoted + "(?![A-Za-z0-9_])");
        Matcher m = p.matcher(text);
        return m.replaceAll(Matcher.quoteReplacement(replacement));
    }

    @Override
    public void onDisable() {
        resetAliases();
    }
}
