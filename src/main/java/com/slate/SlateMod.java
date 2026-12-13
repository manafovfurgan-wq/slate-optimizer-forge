package com.slate;

import com.slate.core.Module;
import com.slate.core.SlateClient;
import com.slate.core.SlateInput;
import com.slate.manager.MacroManager;
import com.slate.manager.ProfileManager;
import com.slate.module.animations.HeadPositionFixModule;
import com.slate.module.animations.ParallaxFixModule;
import com.slate.module.combat.AimAssistModule;
import com.slate.module.combat.AutoClickerModule;
import com.slate.module.combat.InstantWTapModule;
import com.slate.module.combat.JumpResetModule;
import com.slate.module.combat.NoHitDelayModule;
import com.slate.module.esp.Esp2DModule;
import com.slate.module.esp.HitboxesModule;
import com.slate.module.esp.InvisibleHitboxModule;
import com.slate.module.esp.ItemEspModule;
import com.slate.module.esp.MobEspModule;
import com.slate.module.esp.NametagsModule;
import com.slate.module.hud.ParodyHudModule;
import com.slate.module.movement.GodPlaceModule;
import com.slate.module.movement.InvWalkModule;
import com.slate.module.movement.NoJumpDelayModule;
import com.slate.module.movement.ToggleSprintModule;
import com.slate.module.utility.LocalNickerModule;
import com.slate.module.utility.PanicModule;
import com.slate.module.utility.ReachModule;
import com.slate.module.utility.TargetFilterModule;
import com.slate.module.visuals.CustomHitColorModule;
import com.slate.module.visuals.NoFireOverlayModule;
import com.slate.module.visuals.TrajectoriesModule;
import com.slate.ui.SlateClickGuiScreen;
import com.slate.ui.SlateFontRenderer;
import com.slate.ui.SlateRender2D;
import com.slate.ui.SlateTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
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
        SlateClient client = SlateClient.get();

        // Combat
        client.registerModule(new AimAssistModule());
        client.registerModule(new AutoClickerModule());
        client.registerModule(new JumpResetModule());
        client.registerModule(new InstantWTapModule());
        client.registerModule(new NoHitDelayModule());

        // Movement
        client.registerModule(new InvWalkModule());
        client.registerModule(new GodPlaceModule());
        client.registerModule(new NoJumpDelayModule());
        client.registerModule(new ToggleSprintModule());

        // ESP
        client.registerModule(new Esp2DModule());
        client.registerModule(new HitboxesModule());
        client.registerModule(new NametagsModule());
        client.registerModule(new InvisibleHitboxModule());
        client.registerModule(new ItemEspModule());
        client.registerModule(new MobEspModule());

        // Visuals
        client.registerModule(new CustomHitColorModule());
        client.registerModule(new NoFireOverlayModule());
        client.registerModule(new TrajectoriesModule());

        // Animations
        client.registerModule(new HeadPositionFixModule());
        client.registerModule(new ParallaxFixModule());

        // Utility & HUD
        client.registerModule(new TargetFilterModule());
        client.registerModule(new LocalNickerModule());
        client.registerModule(new PanicModule());
        client.registerModule(new ReachModule());
        client.registerModule(new ParodyHudModule());

        ProfileManager.get().init();
        MacroManager.get().init();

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
                    "\u00A78[\u00A77Slate.gg\u00A78] \u00A7fStage 5 loaded \u00A78| \u00A77Double-tap \u00A7fP \u00A78| \u00A77Mixins: " + mixinStatus
            ));
        }

        SlateInput.poll(mc);
        MacroManager.get().pollInGame(mc);
        SlateClient.get().onClientTick(mc);
    }

    @SubscribeEvent
    public void onAttackEntity(AttackEntityEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || event.entityPlayer != mc.thePlayer) return;
        Module wtap = SlateClient.get().getModuleById("instant_wtap");
        if (wtap instanceof InstantWTapModule) {
            ((InstantWTapModule) wtap).onPlayerAttack(mc, event.target);
        }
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
        String toast = SlateClient.get().getActiveHudToast();
        if (!toast.isEmpty()) {
            int sw = event.resolution.getScaledWidth();
            SlateFontRenderer font = SlateFontRenderer.small();
            float tw = font.getStringWidth(toast) + 18.0F;
            float tx = (sw - tw) * 0.5F;
            SlateRender2D.drawRoundedRect(tx, 14.0D, tw, 16.0D, 5.0D, SlateTheme.withAlpha(SlateTheme.BG_WINDOW, 0.92F));
            SlateRender2D.drawRoundedOutline(tx, 14.0D, tw, 16.0D, 5.0D, 1.0F, SlateTheme.withAlpha(SlateTheme.activeAccentRgb(0.0F), 0.70F));
            font.drawCenteredString(toast, sw * 0.5F, font.centerY(14.0F, 16.0F), SlateTheme.withAlpha(SlateTheme.TEXT_PRIMARY, 0.96F));
        }
    }

    @SubscribeEvent
    public void onRender3D(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return;
        SlateClient.get().onRender3D(mc, event.partialTicks);
    }

    @SubscribeEvent
    public void onRenderName(RenderLivingEvent.Specials.Pre event) {
        if (!(event.entity instanceof EntityPlayer)) return;
        Module m = SlateClient.get().getModuleById("nametags");
        if (m instanceof NametagsModule && m.isEnabled() && ((NametagsModule) m).hideVanilla.get()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        if (event.message == null) return;
        String formatted = event.message.getFormattedText();
        String unformatted = event.message.getUnformattedText();

        Module lnMod = SlateClient.get().getModuleById("local_nicker");
        if (lnMod instanceof LocalNickerModule && lnMod.isEnabled() && ((LocalNickerModule) lnMod).applyToChat.get()) {
            String rewritten = ((LocalNickerModule) lnMod).rewriteText(formatted);
            if (rewritten != null && !rewritten.equals(formatted)) {
                event.setCanceled(true);
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null && mc.thePlayer != null) {
                    mc.thePlayer.addChatMessage(new ChatComponentText(rewritten));
                }
                return;
            }
        }

        SlateClient.get().onChatMessage(formatted, unformatted);
    }
}
