package dev.capsulearena.arena.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** The units to pick from during a tag or grid battle, as numbered item slots. */
final class DeckCards {
    private DeckCards() {}
    private static final int SIZE = 42, STEP = 46;
    static void render(GuiGraphics g) {
        var grid = ArenaGridClient.view();
        var tag = ArenaTagClient.view();
        if (grid != null && grid.running() && grid.destroyed()) {
            for (int i = 0; i < grid.banks().size(); i++) {
                var bank = grid.banks().get(i);
                card(g, i, grid.banks().size(), bank.unitId(), bank.hp(), bank.fullHp(), i == grid.active());
            }
        } else if (tag != null && tag.running() && ArenaTagClient.modal()) {
            for (int i = 0; i < tag.banks().size(); i++) {
                var bank = tag.banks().get(i);
                card(g, i, tag.banks().size(), bank.unitId(), bank.hp(), bank.fullHp(), i == tag.active());
            }
        }
    }
    private static void card(GuiGraphics g, int index, int count, int unit, double health, double full, boolean active) {
        int x = (g.guiWidth() - count * STEP) / 2 + index * STEP, y = g.guiHeight() / 2 - 28;
        RoomUi.slot(g, x, y, SIZE, SIZE);
        RoomUi.portrait(g, unit, x + 1, y + 1, SIZE - 2);
        if (active) g.renderOutline(x - 1, y - 1, SIZE + 2, SIZE + 2, 0xFFFFFFFF);
        if (health <= 0) g.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, 0xA0000000);
        float left = full <= 0 ? 0 : (float) Math.clamp(health / full, 0, 1);
        g.fill(x + 1, y + SIZE + 2, x + SIZE - 1, y + SIZE + 4, 0xFF000000);
        g.fill(x + 1, y + SIZE + 2, x + 1 + Math.round((SIZE - 2) * left), y + SIZE + 3,
                0xFF000000 | net.minecraft.util.Mth.hsvToRgb(left / 3, 1, 1));
        g.drawString(Minecraft.getInstance().font, Integer.toString(index + 1), x + 3, y + 3, 0xFFFFFF);
    }
}
