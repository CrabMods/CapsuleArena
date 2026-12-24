package dev.capsulearena.arena.hud;

import dev.capsulearena.arena.battle.SourceRoomView;
import dev.capsulearena.hud.SourceUiLibrary;
import dev.capsulearena.hud.SourceUiPanel;
import dev.capsulearena.hud.SourceUiPanel.Draw;
import dev.capsulearena.hud.SourceUnitCatalog;
import java.util.*;

/** Draw lists for the imported hangar and result panels, in the 1024x768 source canvas. */
public final class MatchPanels {
    /** A pilot's name; the screen resolves it and draws it in the game font. */
    public record Name(UUID pilot, float x, float y, int width) {}
    public record Canvas(List<Draw> draws, List<Name> names) {}
    private static final int SLOTS = 8;
    private static final Set<String> SLOT_SPRITES = Set.of("Slot", "Window", "UserNameIcon", "ReadyIcon", "RoomZzang");

    private final MatchPresentation content;
    public MatchPanels(MatchPresentation content) {
        if (content.panels() == null) throw new IllegalArgumentException("no match panels");
        this.content = content;
    }

    /** The first team stands in the even slots, the second in the odd ones; a match without teams fills them in order. */
    public static SourceRoomView.Seat[] slots(SourceRoomView view) {
        var slots = new SourceRoomView.Seat[SLOTS];
        for (var seat : view.seats()) {
            int step = seat.team() == 0 ? 1 : 2;
            for (int i = seat.team() == 2 ? 1 : 0; i < SLOTS; i += step) if (slots[i] == null) { slots[i] = seat; break; }
        }
        return slots;
    }

    /** The team whose empty slot is at this source position, or 0. */
    public int emptySlotTeam(SourceRoomView view, double x, double y) {
        var dialog = content.library().dialog(content.panels().hangar());
        var slots = slots(view);
        for (int i = 0; i < SLOTS; i++) {
            var w = dialog.widget("Window" + i);
            if (slots[i] == null && w != null && w.contains(x - dialog.root().x() - w.x(), y - dialog.root().y() - w.y()))
                return i % 2 + 1;
        }
        return 0;
    }

    public Canvas hangar(SourceRoomView view) {
        var panel = new SourceUiPanel(content.library(), content.panels().hangar());
        var slots = slots(view);
        for (var w : panel.dialog().children()) {
            String base = w.name().replaceAll("\\d+$", "");
            boolean shown = SLOT_SPRITES.contains(base);
            if (shown) {
                int i = Integer.parseInt(w.name().substring(base.length()));
                var seat = i < SLOTS ? slots[i] : null;
                shown = switch (base) {
                    case "Slot" -> i < SLOTS;
                    case "Window" -> i < SLOTS && seat == null;
                    case "UserNameIcon" -> seat != null;
                    case "RoomZzang" -> seat != null && seat.pilot().equals(view.host());
                    default -> seat != null && seat.ready() && !seat.pilot().equals(view.host());
                };
            }
            panel.setVisible(w.name(), shown);
        }
        var draws = new ArrayList<>(panel.draws());
        var names = new ArrayList<Name>();
        for (int i = 0; i < SLOTS; i++) {
            if (slots[i] == null) continue;
            var window = panel.dialog().widget("Window" + i);
            var name = panel.dialog().widget("UserName" + i);
            float x = panel.dialog().root().x(), y = panel.dialog().root().y();
            portrait(draws, slots[i].unit(), x + window.x(), y + window.y(), window.width(), window.height());
            names.add(new Name(slots[i].pilot(), x + name.x() + 4, y + name.y(), name.width() - 6));
        }
        return new Canvas(List.copyOf(draws), List.copyOf(names));
    }

    /**
     * The viewer's result. This game grants no experience or points, so those rows read zero. The
     * score breakdown and assists are not recorded by the match and their rows stay out.
     */
    public Canvas results(SourceRoomView view, UUID viewer) {
        var seat = view.seats().stream().filter(s -> s.pilot().equals(viewer)).findFirst().orElse(null);
        if (seat == null) return new Canvas(List.of(), List.of());
        var p = content.panels();
        var draws = new ArrayList<Draw>();
        var names = new ArrayList<Name>();
        panel(draws, p.result());
        var unit = panel(draws, p.resultUnit());
        for (String key : List.of("Kill_Static", "Death_Static", "GetExp_Static", "UnitExp_Static", "UpskillExp_Static"))
            label(draws, unit, key, key);
        if (scored(view)) {
            number(draws, unit, "StarNum_Static", seat.stars());
            number(draws, unit, "KillNum_Static", seat.kills());
            number(draws, unit, "DeathNum_Static", seat.deaths());
        }
        var entry = SourceUnitCatalog.bundled().entry(seat.unit());
        if (entry != null && !entry.labelSprite().isEmpty()) {
            var w = unit.widget("UnitName_Static");
            sprite(draws, SourceUnitCatalog.bundled().library(), entry.labelSprite(), "UnitName_Static",
                    unit.root().x() + w.x(), unit.root().y() + w.y(), -1);
        }
        var player = panel(draws, p.resultPlayer());
        label(draws, player, "GetExp_Static", "GetExp_Static");
        label(draws, player, "UserExp_Static", "UserExp_Static");
        var user = player.widget("UserName_Static");
        names.add(new Name(viewer, player.root().x() + user.x(), player.root().y() + user.y(), user.width()));
        var points = panel(draws, p.resultPoints());
        label(draws, points, "GetPoint_Static", "GetPoint_Static");
        label(draws, points, "TotalPoint_Static", "TotalPoint_Static");
        portrait(draws, seat.unit(), 100, 240, 300, 340);
        sprite(draws, content.library(), view.roomType() == 1 ? "result/rank-" + seat.rank() : "result/winner-" + view.winner(),
                "Outcome", 20, 140, -1);
        return new Canvas(List.copyOf(draws), List.copyOf(names));
    }

    /** Servers before 0.1.2 decide a team match without sending pilot scores; leave those numbers blank. */
    static boolean scored(SourceRoomView view) {
        return view.roomType() == 1 || view.winner() == 0
                || view.seats().stream().anyMatch(s -> s.stars() != 0 || s.kills() != 0 || s.deaths() != 0);
    }

    private SourceUiLibrary.Dialog panel(List<Draw> draws, String id) {
        var panel = new SourceUiPanel(content.library(), id);
        // Zero experience: no filled bars.
        for (var w : panel.dialog().children()) if (w.name().endsWith("Bar_Icon")) panel.setVisible(w.name(), false);
        draws.addAll(panel.draws());
        return panel.dialog();
    }
    private void label(List<Draw> draws, SourceUiLibrary.Dialog dialog, String widget, String key) {
        var w = dialog.widget(widget);
        sprite(draws, content.library(), "result/label/" + key, widget, dialog.root().x() + w.x(), dialog.root().y() + w.y(), -1);
    }
    /** Right-aligned like the panel's own number fields. */
    private void number(List<Draw> draws, SourceUiLibrary.Dialog dialog, String widget, int value) {
        var w = dialog.widget(widget);
        String digits = Integer.toString(Math.max(0, value));
        float x = dialog.root().x() + w.x() + w.width();
        for (int i = digits.length() - 1; i >= 0; i--) {
            var sprite = content.library().sprite("result/digit/" + digits.charAt(i));
            x -= sprite.frames().getFirst().width();
            sprite(draws, content.library(), "result/digit/" + digits.charAt(i), widget, x, dialog.root().y() + w.y(), -1);
        }
    }
    private static void portrait(List<Draw> draws, int unitId, float x, float y, int width, int height) {
        var catalog = SourceUnitCatalog.bundled();
        var entry = catalog.entry(unitId);
        var sprite = entry == null ? null : catalog.library().sprite(entry.sprite(1));
        if (sprite == null) return;
        var f = sprite.frames().getFirst();
        double scale = Math.min((double) width / f.width(), (double) height / f.height());
        int w = (int) (f.width() * scale), h = (int) (f.height() * scale);
        draws.add(new Draw("Portrait", 0, 0, catalog.library().texture(f.texturePath()).resource(),
                x + (width - w) / 2f, y + height - h, w, h, f.u0(), f.v0(), f.u1(), f.v1(), f.argb()));
    }
    private static void sprite(List<Draw> draws, SourceUiLibrary library, String path, String widget, float x, float y, int argb) {
        var sprite = library.sprite(path);
        if (sprite == null) return;
        var f = sprite.frames().getFirst();
        draws.add(new Draw(widget, 0, 0, library.texture(f.texturePath()).resource(), x, y, f.width(), f.height(),
                f.u0(), f.v0(), f.u1(), f.v1(), argb & f.argb()));
    }
}
