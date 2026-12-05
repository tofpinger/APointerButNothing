package com.tofpinger.apbn.intro;

import com.badlogic.gdx.graphics.g2d.Sprite;

/** Bố cục PNG của bông Poynting, dùng chung cho Intro và màn kết. Không quản lý giải đố. */
public final class BloomLayout {
    public static final int PETALS_PER_LAYER = 4;
    private static final float CANVAS_WIDTH = 600f;
    private static final float CANVAS_HEIGHT = 650f;
    private static final float BACK_PETAL_SCALE = 1.30f;
    // Khớp GameConfig.PETAL_IMAGE_PATHS: lớp 3, 2, 1; mỗi lớp back, left, right, front.
    private static final float[] PETAL_X = {231, 179, 285, 225, 211, 144, 280, 204, 184, 98, 274, 174};
    private static final float[] PETAL_Y = {324, 377, 377, 353, 242, 304, 304, 280, 158, 230, 230, 206};
    private static final float[] PETAL_WIDTH = {138, 136, 136, 150, 178, 175, 175, 192, 231, 228, 228, 251};
    private static final float[] PETAL_HEIGHT = {254, 229, 229, 241, 330, 297, 297, 314, 408, 367, 367, 388};
    private static final float BASE_X = 90f, BASE_Y = 472f, BASE_WIDTH = 420f, BASE_HEIGHT = 160f;
    private static final float CORE_X = 228f, CORE_Y = 403f, CORE_WIDTH = 145f, CORE_HEIGHT = 191f;

    private BloomLayout() {
    }

    public static int petalCount() {
        return PETAL_X.length;
    }

    public static float centerX(float compositionX) {
        return compositionX + GameConfig.OVERVIEW_FLOWER_OFFSET_X;
    }

    public static float centerY(float compositionY) {
        return compositionY + GameConfig.OVERVIEW_FLOWER_OFFSET_Y;
    }

    public static void placeBaseBack(Sprite sprite, float centerX, float centerY, float scale) {
        place(sprite, BASE_X, BASE_Y, BASE_WIDTH, BASE_HEIGHT, centerX, centerY, scale, 0f, 0f, 0f);
    }

    public static void placeBaseFront(Sprite sprite, float centerX, float centerY, float scale) {
        place(sprite, BASE_X, BASE_Y, BASE_WIDTH, BASE_HEIGHT, centerX, centerY, scale, 0f, 0f, 0f);
    }

    public static void placeCore(Sprite sprite, float centerX, float centerY, float scale) {
        place(sprite, CORE_X, CORE_Y, CORE_WIDTH, CORE_HEIGHT, centerX, centerY, scale, 0f, 0f, 0f);
    }

    public static void placePetal(Sprite sprite, int index, float centerX, float centerY, float scale,
                                  float offsetX, float offsetY, float rotation) {
        if (index < 0 || index >= PETAL_X.length) {
            throw new IllegalArgumentException("BloomLayout: chỉ số cánh ngoài khoảng.");
        }
        float backScale = index % PETALS_PER_LAYER == 0 ? BACK_PETAL_SCALE : 1f;
        float width = PETAL_WIDTH[index] * backScale;
        float height = PETAL_HEIGHT[index] * backScale;
        float x = PETAL_X[index] - (width - PETAL_WIDTH[index]) * 0.5f;
        float y = PETAL_Y[index] - (height - PETAL_HEIGHT[index]);
        place(sprite, x, y, width, height, centerX, centerY, scale, offsetX, offsetY, rotation);
    }

    private static void place(Sprite sprite, float x, float y, float width, float height,
                              float centerX, float centerY, float scale,
                              float offsetX, float offsetY, float rotation) {
        float fittedWidth = GameConfig.fitWidth(sprite.getTexture().getWidth(),
                sprite.getTexture().getHeight(), width, height);
        float fittedHeight = GameConfig.fitHeight(sprite.getTexture().getWidth(),
                sprite.getTexture().getHeight(), width, height);
        // Neo giữa đáy khung metadata, giữ tỷ lệ PNG và gốc cánh nối với đế lá.
        float drawX = centerX(centerX) + (x + (width - fittedWidth) * 0.5f - CANVAS_WIDTH * 0.5f)
                * scale + offsetX;
        float drawY = centerY(centerY) + (CANVAS_HEIGHT * 0.5f - y - height) * scale + offsetY;
        sprite.setBounds(drawX, drawY, fittedWidth * scale, fittedHeight * scale);
        sprite.setOriginCenter();
        sprite.setRotation(rotation);
    }
}
