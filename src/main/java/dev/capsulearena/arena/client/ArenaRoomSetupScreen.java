package dev.capsulearena.arena.client;

import dev.capsulearena.api.PracticeMatch;
import dev.capsulearena.arena.network.RoomActionPayload;
import dev.capsulearena.arena.network.RoomSnapshotPayload;
import dev.capsulearena.battle.SourceRoomUnitBanks;
import dev.capsulearena.hud.SourceUnitCatalog;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Before a room: create one, join one nearby, or use a page of an add-on. */
public final class ArenaRoomSetupScreen extends RoomWindow {
    private record Mode(String id, int mode, int team, Item icon) {}
    private static final List<Mode> MODES = List.of(new Mode("practice", 11, 1, Items.TARGET), new Mode("time", 1, 1, Items.CLOCK),
            new Mode("death", 3, 1, Items.SKELETON_SKULL), new Mode("personal", 1, 0, Items.DIAMOND_SWORD),
            new Mode("leader", 9, 1, Items.GOLDEN_HELMET), new Mode("tag", 7, 1, Items.ENDER_PEARL), new Mode("grid", 6, 1, Items.DARK_OAK_BOAT));
    private static final int W = 300, H = 192, TAB = 28, ROW = 20, ROWS = 8, LIST = 132;
    private static final ResourceLocation SCROLLER = ResourceLocation.withDefaultNamespace("widget/scroller"),
            SCROLLER_BACK = ResourceLocation.withDefaultNamespace("widget/scroller_background");
    private static int lastTab;

    private RoomSnapshotPayload snapshot;
    private final List<RoomMenuTab> tabs = new ArrayList<>();
    private List<RoomMenuTab.Choice> choices = List.of();
    private int tab, selected, scroll, team = 1;

    public ArenaRoomSetupScreen(RoomSnapshotPayload snapshot) {
        super(RoomUi.label("open"));
        this.snapshot = snapshot;
        tabs.add(new RoomMenuTab(new ItemStack(Items.WRITABLE_BOOK), RoomUi.label("mode"), this::modes));
        tabs.add(new RoomMenuTab(new ItemStack(Items.OAK_DOOR), RoomUi.label("stage"), this::offers));
        tabs.addAll(RoomMenuTab.added());
        tab = Math.min(lastTab, tabs.size() - 1);
    }
    void refresh(RoomSnapshotPayload next) { snapshot = next; rebuildWidgets(); }
    @Override protected int status() { return snapshot.status(); }

    private List<RoomMenuTab.Choice> modes() {
        return MODES.stream().filter(m -> m.mode != 11 || PracticeMatch.available()).map(m -> new RoomMenuTab.Choice(m.id, new ItemStack(m.icon),
                RoomUi.label(m.id), RoomUi.label("about." + m.id), RoomUi.label("create"), false,
                () -> ArenaRoomClient.send(RoomActionPayload.Action.CREATE, RoomActionPayload.NONE, 0, m.mode, m.team))).toList();
    }
    private List<RoomMenuTab.Choice> offers() {
        var result = new ArrayList<RoomMenuTab.Choice>();
        for (var offer : snapshot.offers()) {
            String key = RoomUi.modeKey(offer.mode(), offer.roomType());
            var icon = MODES.stream().filter(m -> m.id.equals(key)).findFirst().orElseThrow().icon;
            result.add(new RoomMenuTab.Choice("room-" + (result.size() + 1), new ItemStack(icon),
                    Component.literal((result.size() + 1) + ". ").append(RoomUi.label(key)), RoomUi.label("inside", offer.count()),
                    RoomUi.label("enter"), false, () -> ArenaRoomClient.send(RoomActionPayload.Action.JOIN, offer.room(), offer.revision(), 0,
                    offer.roomType() == 1 ? 0 : offer.mode() == 11 ? 1 : team)));
        }
        return result;
    }
    /** The offer behind the selected row, when the player can choose a team for it. */
    private boolean choosesTeam() {
        if (tab != 1 || selected >= snapshot.offers().size()) return false;
        var offer = snapshot.offers().get(selected);
        return offer.roomType() != 1 && offer.mode() != 11;
    }

    @Override protected void layout() {
        place(W, H, TAB);
        choices = List.copyOf(tabs.get(tab).choices().get());
        selected = Math.clamp(selected, 0, Math.max(0, choices.size() - 1));
        scroll = Math.clamp(scroll, 0, Math.max(0, choices.size() - ROWS));
        for (int i = 0; i < tabs.size(); i++) control("tab-" + i, new Tab(i));
        for (int i = scroll; i < Math.min(choices.size(), scroll + ROWS); i++) control(choices.get(i).id(), new Row(i));
        if (choices.isEmpty()) return;
        var choice = choices.get(selected);
        int x = left + W - 8 - 144;
        if (choosesTeam()) {
            button("team", x, top + H - 28, 62, RoomUi.label("team" + team), () -> { team = 3 - team; rebuildWidgets(); });
            button("run", x + 66, top + H - 28, 78, choice.action(), choice.run());
        } else button("run", x, top + H - 28, 144, choice.action(), choice.run()).active = !choice.current();
    }

    @Override protected void drawBehind(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < tabs.size(); i++) if (i != tab) drawTab(g, i);
    }
    private void drawTab(GuiGraphics g, int i) {
        int x = left + i * 27;
        g.blitSprite(ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_" + (i == tab ? "selected_" : "unselected_")
                + (i == 0 ? 1 : 2)), x, top - TAB, 26, 32);
        g.renderItem(tabs.get(i).icon(), x + 5, top - TAB + 9);
    }
    @Override protected void drawContents(GuiGraphics g, int mouseX, int mouseY, float partial) {
        drawTab(g, tab);
        text(g, tabs.get(tab).title().getString(), left + 8, top + 6, W - 16, RoomUi.LABEL);
        if (choices.size() > ROWS) {
            int x = left + 8 + LIST, y = top + 18, h = ROWS * ROW, bar = Math.max(32, h * ROWS / choices.size());
            g.blitSprite(SCROLLER_BACK, x, y, 6, h);
            g.blitSprite(SCROLLER, x, y + (h - bar) * scroll / (choices.size() - ROWS), 6, bar);
        }
        int x = left + W - 8 - 144, floor = RoomUi.bay(g, x, top + 18, 144, 88, 12);
        int unit = ArenaRoomClient.lastUnit();
        g.enableScissor(x + 1, top + 19, x + 143, top + 105);
        RoomUi.unit(g, unit, x + 72, floor + 6, 120, 72, 24, opened);
        g.disableScissor();
        if (choices.isEmpty()) {
            for (int i = 0; i < ROWS; i++) RoomUi.slot(g, left + 8, top + 18 + i * ROW, LIST, ROW);
            wrapped(g, RoomUi.label("empty"), x, top + 112, 144, RoomUi.LABEL, 5);
            return;
        }
        var choice = choices.get(selected);
        text(g, choice.name().getString(), x, top + 111, 144, RoomUi.LABEL);
        wrapped(g, choice.detail(), x, top + 123, 144, RoomUi.FAINT, 4);
    }
    private void wrapped(GuiGraphics g, Component value, int x, int y, int w, int color, int lines) {
        var split = font.split(value, w);
        for (int i = 0; i < Math.min(lines, split.size()); i++) g.drawString(font, split.get(i), x, y + i * 10, color, false);
    }
    @Override protected void drawTooltips(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < tabs.size(); i++)
            if (over(left + i * 27, top - TAB, 26, TAB, mouseX, mouseY)) g.renderTooltip(font, tabs.get(i).title(), mouseX, mouseY);
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        int next = Math.clamp(scroll - (int) Math.signum(dy), 0, Math.max(0, choices.size() - ROWS));
        if (next == scroll) return false;
        scroll = next; rebuildWidgets();
        return true;
    }

    /** The tab art is drawn with the window; this is its clickable area. */
    private final class Tab extends AbstractButton {
        private final int index;
        Tab(int index) { super(left + index * 27, top - TAB, 26, TAB, tabs.get(index).title()); this.index = index; }
        @Override public void onPress() {
            if (tab == index) return;
            tab = lastTab = index; selected = scroll = 0; rebuildWidgets();
        }
        @Override protected void renderWidget(GuiGraphics g, int x, int y, float partial) {}
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
    private final class Row extends AbstractButton {
        private final int index;
        Row(int index) {
            super(left + 8, top + 18 + (index - scroll) * ROW, LIST, ROW, choices.get(index).name());
            this.index = index;
        }
        @Override public void onPress() { if (selected != index) { selected = index; ArenaRoomSetupScreen.this.rebuildWidgets(); } }
        @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            boolean lit = index == selected || isHoveredOrFocused();
            g.blitSprite(ResourceLocation.withDefaultNamespace(lit ? "widget/button_highlighted" : "widget/button"), getX(), getY(), width, height);
            var choice = choices.get(index);
            g.renderItem(choice.icon(), getX() + 3, getY() + 2);
            g.drawString(font, clip(getMessage().getString(), width - 26 - (choice.current() ? 10 : 0)), getX() + 23, getY() + 6,
                    index == selected ? 0xFFFFA0 : 0xFFFFFF);
            if (choice.current()) g.drawString(font, "✔", getX() + width - 12, getY() + 6, 0x80FF80);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
    /** The first unit the catalogue offers for this mode. */
    static int firstUnit(int mode) {
        return SourceUnitCatalog.bundled().entries().stream().filter(e -> e.catalogEnabled() && !SourceRoomUnitBanks.forms(e.unitId(), mode).isEmpty())
                .mapToInt(SourceUnitCatalog.Entry::unitId).findFirst().orElse(0);
    }
}
