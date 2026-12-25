package dev.capsulearena.arena.network;

import dev.capsulearena.network.*;

import java.util.function.Consumer;
/** Dedicated-server-safe client receiver. */
public final class RoomClientBridge {
    private static Consumer<RoomSnapshotPayload> receiver=ignored -> {};
    public static void install(Consumer<RoomSnapshotPayload> value) {receiver=java.util.Objects.requireNonNull(value);}
    public static void receive(RoomSnapshotPayload value) {receiver.accept(value);}
    private static Consumer<RoomAssistsPayload> assists=ignored -> {};
    public static void installAssists(Consumer<RoomAssistsPayload> value) {assists=java.util.Objects.requireNonNull(value);}
    public static void receive(RoomAssistsPayload value) {assists.accept(value);}
    private RoomClientBridge() {}
}
