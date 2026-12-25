package dev.capsulearena.arena.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.capsulearena.arena.battle.SourceTagShipData;
import dev.capsulearena.client.renderer.UnitPreview;
import dev.capsulearena.content.ContentIdentity;
import dev.capsulearena.content.PrivateContentStreams;
import dev.capsulearena.hud.SourceUiLibrary;
import dev.capsulearena.hud.SourceUnitCatalog;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Drawing shared by the room windows. Everything but the units comes from the game's own container art, so a
 * resource pack that restyles chests and buttons restyles these windows too. */
final class RoomUi {
    static final int LABEL = 0x404040, FAINT = 0x6B6B6B, RED = 0xA32020, GREEN = 0x2B7A2B, WHITE = 0xFFFFFF;
    static final int TEAM_ONE = 0xFF2F62B8, TEAM_TWO = 0xFFC2601A, NO_TEAM = 0xFFB8903A;
    private static final ResourceLocation CONTAINER = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    private static final ResourceLocation FLOOR = ResourceLocation.withDefaultNamespace("textures/block/smooth_stone.png");
    private static final ResourceLocation WALL = ResourceLocation.withDefaultNamespace("textures/block/deepslate_tiles.png");
    private static final float STANDING_BLOCKS = 2.6f;
    private static final Set<Integer> MISSING = new HashSet<>();
    private static long loadedFrame = -1;

    private RoomUi() {}

    static String text(String key, Object... values) { return I18n.get("arena.matches." + key, values); }
    static Component label(String key, Object... values) { return Component.translatable("arena.matches." + key, values); }
    static int teamColor(int team) { return team == 1 ? TEAM_ONE : team == 2 ? TEAM_TWO : NO_TEAM; }

    /** Whether this is one of the windows for rooms, and not one an add-on made with the same base. */
    static boolean isRoomWindow(net.minecraft.client.gui.screens.Screen screen) {
        return screen instanceof ArenaRoomSetupScreen || screen instanceof ArenaRoomScreen || screen instanceof RoomPickerScreen;
    }

    static String unitName(int unit) {
        String key = "arena.matches." + unit;
        if (I18n.exists(key)) return I18n.get(key);
        var entry = SourceUnitCatalog.bundled().entry(unit);
        return entry == null ? Integer.toString(unit) : entry.name();
    }

    static String pilotName(UUID pilot) {
        var connection = Minecraft.getInstance().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(pilot);
        return info == null ? pilot.toString().substring(0, 6) : info.getProfile().getName();
    }

    static String modeKey(int mode, int roomType) {
        if (roomType == 1) return "personal";
        return switch (mode) {
            case 3 -> "death";
            case 6 -> "grid";
            case 7 -> "tag";
            case 9 -> "leader";
            case 11 -> "practice";
            default -> "time";
        };
    }

    /** The chest window at any size: its corners and edges, with its blank title row as the filling. */
    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        final int e = 4, right = 172, bottom = 218;
        part(g, x + e, y + e, w - 2 * e, h - 2 * e, 9, 5, 158, 10);
        part(g, x + e, y, w - 2 * e, e, 9, 0, 158, e);
        part(g, x + e, y + h - e, w - 2 * e, e, 9, bottom, 158, e);
        part(g, x, y + e, e, h - 2 * e, 0, 5, e, 10);
        part(g, x + w - e, y + e, e, h - 2 * e, right, 5, e, 10);
        part(g, x, y, e, e, 0, 0, e, e);
        part(g, x + w - e, y, e, e, right, 0, e, e);
        part(g, x, y + h - e, e, e, 0, bottom, e, e);
        part(g, x + w - e, y + h - e, e, e, right, bottom, e, e);
    }
    private static void part(GuiGraphics g, int x, int y, int w, int h, int u, int v, int uw, int vh) {
        g.blit(CONTAINER, x, y, w, h, u, v, uw, vh, 256, 256);
    }

    /** An item slot at any size; its one-pixel rim keeps its width. */
    static void slot(GuiGraphics g, int x, int y, int w, int h) {
        int[] xs = {x, x + 1, x + w - 1}, ws = {1, w - 2, 1}, us = {0, 1, 17}, uw = {1, 16, 1};
        int[] ys = {y, y + 1, y + h - 1}, hs = {1, h - 2, 1};
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) stretch(g, xs[i], ys[j], ws[i], hs[j], us[i], us[j], uw[i], uw[j]);
    }
    private static void stretch(GuiGraphics g, int x, int y, int w, int h, int u, int v, int uw, int vh) {
        var sprite = Minecraft.getInstance().getGuiSprites().getSprite(SLOT);
        RenderSystem.setShaderTexture(0, sprite.atlasLocation());
        RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);
        var matrix = g.pose().last().pose();
        var b = com.mojang.blaze3d.vertex.Tesselator.getInstance().begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS,
                com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX);
        float u0 = sprite.getU(u / 18f), u1 = sprite.getU((u + uw) / 18f), v0 = sprite.getV(v / 18f), v1 = sprite.getV((v + vh) / 18f);
        b.addVertex(matrix, x, y, 0).setUv(u0, v0);
        b.addVertex(matrix, x, y + h, 0).setUv(u0, v1);
        b.addVertex(matrix, x + w, y + h, 0).setUv(u1, v1);
        b.addVertex(matrix, x + w, y, 0).setUv(u1, v0);
        com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(b.buildOrThrow());
    }

    /** A recessed hangar bay of blocks for units to stand in. @return the height of its floor */
    static int bay(GuiGraphics g, int x, int y, int w, int h, int floor) {
        slot(g, x, y, w, h);
        g.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
        g.setColor(.95f, .97f, 1, 1);
        tiles(g, WALL, x + 1, y + 1, w - 2, h - 2 - floor);
        g.setColor(.62f, .62f, .64f, 1);
        tiles(g, FLOOR, x + 1, y + h - 1 - floor, w - 2, floor);
        g.setColor(1, 1, 1, 1);
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1 - floor, 0x60000000, 0x00000000);
        g.fill(x + 1, y + h - 1 - floor, x + w - 1, y + h - floor, 0x60FFFFFF);
        g.disableScissor();
        return y + h - 1 - floor;
    }
    private static void tiles(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h) {
        g.blit(texture, x, y, 0, 0, w, h, 16, 16);
    }

    /** The unit's catalogue picture, fitted into a square. */
    static void portrait(GuiGraphics g, int unit, int x, int y, int size) {
        var catalog = SourceUnitCatalog.bundled();
        var entry = catalog.entry(unit);
        if (entry != null) sprite(g, catalog.library(), entry.sprite(1), x, y, size, size);
    }

    static boolean sprite(GuiGraphics g, SourceUiLibrary library, String id, int x, int y, int w, int h) {
        var sprite = library.sprite(id);
        if (sprite == null || sprite.frames().isEmpty()) return false;
        var f = sprite.frames().getFirst();
        var texture = library.texture(f.texturePath());
        if (texture == null) return false;
        float scale = Math.min((float) w / f.width(), (float) h / f.height());
        int dw = Math.round(f.width() * scale), dh = Math.round(f.height() * scale);
        RenderSystem.enableBlend();
        g.blit(ResourceLocation.parse(texture.resource()), x + (w - dw) / 2, y + (h - dh) / 2, dw, dh,
                f.u0() * texture.width(), f.v0() * texture.height(), Math.round((f.u1() - f.u0()) * texture.width()),
                Math.round((f.v1() - f.v0()) * texture.height()), texture.width(), texture.height());
        return true;
    }

    /** Draws the unit in its idle motion, standing at (x, feet) and at most this wide and high. Units keep one scale
     * unless one would not fit. The picture takes its place while the model is missing. */
    static void unit(GuiGraphics g, int unit, float x, float feet, float width, float height, float yaw, long since) {
        if (!MISSING.contains(unit)) {
            String id = Integer.toString(unit);
            if (!UnitPreview.loaded(id)) {
                // One new model per frame keeps a full room responsive while it loads.
                if (loadedFrame == frames) return;
                loadedFrame = frames;
            }
            var size = UnitPreview.bounds(id);
            if (size != null) {
                float below = Math.min(0, size.bottom());
                float scale = Math.min(height / Math.max(STANDING_BLOCKS, size.top() - below), width * .62f / Math.max(.1f, size.reach()));
                g.flush();
                com.mojang.blaze3d.platform.Lighting.setupForEntityInInventory();
                g.pose().pushPose();
                g.pose().translate(x, feet + below * scale, 150);
                g.pose().scale(scale, -scale, scale);
                g.pose().mulPose(Axis.XP.rotationDegrees(5));
                g.pose().mulPose(Axis.YP.rotationDegrees(yaw));
                UnitPreview.draw(id, (net.minecraft.Util.getMillis() - since) / 1000f, g.pose(), g.bufferSource(), LightTexture.FULL_BRIGHT);
                g.pose().popPose();
                g.flush();
                com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
                return;
            }
            MISSING.add(unit);
        }
        int side = (int) Math.min(width, height);
        portrait(g, unit, Math.round(x - side / 2f), Math.round(feet - side), side);
    }
    private static long frames;
    static void nextFrame() { frames++; }
    static void forgetMissing() { MISSING.clear(); }

    /** Pictures of the carriers, when the content supplies them. */
    private static final class ShipArt {
        static final SourceUiLibrary LIBRARY = load();
        private static SourceUiLibrary load() {
            String path = "assets/" + ContentIdentity.namespace() + "/" + ContentIdentity.root() + "/room-adapter.json";
            try (var stream = PrivateContentStreams.open(path)) {
                return stream == null ? null : SourceUnitCatalog.bundled().library().withGraphics(com.google.gson.JsonParser
                        .parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject());
            } catch (java.io.IOException | RuntimeException error) {
                dev.capsulearena.CapsuleArena.LOGGER.warn("Carrier pictures are unavailable", error);
                return null;
            }
        }
    }
    static List<Integer> ships() { return SourceTagShipData.profiles().keySet().stream().sorted().toList(); }
    static void ship(GuiGraphics g, int ship, int x, int y, int w, int h) {
        if (ShipArt.LIBRARY == null || !sprite(g, ShipArt.LIBRARY, "room-ship/" + ship, x, y, w, h)) {
            int size = Math.min(w, h);
            g.pose().pushPose();
            g.pose().translate(x + (w - size) / 2f, y + (h - size) / 2f, 0);
            g.pose().scale(size / 16f, size / 16f, 1);
            g.renderItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BEACON), 0, 0);
            g.pose().popPose();
        }
    }
    static String shipName(int ship) { return text("ship") + " " + (ships().indexOf(ship) + 1); }
}
