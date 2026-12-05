package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Quản lý các lớp hiệu ứng nền và bộ lọc áp dụng lên toàn bộ khung hình. */
final class STBackgroundEffects {
    // Các lớp hiệu ứng và trạng thái nội suy.
    // Mã lớp dùng trong lệnh setLayer; các mảng lưu cường độ đầu, đích và thời gian chuyển tiếp.

    static final int DARKEN = 0, GRAIN = 1, VIGNETTE = 2, SCANLINES = 3;
    static final int LIGHT_BANDS = 4, BEAT_GLOW = 5, GLITCH = 6, MONO = 7, COOL_FILTER = 8;
    private static final int LAYER_COUNT = 9;
    private final float[] strength = new float[LAYER_COUNT];
    private final float[] start = new float[LAYER_COUNT];
    private final float[] target = new float[LAYER_COUNT];
    private final float[] elapsed = new float[LAYER_COUNT];
    private final float[] duration = new float[LAYER_COUNT];
    // Texture, bộ lọc và các hiệu ứng ngắn.
    // Lưu ảnh dùng lại, bản chụp khung hình cùng đồng hồ nhạc, lóe sáng và rung.

    private final Texture noise, vignette, glow;
    private Texture frameCopy;
    private TextureRegion frameCopyRegion;
    private ShaderProgram glitchFilter;
    private int frameWidth, frameHeight;
    private float musicTime, beatPulse;
    private float flashStrength, flashRemaining, flashDuration;
    private float shakeStrength, shakeRemaining, shakeDuration, offsetX, offsetY;

    // Vòng đời tài nguyên hiệu ứng.
    // Tạo texture nhiễu, tối viền, quầng sáng; reset khi chơi lại và dispose khi rời screen.

    STBackgroundEffects() {
        noise = createNoise();
        vignette = createRadialTexture(true);
        glow = createRadialTexture(false);
    }

    void reset() {
        clear(0f);
        musicTime = beatPulse = 0f;
    }

    void dispose() {
        noise.dispose();
        vignette.dispose();
        glow.dispose();
        if (frameCopy != null) frameCopy.dispose();
        if (glitchFilter != null) glitchFilter.dispose();
    }

    // Lệnh điều khiển hiệu ứng.
    // Đặt hoặc bật tắt từng lớp, xóa hiệu ứng, tạo lóe sáng và rung với cường độ cùng thời lượng riêng.

    // Cường độ nằm trong 0–1, thời gian chuyển tính bằng giây; có thể ghép nhiều lớp.
    void setLayer(int layer, float value, float transition) {
        if (layer < 0 || layer >= LAYER_COUNT) throw new IllegalArgumentException("Unknown background layer");
        start[layer] = strength[layer];
        target[layer] = MathUtils.clamp(value, 0f, 1f);
        elapsed[layer] = 0f;
        duration[layer] = Math.max(0f, transition);
        if (duration[layer] == 0f) strength[layer] = target[layer];
    }

    void toggleLayer(int layer, float value, float transition) {
        setLayer(layer, target[layer] > 0f ? 0f : value, transition);
    }

    void clear(float transition) {
        for (int i = 0; i < LAYER_COUNT; i++) setLayer(i, 0f, transition);
        flashRemaining = shakeRemaining = offsetX = offsetY = 0f;
    }

    void flash(float value, float seconds) {
        flashStrength = MathUtils.clamp(value, 0f, 1f);
        flashRemaining = flashDuration = Math.max(0f, seconds);
    }

    void shake(float value, float seconds) {
        shakeStrength = MathUtils.clamp(value, 0f, 1f);
        shakeRemaining = shakeDuration = Math.max(0f, seconds);
        offsetX = offsetY = 0f;
    }

    // Cập nhật chuyển tiếp và độ rung.
    // Nội suy cường độ từng lớp theo delta, giảm thời lượng và tính độ lệch camera theo nhạc.

    void update(float delta, float seconds, float pulse) {
        musicTime = seconds;
        beatPulse = MathUtils.clamp(pulse, 0f, 1f);
        for (int i = 0; i < LAYER_COUNT; i++) {
            if (elapsed[i] < duration[i]) {
                elapsed[i] = Math.min(duration[i], elapsed[i] + delta);
                float t = elapsed[i] / duration[i];
                strength[i] = MathUtils.lerp(start[i], target[i], t * t * (3f - 2f * t));
            }
        }
        flashRemaining = Math.max(0f, flashRemaining - delta);
        shakeRemaining = Math.max(0f, shakeRemaining - delta);
        float shake = shakeRemaining > 0f && shakeDuration > 0f
            ? shakeStrength * (shakeRemaining / shakeDuration) : 0f;
        float glitch = strength[GLITCH];
        int frame = (int)(musicTime * 24f);
        float amplitude = 24f * shake + 12f * glitch;
        offsetX = (hash(frame * 2) * 2f - 1f) * amplitude;
        offsetY = (hash(frame * 2 + 1) * 2f - 1f) * amplitude * 0.65f;
    }

    // Đọc trạng thái để screen vẽ.
    // Cung cấp độ lệch camera và báo có lớp phủ nào cần vẽ trên toàn màn hình hay không.

    float shakeX() {
        return offsetX;
    }

    float shakeY() {
        return offsetY;
    }

    boolean hasScreenEffect() {
        if (flashRemaining > 0f) return true;
        for (float layer : strength) if (layer > 0.001f) return true;
        return false;
    }

    // Bộ lọc và lớp phủ toàn màn hình.
    // Chụp khung hình khi bộ lọc cần lấy mẫu; các lớp vẽ sau đó phủ cả gameplay, HUD và mép cửa sổ.

    void applyScreenFilters(SpriteBatch batch, float width, float height) {
        if (strength[GLITCH] <= 0.001f && strength[MONO] <= 0.001f) return;
        int pixelWidth = Gdx.graphics.getBackBufferWidth(), pixelHeight = Gdx.graphics.getBackBufferHeight();
        if (pixelWidth <= 0 || pixelHeight <= 0) return;
        if (frameCopy == null) {
            // A 1x1 TextureRegion contracts its UVs in libGDX; start at 2x2
            // so the full copied frame remains visible after resizing the texture.
            Pixmap pixel = new Pixmap(2, 2, Pixmap.Format.RGBA8888);
            frameCopy = new Texture(pixel);
            pixel.dispose();
            frameCopy.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            frameCopyRegion = new TextureRegion(frameCopy);
            frameCopyRegion.flip(false, true);
            glitchFilter = new ShaderProgram(FILTER_VERTEX, FILTER_FRAGMENT);
            if (!glitchFilter.isCompiled()) throw new IllegalStateException(glitchFilter.getLog());
        }
        frameCopy.bind();
        if (frameWidth != pixelWidth || frameHeight != pixelHeight) {
            Gdx.gl.glTexImage2D(GL20.GL_TEXTURE_2D, 0, GL20.GL_RGBA, pixelWidth, pixelHeight, 0,
                GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, null);
            frameWidth = pixelWidth;
            frameHeight = pixelHeight;
        }
        Gdx.gl.glCopyTexSubImage2D(GL20.GL_TEXTURE_2D, 0, 0, 0, 0, 0, pixelWidth, pixelHeight);
        ShaderProgram previousShader = batch.getShader();
        boolean blended = batch.isBlendingEnabled();
        batch.setShader(glitchFilter);
        batch.disableBlending();
        batch.begin();
        glitchFilter.setUniformf("u_time", musicTime);
        glitchFilter.setUniformf("u_strength", strength[GLITCH]);
        glitchFilter.setUniformf("u_mono", strength[MONO]);
        batch.draw(frameCopyRegion, 0f, 0f, width, height);
        batch.end();
        if (blended) batch.enableBlending();
        batch.setShader(previousShader);
    }

    void draw(SpriteBatch batch, ShapeDrawer shapes, float width, float height) {
        float oldColor = batch.getPackedColor();
        if (strength[DARKEN] > 0f) {
            shapes.setColor(0f, 0f, 0f, 0.72f * strength[DARKEN]);
            shapes.filledRectangle(0f, 0f, width, height);
        }
        if (strength[LIGHT_BANDS] > 0f) {
            float a = strength[LIGHT_BANDS] * 0.25f;
            batch.setColor(0.34f, 0.40f, 0.72f, a);
            batch.draw(glow, -width * 0.22f + MathUtils.sin(musicTime * 0.13f) * width * 0.08f,
                height * 0.24f, width * 1.15f, height * 0.52f);
            batch.setColor(0.75f, 0.57f, 0.35f, a * 0.8f);
            batch.draw(glow, width * 0.3f, height * 0.42f + MathUtils.sin(musicTime * 0.10f) * height * 0.08f,
                width * 0.9f, height * 0.4f);
        }
        if (strength[BEAT_GLOW] > 0f) {
            batch.setColor(0.9f, 0.76f, 0.54f, strength[BEAT_GLOW] * (0.07f + 0.20f * beatPulse));
            batch.draw(glow, width * 0.15f, height * 0.45f, width * 0.7f, height * 0.65f);
        }
        if (strength[GRAIN] > 0f) {
            float offset = (int)(musicTime * 18f) * 0.173f;
            batch.setColor(1f, 1f, 1f, strength[GRAIN] * 0.36f);
            batch.draw(noise, 0f, 0f, width, height, offset, offset * 0.7f,
                width / 220f + offset, height / 220f + offset * 0.7f);
        }
        if (strength[SCANLINES] > 0f) {
            shapes.setColor(0f, 0f, 0f, strength[SCANLINES] * 0.45f);
            for (float y = 0f; y < height; y += 9f) shapes.filledRectangle(0f, y, width, 2f);
        }
        if (strength[GLITCH] > 0f) {
            int frame = (int)(musicTime * 14f);
            for (int i = 0; i < 20; i++) {
                float x = hash(frame * 31 + i * 4) * width;
                float y = hash(frame * 31 + i * 4 + 1) * height;
                float w = width * (0.08f + 0.4f * hash(frame * 31 + i * 4 + 2));
                shapes.setColor(i % 3 == 0 ? 1f : 0.58f, 0.72f, 0.92f, strength[GLITCH] * 0.28f);
                shapes.filledRectangle(x, y, w, 1f + 7f * hash(frame * 31 + i * 4 + 3));
            }
        }
        if (strength[VIGNETTE] > 0f) {
            batch.setColor(1f, 1f, 1f, strength[VIGNETTE] * 0.9f);
            batch.draw(vignette, 0f, 0f, width, height);
        }
        if (strength[COOL_FILTER] > 0f) {
            shapes.setColor(0.12f, 0.30f, 0.62f, strength[COOL_FILTER] * 0.32f);
            shapes.filledRectangle(0f, 0f, width, height);
        }
        if (flashRemaining > 0f && flashDuration > 0f) {
            float fade = flashRemaining / flashDuration;
            shapes.setColor(1f, 0.96f, 0.85f, flashStrength * fade * fade * 0.45f);
            shapes.filledRectangle(0f, 0f, width, height);
        }
        shapes.setColor(Color.WHITE);
        batch.setPackedColor(oldColor);
    }

    // Tạo texture và số nhiễu xác định.
    // Sinh ảnh nhiễu, ảnh gradient tròn và hàm hash dùng chung cho các hiệu ứng chuyển động.

    private static Texture createNoise() {
        Pixmap pixmap = new Pixmap(128, 128, Pixmap.Format.RGBA8888);
        pixmap.setBlending(Pixmap.Blending.None);
        java.util.Random random = new java.util.Random(2026);
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
            float value = random.nextBoolean() ? 1f : 0f;
            pixmap.setColor(value, value, value, 0.25f + random.nextFloat() * 0.65f);
            pixmap.drawPixel(x, y);
        }
        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        texture.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        return texture;
    }

    private static Texture createRadialTexture(boolean darkEdges) {
        Pixmap pixmap = new Pixmap(128, 128, Pixmap.Format.RGBA8888);
        pixmap.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
            float dx = (x + 0.5f) / 64f - 1f, dy = (y + 0.5f) / 64f - 1f;
            float distance = Math.min(1f, (float)Math.sqrt(dx * dx + dy * dy));
            float alpha = darkEdges ? MathUtils.clamp((distance - 0.3f) / 0.7f, 0f, 1f)
                : 1f - distance;
            alpha *= alpha;
            float color = darkEdges ? 0f : 1f;
            pixmap.setColor(color, color, color, alpha);
            pixmap.drawPixel(x, y);
        }
        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        return texture;
    }

    private static float hash(int n) {
        n = (n ^ 61) ^ (n >>> 16);
        n *= 9;
        n ^= n >>> 4;
        n *= 0x27d4eb2d;
        n ^= n >>> 15;
        return (n & 0x00ffffff) / 16777215f;
    }

    // Shader bộ lọc toàn màn hình.
    // Lấy mẫu ảnh khung hình để tạo lệch hàng, tách màu hoặc đơn sắc theo cường độ đang bật.

    private static final String FILTER_VERTEX = """
        attribute vec4 a_position;
        attribute vec4 a_color;
        attribute vec2 a_texCoord0;
        uniform mat4 u_projTrans;
        varying vec2 v_texCoords;
        void main() { v_texCoords = a_texCoord0; gl_Position = u_projTrans * a_position; }
        """;

    private static final String FILTER_FRAGMENT = """
        #ifdef GL_ES
        precision mediump float;
        #endif
        varying vec2 v_texCoords;
        uniform sampler2D u_texture;
        uniform float u_time;
        uniform float u_strength;
        uniform float u_mono;
        float randomValue(float n) { return fract(sin(n * 127.1 + 19.7) * 43758.5453); }
        void main() {
            float frame = floor(u_time * 14.0);
            float band = floor(v_texCoords.y * 38.0);
            float seed = randomValue(band * 17.0 + frame * 23.0);
            float tearing = step(0.68, seed) * (randomValue(band + frame * 5.0) - 0.5);
            float shift = tearing * 0.10 * u_strength;
            float split = (0.002 + abs(tearing) * 0.015) * u_strength;
            vec2 uv = vec2(clamp(v_texCoords.x + shift, 0.001, 0.999), v_texCoords.y);
            vec2 redUv = vec2(clamp(uv.x + split, 0.001, 0.999), uv.y);
            vec2 blueUv = vec2(clamp(uv.x - split, 0.001, 0.999), uv.y);
            vec4 center = texture2D(u_texture, uv);
            vec3 color = vec3(texture2D(u_texture, redUv).r, center.g, texture2D(u_texture, blueUv).b);
            float gray = dot(color, vec3(0.299, 0.587, 0.114));
            gl_FragColor = vec4(mix(color, vec3(gray), u_mono), center.a);
        }
        """;
}
