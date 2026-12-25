package dev.capsulearena.arena.network;

import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Each pilot's assists, sent just before the results. Optional, so versions without it can still play together. */
public record RoomAssistsPayload(UUID room, Map<UUID, Integer> assists) implements CustomPacketPayload {
    public static final Type<RoomAssistsPayload> TYPE = new Type<>(ResourceLocation.parse("capsulearena_matches:room_assists"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RoomAssistsPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeUUID(p.room); b.writeVarInt(p.assists.size());
        p.assists.forEach((pilot, count) -> { b.writeUUID(pilot); b.writeVarInt(count); });
    }, b -> {
        var room = b.readUUID(); int size = b.readVarInt();
        if (size < 0 || size > 12) throw new IllegalArgumentException("room assist count");
        var assists = new LinkedHashMap<UUID, Integer>();
        for (int i = 0; i < size; i++) assists.put(b.readUUID(), b.readVarInt());
        return new RoomAssistsPayload(room, assists);
    });
    public RoomAssistsPayload { assists = Map.copyOf(assists); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
