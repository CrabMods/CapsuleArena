package dev.capsulearena.arena.client;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A container panel in the middle of the screen, with the game's own controls on it. Add-ons may use it for their own windows. */
public abstract class RoomWindow extends Screen {
    protected int left, top, panelWidth, panelHeight;
    private final Map<String, AbstractWidget> controls = new LinkedHashMap<>();
    protected final long opened = net.minecraft.Util.getMillis();

    protected RoomWindow(Component title) { super(title); }

    /** Sets the panel bounds and adds the controls. */
    protected abstract void layout();
    protected abstract void drawContents(GuiGraphics g, int mouseX, int mouseY, float partial);
    /** The status of the last request; see the {@code err} texts. */
    protected int status() { return 0; }

    protected final void place(int w, int h, int above) {
        panelWidth = w; panelHeight = h;
        left = (width - w) / 2;
        top = (height - h - above) / 2 + above;
    }
    @Override protected final void init() { controls.clear(); layout(); }

    protected final <T extends AbstractWidget> T control(String id, T widget) {
        controls.put(id, widget);
        return addRenderableWidget(widget);
    }
    protected final Button button(String id, int x, int y, int w, Component text, Runnable action) {
        return control(id, Button.builder(text, b -> { if (!ArenaRoomClient.waiting()) action.run(); }).bounds(x, y, w, 20).build());
    }
    /** Where a control stands, or null when the window does not offer it now. */
    public final ScreenRectangle control(String id) {
        var widget = controls.get(id);
        return widget == null || !widget.visible || !widget.active ? null : widget.getRectangle();
    }

    public final ScreenRectangle panelBounds() { return new ScreenRectangle(left, top, panelWidth, panelHeight); }

    protected final UUID self() { return minecraft.player.getUUID(); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderTransparentBackground(g);
        drawBehind(g, mouseX, mouseY);
        RoomUi.panel(g, left, top, panelWidth, panelHeight);
    }
    protected void drawBehind(GuiGraphics g, int mouseX, int mouseY) {}
    @Override public final void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        RoomUi.nextFrame();
        super.render(g, mouseX, mouseY, partial);
        drawContents(g, mouseX, mouseY, partial);
        if (status() >= 1 && status() <= 8 && status() != 7)
            g.drawCenteredString(font, RoomUi.label("err" + status()), width / 2, Math.min(top + panelHeight + 3, height - 10), 0xFF7070);
        drawTooltips(g, mouseX, mouseY);
    }
    protected void drawTooltips(GuiGraphics g, int mouseX, int mouseY) {}

    protected final void text(GuiGraphics g, String value, int x, int y, int w, int color) {
        g.drawString(font, clip(value, w), x, y, color, false);
    }
    protected final void centered(GuiGraphics g, String value, int x, int y, int w, int color, boolean shadow) {
        value = clip(value, w);
        g.drawString(font, value, x - font.width(value) / 2, y, color, shadow);
    }
    protected final String clip(String value, int w) {
        return font.width(value) <= w ? value : font.plainSubstrByWidth(value, Math.max(0, w - font.width("…"))) + "…";
    }
    /** A recessed area for text or items. */
    protected static void inset(GuiGraphics g, int x, int y, int w, int h) { RoomUi.slot(g, x, y, w, h); }
    protected static boolean over(int x, int y, int w, int h, double mouseX, double mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h;
    }
}
