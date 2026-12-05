package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.ui.GameFrame;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Nhóm nền Touhou: sao, lịch hiệu ứng, bộ lọc toàn màn hình và hố galaxy. */
final class STBackground {
    // Các lớp hiệu ứng và trạng thái nội suy.
    // Mã lớp dùng trong lệnh setLayer; các mảng lưu cường độ đầu, đích và thời gian chuyển tiếp.

    static final int DARKEN = 0, GRAIN = 1, VIGNETTE = 2;
    static final int LIGHT_BANDS = 3, BEAT_GLOW = 4, GLITCH = 5;
    private static final int LAYER_COUNT = 6;

    // Cue theo giây nhạc: [thời gian, lớp/lệnh, cường độ/hướng, giây chuyển tiếp].
    private static final int FLASH = -1, SHAKE = -2, SIDE_IMPACT = -3;
    private static final float[][] CUES = {
        {STLaserChart.FUNNEL_START, VIGNETTE, 0.78f, 1.1f},
        {STLaserChart.TECHNO_START, VIGNETTE, 0f, 0f},
        {122.719f, FLASH, 0.5f, 0.24f},
        {122.719f, SHAKE, 0.4f, 0.22f},
        {122.719f, GLITCH, 0.45f, 0f},
        {122.859f, GLITCH, 0f, 0.1f},
        // Ảnh khung hình bật về sau khi dồn xong; hai bên dùng hướng đối xứng.
        {STLaserChart.RIGHT_PRESSURE_END, SIDE_IMPACT, 1f, 0.34f},
        {STLaserChart.LEFT_PRESSURE_END, SIDE_IMPACT, -1f, 0.34f}
    };

    private int nextCue;
    private final float[][] stars = new float[85][3];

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
    private float impactDirection, impactStrength, impactRemaining, impactDuration;

    // Vòng đời tài nguyên hiệu ứng.
    // Tạo texture nhiễu, tối viền, quầng sáng; reset khi chơi lại và dispose khi rời screen.

    STBackground() {
        noise = createNoise();
        vignette = createRadialTexture(true);
        glow = createRadialTexture(false);
    }

    void reset(float startTime) {
        clear(0f);
        musicTime = beatPulse = 0f;
        nextCue = 0;
        while (nextCue < CUES.length && CUES[nextCue][0] < startTime) {
            float[] cue = CUES[nextCue++];
            int command = (int)cue[1];
            if (command >= 0) setLayer(command, cue[2], 0f);
        }
    }

    void dispose() {
        noise.dispose();
        vignette.dispose();
        glow.dispose();
        if (frameCopy != null) frameCopy.dispose();
        if (glitchFilter != null) glitchFilter.dispose();
    }

    // Lệnh điều khiển hiệu ứng.
    // Đặt từng lớp, xóa hiệu ứng, tạo lóe sáng và rung với cường độ cùng thời lượng riêng.

    // Cường độ nằm trong 0–1, thời gian chuyển tính bằng giây; có thể ghép nhiều lớp.
    void setLayer(int layer, float value, float transition) {
        if (layer < 0 || layer >= LAYER_COUNT) throw new IllegalArgumentException("Unknown background layer");
        start[layer] = strength[layer];
        target[layer] = MathUtils.clamp(value, 0f, 1f);
        elapsed[layer] = 0f;
        duration[layer] = Math.max(0f, transition);
        if (duration[layer] == 0f) strength[layer] = target[layer];
    }

    void clear(float transition) {
        for (int i = 0; i < LAYER_COUNT; i++) setLayer(i, 0f, transition);
        flashRemaining = shakeRemaining = impactRemaining = offsetX = offsetY = 0f;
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

    // Hướng -1/+1 giật sang trái/phải rồi nảy về. Chỉ biến dạng ảnh đã vẽ.
    void sideImpact(float direction, float value, float seconds) {
        impactDirection = direction < 0f ? -1f : 1f;
        impactStrength = MathUtils.clamp(value, 0f, 1f);
        impactRemaining = impactDuration = Math.max(0f, seconds);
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
        impactRemaining = Math.max(0f, impactRemaining - delta);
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
        if (flashRemaining > 0f || impactRemaining > 0f) return true;
        for (float layer : strength) if (layer > 0.001f) return true;
        return false;
    }

    // Bộ lọc và lớp phủ toàn màn hình.
    // Chụp khung hình khi bộ lọc cần lấy mẫu; các lớp vẽ sau đó phủ cả gameplay, HUD và mép cửa sổ.

    void applyScreenFilters(SpriteBatch batch, float width, float height) {
        if (strength[GLITCH] <= 0.001f && impactRemaining <= 0f) return;
        int backWidth = Gdx.graphics.getBackBufferWidth(), backHeight = Gdx.graphics.getBackBufferHeight();
        int pixelWidth = GameFrame.width(backWidth, backHeight), pixelHeight = GameFrame.height(backWidth, backHeight);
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
            glitchFilter = STShaders.createScreenFilter();
        }
        frameCopy.bind();
        if (frameWidth != pixelWidth || frameHeight != pixelHeight) {
            Gdx.gl.glTexImage2D(GL20.GL_TEXTURE_2D, 0, GL20.GL_RGBA, pixelWidth, pixelHeight, 0,
                GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, null);
            frameWidth = pixelWidth;
            frameHeight = pixelHeight;
        }
        Gdx.gl.glCopyTexSubImage2D(GL20.GL_TEXTURE_2D, 0, 0, 0,
            (backWidth - pixelWidth) / 2, (backHeight - pixelHeight) / 2, pixelWidth, pixelHeight);
        ShaderProgram previousShader = batch.getShader();
        boolean blended = batch.isBlendingEnabled();
        batch.setShader(glitchFilter);
        batch.disableBlending();
        batch.begin();
        glitchFilter.setUniformf("u_time", musicTime);
        glitchFilter.setUniformf("u_strength", strength[GLITCH]);
        float impactProgress = impactDuration > 0f ? 1f - impactRemaining / impactDuration : 1f;
        glitchFilter.setUniformf("u_impact", impactDirection, impactProgress,
            impactRemaining > 0f ? impactStrength : 0f);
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
        if (flashRemaining > 0f && flashDuration > 0f) {
            float fade = flashRemaining / flashDuration;
            shapes.setColor(1f, 0.96f, 0.85f, flashStrength * fade * fade * 0.45f);
            shapes.filledRectangle(0f, 0f, width, height);
        }
        shapes.setColor(Color.WHITE);
        batch.setPackedColor(oldColor);
    }

    // Lịch nhạc chỉ phát mỗi cue một lần; các cue trước mốc nhảy phase đã được reset bỏ qua.
    void updateChart(float musicSeconds) {
        while (nextCue < CUES.length && musicSeconds >= CUES[nextCue][0]) {
            float[] cue = CUES[nextCue++];
            int command = (int)cue[1];
            if (command >= 0) setLayer(command, cue[2], cue[3]);
            else if (musicSeconds - cue[0] <= 0.2f) {
                if (command == FLASH) flash(cue[2], cue[3]);
                else if (command == SHAKE) shake(cue[2], cue[3]);
                else if (command == SIDE_IMPACT) sideImpact(Math.signum(cue[2]), Math.abs(cue[2]), cue[3]);
            }
        }
    }

    // Sao cuộn vòng qua mép; vị trí riêng, không phụ thuộc shader hay góc camera.
    void resetStars() {
        java.util.Random random = new java.util.Random(2026);
        for (float[] star : stars) {
            star[0] = random.nextFloat() * APointerButNothing.V_WIDTH;
            star[1] = random.nextFloat() * APointerButNothing.V_HEIGHT;
            star[2] = 0.5f + random.nextFloat();
        }
    }

    void updateStars(float delta) {
        for (float[] star : stars) {
            float radius = star[2];
            float wrapSpan = APointerButNothing.V_HEIGHT + radius * 2f;
            star[1] -= 12f * radius * delta;
            while (star[1] < -radius) star[1] += wrapSpan;
        }
    }

    void drawStars(ShapeDrawer shapes) {
        for (float[] star : stars) {
            shapes.setColor(1f, 1f, 1f, 0.25f + star[2] * 0.3f);
            shapes.filledCircle(star[0], star[1], star[2]);
        }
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
}

/** Tạo hố theo điểm, phản ứng với nhạc và vẽ galaxy bằng shader riêng. */
final class STWhiteHole {
    // Ngưỡng điểm, hình học và mốc nhịp của hố.
    // Điểm quyết định độ lớn; tâm, bán kính và tỷ lệ framebuffer dùng cho lớp galaxy.

    // Dùng chung cho nhấp nháy khi đủ điểm và điều kiện thoát trong STTransitions.
    static final int SCORE_TARGET = 3_500_000;
    static final float X = APointerButNothing.V_WIDTH / 2f;
    static final float Y = 558f;
    private static final float MIN_RADIUS = 22f;
    private static final float MAX_RADIUS = 136f;
    private static final float RENDER_SCALE = 0.75f;
    /** Slow accents detected from Melodiniq_riel; spacing follows its changing tempo. */
    private static final float[] MUSIC_PULSE_CUES = {
        0.350f, 1.790f, 3.143f, 4.703f, 6.363f, 7.923f, 9.673f, 11.383f,
        13.243f, 14.953f, 16.823f, 18.693f, 20.563f, 22.113f, 23.663f, 25.223f,
        26.773f, 28.183f, 30.043f, 31.913f, 33.773f, 35.633f, 37.503f, 39.373f,
        41.233f, 43.093f, 44.963f, 46.763f, 48.613f, 50.403f, 52.273f, 54.133f,
        55.993f, 57.863f, 59.373f, 60.813f, 62.373f, 63.923f, 65.323f, 66.883f,
        68.273f, 69.833f, 71.393f, 72.783f, 74.643f, 76.513f, 77.993f, 79.473f,
        80.923f, 82.373f, 83.903f, 85.293f, 86.953f, 88.653f, 90.233f, 91.863f,
        93.543f, 95.223f, 96.913f, 98.573f, 100.323f, 102.073f, 103.803f, 105.533f,
        107.253f, 108.953f, 110.633f, 112.303f, 113.963f, 115.593f, 117.343f, 118.943f,
        120.533f, 122.053f, 123.753f, 125.223f, 126.873f, 128.403f, 129.923f, 131.573f,
        133.233f, 134.753f, 136.273f, 137.803f, 139.333f, 140.853f, 142.363f, 143.853f,
        145.363f, 146.863f, 148.363f, 149.863f, 151.363f, 152.853f, 154.363f, 155.853f,
        157.363f, 158.863f, 160.363f, 161.863f, 163.423f, 164.893f, 166.373f, 167.813f,
        169.293f, 170.873f, 172.503f, 174.103f, 175.673f, 177.283f
    };

    // Tài nguyên GPU và trạng thái chuyển tiếp.
    // Theo dõi độ đầy, mức mở, màu sau boss và tan biến; shader cùng framebuffer được dùng lại giữa các frame.

    private ShaderProgram shader;
    private FrameBuffer galaxyBuffer;
    private TextureRegion galaxyImage;
    private float visibleProgress;
    private float age;
    private float opening;
    private float aftermath;
    private float chargeGlow;
    private float musicSeconds;
    private float dissolve;
    private boolean bossCleared;
    private boolean scoreReady;

    // Vòng đời tài nguyên galaxy.
    // Reset trạng thái khi chơi lại và giải phóng shader, framebuffer khi đóng screen.

    void reset() {
        visibleProgress = 0f;
        age = 0f;
        opening = 0f;
        aftermath = 0f;
        chargeGlow = 0f;
        musicSeconds = 0f;
        dissolve = 0f;
        bossCleared = false;
        scoreReady = false;
    }

    void dispose() {
        if (shader != null) shader.dispose();
        shader = null;
        if (galaxyBuffer != null) galaxyBuffer.dispose();
        galaxyBuffer = null;
        galaxyImage = null;
    }

    // Cập nhật độ đầy và trạng thái hố.
    // Làm mượt kích thước theo điểm, mở hố khi đủ điều kiện và nhận tiến độ tan biến từ đoạn kết.

    void update(float delta, int score, boolean bossDefeated, float playbackSeconds) {
        musicSeconds = Math.max(0f, playbackSeconds);
        bossCleared = bossDefeated;
        float target = MathUtils.clamp(score / (float)SCORE_TARGET, 0f, 1f);
        visibleProgress = MathUtils.lerp(visibleProgress, target,
            Math.min(1f, delta * 2.4f));
        scoreReady = score >= SCORE_TARGET;
        opening = MathUtils.lerp(opening, bossDefeated && scoreReady ? 1f : 0f,
            Math.min(1f, delta * 1.8f));
        float transition = 1f - (float)Math.exp(-delta * 1.2f);
        aftermath = MathUtils.lerp(aftermath, bossDefeated ? 1f : 0f, transition);
        chargeGlow = MathUtils.lerp(chargeGlow, scoreReady ? 1f : 0f, transition);
        age += delta;
    }

    void setDissolve(float progress) {
        dissolve = MathUtils.clamp(progress, 0f, 1f);
    }

    // Các giá trị suy ra từ trạng thái hiện tại.
    // Tính bán kính, độ rộng trường sáng và độ sáng sẵn sàng; chỉ hố đầy điểm mới phản ứng theo nhịp.

    float radius() {
        // Square root makes every early score gain visibly affect the portal.
        return MIN_RADIUS + (MAX_RADIUS - MIN_RADIUS) * (float)Math.sqrt(visibleProgress);
    }

    float fieldExtent() {
        return MathUtils.lerp(3.3f, 5.4f, aftermath);
    }

    float readinessBrightness() {
        // Keep the uncharged field dim and steady; only a full charge follows the beat.
        if (!scoreReady) return 0.7f;
        float pulse = musicPulse();
        float subtleBeat = 0.88f + 0.22f * pulse;
        if (bossCleared) return subtleBeat;
        return MathUtils.lerp(0.7f, subtleBeat + 0.18f + 0.92f * pulse, chargeGlow);
    }

    float musicPulse() {
        return sampleMusicPulse(musicSeconds);
    }

    // Vẽ galaxy vào framebuffer rồi ghép lên nền.
    // Truyền trạng thái vào shader và khôi phục shader, màu, blending sau khi vẽ xong.

    void draw(SpriteBatch batch, Texture pixel, float shipWidth, float shipHeight, Viewport viewport,
        float shakeX, float shakeY) {
        if (dissolve >= 1f || viewport.getScreenWidth() <= 0 || viewport.getScreenHeight() <= 0) return;
        ensureShader();
        ensureRenderTarget(viewport);
        ShaderProgram previousShader = batch.getShader();
        int previousSource = batch.getBlendSrcFunc();
        int previousDestination = batch.getBlendDstFunc();
        int previousSourceAlpha = batch.getBlendSrcFuncAlpha();
        int previousDestinationAlpha = batch.getBlendDstFuncAlpha();
        float previousColor = batch.getPackedColor();
        float radius = radius();
        float width = radius * fieldExtent() * 2f;
        float height = width * (5.8f / 6.6f);

        // Only the galaxy uses fewer pixels. World sprites and the HUD render afterward.
        galaxyBuffer.begin();
        Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        batch.setShader(shader);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(Color.WHITE);
        batch.begin();
        shader.setUniformf("u_time", age);
        shader.setUniformf("u_opening", opening);
        shader.setUniformf("u_aftermath", aftermath);
        shader.setUniformf("u_readinessBrightness", readinessBrightness());
        shader.setUniformf("u_dissolve", dissolve);
        shader.setUniformf("u_fieldSpan", width / radius, height / radius);
        // Include the ship's corners after the vortex's vertical foreshortening.
        float halfWidth = shipWidth / 2f;
        float halfHeight = shipHeight / (2f * 0.84f);
        float shipRadius = (float)Math.sqrt(halfWidth * halfWidth + halfHeight * halfHeight);
        shader.setUniformf("u_coreRadius", Math.max(0.23f, shipRadius * 1.10f / radius));
        // Small plumes stay diffuse instead of shimmering as narrow stripes.
        shader.setUniformf("u_detail", MathUtils.clamp((radius - MIN_RADIUS) / 70f, 0f, 1f));
        // A large closed portal recedes into the background to preserve bullet contrast.
        shader.setUniformf("u_dormantOpacity", MathUtils.lerp(0.46f, 0.24f, visibleProgress));
        batch.draw(pixel, X - width / 2f, Y - height / 2f, width, height);
        batch.end();
        galaxyBuffer.end(HdpiUtils.toBackBufferX(viewport.getScreenX()),
            HdpiUtils.toBackBufferY(viewport.getScreenY()),
            HdpiUtils.toBackBufferX(viewport.getScreenWidth()),
            HdpiUtils.toBackBufferY(viewport.getScreenHeight()));

        batch.setShader(previousShader);
        // The buffer already contains the emitted light, including its transparency.
        batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE);
        batch.begin();
        batch.draw(galaxyImage, -shakeX, -shakeY, viewport.getWorldWidth(), viewport.getWorldHeight());
        batch.end();
        batch.setBlendFunctionSeparate(previousSource, previousDestination,
            previousSourceAlpha, previousDestinationAlpha);
        batch.setPackedColor(previousColor);
    }

    private void ensureShader() {
        if (shader == null) shader = STShaders.createGalaxy();
    }

    private void ensureRenderTarget(Viewport viewport) {
        int width = Math.max(1, Math.round(HdpiUtils.toBackBufferX(viewport.getScreenWidth()) * RENDER_SCALE));
        int height = Math.max(1, Math.round(HdpiUtils.toBackBufferY(viewport.getScreenHeight()) * RENDER_SCALE));
        if (galaxyBuffer != null && galaxyBuffer.getWidth() == width && galaxyBuffer.getHeight() == height) return;
        if (galaxyBuffer != null) galaxyBuffer.dispose();
        galaxyBuffer = new FrameBuffer(Pixmap.Format.RGBA8888, width, height, false);
        Texture texture = galaxyBuffer.getColorBufferTexture();
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        galaxyImage = new TextureRegion(texture);
        galaxyImage.flip(false, true);
    }

    // Nội suy độ sáng theo nhịp nhạc.
    // Tìm hai cue bao quanh thời gian hiện tại, rồi tạo một nhịp sáng mượt giữa chúng.

    private static float sampleMusicPulse(float seconds) {
        if (!Float.isFinite(seconds)) return 0f;
        int first = 0, last = MUSIC_PULSE_CUES.length - 1;
        if (seconds <= MUSIC_PULSE_CUES[first] || seconds >= MUSIC_PULSE_CUES[last]) return 1f;
        while (last - first > 1) {
            int middle = (first + last) >>> 1;
            if (MUSIC_PULSE_CUES[middle] <= seconds) first = middle;
            else last = middle;
        }
        float phase = (seconds - MUSIC_PULSE_CUES[first]) / (MUSIC_PULSE_CUES[last] - MUSIC_PULSE_CUES[first]);
        // Zero slope at both ends prevents a flash when moving to the next cue.
        return 0.5f + 0.5f * (float)Math.cos(phase * Math.PI * 2.0);
    }
}
