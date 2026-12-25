package dev.capsulearena.arena.hud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.capsulearena.content.ContentIdentity;
import dev.capsulearena.content.PrivateContentStreams;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Match music supplied by imported content. Read from {@code presentation/match.json} in a content
 * resource folder, see docs/MATCH_PRESENTATION.md. The file may be absent.
 * Nothing here affects the match, so a server does not need the files.
 */
public record MatchPresentation(Music music) {
    public record Track(String main, String ambient) {}
    public record Music(String room, String result, String battle, int fadeInMs, int fadeOutMs,
                        Map<String, Track> maps, Map<String, String> placements) {
        /** The track pair of the map placed in this dimension, or of the pack's default map. */
        public Track battle(String dimension) { return maps.get(placements.getOrDefault(dimension, battle)); }
    }
    public static final MatchPresentation NONE = new MatchPresentation(null);

    private static final class Bundled { static final MatchPresentation VALUE = load(); }
    public static MatchPresentation get() { return Bundled.VALUE; }

    private static MatchPresentation load() {
        JsonObject table = read("match.json");
        return table == null ? NONE : parse(table);
    }

    private static JsonObject read(String file) {
        String path = "assets/" + ContentIdentity.namespace() + "/" + ContentIdentity.root() + "/presentation/" + file;
        try (var stream = PrivateContentStreams.open(path)) {
            return stream == null ? null
                    : JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException error) {
            throw new IllegalStateException("match presentation " + file, error);
        }
    }

    /** Other keys, such as the panels of earlier versions, are ignored. */
    public static MatchPresentation parse(JsonObject table) {
        if (table.get("schemaVersion").getAsInt() != 1) throw new IllegalArgumentException("match presentation schema");
        return new MatchPresentation(table.has("music") ? music(table.getAsJsonObject("music")) : null);
    }

    private static Music music(JsonObject m) {
        var maps = new HashMap<String, Track>();
        m.getAsJsonObject("maps").entrySet().forEach(e -> {
            var row = e.getValue().getAsJsonObject();
            maps.put(e.getKey(), new Track(sound(row, "main"), row.has("ambient") ? sound(row, "ambient") : null));
        });
        var placements = new HashMap<String, String>();
        if (m.has("placements")) m.getAsJsonObject("placements").entrySet()
                .forEach(e -> placements.put(e.getKey(), e.getValue().getAsString()));
        var music = new Music(sound(m, "room"), sound(m, "result"), text(m, "battle"), fade(m, "fadeInMs"),
                fade(m, "fadeOutMs"), Map.copyOf(maps), Map.copyOf(placements));
        if (!maps.containsKey(music.battle) || !maps.keySet().containsAll(placements.values()))
            throw new IllegalArgumentException("match music names an unknown map");
        return music;
    }
    private static String text(JsonObject o, String key) {
        String value = o.get(key).getAsString();
        if (value.isBlank()) throw new IllegalArgumentException("match presentation " + key);
        return value;
    }
    private static String sound(JsonObject o, String key) {
        String id = text(o, key);
        if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) throw new IllegalArgumentException("match sound " + id);
        return id;
    }
    private static int fade(JsonObject o, String key) {
        int ms = o.get(key).getAsInt();
        if (ms < 0 || ms > 60000) throw new IllegalArgumentException("match music " + key);
        return ms;
    }
}
