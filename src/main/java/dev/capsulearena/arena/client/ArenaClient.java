package dev.capsulearena.arena.client;

import dev.capsulearena.api.CombatInput;
import dev.capsulearena.arena.network.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

public final class ArenaClient {
    public static final KeyMapping ROOM_KEY=new KeyMapping("key.capsulearena_matches.open",GLFW.GLFW_KEY_B,"key.categories.capsulearena");
    public static final KeyMapping TAG_KEY=new KeyMapping("key.capsulearena.tag",GLFW.GLFW_KEY_TAB,"key.categories.capsulearena");
    private ArenaClient() {}
    public static void init(IEventBus bus) {
        bus.addListener((RegisterClientReloadListenersEvent event)->event.registerReloadListener(
                (net.minecraft.server.packs.resources.ResourceManagerReloadListener)resources->RoomUi.forgetMissing()));
        bus.addListener((RegisterKeyMappingsEvent event)->{
            event.register(ROOM_KEY);
            event.register(TAG_KEY);
            RoomClientBridge.install(ArenaRoomClient::receive);
            RoomClientBridge.installAssists(ArenaRoomClient::receiveAssists);
            TagClientBridge.install(ArenaTagClient::receive);
            GridClientBridge.install(ArenaGridClient::receive);
            CombatInput.register(ArenaGridClient::key);
            CombatInput.register(ArenaTagClient::key);
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event)->{
            var mc=Minecraft.getInstance();
            while(ROOM_KEY.consumeClick()) if(mc.screen==null && mc.player!=null && mc.level!=null) ArenaRoomClient.open();
            MatchMusicPlayer.tick();
            if(mc.player==null)return;
            ArenaRoomClient.tick();
            ArenaTagClient.tick();
            ArenaGridClient.tick();
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event)->{
            MatchMusicPlayer.reset(); ArenaRoomClient.reset(); ArenaTagClient.reset(); ArenaGridClient.reset();
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,MatchMusicPlayer::select);
        // The battle display would show around the room window.
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Pre event)->{
            if(Minecraft.getInstance().screen instanceof ArenaRoomScreen room && room.hidesHud())event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post event)->{
            if(Minecraft.getInstance().player==null)return;
            // Content without its own deck art gets plain cards.
            if(dev.capsulearena.arena.hud.SourceTagHud.bundled().units().isEmpty()){ DeckCards.render(event.getGuiGraphics());return; }
            ArenaTagHudRenderer.render(event.getGuiGraphics());
            ArenaGridHudRenderer.render(event.getGuiGraphics());
        });
    }
}
