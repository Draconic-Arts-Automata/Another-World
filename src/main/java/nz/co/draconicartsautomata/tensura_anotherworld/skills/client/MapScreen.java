package nz.co.draconicartsautomata.tensura_anotherworld.skills.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.WorldMap;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.core.ChunkSet;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.network.MapPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The World Map: the explored land of the world the player is in, dim where they haven't been themselves. Drag to move, scroll to come nearer or
 * go farther, press a place to choose it and then the button to go there.
 */
public final class MapScreen extends Screen {
    private static final String K = "screen.tensura_anotherworld.map.";
    private static final int EDGE = 16, TOP = 22, FOOT = 30, BLOCKS = 512;
    private static final double[] SCALES = {0.5, 1, 2, 3, 4};

    /** A region as drawn, or asked for and not here yet. */
    private static final class Tile {
        @Nullable ResourceLocation texture;
        long[] been = new long[ChunkSet.WORDS];
    }

    private final Map<Long, Tile> tiles = new HashMap<>();
    private final double cost;
    /** The place in the middle, in blocks. */
    private double x, z;
    private int zoom = 2;
    private boolean dragged;
    private int @Nullable [] chosen;
    private Button go;

    private MapScreen(double cost) {
        super(Component.translatable(K + "title"));
        this.cost = cost;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            x = mc.player.getX();
            z = mc.player.getZ();
        }
    }

    public static void open(double cost) {
        Minecraft.getInstance().setScreen(new MapScreen(cost));
    }

    public static void receive(MapPayloads.Region region) {
        if (Minecraft.getInstance().screen instanceof MapScreen map) map.put(region);
    }

    private void put(MapPayloads.Region region) {
        Tile tile = tiles.get(ChunkSet.key(region.x(), region.z()));
        if (tile == null) return;
        tile.been = region.been();
        int n = WorldMap.PIXELS;
        if (region.colours().length != n * n) return;
        NativeImage image = new NativeImage(n, n, false);
        for (int pz = 0; pz < n; pz++) {
            for (int px = 0; px < n; px++) {
                int packed = region.colours()[pz * n + px] & 0xFF, colour = packed < 4 ? 0 : MapColor.getColorFromPackedId(packed);
                if (colour != 0 && !ChunkSet.has(tile.been, px / WorldMap.CELLS, pz / WorldMap.CELLS)) colour = dim(colour);
                image.setPixelRGBA(px, pz, colour);
            }
        }
        drop(tile);
        tile.texture = minecraft.getTextureManager().register("tensura_anotherworld_map", new DynamicTexture(image));
    }

    private static int dim(int colour) {
        return colour & 0xFF000000 | (colour >> 16 & 255) * 2 / 5 << 16 | (colour >> 8 & 255) * 2 / 5 << 8 | (colour & 255) * 2 / 5;
    }

    private void drop(Tile tile) {
        if (tile.texture != null) minecraft.getTextureManager().release(tile.texture);
        tile.texture = null;
    }

    @Override
    protected void init() {
        go = addRenderableWidget(Button.builder(Component.translatable(K + "go"), b -> {
            if (chosen == null) return;
            PacketDistributor.sendToServer(new MapPayloads.Go(chosen[0], chosen[1]));
            onClose();
        }).bounds(width - EDGE - 110, height - FOOT + 5, 110, 20).build());
        choose(chosen);
    }

    private void choose(int @Nullable [] place) {
        chosen = place;
        go.active = place != null && been(place[0], place[1]);
    }

    private boolean been(int bx, int bz) {
        Tile tile = tiles.get(ChunkSet.key(bx >> 9, bz >> 9));
        return tile != null && ChunkSet.has(tile.been, bx >> 4, bz >> 4);
    }

    /** Screen pixels a block. */
    private double scale() {
        return SCALES[zoom] / 4;
    }

    private int blockX(double mouseX) {
        return Mth.floor(x + (mouseX - width / 2.0) / scale());
    }

    private int blockZ(double mouseY) {
        return Mth.floor(z + (mouseY - (TOP + height - FOOT) / 2.0) / scale());
    }

    private int screenX(double blockX) {
        return (int) Math.round(width / 2.0 + (blockX - x) * scale());
    }

    private int screenZ(double blockZ) {
        return (int) Math.round((TOP + height - FOOT) / 2.0 + (blockZ - z) * scale());
    }

    private boolean onMap(double mouseX, double mouseY) {
        return mouseX >= EDGE && mouseX < width - EDGE && mouseY >= TOP && mouseY < height - FOOT;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        g.fill(EDGE - 2, TOP - 2, width - EDGE + 2, height - FOOT + 2, 0xFF6B5A3A);
        g.fill(EDGE, TOP, width - EDGE, height - FOOT, 0xFF17140F);
        g.enableScissor(EDGE, TOP, width - EDGE, height - FOOT);
        for (int rx = blockX(EDGE) >> 9; rx <= blockX(width - EDGE) >> 9; rx++) {
            for (int rz = blockZ(TOP) >> 9; rz <= blockZ(height - FOOT) >> 9; rz++) {
                int askX = rx, askZ = rz;
                Tile tile = tiles.computeIfAbsent(ChunkSet.key(rx, rz), k -> {
                    PacketDistributor.sendToServer(new MapPayloads.Ask(askX, askZ));
                    return new Tile();
                });
                if (tile.texture == null) continue;
                int x0 = screenX(rx * (double) BLOCKS), z0 = screenZ(rz * (double) BLOCKS);
                int w = screenX((rx + 1.0) * BLOCKS) - x0, h = screenZ((rz + 1.0) * BLOCKS) - z0;
                g.blit(tile.texture, x0, z0, w, h, 0, 0, WorldMap.PIXELS, WorldMap.PIXELS, WorldMap.PIXELS, WorldMap.PIXELS);
            }
        }
        if (minecraft.player != null) mark(g, screenX(minecraft.player.getX()), screenZ(minecraft.player.getZ()), 0xFFFFFFFF);
        if (chosen != null) mark(g, screenX(chosen[0] + 0.5), screenZ(chosen[1] + 0.5), go.active ? 0xFFFFD35A : 0xFFD8564A);
        g.disableScissor();
    }

    private static void mark(GuiGraphics g, int cx, int cy, int colour) {
        g.fill(cx - 3, cy - 3, cx + 4, cy + 4, 0xFF000000);
        g.fill(cx - 2, cy - 2, cx + 3, cy + 3, colour);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        g.drawString(font, title, EDGE, 7, 0xFFE9D9B0);
        if (onMap(mouseX, mouseY)) {
            String at = blockX(mouseX) + ", " + blockZ(mouseY);
            g.drawString(font, at, width - EDGE - font.width(at), 7, 0xFFC8C8C8);
        }
        Component line = chosen == null ? Component.translatable(K + "choose") : go.active ? Component.translatable(K + "chosen", chosen[0], chosen[1], Math.round(cost))
                : Component.translatable(K + "never_been");
        g.drawWordWrap(font, line, EDGE, height - FOOT + 7, width - 2 * EDGE - 118, 0xFFC8C8C8);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        dragged = false;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (super.mouseDragged(mouseX, mouseY, button, dx, dy)) return true;
        if (!onMap(mouseX, mouseY)) return false;
        dragged = true;
        x -= dx / scale();
        z -= dy / scale();
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (super.mouseReleased(mouseX, mouseY, button)) return true;
        if (dragged || button != 0 || !onMap(mouseX, mouseY)) return false;
        choose(new int[]{blockX(mouseX), blockZ(mouseY)});
        return true;
    }

    /** Comes nearer or goes farther, keeping the place under the mouse where it is. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double sx, double sy) {
        int next = Mth.clamp(zoom + (sy > 0 ? 1 : -1), 0, SCALES.length - 1);
        if (next == zoom || !onMap(mouseX, mouseY)) return false;
        double ox = mouseX - width / 2.0, oz = mouseY - (TOP + height - FOOT) / 2.0, before = scale();
        zoom = next;
        x += ox / before - ox / scale();
        z += oz / before - oz / scale();
        return true;
    }

    @Override
    public void removed() {
        tiles.values().forEach(this::drop);
        tiles.clear();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
