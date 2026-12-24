package dev.capsulearena.arena.hud;

import dev.capsulearena.arena.battle.SourceRoomView;

/** Which imported music belongs to the viewer's current room state. */
public record MatchCue(String main, String ambient) {
    /**
     * @param inRoom  the player holds a seat in the room
     * @param screen  a room screen is open; the room list has music too
     */
    public static MatchCue of(MatchPresentation.Music music, SourceRoomView view, boolean inRoom, boolean screen, String dimension) {
        if (music == null || view == null) return null;
        if (!inRoom) return screen ? new MatchCue(music.room(), null) : null;
        return switch (view.phase()) {
            case 0 -> new MatchCue(music.room(), null);
            case 1, 2 -> { var t = music.battle(dimension); yield new MatchCue(t.main(), t.ambient()); }
            // Leaving the result returns to the room.
            case 3 -> new MatchCue(screen ? music.result() : music.room(), null);
            default -> null;
        };
    }
}
