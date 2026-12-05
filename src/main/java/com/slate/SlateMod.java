package com.slate;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod(modid = SlateMod.MOD_ID, name = SlateMod.MOD_NAME, version = SlateMod.VERSION, clientSideOnly = true)
public class SlateMod {
    public static final String MOD_ID = "slate";
    public static final String MOD_NAME = "SlateOptimizer";
    public static final String VERSION = "1.0.0";

    public static volatile boolean mixinVerified = false;
    private boolean sentWelcome = false;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        System.out.println("[SlateOptimizer] Stage 0 initialized on 1.8.9 Forge!");
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || sentWelcome) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.thePlayer != null) {
            sentWelcome = true;
            String mixinStatus = mixinVerified ? "\u00A7aOK" : "\u00A7eFallback";
            mc.thePlayer.addChatMessage(new ChatComponentText(
                    "\u00A78[\u00A77Slate.gg\u00A78] \u00A7fStage 0 loaded \u00A78| \u00A77Mixins: " + mixinStatus
            ));
        }
    }
}
