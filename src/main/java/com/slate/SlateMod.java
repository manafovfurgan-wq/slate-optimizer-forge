package com.slate;

import com.slate.core.SlateClient;
import com.slate.core.SlateInput;
import com.slate.manager.ProfileManager;
import com.slate.module.movement.ToggleSprintModule;
import com.slate.ui.SlateClickGuiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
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
        // Register initial Movement module for Stage 2 live UI inspection
        SlateClient.get().registerModule(new ToggleSprintModule());

        ProfileManager.get().init();

        SlateInput.setMenuOpenAction(new Runnable() {
            @Override
            public void run() {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null && mc.currentScreen == null) {
                    mc.displayGuiScreen(new SlateClickGuiScreen());
                }
            }
        });

        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return;

        if (!sentWelcome) {
            sentWelcome = true;
            String mixinStatus = mixinVerified ? "\u00A7aOK" : "\u00A7eFallback";
            mc.thePlayer.addChatMessage(new ChatComponentText(
                    "\u00A78[\u00A77Slate.gg\u00A78] \u00A7fStage 2 UI loaded \u00A78| \u00A77Double-tap \u00A7fP \u00A77to open \u00A78| \u00A77Mixins: " + mixinStatus
            ));
        }

        SlateInput.poll(mc);
        SlateClient.get().onClientTick(mc);
    }

    @SubscribeEvent
    public void onRender2D(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.TEXT) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return;
        SlateClient.get().onRender2D(
                mc,
                event.resolution.getScaledWidth(),
                event.resolution.getScaledHeight(),
                event.partialTicks
        );
    }

    @SubscribeEvent
    public void onRender3D(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return;
        SlateClient.get().onRender3D(mc, event.partialTicks);
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        if (event.message == null) return;
        SlateClient.get().onChatMessage(
                event.message.getFormattedText(),
                event.message.getUnformattedText()
        );
    }
}
