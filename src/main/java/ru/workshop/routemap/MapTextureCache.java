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

    // Размер кэша (1024x1024 блока вокруг центра)
    private static final int SIZE = 1024;
    private static final int HALF = SIZE / 2;
    private static int centerX = 0;
    private static int centerZ = 0;

    /**
     * Вызывай этот метод каждый раз, когда сканер записывает новые блоки в TerrainData
     */
    public static void markDirty() {
        dirty = true;
    }

    /**
     * Перерисовывает картинку в памяти только если появились новые блоки
     * @param terrainColors Карта координат (packed long BlockPos или ключ) -> RGB цвет блока
     */
    public static void updateTexture(int playerX, int playerZ, Map<Long, Integer> terrainColors) {
        if (texture == null) {
            image = new NativeImage(SIZE, SIZE, true);
            texture = new NativeImageBackedTexture(image);
            textureId = Identifier.of("routemap", "dynamic_terrain_map");
            MinecraftClient.getInstance().getTextureManager().registerTexture(textureId, texture);
            dirty = true;
        }

        // Если игрок ушел далеко от центра кэша — сдвигаем центр и перерисовываем
        if (Math.abs(playerX - centerX) > 256 || Math.abs(playerZ - centerZ) > 256) {
            centerX = playerX;
            centerZ = playerZ;
            dirty = true;
        }

        if (!dirty) return;

        // Очищаем картинку (прозрачный фон)
        image.fillRect(0, 0, SIZE, SIZE, 0x00000000);

        for (Map.Entry<Long, Integer> entry : terrainColors.entrySet()) {
            long packedPos = entry.getKey();
            // Распаковка координат X и Z (стандартный формат: X в старших 32 битах, Z в младших)
            int bx = (int) (packedPos >> 32);
            int bz = (int) packedPos;

            int px = (bx - centerX) + HALF;
            int pz = (bz - centerZ) + HALF;

            if (px >= 0 && px < SIZE && pz >= 0 && pz < SIZE) {
                int rgb = entry.getValue();
                // NativeImage использует формат ABGR (Alpha, Blue, Green, Red)
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                int abgr = (0xFF << 24) | (b << 16) | (g << 8) | r;

                image.setColorArgb(px, pz, abgr);
            }
        }

        // Загружаем готовую картинку в видеокарту за 1 операцию
        texture.upload();
        dirty = false;
    }

    /**
     * Быстрая отрисовка всей карты одним вызовом на экране FullMapScreen
     */
    public static void drawMap(DrawContext context, int screenCenterX, int screenCenterY, int mapCenterX, int mapCenterZ, float zoom) {
        if (textureId == null) return;

        context.getMatrices().push();
        context.getMatrices().translate(screenCenterX, screenCenterY, 0);
        context.getMatrices().scale(zoom, zoom, 1.0f);

        int drawX = (centerX - mapCenterX) - HALF;
        int drawY = (centerZ - mapCenterZ) - HALF;

        // В 1.21.11 используется RenderLayer::getGuiTextured для отрисовки GUI-текстур
        context.drawTexture(RenderLayer::getGuiTextured, textureId, drawX, drawY, 0, 0, SIZE, SIZE, SIZE, SIZE);

        context.getMatrices().pop();
    }
}
