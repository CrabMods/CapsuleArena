package dev.capsulearena.arena.hud;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.capsulearena.arena.battle.SourceRoomView;
import java.util.*;
import org.junit.jupiter.api.Test;

class MatchPresentationTest {
    private static final String MUSIC = """
        {"schemaVersion":1,"music":{"room":"demo:room","result":"demo:result","battle":"plain",
         "fadeInMs":1000,"fadeOutMs":500,"maps":{"plain":{"main":"demo:a"},"sea":{"main":"demo:b","ambient":"demo:waves"}},
         "placements":{"demo:ocean":"%s"}}}""";
    private static JsonObject json(String text) { return JsonParser.parseString(text).getAsJsonObject(); }
    private static MatchPresentation.Music music() { return MatchPresentation.parse(json(MUSIC.formatted("sea")), null).music(); }
    private static SourceRoomView view(int phase, SourceRoomView.Seat... seats) {
        return new SourceRoomView(new UUID(0, 9), 1, new UUID(0, 1), 1, phase, 0, 0, List.of(seats));
    }
    private static SourceRoomView.Seat seat(int id, int team) { return new SourceRoomView.Seat(new UUID(0, id), 5, team, false); }

    @Test void musicOnlyContentKeepsTheBuiltInScreens() {
        var content = MatchPresentation.parse(json(MUSIC.formatted("sea")), null);
        assertFalse(content.roomPanels());
        assertNull(content.panels());
    }
    @Test void refusesBadContent() {
        assertThrows(IllegalArgumentException.class, () -> MatchPresentation.parse(json(MUSIC.formatted("moon")), null));
        assertThrows(IllegalArgumentException.class, () -> MatchPresentation.parse(json(MUSIC.formatted("sea").replace("demo:room", "Demo Room")), null));
        assertThrows(IllegalArgumentException.class, () -> MatchPresentation.parse(json("{\"schemaVersion\":2}"), null));
        assertThrows(IllegalArgumentException.class, () -> MatchPresentation.parse(json("{\"schemaVersion\":1,\"panels\":{}}"), null));
    }
    @Test void cueFollowsTheRoom() {
        var m = music();
        assertNull(MatchCue.of(null, view(0), true, true, "x"));
        assertNull(MatchCue.of(m, view(0), false, false, "x"));
        assertEquals("demo:room", MatchCue.of(m, view(0), false, true, "x").main());
        assertEquals("demo:room", MatchCue.of(m, view(0), true, false, "x").main());
        assertEquals(new MatchCue("demo:a", null), MatchCue.of(m, view(2), true, false, "x"));
        assertEquals(new MatchCue("demo:b", "demo:waves"), MatchCue.of(m, view(1), true, false, "demo:ocean"));
        assertEquals("demo:result", MatchCue.of(m, view(3), true, true, "x").main());
        assertEquals("demo:room", MatchCue.of(m, view(3), true, false, "x").main());
        assertNull(MatchCue.of(m, view(4), true, true, "x"));
    }
    @Test void teamsStandOnTheirOwnSide() {
        var slots = MatchPanels.slots(view(0, seat(1, 1), seat(2, 2), seat(3, 2), seat(4, 1)));
        assertEquals(new UUID(0, 1), slots[0].pilot());
        assertEquals(new UUID(0, 2), slots[1].pilot());
        assertEquals(new UUID(0, 4), slots[2].pilot());
        assertEquals(new UUID(0, 3), slots[3].pilot());
        assertNull(slots[4]);
        var free = MatchPanels.slots(view(0, seat(1, 0), seat(2, 0), seat(3, 0)));
        assertEquals(new UUID(0, 3), free[2].pilot());
        var full = new SourceRoomView.Seat[12];
        for (int i = 0; i < 12; i++) full[i] = seat(i + 1, 1);
        assertEquals(4, Arrays.stream(MatchPanels.slots(view(0, full))).filter(Objects::nonNull).count());
    }
    @Test void missingPilotScoresAreNotShownAsZero() {
        var unscored = new SourceRoomView(new UUID(0, 9), 1, new UUID(0, 1), 1, 3, 1, 0, List.of(seat(1, 1), seat(2, 2)));
        assertFalse(MatchPanels.scored(unscored));
        var scored = new SourceRoomView.Seat(new UUID(0, 1), 5, 1, false, List.of(5), 0, 3, 1, 0, 0);
        assertTrue(MatchPanels.scored(new SourceRoomView(new UUID(0, 9), 1, new UUID(0, 1), 1, 3, 1, 0, List.of(scored))));
        assertTrue(MatchPanels.scored(new SourceRoomView(new UUID(0, 9), 1, new UUID(0, 1), 1, 3, 0, 0, List.of(seat(1, 1)))));
    }
}
