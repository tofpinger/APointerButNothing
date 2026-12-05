package com.tofpinger.apbn.intro;

import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;

/** Bông Poynting ghép theo vị trí của assembly_metadata.json trên canvas 600 x 650. */
public final class FlowerPuzzle implements Disposable {
    public enum PetalState { INTACT, DRAGGING, FADING, REMOVED }

    public static final float PETAL_DETACH_DISTANCE = 170f;
    public static final float PETAL_FADE_DURATION_SECONDS = 0.8f;
    public static final float PETAL_SPRING_RATE = 12f;
    public static final float TILT_DEGREES_PER_UNIT = 0.15f;
    public static final float MAX_TILT_DEGREES = 25f;
    private static final float CORE_FLASH_DURATION_SECONDS = 1.4f;
    private static final float CORE_FLASH_FADE_OUT_SECONDS = 0.7f;
    private static final float CORE_FLASH_WIDTH = 900f;
    private static final float CORE_FLASH_HEIGHT = 900f;
    private static final float CORE_FLASH_MAX_ALPHA = 1f;
    private static final float CORE_FLASH_INTENSITY = 1.6f;
    private static final float PETAL_GLOW_TINT_RED = 1f;
    private static final float PETAL_GLOW_TINT_GREEN = 0.58f;
    private static final float PETAL_GLOW_TINT_BLUE = 0.22f;
    private static final float PETAL_SURFACE_GLOW_ALPHA = 0.34f;
    private static final float[] BLOOM_SPARKLE_X = {
            -210f, -165f, -90f, 0f, 95f, 170f, 220f, 230f, 185f, 115f, 30f,
            -60f, -150f, -230f, -180f, -30f, 120f, 210f, 150f, 0f, -100f, -220f
    };
    private static final float[] BLOOM_SPARKLE_Y = {
            40f, 120f, 190f, 235f, 205f, 145f, 70f, -20f, -100f, -165f, -185f,
            -175f, -130f, -55f, 250f, 285f, 245f, 190f, -210f, -245f, -210f, 145f
    };
    private static final float[] BLOOM_SPARKLE_SIZE = {
            10f, 8f, 12f, 9f, 11f, 8f, 12f, 9f, 11f, 8f, 10f,
            9f, 12f, 8f, 10f, 12f, 9f, 11f, 8f, 12f, 9f, 11f
    };
    private static final int PETALS_PER_LAYER = BloomLayout.PETALS_PER_LAYER;
    private static final float BACK_PETAL_FADE_DELAY_SECONDS = 0.18f;

    private final int count = GameConfig.PETAL_COUNT;
    private final PoyntingCursor poynting;
    private final Sprite baseBackSprite;
    private final Sprite baseFrontSprite;
    private final Sprite coreSprite;
    private final Sprite coreFlashSprite;
    private final ShaderProgram coreFlashShader;
    private final Sprite[] petalSprites;
    private final PetalState[] states;
    private final float[] offX;
    private final float[] offY;
    private final float[] fadeTimeRemaining;
    private final float[] backPetalDelayRemaining;
    private final boolean[] backPetalDelayStarted;
    private float centerX = GameConfig.FLOWER_COMPOSITION_CENTER_X;
    private float centerY = GameConfig.FLOWER_COMPOSITION_CENTER_Y;
    private float zoom = GameConfig.OVERVIEW_FLOWER_SCALE;
    private boolean visible = true;
    private int dragged = -1;
    private float grabX, grabY, pointerX, pointerY;
    private int removedCount;
    private float coreFlashTime = -1f;
    private float sparkleTime;
    private boolean finished;

    public FlowerPuzzle(AssetCatalog assets, PoyntingCursor poynting) {
        if (assets == null || poynting == null) {
            throw new IllegalArgumentException("FlowerPuzzle: assets và poynting không được null.");
        }
        if (count != BloomLayout.petalCount() || count != GameConfig.PETAL_IMAGE_PATHS.size()) {
            throw new IllegalStateException("FlowerPuzzle: thiếu ảnh hoặc vị trí của cánh hoa.");
        }
        this.poynting = poynting;
        baseBackSprite = new Sprite(assets.getBloomBaseBackTexture());
        baseFrontSprite = new Sprite(assets.getBloomBaseFrontTexture());
        coreSprite = new Sprite(assets.getBloomCoreTexture());
        coreFlashSprite = new Sprite(assets.getTexture(GameConfig.WHITE_FLASH_IMAGE));
        petalSprites = new Sprite[count];
        states = new PetalState[count];
        offX = new float[count];
        offY = new float[count];
        fadeTimeRemaining = new float[count];
        backPetalDelayRemaining = new float[count];
        backPetalDelayStarted = new boolean[count];
        for (int i = 0; i < count; i++) {
            petalSprites[i] = new Sprite(assets.getPetalTexture(i));
            states[i] = PetalState.INTACT;
        }
        coreFlashShader = createCoreFlashShader();
        syncPoynting();
    }

    public void setCenter(float x, float y) {
        centerX = x;
        centerY = y;
        syncPoynting();
    }

    public void setZoom(float zoom) {
        if (zoom <= 0f) throw new IllegalArgumentException("FlowerPuzzle: zoom phải > 0.");
        this.zoom = zoom;
        syncPoynting();
    }

    public float getZoom() { return zoom; }
    public float getFocusX() { return groupCenterX(); }
    public float getFocusY() { return groupCenterY(); }
    public float getCompositionCenterX() { return groupCenterX(); }
    public float getCompositionCenterY() { return groupCenterY(); }

    public void setPoyntingFrame(float frameWidth, float frameHeight) {
        poynting.setFrame(frameWidth, frameHeight);
        if (!finished) syncPoynting();
    }

    public void setVisible(boolean visible) { this.visible = visible; }
    public boolean isVisible() { return visible; }
    public PetalState getPetalState(int index) { checkIndex(index); return states[index]; }
    public int getRemovedCount() { return removedCount; }
    public boolean isCompleted() { return removedCount == count; }
    public boolean isFinished() { return finished; }
    public int getDraggedPetal() { return dragged; }

    /** Nhịp sáng 0..1 dùng chung cho white flash và sprite Poynting khi xuất hiện. */
    public float getRevealLightStrength() {
        if (coreFlashTime < 0f) return 0f;
        float rise = MathUtils.clamp(coreFlashTime / CORE_FLASH_DURATION_SECONDS, 0f, 1f);
        float fall = MathUtils.clamp((coreFlashTime - CORE_FLASH_DURATION_SECONDS)
                / CORE_FLASH_FADE_OUT_SECONDS, 0f, 1f);
        return rise * rise * (3f - 2f * rise) * (1f - fall * fall * (3f - 2f * fall));
    }

    /** Chỉ cánh trước và hai bên của lớp ngoài cùng chưa gỡ hết nhận input. */
    public int petalAt(float x, float y) {
        if (!visible || finished || coreFlashTime >= 0f) return -1;
        int first = activeLayerStart();
        for (int i = first + PETALS_PER_LAYER - 1; i > first; i--) {
            if (states[i] == PetalState.INTACT && petalContains(i, x, y)) return i;
        }
        return -1;
    }

    public boolean beginDrag(float x, float y) {
        if (dragged != -1) return false;
        int i = petalAt(x, y);
        if (i == -1) return false;
        states[i] = PetalState.DRAGGING;
        dragged = i;
        grabX = x - offX[i];
        grabY = y - offY[i];
        pointerX = x;
        pointerY = y;
        return true;
    }

    public void dragTo(float x, float y) {
        if (dragged != -1) { pointerX = x; pointerY = y; }
    }

    public void endDrag() {
        if (dragged != -1) { states[dragged] = PetalState.INTACT; dragged = -1; }
    }

    public void update(float delta) {
        if (delta <= 0f) return;
        sparkleTime = (sparkleTime + delta) % 10000f;
        updatePetals(delta);
        updateDrag();
        if (coreFlashTime < 0f && removedCount == count && allPetalsRemoved()) {
            coreFlashTime = 0f;
        } else if (coreFlashTime >= 0f) {
            coreFlashTime = Math.min(coreFlashTime + delta,
                    CORE_FLASH_DURATION_SECONDS + CORE_FLASH_FADE_OUT_SECONDS);
        }
        if (!finished && coreFlashTime >= CORE_FLASH_DURATION_SECONDS) {
            finished = true;
            poynting.setVisible(true);
        }
        if (!finished) syncPoynting();
    }

    private void updateDrag() {
        if (dragged == -1) return;
        int d = dragged;
        offX[d] = pointerX - grabX;
        offY[d] = pointerY - grabY;
        float distance = (float) Math.sqrt(offX[d] * offX[d] + offY[d] * offY[d]);
        if (distance >= PETAL_DETACH_DISTANCE * zoom) {
            fadePetal(d);
            dragged = -1;
        }
    }

    private void fadePetal(int index) {
        states[index] = PetalState.FADING;
        fadeTimeRemaining[index] = PETAL_FADE_DURATION_SECONDS;
        removedCount++;
    }

    private void updatePetals(float dt) {
        float spring = (float) Math.exp(-PETAL_SPRING_RATE * dt);
        for (int i = 0; i < count; i++) {
            if (states[i] == PetalState.INTACT) {
                offX[i] *= spring;
                offY[i] *= spring;
            } else if (states[i] == PetalState.FADING) {
                fadeTimeRemaining[i] = Math.max(0f, fadeTimeRemaining[i] - dt);
                if (fadeTimeRemaining[i] <= 0f) states[i] = PetalState.REMOVED;
            }
        }
        updateBackPetalFade(dt);
    }

    /** Cánh lưng tự mờ một nhịp sau khi ba cánh còn lại của lớp đã biến mất. */
    private void updateBackPetalFade(float dt) {
        for (int first = 0; first < count; first += PETALS_PER_LAYER) {
            if (states[first] != PetalState.INTACT) continue;
            boolean otherPetalsRemoved = true;
            for (int i = first + 1; i < first + PETALS_PER_LAYER; i++) {
                if (states[i] != PetalState.REMOVED) {
                    otherPetalsRemoved = false;
                    break;
                }
            }
            if (!otherPetalsRemoved) continue;
            if (!backPetalDelayStarted[first]) {
                backPetalDelayStarted[first] = true;
                backPetalDelayRemaining[first] = BACK_PETAL_FADE_DELAY_SECONDS;
                continue;
            }
            backPetalDelayRemaining[first] = Math.max(0f, backPetalDelayRemaining[first] - dt);
            if (backPetalDelayRemaining[first] <= 0f) fadePetal(first);
        }
    }

    private int activeLayerStart() {
        for (int first = count - PETALS_PER_LAYER; first >= 0; first -= PETALS_PER_LAYER) {
            for (int i = first; i < first + PETALS_PER_LAYER; i++) {
                if (states[i] != PetalState.REMOVED) return first;
            }
        }
        return 0;
    }

    private boolean allPetalsRemoved() {
        for (PetalState state : states) if (state != PetalState.REMOVED) return false;
        return true;
    }

    public void render(SpriteBatch batch) {
        if (!visible) return;
        float baseLeavesAlpha = 1f - MathUtils.clamp(coreFlashTime / CORE_FLASH_DURATION_SECONDS, 0f, 1f);
        drawFlowerGlow(batch, baseLeavesAlpha);
        BloomLayout.placeBaseBack(baseBackSprite, centerX, centerY, zoom);
        baseBackSprite.setAlpha(baseLeavesAlpha);
        baseBackSprite.draw(batch);
        baseBackSprite.setAlpha(1f);
        // Cánh lưng ngoài nằm sau cánh lưng trong và lõi, tạo các lớp ôm nhau.
        for (int first = count - PETALS_PER_LAYER; first >= 0; first -= PETALS_PER_LAYER) {
            drawPetal(batch, first);
        }
        if (!finished) {
            BloomLayout.placeCore(coreSprite, centerX, centerY, zoom);
            coreSprite.setAlpha(1f);
            coreSprite.draw(batch);
        }
        // Phía trước vẽ từ trong ra ngoài để lớp ngoài bao lấy nụ bên trong.
        for (int first = 0; first < count; first += PETALS_PER_LAYER) {
            for (int i = first + 1; i < first + PETALS_PER_LAYER; i++) {
                if (i != dragged) drawPetal(batch, i);
            }
        }
        if (dragged != -1) drawPetal(batch, dragged);
        // Đế lá trước phủ nhẹ lên gốc cánh để nối cụm hoa với phần thân bên dưới.
        BloomLayout.placeBaseFront(baseFrontSprite, centerX, centerY, zoom);
        baseFrontSprite.setAlpha(baseLeavesAlpha);
        baseFrontSprite.draw(batch);
        baseFrontSprite.setAlpha(1f);
        drawCoreFlash(batch);
    }

    /** Viền sáng vàng bám theo sprite cánh/đế, kèm bụi sáng nhỏ quanh bông. */
    private void drawFlowerGlow(SpriteBatch batch, float baseLeavesAlpha) {
        ShaderProgram previousShader = batch.getShader();
        int src = batch.getBlendSrcFunc();
        int dst = batch.getBlendDstFunc();
        int srcAlpha = batch.getBlendSrcFuncAlpha();
        int dstAlpha = batch.getBlendDstFuncAlpha();
        try {
            batch.setShader(null);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);

            BloomLayout.placeBaseBack(baseBackSprite, centerX, centerY, zoom);
            drawSilhouetteGlow(batch, baseBackSprite, baseLeavesAlpha);
            if (!finished) {
                BloomLayout.placeCore(coreSprite, centerX, centerY, zoom);
                drawSilhouetteGlow(batch, coreSprite, 1f);
            }
            BloomLayout.placeBaseFront(baseFrontSprite, centerX, centerY, zoom);
            drawSilhouetteGlow(batch, baseFrontSprite, baseLeavesAlpha);

            drawBloomSparkles(batch);
        } finally {
            coreFlashSprite.setColor(1f, 1f, 1f, 1f);
            batch.setShader(previousShader);
            batch.setBlendFunctionSeparate(src, dst, srcAlpha, dstAlpha);
        }
    }

    private void drawSilhouetteGlow(SpriteBatch batch, Sprite sprite, float alpha) {
        float x = sprite.getX();
        float y = sprite.getY();
        float width = sprite.getWidth();
        float height = sprite.getHeight();
        float rotation = sprite.getRotation();
        drawGlowCopy(batch, sprite, x, y, width, height, rotation, 1.34f, alpha * 0.055f);
        drawGlowCopy(batch, sprite, x, y, width, height, rotation, 1.22f, alpha * 0.09f);
        drawGlowCopy(batch, sprite, x, y, width, height, rotation, 1.10f, alpha * 0.13f);
    }

    private void drawGlowCopy(SpriteBatch batch, Sprite sprite, float x, float y, float width, float height,
                              float rotation, float scale, float alpha) {
        float expandedWidth = width * scale;
        float expandedHeight = height * scale;
        sprite.setBounds(x + (width - expandedWidth) * 0.5f,
                y + (height - expandedHeight) * 0.5f, expandedWidth, expandedHeight);
        sprite.setOriginCenter();
        sprite.setRotation(rotation);
        sprite.setColor(PETAL_GLOW_TINT_RED, PETAL_GLOW_TINT_GREEN,
                PETAL_GLOW_TINT_BLUE, alpha);
        sprite.draw(batch);
        sprite.setColor(1f, 1f, 1f, 1f);
    }

    private void drawBloomSparkles(SpriteBatch batch) {
        batch.setShader(coreFlashShader);
        coreFlashShader.setUniformf("u_intensity", 1.25f);
        float centerX = groupCenterX();
        float centerY = groupCenterY();
        for (int i = 0; i < BLOOM_SPARKLE_X.length; i++) {
            float pulse = 0.5f + 0.5f * MathUtils.sin(sparkleTime * (1.1f + (i % 5) * 0.23f) + i * 2.17f);
            float size = BLOOM_SPARKLE_SIZE[i] * zoom;
            float x = centerX + BLOOM_SPARKLE_X[i] * zoom;
            float y = centerY + BLOOM_SPARKLE_Y[i] * zoom;
            coreFlashSprite.setBounds(x - size * 0.5f, y - size * 0.5f, size, size);
            coreFlashSprite.setColor(1f, 0.78f, 0.38f, 0.14f + pulse * 0.25f);
            coreFlashSprite.draw(batch);
        }
    }

    /** Vùng sáng cục bộ dùng white_flash.png; Poynting được màn hình vẽ phía trên khi lõi mở. */
    private void drawCoreFlash(SpriteBatch batch) {
        if (coreFlashTime < 0f
                || coreFlashTime >= CORE_FLASH_DURATION_SECONDS + CORE_FLASH_FADE_OUT_SECONDS) return;
        float rise = MathUtils.clamp(coreFlashTime / CORE_FLASH_DURATION_SECONDS, 0f, 1f);
        float fall = MathUtils.clamp((coreFlashTime - CORE_FLASH_DURATION_SECONDS)
                / CORE_FLASH_FADE_OUT_SECONDS, 0f, 1f);
        float easedRise = rise * rise * (3f - 2f * rise);
        float easedFall = fall * fall * (3f - 2f * fall);
        float spread = (0.6f + 0.4f * easedRise + 0.12f * easedFall) * zoom;
        float width = GameConfig.fitWidth(coreFlashSprite.getTexture().getWidth(),
                coreFlashSprite.getTexture().getHeight(), CORE_FLASH_WIDTH, CORE_FLASH_HEIGHT) * spread;
        float height = GameConfig.fitHeight(coreFlashSprite.getTexture().getWidth(),
                coreFlashSprite.getTexture().getHeight(), CORE_FLASH_WIDTH, CORE_FLASH_HEIGHT) * spread;
        BloomLayout.placeCore(coreSprite, centerX, centerY, zoom);
        float x = coreSprite.getX() + coreSprite.getWidth() * 0.5f;
        float y = coreSprite.getY() + coreSprite.getHeight() * 0.5f;
        coreFlashSprite.setBounds(x - width * 0.5f, y - height * 0.5f, width, height);
        coreFlashSprite.setAlpha(CORE_FLASH_MAX_ALPHA * getRevealLightStrength());

        drawFlashSprite(batch, CORE_FLASH_INTENSITY);
    }

    private void drawFlashSprite(SpriteBatch batch, float intensity) {
        ShaderProgram previousShader = batch.getShader();
        int src = batch.getBlendSrcFunc();
        int dst = batch.getBlendDstFunc();
        int srcAlpha = batch.getBlendSrcFuncAlpha();
        int dstAlpha = batch.getBlendDstFuncAlpha();
        try {
            batch.setShader(coreFlashShader);
            coreFlashShader.setUniformf("u_intensity", intensity);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            coreFlashSprite.draw(batch);
        } finally {
            batch.setShader(previousShader);
            batch.setBlendFunctionSeparate(src, dst, srcAlpha, dstAlpha);
        }
    }

    private static ShaderProgram createCoreFlashShader() {
        String vertex =
                "attribute vec4 a_position;\n"
                + "attribute vec4 a_color;\n"
                + "attribute vec2 a_texCoord0;\n"
                + "uniform mat4 u_projTrans;\n"
                + "varying vec4 v_color;\n"
                + "varying vec2 v_texCoords;\n"
                + "void main() {\n"
                + "    v_color = a_color;\n"
                + "    v_color.a *= 255.0 / 254.0;\n"
                + "    v_texCoords = a_texCoord0;\n"
                + "    gl_Position = u_projTrans * a_position;\n"
                + "}\n";
        String fragment =
                "#ifdef GL_ES\nprecision mediump float;\n#endif\n"
                + "varying vec4 v_color;\n"
                + "varying vec2 v_texCoords;\n"
                + "uniform sampler2D u_texture;\n"
                + "uniform float u_intensity;\n"
                + "void main() {\n"
                + "    vec4 light = texture2D(u_texture, v_texCoords) * v_color;\n"
                + "    float radius = length((v_texCoords - vec2(0.5)) * 2.0);\n"
                + "    light.a *= u_intensity * (1.0 - smoothstep(0.15, 1.0, radius));\n"
                + "    gl_FragColor = light;\n"
                + "}\n";
        ShaderProgram shader = new ShaderProgram(vertex, fragment);
        if (!shader.isCompiled()) {
            String log = shader.getLog();
            shader.dispose();
            throw new IllegalStateException("FlowerPuzzle: không tạo được hiệu ứng white flash: " + log);
        }
        return shader;
    }

    @Override
    public void dispose() {
        coreFlashShader.dispose();
    }

    private void drawPetal(SpriteBatch batch, int i) {
        if (states[i] == PetalState.REMOVED) return;
        Sprite sprite = petalSprites[i];
        placePetalSprite(i);
        float alpha = states[i] == PetalState.FADING
                ? MathUtils.clamp(fadeTimeRemaining[i] / PETAL_FADE_DURATION_SECONDS, 0f, 1f)
                : 1f;
        drawPetalHalo(batch, sprite, alpha);
        sprite.setAlpha(alpha);
        sprite.draw(batch);
        drawPetalSurfaceGlow(batch, sprite, alpha, i);
    }

    /** Viền sáng riêng cho từng cánh, nằm dưới chính sprite để không che hình gốc. */
    private void drawPetalHalo(SpriteBatch batch, Sprite sprite, float alpha) {
        int src = batch.getBlendSrcFunc();
        int dst = batch.getBlendDstFunc();
        int srcAlpha = batch.getBlendSrcFuncAlpha();
        int dstAlpha = batch.getBlendDstFuncAlpha();
        try {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            drawSilhouetteGlow(batch, sprite, alpha);
        } finally {
            batch.setBlendFunctionSeparate(src, dst, srcAlpha, dstAlpha);
        }
    }

    /** Làm sáng mặt ảnh cánh theo màu vàng ấm, giữ nguyên alpha fade của sprite. */
    private void drawPetalSurfaceGlow(SpriteBatch batch, Sprite sprite, float petalAlpha, int petalIndex) {
        int src = batch.getBlendSrcFunc();
        int dst = batch.getBlendDstFunc();
        int srcAlpha = batch.getBlendSrcFuncAlpha();
        int dstAlpha = batch.getBlendDstFuncAlpha();
        try {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            float pulse = 0.88f + 0.12f * MathUtils.sin(sparkleTime * 1.3f + petalIndex * 1.07f);
            sprite.setColor(1f, 0.82f, 0.60f, PETAL_SURFACE_GLOW_ALPHA * pulse * petalAlpha);
            sprite.draw(batch);
        } finally {
            sprite.setColor(1f, 1f, 1f, 1f);
            batch.setBlendFunctionSeparate(src, dst, srcAlpha, dstAlpha);
        }
    }

    private void placePetalSprite(int i) {
        BloomLayout.placePetal(petalSprites[i], i, centerX, centerY, zoom,
                offX[i], offY[i], rotationDegrees(i));
    }

    private float rotationDegrees(int i) {
        return MathUtils.clamp(-offX[i] / zoom * TILT_DEGREES_PER_UNIT,
                -MAX_TILT_DEGREES, MAX_TILT_DEGREES);
    }

    private boolean petalContains(int i, float x, float y) {
        Sprite sprite = petalSprites[i];
        placePetalSprite(i);
        float cx = sprite.getX() + sprite.getWidth() * 0.5f;
        float cy = sprite.getY() + sprite.getHeight() * 0.5f;
        float angle = -rotationDegrees(i) * MathUtils.degreesToRadians;
        float vx = x - cx, vy = y - cy;
        float lx = vx * MathUtils.cos(angle) - vy * MathUtils.sin(angle);
        float ly = vx * MathUtils.sin(angle) + vy * MathUtils.cos(angle);
        return Math.abs(lx) <= sprite.getWidth() * 0.5f
                && Math.abs(ly) <= sprite.getHeight() * 0.5f;
    }

    private void syncPoynting() {
        if (finished) return;
        BloomLayout.placeCore(coreSprite, centerX, centerY, zoom);
        float px = coreSprite.getX() + coreSprite.getWidth() * 0.5f;
        float py = coreSprite.getY() + coreSprite.getHeight() * 0.5f;
        poynting.placeAt(px, py);
        poynting.setVisible(false);
    }

    private float groupCenterX() {
        return BloomLayout.centerX(centerX);
    }

    private float groupCenterY() {
        return BloomLayout.centerY(centerY);
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= count) {
            throw new IllegalArgumentException("FlowerPuzzle: chỉ số cánh " + index
                    + " ngoài khoảng 0.." + (count - 1) + ".");
        }
    }
}
