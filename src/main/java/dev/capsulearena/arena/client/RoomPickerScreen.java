package dev.capsulearena.arena.client;

import dev.capsulearena.arena.network.RoomSnapshotPayload;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

/** A scrolling grid of slots with a search field and a large view of the pointed entry, like the creative inventory. */
abstract class RoomPickerScreen extends RoomWindow {
    private static final int CELL = 27, VIEW = 104;
    private static final ResourceLocation SCROLLER = ResourceLocation.withDefaultNamespace("container/creative_inventory/scroller"),
            NO_SCROLLER = ResourceLocation.withDefaultNamespace("container/creative_inventory/scroller_disabled");
    protected final RoomSnapshotPayload snapshot;
    private final List<Integer> all;
    private List<Integer> shown;
    private int columns, rows, scroll, pointed;
    private long pointedSince;
    private EditBox search;
    private String query = "";
    private boolean dragging, placed;

    RoomPickerScreen(Component title, RoomSnapshotPayload snapshot, List<Integer> all, int current) {
        super(title);
        this.snapshot = snapshot;
        this.all = shown = all;
        pointed = current;
    }
    protected abstract String name(int id);
    protected abstract void drawIcon(GuiGraphics g, int id, int x, int y, int size);
    protected abstract void drawLarge(GuiGraphics g, int id, int x, int y, int w, int h);
    protected abstract void choose(int id);
    protected abstract int chosen();

    @Override protected void layout() {
        int w = Math.clamp(width - 8, 304, 452), h = Math.clamp(height - 16, 200, 290);
        columns = (w - 16 - 8 - VIEW - 18) / CELL;
        rows = (h - 24 - 8) / CELL;
        place(16 + 8 + VIEW + 18 + columns * CELL, 32 + rows * CELL, 0);
        search = new EditBox(font, gridLeft() + columns * CELL - 100, top + 5, 100, 14, RoomUi.label("search"));
        search.setMaxLength(50);
        search.setHint(RoomUi.label("search").copy().withStyle(net.minecraft.ChatFormatting.GRAY));
        search.setValue(query);
        search.setResponder(this::filter);
        control("search", search);
        if (!placed) {
            placed = true;
            scroll = Math.max(0, shown.indexOf(chosen()) / columns - rows / 2);
        }
        scroll = Math.clamp(scroll, 0, lastRow());
        button("back", left + 8, top + panelHeight - 28, VIEW, RoomUi.label("back"), this::onClose);
    }
    private void filter(String value) {
        query = value;
        String wanted = value.strip().toLowerCase(Locale.ROOT);
        shown = wanted.isEmpty() ? all : all.stream().filter(id -> name(id).toLowerCase(Locale.ROOT).contains(wanted)
                || Integer.toString(id).startsWith(wanted)).toList();
        scroll = 0;
    }
    private int gridLeft() { return left + 8 + VIEW + 8; }
    private int gridTop() { return top + 24; }
    private int lastRow() { return Math.max(0, (shown.size() + columns - 1) / columns - rows); }
    private int at(double x, double y) {
        if (!over(gridLeft(), gridTop(), columns * CELL, rows * CELL, x, y)) return 0;
        int index = ((int) (y - gridTop()) / CELL + scroll) * columns + (int) (x - gridLeft()) / CELL;
        return index < shown.size() ? shown.get(index) : 0;
    }
    /** The entries in view, in reading order. */
    public final List<Integer> visible() { return shown.stream().skip((long) scroll * columns).limit((long) rows * columns).toList(); }
    /** The middle of the slot of a visible entry. */
    public final double[] slotCenter(int id) {
        int index = visible().indexOf(id);
        if (index < 0) throw new IllegalArgumentException("not in view: " + id);
        return new double[]{gridLeft() + (index % columns + .5) * CELL, gridTop() + (index / columns + .5) * CELL};
    }

    @Override protected void drawContents(GuiGraphics g, int mouseX, int mouseY, float partial) {
        text(g, title.getString(), left + 8, top + 8, gridLeft() + columns * CELL - 104 - left - 8, RoomUi.LABEL);
        int over = at(mouseX, mouseY);
        if (over != 0 && over != pointed) { pointed = over; pointedSince = net.minecraft.Util.getMillis(); }
        for (int i = 0; i < rows * columns; i++) {
            int x = gridLeft() + i % columns * CELL, y = gridTop() + i / columns * CELL, index = scroll * columns + i;
            RoomUi.slot(g, x, y, CELL, CELL);
            if (index >= shown.size()) continue;
            int id = shown.get(index);
            if (id == chosen()) g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 0xFF8FA66A);
            drawIcon(g, id, x + 1, y + 1, CELL - 2);
            if (id == over) g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 0x50FFFFFF);
        }
        int bar = gridLeft() + columns * CELL + 4, h = rows * CELL;
        RoomUi.slot(g, bar, gridTop(), 14, h);
        g.blitSprite(lastRow() == 0 ? NO_SCROLLER : SCROLLER, bar + 1, gridTop() + 1 + (h - 17) * scroll / Math.max(1, lastRow()), 12, 15);
        int viewHeight = panelHeight - 24 - 32 - 22;
        int floor = RoomUi.bay(g, left + 8, top + 24, VIEW, viewHeight, 18);
        if (pointed != 0) {
            // Passing over many slots does not load every model on the way.
            g.enableScissor(left + 9, top + 25, left + 7 + VIEW, top + 23 + viewHeight);
            if (net.minecraft.Util.getMillis() - pointedSince > 180) drawLarge(g, pointed, left + 9, top + 28, VIEW - 2, floor + 8 - top - 28);
            else drawIcon(g, pointed, left + 8 + VIEW / 2 - 32, floor - 58, 64);
            g.disableScissor();
            var lines = font.split(Component.literal(name(pointed)), VIEW);
            for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(font, lines.get(i), left + 8, top + 27 + viewHeight + i * 10, RoomUi.LABEL, false);
        }
    }
    @Override protected void drawTooltips(GuiGraphics g, int mouseX, int mouseY) {
        int id = at(mouseX, mouseY);
        if (id != 0) g.renderTooltip(font, Component.literal(name(id)), mouseX, mouseY);
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        int id = button == 0 ? at(x, y) : 0;
        if (id != 0) {
            if (ArenaRoomClient.waiting()) return false;
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1));
            choose(id);
            return true;
        }
        if (button == 0 && over(gridLeft() + columns * CELL + 4, gridTop(), 14, rows * CELL, x, y)) { dragging = true; drag(y); return true; }
        return super.mouseClicked(x, y, button);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0) dragging = false;
        return super.mouseReleased(x, y, button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (dragging) { drag(y); return true; }
        return super.mouseDragged(x, y, button, dx, dy);
    }
    private void drag(double y) {
        scroll = Math.clamp((int) Math.round((y - gridTop() - 8) / (rows * CELL - 16) * lastRow()), 0, lastRow());
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        scroll = Math.clamp(scroll - (int) Math.signum(dy), 0, lastRow());
        return true;
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_PAGE_UP) {
            scroll = Math.clamp(scroll + (key == GLFW.GLFW_KEY_PAGE_DOWN ? rows : -rows), 0, lastRow());
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public void onClose() {
        var current = ArenaRoomClient.current();
        minecraft.setScreen(current == null ? null : new ArenaRoomScreen(current));
    }
}
