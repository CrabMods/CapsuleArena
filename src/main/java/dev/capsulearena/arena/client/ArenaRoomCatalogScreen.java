package dev.capsulearena.arena.client;

import dev.capsulearena.arena.battle.SourceRoomRoster;
import dev.capsulearena.arena.network.RoomActionPayload;
import dev.capsulearena.arena.network.RoomSnapshotPayload;
import dev.capsulearena.battle.SourceRoomUnitBanks;
import dev.capsulearena.hud.SourceUnitCatalog;
import net.minecraft.client.gui.GuiGraphics;

/** Picks the unit of the player's seat, or of one place in their sortie order. */
public final class ArenaRoomCatalogScreen extends RoomPickerScreen {
    private final int bankSlot;
    public ArenaRoomCatalogScreen(RoomSnapshotPayload snapshot, int slot) {
        super(SourceRoomRoster.deckMode(snapshot.mode()) ? RoomUi.label("rosterSlot", slot + 1) : RoomUi.label("roster"), snapshot,
                SourceUnitCatalog.bundled().entries().stream()
                        .filter(e -> e.catalogEnabled() && !SourceRoomUnitBanks.forms(e.unitId(), snapshot.mode()).isEmpty())
                        .map(SourceUnitCatalog.Entry::unitId).toList(), chosen(snapshot, slot));
        bankSlot = slot;
    }
    private static int chosen(RoomSnapshotPayload snapshot, int slot) {
        var self = net.minecraft.client.Minecraft.getInstance().player.getUUID();
        return snapshot.seats().stream().filter(s -> s.pilot().equals(self) && slot < s.banks().size()).map(s -> s.banks().get(slot)).findFirst().orElse(0);
    }
    public int bankSlot() { return bankSlot; }
    @Override protected int chosen() { return chosen(snapshot, bankSlot); }
    @Override protected String name(int id) { return RoomUi.unitName(id); }
    @Override protected void drawIcon(GuiGraphics g, int id, int x, int y, int size) { RoomUi.portrait(g, id, x, y, size); }
    @Override protected void drawLarge(GuiGraphics g, int id, int x, int y, int w, int h) { RoomUi.unit(g, id, x + w / 2f, y + h, w * .8f, h, 24, opened); }
    @Override protected void choose(int id) {
        var room = ArenaRoomClient.current();
        if (room == null || !room.room().equals(snapshot.room())) return;
        ArenaRoomClient.send(SourceRoomRoster.deckMode(room.mode()) ? RoomActionPayload.Action.SELECT_BANK : RoomActionPayload.Action.SELECT,
                room.room(), room.revision(), id, bankSlot);
    }
}
