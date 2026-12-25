package dev.capsulearena.arena.client;

import dev.capsulearena.arena.network.RoomActionPayload;
import dev.capsulearena.arena.network.RoomSnapshotPayload;
import net.minecraft.client.gui.GuiGraphics;

/** Picks the carrier of the player's seat; the server resolves its values. */
public final class ArenaRoomShipScreen extends RoomPickerScreen {
    public ArenaRoomShipScreen(RoomSnapshotPayload snapshot) { super(RoomUi.label("load"), snapshot, RoomUi.ships(), chosen(snapshot)); }
    private static int chosen(RoomSnapshotPayload snapshot) {
        var self = net.minecraft.client.Minecraft.getInstance().player.getUUID();
        return snapshot.seats().stream().filter(s -> s.pilot().equals(self)).mapToInt(RoomSnapshotPayload.Seat::shipId).findFirst().orElse(0);
    }
    @Override protected int chosen() { return chosen(snapshot); }
    @Override protected String name(int id) { return RoomUi.shipName(id); }
    @Override protected void drawIcon(GuiGraphics g, int id, int x, int y, int size) { RoomUi.ship(g, id, x, y, size, size); }
    @Override protected void drawLarge(GuiGraphics g, int id, int x, int y, int w, int h) { RoomUi.ship(g, id, x, y, w, h); }
    @Override protected void choose(int id) {
        var room = ArenaRoomClient.current();
        if (room != null && room.room().equals(snapshot.room()))
            ArenaRoomClient.send(RoomActionPayload.Action.SELECT_SHIP, room.room(), room.revision(), id, 0);
    }
}
