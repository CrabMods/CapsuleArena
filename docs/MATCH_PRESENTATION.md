# Match presentation

A content collection can supply its own room panels, result panels and match music. Without these files the mod keeps its built-in lobby and Minecraft's own music.

内容包可以提供自己的房间面板、结算面板和对战音乐。没有这些文件时，模组使用自带的房间界面和 Minecraft 原有音乐。

## Location

Put the files in a resource folder (`pack.mcmeta`, no `pack.json`) under a content root. `<ns>` and `<root>` are the collection's `content-identity.json` values.

| File | Content |
| --- | --- |
| `assets/<ns>/<root>/presentation/match.json` | Panel roles and music |
| `assets/<ns>/<root>/presentation/match-ui.json` | UI carrier with the panels, needed when `panels` is present |
| `assets/<ns>/sounds.json` and `sounds/` | Music events, `"stream": true` |

Only the client reads them. The server does not need the folder and it takes no part in the content check when joining. Restart the client after a change.

## match.json

```json
{
  "schemaVersion": 1,
  "roomPanels": true,
  "panels": {
    "hangar": "0001",
    "result": "0002",
    "resultUnit": "0003",
    "resultPlayer": "0004"
  },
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

`panels` and `music` are independent and either may be left out.

- `roomPanels` turns on the imported room screens. They also need the collection's room carrier (`room-ui.json`). The JVM property `-Dcapsulearena.matches.legacyCanvas=true` or `false` overrides it.
- `music.battle` names the map used in dimensions without an entry in `placements`.
- `ambient` plays together with `main`.
- A new track replaces the old one at once and fades in. Leaving the room fades the music out. All tracks use the music volume.

| Situation | Track |
| --- | --- |
| Room screens open, or seated in a waiting room | `room` |
| Battle | the map's `main` and `ambient` |
| Result screen | `result` |
| Result closed, still seated | `room` |

## Panel roles

Coordinates use the 1024 × 768 canvas of the UI carrier. The mod fills these widgets and draws all other sprites of the result panels as they are.

`hangar`, with `N` from 0 to 7. The first team stands in even slots, the second in odd slots. Rooms without teams fill the slots in order. Pilots without a slot are named in a line at the top. A room allows twelve.

| Widget | Shown |
| --- | --- |
| `SlotN` | always |
| `WindowN` | the slot is empty. Clicking it changes to that side. A taken slot shows the unit in 3D instead, standing on the middle of `SlotN` below `UserNameIconN`. If its model is missing, the portrait fills this rectangle. |
| `UserNameIconN`, `UserNameN` | name plate and name |
| `RoomZzangN` | room host |
| `ReadyIconN` | ready pilot |

`result` is the frame behind the other two. The unit stands at the left in 3D.

| Panel | Widgets |
| --- | --- |
| `resultUnit` | `UnitName_Static`, `StarNum_Static`, `KillNum_Static`, `DeathNum_Static`, `SupportNum_Static`; captions `Kill_Static`, `Death_Static`, `SupportStatic` |
| `resultPlayer` | `UserName_Static` |

Caption sprites are `result/label/<widget>`, digits are `result/digit/0` to `9`, and outcomes are `result/winner-0` to `2` and `result/rank-0` to `12`. This mod has no accounts, so experience, points and grades do not exist here. Both panels are drawn only down to their `GetExp_Static` row and closed with their own lower edge. Stars, defeats and assists stay blank when an older server sends none. Assists also need the `SupportStatic` caption.

A pilot earns an assist when their current unit took more than half of the destroyed unit's maximum health and another pilot destroyed it.
