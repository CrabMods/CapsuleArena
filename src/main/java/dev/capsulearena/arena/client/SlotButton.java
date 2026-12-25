package dev.capsulearena.arena.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** An item slot that can be clicked; its window draws what is in it. */
final class SlotButton extends AbstractButton {
    private final Runnable action;
    SlotButton(int x, int y, int size, Component name, Runnable action) {
        super(x, y, size, size, name);
        this.action = action;
    }
    @Override public void onPress() { if (!ArenaRoomClient.waiting()) action.run(); }
    @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
        RoomUi.slot(g, getX(), getY(), width, height);
        if (isHoveredOrFocused()) g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0x80FFFFFF);
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
}
