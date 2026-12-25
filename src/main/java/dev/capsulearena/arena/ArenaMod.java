package dev.capsulearena.arena;

import dev.capsulearena.api.CombatModes;
import dev.capsulearena.api.PracticeMatch;
import dev.capsulearena.arena.battle.*;
import dev.capsulearena.arena.network.*;
import dev.capsulearena.battle.SourceBattleMatchController;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(ArenaMod.ID)
public final class ArenaMod {
    public static final String ID="capsulearena_matches";
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID,path); }
    private static String name(int mode,boolean personal){
        return switch(mode){
            case 1 -> personal ? "personal" : "time";
            case 3 -> "death";
            case 6 -> "grid";
            case 7 -> "tag";
            case 9 -> "leader";
            default -> throw new IllegalArgumentException("Unknown arena mode "+mode);
        };
    }
    public ArenaMod(IEventBus modBus){
        CombatModes.register(id("time"),(level,seconds,n)->new SourceTimeMatchController(level,1,seconds,n),SourceRoomService::isMember);
        CombatModes.register(id("personal"),SourcePersonalMatchController::new,p->false);
        CombatModes.register(id("death"),(level,seconds,n)->new SourceDeathMatchController(level,3,seconds,n),p->false);
        CombatModes.register(id("grid"),SourceGridMatchController::new,p->false);
        CombatModes.register(id("tag"),SourceTagMatchController::new,p->false);
        CombatModes.register(id("leader"),(level,seconds,n)->new SourceLeaderMatchController(level,seconds,n,level.random.nextInt()),p->false);
        modBus.addListener(ArenaMod::registerPayloads);
        NeoForge.EVENT_BUS.addListener(SourceRoomService::onLevelTick);
        NeoForge.EVENT_BUS.addListener(SourceRoomService::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(SourceRoomService::onUnitDamaged);
        NeoForge.EVENT_BUS.addListener(SourceRoomService::onUnitDefeated);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event)->{
            if(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)SourceRoomService.forget(player);
        });
        if(FMLEnvironment.dist==Dist.CLIENT) dev.capsulearena.arena.client.ArenaClient.init(modBus);
    }
    public static SourceBattleMatchController create(ServerLevel level,int mode,boolean personal,int seconds,int count) {
        return mode==11 ? PracticeMatch.create(level,seconds,2*count)
                : CombatModes.create(id(name(mode,personal)),level,seconds,count);
    }
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(GridSelectPayload.TYPE,GridSelectPayload.STREAM_CODEC,
                (payload,context)->context.enqueueWork(()->{
                    if(context.player() instanceof net.minecraft.server.level.ServerPlayer player)
                        dev.capsulearena.arena.battle.SourceGridNetwork.handle(player,payload);
                })
        ).playToClient(GridSnapshotPayload.TYPE,GridSnapshotPayload.STREAM_CODEC,
                (payload,context)->context.enqueueWork(()->GridClientBridge.receive(payload))
        ).playToServer(TagSelectPayload.TYPE,TagSelectPayload.STREAM_CODEC,
                (payload,context)->context.enqueueWork(()->{
                    if(context.player() instanceof net.minecraft.server.level.ServerPlayer player)
                        dev.capsulearena.arena.battle.SourceTagNetwork.handle(player,payload);
                })
        ).playToClient(TagSnapshotPayload.TYPE,TagSnapshotPayload.STREAM_CODEC,
                (payload,context)->context.enqueueWork(()->TagClientBridge.receive(payload))
        ).playToServer(RoomActionPayload.TYPE,RoomActionPayload.STREAM_CODEC,
                (payload,context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player)
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                                dev.capsulearena.arena.battle.SourceRoomService.handle(player,payload));
                })
        ).playToClient(RoomSnapshotPayload.TYPE,RoomSnapshotPayload.STREAM_CODEC,
                (payload,context) -> context.enqueueWork(() -> RoomClientBridge.receive(payload))
        );
        event.registrar("1").optional().playToClient(RoomAssistsPayload.TYPE,RoomAssistsPayload.STREAM_CODEC,
                (payload,context) -> context.enqueueWork(() -> RoomClientBridge.receive(payload)));
    }
}
