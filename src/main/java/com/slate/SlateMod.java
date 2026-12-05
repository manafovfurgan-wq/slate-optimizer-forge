// ... existing code ...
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
import com.slate.module.utility.LocalNickerModule;
import com.slate.module.utility.PanicModule;
import com.slate.module.utility.TargetFilterModule;
import com.slate.module.visuals.CustomHitColorModule;
// ... existing code ...
        // Animations
        client.registerModule(new HeadPositionFixModule());
        client.registerModule(new ParallaxFixModule());

        // Utility
        client.registerModule(new TargetFilterModule());
        client.registerModule(new LocalNickerModule());
        client.registerModule(new PanicModule());

        // HUD
        client.registerModule(new ParodyHudModule());

        ProfileManager.get().init();
        MacroManager.get().init();

        SlateInput.setMenuOpenAction(new Runnable() {
// ... existing code ...
        SlateInput.poll(mc);
        MacroManager.get().pollInGame(mc);
        SlateClient.get().onClientTick(mc);
    }

// ... existing existing code ...
    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        if (event.message == null) return;
        String formatted = event.message.getFormattedText();
        String unformatted = event.message.getUnformattedText();

        Module lnMod = SlateClient.get().getModuleById("local_nicker");
        if (lnMod instanceof LocalNickerModule && lnMod.isEnabled() && ((LocalNickerModule) lnMod).applyToChat.get()) {
            String rewritten = ((LocalNickerModule) lnMod).sanitizeText(formatted);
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
