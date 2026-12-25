package dev.capsulearena.arena.client;

import dev.capsulearena.arena.battle.SourceRoomRoster;
import dev.capsulearena.arena.network.RoomActionPayload.Action;
import dev.capsulearena.arena.network.RoomSnapshotPayload;
import dev.capsulearena.arena.network.RoomSnapshotPayload.Seat;
import dev.capsulearena.client.hud.ArenaPersonaHudRenderer;
import dev.capsulearena.data.UnitRegistry;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** A joined room: who stands where before the launch, the score during the match, and its results.
 * Escape only closes the window; leaving has its own button and Backspace. */
public final class ArenaRoomScreen extends RoomWindow {
    private static final int ROWS = 6, ROW = 12, DECK = 100, BANKS = 4;
    private RoomSnapshotPayload snapshot;
    private int listTop, listWidth;

    public ArenaRoomScreen(RoomSnapshotPayload snapshot) {
        super(RoomUi.label(RoomUi.modeKey(snapshot.mode(), snapshot.roomType())));
        this.snapshot = snapshot;
    }
    public RoomSnapshotPayload snapshot() { return snapshot; }
    void refresh(RoomSnapshotPayload next) {
        boolean stage = next.phase() != snapshot.phase();
        snapshot = next;
        if (stage) RoomUi.forgetMissing();
        rebuildWidgets();
    }
    @Override protected int status() { return snapshot.status(); }
    /** During and after a match the battle display would show behind the window. */
    boolean hidesHud() { return snapshot.phase() >= 2; }

    private Seat own() { return snapshot.seats().stream().filter(s -> s.pilot().equals(self())).findFirst().orElse(null); }
    private boolean host() { return snapshot.host().equals(self()); }
    private boolean lobby() { return snapshot.phase() == 0; }
    private boolean results() { return snapshot.phase() == 3; }
    private boolean solo() { return snapshot.roomType() == 1; }
    private boolean practice() { return snapshot.mode() == 11; }
    private boolean deck() { return SourceRoomRoster.deckMode(snapshot.mode()); }
    private void send(Action action, int value, int team) {
        if (!ArenaRoomClient.waiting()) ArenaRoomClient.send(action, snapshot.room(), snapshot.revision(), value, team);
    }

    @Override protected void layout() {
        place(Math.clamp(width - 8, 304, 420), Math.clamp(height - 26, 214, 290), 0);
        listTop = top + panelHeight - 28 - ROWS * ROW - 6;
        listWidth = (panelWidth - 16 - (deck() ? DECK + 8 : 8)) / 2;
        var seat = own();
        if (seat == null) return;
        int y = top + panelHeight - 26, x = left + 8, end = left + panelWidth - 8;
        button("leave", x, y, 66, RoomUi.label("leave"), () -> send(Action.LEAVE, 0, 0));
        if (!lobby()) {
            boolean replay = results() && host();
            button(replay ? "replay" : "close", end - 90, y, 90, RoomUi.label(replay ? "replay" : "close"),
                    replay ? () -> send(Action.REPLAY, 0, 0) : this::onClose);
            return;
        }
        button("start", end - 90, y, 90, RoomUi.label(host() ? "start" : seat.ready() ? "unready" : "ready"),
                () -> send(host() ? Action.START : Action.READY, seat.ready() ? 0 : 1, 0));
        int free = end - 90 - 4 - (x + 70);
        if (deck()) {
            int dx = left + (panelWidth - DECK) / 2;
            for (int i = 0; i < Math.min(BANKS, seat.banks().size() + 1); i++) {
                int slot = i;
                control("bank-" + (i + 1), new SlotButton(dx + 4 + i * 23, listTop, 23, i < seat.banks().size() ? RoomUi.label("unit", i + 1,
                        RoomUi.unitName(seat.banks().get(i))) : RoomUi.label("add"), () -> chooseUnit(slot)));
            }
            control("ship", new SlotButton(dx + 4, listTop + 27, 23, seat.shipId() == 0 ? RoomUi.label("load")
                    : Component.literal(RoomUi.shipName(seat.shipId())), () -> minecraft.setScreen(new ArenaRoomShipScreen(snapshot))));
            button("clear", dx + 4, listTop + 53, 92, RoomUi.label("clear"), () -> send(Action.REMOVE_LAST_BANK, 0, 0)).active = seat.banks().size() > 1;
        } else {
            boolean level = practice() && host();
            int half = level ? (free - 4) / 2 : free;
            button("unit", x + 70, y, half, RoomUi.label("switch"), () -> chooseUnit(0));
            if (level) button("difficulty", x + 74 + half, y, free - half - 4, RoomUi.label(difficulty()), this::nextDifficulty);
        }
    }
    private String difficulty() { return List.of("easy", "medium", "hard").get(snapshot.aiDifficulty()); }
    private void nextDifficulty() { send(Action.AI_DIFFICULTY, (snapshot.aiDifficulty() + 1) % 3, 0); }
    private void chooseUnit(int slot) { minecraft.setScreen(new ArenaRoomCatalogScreen(snapshot, slot)); }

    @Override protected void drawContents(GuiGraphics g, int mouseX, int mouseY, float partial) {
        String name = title.getString();
        text(g, name, left + 8, top + 6, panelWidth / 2, RoomUi.LABEL);
        if (results()) { drawResults(g); return; }
        String note = lobby() ? RoomUi.text("inside", snapshot.seats().size()) : RoomUi.text("ongoing");
        text(g, note, left + panelWidth - 8 - font.width(note), top + 6, panelWidth / 2, RoomUi.FAINT);
        drawStage(g);
        if (solo()) {
            for (int side = 0; side < 2; side++) drawList(g, side, snapshot.seats().stream().skip(side * ROWS).limit(ROWS).toList(), 0, mouseX, mouseY);
        } else for (int side = 0; side < 2; side++) {
            int team = side + 1;
            drawList(g, side, snapshot.seats().stream().filter(s -> s.team() == team).toList(), team, mouseX, mouseY);
        }
        if (deck()) drawDeck(g);
    }

    private int stageTop() { return top + 17; }
    private int stageHeight() { return listTop - 14 - stageTop(); }
    /** Every pilot's unit: the first team stands on the left, the second on the right. */
    private void drawStage(GuiGraphics g) {
        int x = left + 8, w = panelWidth - 16, h = stageHeight(), floor = RoomUi.bay(g, x, stageTop(), w, h, 20);
        var places = places();
        g.enableScissor(x + 1, stageTop() + 1, x + w - 1, stageTop() + h - 1);
        for (var place : places) {
            int color = RoomUi.teamColor(place.seat.team());
            g.fill(Math.round(place.x - place.w / 2) + 2, floor + 8, Math.round(place.x + place.w / 2) - 2, floor + 9, color);
            RoomUi.unit(g, place.seat.unit(), place.x, floor + 7, place.w, h - 28, place.yaw, opened);
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        for (var place : places) centered(g, RoomUi.pilotName(place.seat.pilot()), Math.round(place.x), floor + 11, Math.round(place.w) - 2,
                place.seat.pilot().equals(self()) ? 0xFFFFA0 : 0xFFFFFF, true);
        g.pose().popPose();
        g.disableScissor();
    }
    private record Place(Seat seat, float x, float w, float yaw) {}
    private List<Place> places() {
        var result = new ArrayList<Place>();
        float x = left + 10, w = panelWidth - 20;
        if (solo()) {
            float step = Math.min(72, w / Math.max(1, snapshot.seats().size())), start = x + (w - step * snapshot.seats().size()) / 2;
            for (var seat : snapshot.seats()) result.add(new Place(seat, start + step * (result.size() + .5f), step, 12));
            return result;
        }
        for (int team = 1; team <= 2; team++) {
            int side = team;
            var seats = snapshot.seats().stream().filter(s -> s.team() == side).toList();
            float half = w / 2 - 4, step = Math.min(72, half / Math.max(1, seats.size())), from = team == 1 ? x : x + w - half;
            float start = from + (half - step * seats.size()) / 2;
            for (int i = 0; i < seats.size(); i++) result.add(new Place(seats.get(i), start + step * (i + .5f), step, team == 1 ? 24 : -24));
        }
        return result;
    }

    private int listLeft(int side) { return side == 0 ? left + 8 : left + panelWidth - 8 - listWidth; }
    private boolean canSwitch(int team) {
        var seat = own();
        return lobby() && team != 0 && !practice() && seat != null && seat.team() != team;
    }
    private void drawList(GuiGraphics g, int side, List<Seat> seats, int team, int mouseX, int mouseY) {
        int x = listLeft(side), h = ROWS * ROW;
        boolean bots = practice() && team == 2;
        if (team != 0) {
            g.fill(x, listTop - 10, x + 3, listTop - 3, RoomUi.teamColor(team));
            String score = snapshot.phase() == 2 ? "  " + (team == 1 ? snapshot.stars1() : snapshot.stars2()) + " ★" : "";
            text(g, bots ? RoomUi.text("bots") : RoomUi.text("team" + team) + score, x + 6, listTop - 11, listWidth - 6, RoomUi.LABEL);
        } else if (side == 0) text(g, RoomUi.text("players"), x, listTop - 11, listWidth, RoomUi.LABEL);
        RoomUi.slot(g, x, listTop - 1, listWidth, h + 2);
        if (bots) {
            // One bot per pilot, at the level the host picked.
            for (int i = 0; i < snapshot.seats().stream().filter(s -> s.team() == 1).count(); i++)
                g.drawString(font, clip(RoomUi.text("bot") + "  " + RoomUi.text(difficulty()), listWidth - 6), x + 4, listTop + 2 + i * ROW, RoomUi.WHITE);
            return;
        }
        for (int i = 0; i < Math.min(ROWS, seats.size()); i++) {
            var seat = seats.get(i);
            int y = listTop + i * ROW;
            if (seat.pilot().equals(self())) g.fill(x + 1, y, x + listWidth - 1, y + ROW, 0x50FFFFFF);
            var info = minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(seat.pilot());
            if (info != null) PlayerFaceRenderer.draw(g, info.getSkin(), x + 3, y + 2, 8);
            else g.fill(x + 3, y + 2, x + 11, y + 10, 0xFF6B6B6B);
            boolean leads = seat.pilot().equals(snapshot.host());
            String state = snapshot.phase() == 2 ? "" : RoomUi.text(leads ? "host" : seat.ready() ? "ready" : "waiting");
            int room = listWidth - 18 - font.width(state);
            g.drawString(font, clip(RoomUi.pilotName(seat.pilot()), room), x + 14, y + 2, RoomUi.WHITE);
            g.drawString(font, state, x + listWidth - 3 - font.width(state), y + 2, leads ? 0xFFD860 : seat.ready() ? 0x90FF90 : 0xD0D0D0);
        }
        if (canSwitch(team) && seats.size() < ROWS && over(x, listTop, listWidth, h, mouseX, mouseY)) {
            int y = listTop + seats.size() * ROW;
            g.fill(x + 1, y, x + listWidth - 1, y + ROW, 0x80FFFFFF);
            centered(g, RoomUi.text("team"), x + listWidth / 2, y + 2, listWidth, RoomUi.LABEL, false);
        }
    }
    private void drawDeck(GuiGraphics g) {
        var seat = own();
        if (seat == null) return;
        int x = left + (panelWidth - DECK) / 2 + 4;
        text(g, RoomUi.text("deck"), x, listTop - 11, DECK - 8, RoomUi.LABEL);
        for (int i = 0; i < BANKS; i++) {
            int sx = x + i * 23;
            if (!lobby() || i > seat.banks().size()) RoomUi.slot(g, sx, listTop, 23, 23);
            if (i < seat.banks().size()) RoomUi.portrait(g, seat.banks().get(i), sx + 1, listTop + 1, 21);
            else if (lobby() && i == seat.banks().size()) centered(g, "+", sx + 12, listTop + 8, 20, RoomUi.WHITE, true);
        }
        if (!lobby()) RoomUi.slot(g, x, listTop + 27, 23, 23);
        if (seat.shipId() != 0) RoomUi.ship(g, seat.shipId(), x + 1, listTop + 28, 21, 21);
        else centered(g, "+", x + 12, listTop + 35, 20, RoomUi.WHITE, true);
        text(g, seat.shipId() == 0 ? RoomUi.text("load") : RoomUi.shipName(seat.shipId()), x + 26, listTop + 35, DECK - 34,
                seat.shipId() == 0 ? RoomUi.RED : RoomUi.LABEL);
    }
    @Override protected void drawTooltips(GuiGraphics g, int mouseX, int mouseY) {
        if (results()) return;
        for (var place : places()) if (over(Math.round(place.x - place.w / 2), stageTop(), Math.round(place.w), stageHeight(), mouseX, mouseY)) {
            var lines = new ArrayList<Component>();
            lines.add(Component.literal(RoomUi.pilotName(place.seat.pilot())));
            for (int unit : place.seat.banks()) lines.add(Component.literal(RoomUi.unitName(unit)).withStyle(ChatFormatting.GRAY));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
        for (var child : children()) if (child instanceof SlotButton b && b.isHovered()) g.renderTooltip(font, b.getMessage(), mouseX, mouseY);
    }

    private void drawResults(GuiGraphics g) {
        var own = own();
        if (own == null) return;
        String outcome = solo() ? own.rank() == 1 ? "win" : "place" : snapshot.winner() == 0 ? "tie" : snapshot.winner() == own.team() ? "win" : "loss";
        int color = outcome.equals("win") ? 0xFFD860 : outcome.equals("loss") ? 0xFF8A7A : 0xFFFFFF;
        int bay = panelWidth * 32 / 100, x = left + 8, y = top + 17, h = panelHeight - 17 - 32, floor = RoomUi.bay(g, x, y, bay, h, 26);
        g.enableScissor(x + 1, y + 1, x + bay - 1, y + h - 1);
        RoomUi.unit(g, own.unit(), x + bay / 2f, floor + 9, bay, h - 62, 20, opened);
        g.disableScissor();
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        g.pose().pushPose();
        String shout = RoomUi.text(outcome, own.rank());
        float scale = Math.min(2, (bay - 6f) / font.width(shout));
        g.pose().translate(x + bay / 2f, y + 6, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, shout, 0, 0, color);
        g.pose().popPose();
        centered(g, RoomUi.unitName(own.unit()), x + bay / 2, floor + 14, bay - 6, RoomUi.WHITE, true);
        drawBadges(g, own.unit(), x + 2, y + 26, bay - 4);
        g.pose().popPose();

        int tx = x + bay + 8, tw = left + panelWidth - 8 - tx, ty = y;
        if (!solo()) {
            String one = RoomUi.text("team1") + "  " + snapshot.stars1(), two = snapshot.stars2() + "  " + (practice() ? RoomUi.text("bots") : RoomUi.text("team2"));
            int middle = tx + tw / 2;
            g.drawString(font, one, middle - 8 - font.width(one), ty, RoomUi.TEAM_ONE, false);
            centered(g, ":", middle, ty, 10, RoomUi.LABEL, false);
            g.drawString(font, two, middle + 8, ty, RoomUi.TEAM_TWO, false);
            ty += 13;
        }
        var heads = List.of("stars", "kills", "assists", "deaths");
        int number = Math.max(27, heads.stream().mapToInt(key -> font.width(RoomUi.text(key))).max().orElse(0) + 5), names = tw - number * 4 - 4;
        for (int i = 0; i < 4; i++) centered(g, RoomUi.text(heads.get(i)), tx + names + number * i + number / 2, ty, number + 2, RoomUi.FAINT, false);
        ty += 11;
        int rows = Math.max(1, snapshot.seats().size()), step = Math.clamp((top + panelHeight - 34 - ty) / rows, 10, 14);
        RoomUi.slot(g, tx, ty - 1, tw, step * rows + 2);
        var order = Comparator.comparingInt((Seat s) -> solo() ? s.rank() : s.team()).thenComparing(Comparator.comparingInt(Seat::stars).reversed());
        for (var seat : snapshot.seats().stream().sorted(order).toList()) {
            if (seat.pilot().equals(self())) g.fill(tx + 1, ty, tx + tw - 1, ty + step, 0x50FFFFFF);
            g.fill(tx + 1, ty, tx + 3, ty + step, RoomUi.teamColor(seat.team()));
            int line = ty + (step - 8) / 2;
            g.drawString(font, clip((solo() ? seat.rank() + ". " : "") + RoomUi.pilotName(seat.pilot()), names - 6), tx + 6, line, RoomUi.WHITE);
            Integer assists = ArenaRoomClient.assists(snapshot.room(), seat.pilot());
            var values = new String[]{"" + seat.stars(), "" + seat.kills(), assists == null ? "-" : "" + assists, "" + seat.deaths()};
            for (int i = 0; i < 4; i++)
                centered(g, snapshot.view().scored() || i == 2 ? values[i] : "-", tx + names + number * i + number / 2, line, number, RoomUi.WHITE, true);
            ty += step;
        }
    }
    /** The names of the badges that the unit's persona shows in the results, as drawn last. */
    public List<String> resultBadges() { return List.copyOf(badges); }
    private final List<String> badges = new ArrayList<>();
    private void drawBadges(GuiGraphics g, int id, int x, int y, int w) {
        badges.clear();
        var unit = UnitRegistry.getUnit(Integer.toString(id));
        var persona = unit == null ? null : unit.getHudPersona();
        if (persona == null) return;
        var texture = ArenaPersonaHudRenderer.texture(persona);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        for (var badge : persona.results()) {
            int[] r = persona.sprite(badge.sprite());
            float scale = Math.min(1, Math.min((float) w / r[2], 24f / r[3]));
            int bw = Math.round(r[2] * scale), bh = Math.round(r[3] * scale);
            g.blit(texture, x + (w - bw) / 2, y, bw, bh, r[0], r[1], r[2], r[3], persona.width(), persona.height());
            y += bh + 2;
            badges.add(badge.sprite());
        }
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) return true;
        if (button != 0 || ArenaRoomClient.waiting()) return false;
        for (int side = 0; side < 2; side++) if (!solo() && canSwitch(side + 1) && over(listLeft(side), listTop, listWidth, ROWS * ROW, x, y)) {
            send(Action.TEAM, 0, side + 1);
            return true;
        }
        return false;
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        var seat = own();
        if (key == GLFW.GLFW_KEY_BACKSPACE) { send(Action.LEAVE, 0, 0); return true; }
        if (lobby() && seat != null && !ArenaRoomClient.waiting()) {
            if (key == GLFW.GLFW_KEY_D && practice() && host()) { nextDifficulty(); return true; }
            if (deck()) {
                int slot = key - GLFW.GLFW_KEY_1;
                if (key == GLFW.GLFW_KEY_S) { minecraft.setScreen(new ArenaRoomShipScreen(snapshot)); return true; }
                if (key == GLFW.GLFW_KEY_DELETE) { send(Action.REMOVE_LAST_BANK, 0, 0); return true; }
                if (slot >= 0 && slot < BANKS && slot <= seat.banks().size()) { chooseUnit(slot); return true; }
            }
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
