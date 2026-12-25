package dev.capsulearena.arena.hud;

import com.google.gson.JsonObject;
import dev.capsulearena.hud.SourceUnitCatalog;

/** The picture of a unit in the tag and grid deck. */
record DeckPortrait(String resource, float u0, float v0, float u1, float v1) {
    /** The deck's own picture, or the catalogue's for units added by other content. Null when neither has one. */
    static DeckPortrait of(JsonObject deckPortraits, int unit) {
        var own = deckPortraits.getAsJsonObject(Integer.toString(unit));
        if (own != null) {
            var uv = own.getAsJsonArray("uv");
            return new DeckPortrait(own.get("resource").getAsString(), uv.get(0).getAsFloat(), uv.get(1).getAsFloat(),
                    uv.get(2).getAsFloat(), uv.get(3).getAsFloat());
        }
        for (boolean world : new boolean[]{false, true}) {
            var catalog = world ? SourceUnitCatalog.world() : SourceUnitCatalog.bundled();
            var entry = catalog.entry(unit);
            var sprite = entry == null ? null : catalog.library().sprite(entry.sprite(1));
            if (sprite == null || sprite.frames().isEmpty()) continue;
            var frame = sprite.frames().getFirst();
            var texture = catalog.library().texture(frame.texturePath());
            if (texture != null) return new DeckPortrait(texture.resource(), frame.u0(), frame.v0(), frame.u1(), frame.v1());
        }
        return null;
    }
}
