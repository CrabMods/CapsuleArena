package dev.capsulearena.arena.client;

import dev.capsulearena.arena.hud.MatchCue;
import dev.capsulearena.arena.hud.MatchPresentation;
import dev.capsulearena.arena.network.RoomActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import java.util.*;

/**
 * Plays the imported room, battle and result music on the music volume. A new track replaces the old one at
 * once and fades in; leaving fades out. Vanilla music waits meanwhile. Without imported music it does nothing.
 */
public final class MatchMusicPlayer {
    private static final int RESTART_TICKS = 100;
    private static final class Track extends AbstractTickableSoundInstance {
        final String id;
        private final float rise, fall;
        private boolean ending;
        int age;
        Track(String id, int fadeInMs, int fadeOutMs) {
            super(SoundEvent.createVariableRangeEvent(ResourceLocation.parse(id)), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.id = id; looping = true; delay = 0; relative = true; attenuation = Attenuation.NONE;
            rise = fadeInMs == 0 ? 1 : 50f / fadeInMs; fall = fadeOutMs == 0 ? 1 : 50f / fadeOutMs;
            volume = fadeInMs == 0 ? 1 : 0;
        }
        float level() { return volume; }
        @Override public boolean canStartSilent() { return true; }
        @Override public void tick() {
            age++;
            volume = Math.clamp(volume + (ending ? -fall : rise), 0, 1);
            if (ending && volume == 0) stop();
        }
    }
    private static MatchCue current;
    private static final List<Track> tracks = new ArrayList<>();
    private MatchMusicPlayer() {}

    /** Track ids now playing, with their volume; for tests and diagnostics. */
    public static Map<String, Float> playing() {
        var result = new LinkedHashMap<String, Float>();
        var sounds = Minecraft.getInstance().getSoundManager();
        for (var t : tracks) if (sounds.isActive(t)) result.put(t.id, t.level());
        return result;
    }
    static void select(SelectMusicEvent event) { if (current != null) event.setMusic(null); }
    static void tick() {
        var mc = Minecraft.getInstance();
        var music = MatchPresentation.get().music();
        if (music == null) return;
        var room = ArenaRoomClient.current();
        boolean screen = mc.screen instanceof SkyportScreen || mc.screen instanceof ArenaRoomScreen || mc.screen instanceof ArenaRoomSetupScreen
                || mc.screen instanceof ArenaRoomCatalogScreen || mc.screen instanceof ArenaRoomShipScreen;
        var cue = mc.level == null || room == null || room.status() == 7 ? null
                : MatchCue.of(music, room.view(), !room.room().equals(RoomActionPayload.NONE), screen, mc.level.dimension().location().toString());
        var sounds = mc.getSoundManager();
        if (!Objects.equals(cue, current)) {
            if (cue == null) tracks.forEach(t -> t.ending = true);
            else { tracks.forEach(sounds::stop); tracks.clear(); start(sounds, cue, music); }
            current = cue;
        } else if (cue != null && tracks.stream().anyMatch(t -> t.age == 0 || !sounds.isActive(t))) {
            // The engine dropped it (resource reload, sound device change, muted game): try again now and then.
            if (++silent >= RESTART_TICKS) { tracks.forEach(sounds::stop); tracks.clear(); start(sounds, cue, music); }
        } else silent = 0;
        if (cue == null) tracks.removeIf(t -> !sounds.isActive(t));
    }
    private static int silent;
    private static void start(net.minecraft.client.sounds.SoundManager sounds, MatchCue cue, MatchPresentation.Music music) {
        silent = 0;
        for (String id : new String[]{cue.main(), cue.ambient()}) {
            if (id == null || sounds.getSoundEvent(ResourceLocation.parse(id)) == null) continue;
            var track = new Track(id, music.fadeInMs(), music.fadeOutMs());
            tracks.add(track); sounds.play(track);
        }
    }
    static void reset() {
        var sounds = Minecraft.getInstance().getSoundManager();
        tracks.forEach(sounds::stop); tracks.clear(); current = null; silent = 0;
    }
}
