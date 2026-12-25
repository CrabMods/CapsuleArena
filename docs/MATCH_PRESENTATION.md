# Match presentation

A content collection can supply match music. Without it Minecraft's own music plays.

内容包可以提供对战音乐。没有时使用 Minecraft 原有音乐。

## Location

Put the files in a resource folder (`pack.mcmeta`, no `pack.json`) under a content root. `<ns>` and `<root>` are the collection's `content-identity.json` values.

| File | Content |
| --- | --- |
| `assets/<ns>/<root>/presentation/match.json` | Music |
| `assets/<ns>/sounds.json` and `sounds/` | Music events, `"stream": true` |

Only the client reads them. The server does not need the folder and it takes no part in the content check when joining. Restart the client after a change.

## match.json

```json
{
  "schemaVersion": 1,
  "music": {
    "room": "demo:arena.bgm.lobby",
    "result": "demo:arena.bgm.end",
    "battle": "plain",
    "fadeInMs": 1000,
    "fadeOutMs": 1000,
    "maps": {
      "plain": {"main": "demo:arena.bgm.field"},
      "harbour": {"main": "demo:arena.bgm.harbour", "ambient": "demo:arena.bgm.waves"}
    },
    "placements": {"minecraft:overworld": "harbour"}
  }
}
```

- `music.battle` names the map used in dimensions without an entry in `placements`.
- `ambient` plays together with `main`.
- A new track replaces the old one at once and fades in. Leaving the room fades the music out. All tracks use the music volume.

| Situation | Track |
| --- | --- |
| Room screens open, or seated in a waiting room | `room` |
| Battle | the map's `main` and `ambient` |
| Result screen | `result` |
| Result closed, still seated | `room` |

## Panels of earlier versions

Version 0.1.4 draws the room and result windows itself. The `roomPanels` and `panels` keys and `match-ui.json` of earlier collections are ignored.

## Assists

A pilot earns an assist when their current unit took more than half of the destroyed unit's maximum health and another pilot destroyed it.
