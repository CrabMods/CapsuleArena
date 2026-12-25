package dev.capsulearena.arena.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * A page of the window that opens before a room is joined. Add-ons register their own pages during client setup;
 * the window lists the choices and runs the selected one.
 * @param choices asked again whenever the page is shown
 */
public record RoomMenuTab(ItemStack icon, Component title, Supplier<List<Choice>> choices) {
    /**
     * @param detail one to four short lines about the choice
     * @param action the text of its button
     * @param current whether the player is already there; the choice is marked and cannot be run
     */
    public record Choice(String id, ItemStack icon, Component name, Component detail, Component action, boolean current, Runnable run) {}

    private static final List<RoomMenuTab> ADDED = new ArrayList<>();
    public static synchronized void register(RoomMenuTab tab) { ADDED.add(tab); }
    static synchronized List<RoomMenuTab> added() { return List.copyOf(ADDED); }
}
