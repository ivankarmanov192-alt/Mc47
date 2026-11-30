package ru.workshop.routemap;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.util.Map;

public class MapTextureCache {
    private static NativeImage image;
    private static NativeImageBackedTexture texture;
    private static Identifier textureId;
    private static boolean dirty = true;

    private static final int SIZE = 1024;
    private static final int HALF = SIZE / 2;
    private static int centerGX = Integer.MIN_VALUE;
    private static int centerGZ = Integer.MIN_VALUE;

    public static void markDirty() {
        dirty = true;
    }

    public static void updateTexture(int viewCenterX, int viewCenterZ) {
        if (texture == null) {
            image = new NativeImage(SIZE, SIZE, true);
            texture = new NativeImageBackedTexture(image);
            textureId = Identifier.of("routemap", "dynamic_terrain_map");
            MinecraftClient.getInstance().getTextureManager().registerTexture(textureId, texture);
            dirty = true;
        }

        int targetGX = viewCenterX >> 1;
        int targetGZ = viewCenterZ >> 1;

        if (centerGX == Integer.MIN_VALUE || Math.abs(targetGX - centerGX) > 256 || Math.abs(targetGZ - centerGZ) > 256) {
            centerGX = targetGX;
            centerGZ = targetGZ;
            dirty = true;
        }

        if (!dirty) return;

        image.fillRect(0, 0, SIZE, SIZE, 0x00000000);

        for (Map.Entry<Long, Integer> entry : MapStorage.terrain.entrySet()) {
            long key = entry.getKey();
            int gx = (int) (key >> 32);
            int gz = (int) key;

            int px = (gx - centerGX) + HALF;
            int pz = (gz - centerGZ) + HALF;

            if (px >= 0 && px < SIZE && pz >= 0 && pz < SIZE) {
                int val = entry.getValue();
                int y = (val >> 24) & 0xFF;
                int r = (val >> 16) & 0xFF;
                int g = (val >> 8) & 0xFF;
                int b = val & 0xFF;

                Integer northVal = MapStorage.terrain.get(MapStorage.packGrid(gx, gz - 1));
                float shade = 1.0f;
                if (northVal != null) {
                    int ny = (northVal >> 24) & 0xFF;
                    if (y > ny) shade = 1.15f;
                    else if (y < ny) shade = 0.82f;
                }

                r = Math.min(255, (int) (r * shade));
                g = Math.min(255, (int) (g * shade));
                b = Math.min(255, (int) (b * shade));

                int abgr = (0xFF << 24) | (b << 16) | (g << 8) | r;
                image.setColorArgb(px, pz, abgr);
            }
        }

        texture.upload();
        dirty = false;
    }

    public static void drawMap(DrawContext ctx, int midX, int midY, int mapRight, int height, double viewCenterX, double viewCenterZ, double zoom) {
        if (textureId == null) return;

        ctx.enableScissor(0, 36, mapRight, height - 20);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(midX, midY, 0);
        float scale = (float) (zoom * 2.0);
        ctx.getMatrices().scale(scale, scale, 1.0f);

        float drawX = (float) ((centerGX * 2.0 - viewCenterX) / 2.0 - HALF);
        float drawY = (float) ((centerGZ * 2.0 - viewCenterZ) / 2.0 - HALF);

        ctx.drawTexture(RenderLayer::getGuiTextured, textureId, (int) drawX, (int) drawY, 0, 0, SIZE, SIZE, SIZE, SIZE);
        ctx.getMatrices().pop();
        ctx.disableScissor();
    }
}
