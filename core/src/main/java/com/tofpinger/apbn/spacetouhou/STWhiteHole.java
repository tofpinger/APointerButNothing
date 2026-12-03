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

/** Tạo hố theo điểm, phản ứng với nhạc và vẽ galaxy bằng shader riêng. */
final class STWhiteHole {
    // Ngưỡng điểm, hình học và mốc nhịp của hố.
    // Điểm quyết định độ lớn; tâm, bán kính và tỷ lệ framebuffer dùng cho lớp galaxy.

    static final int SCORE_TARGET = 1650000;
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
        if (shader != null) return;
        shader = new ShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER);
        if (!shader.isCompiled()) {
            String log = shader.getLog();
            shader.dispose();
            shader = null;
            throw new IllegalStateException("White hole shader failed: " + log);
        }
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

    // Mã shader tạo galaxy.
    // Vertex shader đặt hình lên màn hình; fragment shader pha các lớp xoắn, bụi, màu và tan biến.

    private static final String VERTEX_SHADER = """
        attribute vec4 a_position;
        attribute vec4 a_color;
        attribute vec2 a_texCoord0;
        uniform mat4 u_projTrans;
        varying vec4 v_color;
        varying vec2 v_texCoords;
        void main() {
            v_color = a_color;
            v_color.a *= 255.0 / 254.0;
            v_texCoords = a_texCoord0;
            gl_Position = u_projTrans * a_position;
        }
        """;

    // Fragment shader chồng các dải xoắn rộng, mỗi dải mờ dần về phía ngoài.
    private static final String FRAGMENT_SHADER = """
        #ifdef GL_ES
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        #endif
        varying vec4 v_color;
        varying vec2 v_texCoords;
        uniform sampler2D u_texture;
        uniform float u_time;
        uniform float u_opening;
        uniform float u_dormantOpacity;
        uniform float u_detail;
        uniform float u_coreRadius;
        uniform float u_aftermath;
        uniform float u_readinessBrightness;
        uniform float u_dissolve;
        uniform vec2 u_fieldSpan;

        float hash(vec2 p) {
            return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
        }
        float noise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
                       mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0)), f.x), f.y);
        }
        float plasma(vec2 p) {
            return noise(p) * 0.57 + noise(p * 2.07 + 8.3) * 0.28
                 + noise(p * 4.13 - 3.7) * 0.15;
        }
        vec2 rotate(vec2 p, float angle) {
            float c = cos(angle), s = sin(angle);
            return vec2(c * p.x - s * p.y, s * p.x + c * p.y);
        }
        vec3 galaxyColor(float tone) {
            // One champagne-gold palette follows the clouds instead of coloring each arm.
            vec3 gold = vec3(0.82, 0.56, 0.25);
            vec3 champagne = vec3(1.00, 0.82, 0.48);
            vec3 pearl = vec3(1.00, 0.96, 0.82);
            vec3 cloudColor = mix(gold, champagne, smoothstep(0.25, 0.75, tone));
            return mix(cloudColor, pearl, smoothstep(0.72, 1.0, tone) * 0.35);
        }
        vec3 spiralLayer(vec2 position, float scale, float offset, float layer) {
            vec2 p = rotate(position / scale, offset);
            float r = length(p);
            if (r > 2.05) return vec3(0.0);
            float angle = atan(p.y, p.x);
            float time = u_time;
            float drift = 1.0 / (1.0 + layer * 0.22);
            vec2 flow = rotate(p, time * 0.095 * drift + r * 1.65 + layer * 0.37);
            float cloud = plasma(flow * 3.6 + vec2(time * 0.012, -time * 0.009)
                + layer * vec2(3.1, 8.3));
            float fineCloud = noise(flow * 14.0 + layer * 5.3);
            float dustCloud = plasma(flow * 8.0 + vec2(11.7, 23.4) + layer * 7.3);
            float swirl = (angle + r * 1.65 + (cloud - 0.5) * 0.23)
                * 16.0 / 6.2831853 + time * 0.24 * drift;
            float nearestArm = floor(swirl + 0.5);
            vec3 plumes = vec3(0.0);

            // Only neighboring arms can contribute at a pixel. Their soft skirts are
            // wider than the spacing, so the sixteen plumes blend without dark lanes.
            for (int i = -2; i <= 2; i++) {
                float index = nearestArm + float(i);
                float arm = mod(index, 16.0);
                float seed = hash(vec2(arm, 7.1 + layer * 17.0));
                float bend = sin(r * 3.1 + arm * 1.7 + layer * 2.3 + time * 0.16 * drift) * 0.12;
                float distance = swirl - index + bend;
                float width = (0.27 + seed * 0.06 + (cloud - 0.5) * 0.04)
                    * (1.0 + layer * 0.13);
                float body = exp(-0.5 * distance * distance / (width * width));
                float skirtWidth = width * 2.2;
                float skirt = exp(-0.5 * distance * distance / (skirtWidth * skirtWidth));
                float band = mix(skirt * 0.70, body * 0.95 + skirt * 0.16,
                    u_detail * (1.0 - layer * 0.12));

                // Each plume has its own taper and reach. There is no shared circular rim.
                float reach = 1.13 + seed * 0.57;
                float taper = exp(-r * r / (reach * reach))
                    * (1.0 - smoothstep(reach * 0.70, reach + 0.30, r));
                float dustLanes = 0.56 + 0.44 * smoothstep(0.25, 0.68, dustCloud);
                float texture = (0.40 + smoothstep(0.18, 0.78, cloud) * 0.44
                    + fineCloud * 0.16) * dustLanes;
                float wisps = 0.96 + 0.04 * sin(distance * 12.0 + r * 22.0 + cloud * 3.0);
                float weight = band * taper * texture * mix(1.0, wisps, u_detail);

                // Neighboring clouds share a continuous hue; arm variation stays subtle.
                float colorSeed = hash(vec2(arm + 83.0, 41.0 + layer * 11.0));
                float colorTone = clamp((cloud - 0.25) * 1.7 + (colorSeed - 0.5) * 0.12, 0.0, 1.0);
                vec3 spectral = galaxyColor(colorTone);
                vec3 cold = mix(vec3(0.20, 0.38, 0.61), vec3(0.43, 0.67, 0.84), seed);
                plumes += mix(cold, spectral, u_opening) * weight;
            }
            return plumes;
        }
        void main() {
            vec2 uv = (v_texCoords - 0.5) * u_fieldSpan;
            uv.y = -uv.y;
            vec2 p = rotate(uv, -0.16);
            p.y /= 0.84;
            float r = length(p);
            if (r > u_fieldSpan.x * 0.5) discard;

            // Enlarged, softer copies drift behind the main field and become much fainter.
            vec3 plumes = spiralLayer(p, 1.0, 0.0, 0.0);
            plumes += spiralLayer(p, 1.28, 0.29, 1.0) * 0.27;
            plumes += spiralLayer(p, 1.56, -0.38, 2.0) * 0.10;
            // The victory spiral uses the same origin. Its size and opacity ease in
            // after boss defeat, while the foreground layers keep their own scale.
            if (u_aftermath > 0.0001) {
                float rearScale = mix(1.56, 2.60, u_aftermath);
                plumes += spiralLayer(p, rearScale, 0.61, 3.0) * u_aftermath * 0.17;
            }

            // Compress overlapping light so broad colored areas keep their color.
            vec3 light = vec3(1.0) - exp(-plumes * 1.32);
            float luminance = dot(light, vec3(0.2126, 0.7152, 0.0722));
            light = max(vec3(0.0), mix(vec3(luminance), light, 1.0));
            // Small irregular grains follow the luminous clouds, never an orbit or ring.
            vec2 dustFlow = rotate(p, u_time * 0.025);
            float dust = pow(noise(dustFlow * 58.0 + vec2(19.0, 43.0)), 15.0);
            float cloudMask = min(1.0, dot(plumes, vec3(0.3333)));
            light += mix(vec3(0.58, 0.69, 0.82), vec3(1.0, 0.84, 0.56), u_opening) * dust * cloudMask * 0.22 * u_detail;
            // Scattered stellar pinpoints and fine grains give the luminous dust a
            // Milky Way texture. Their positions are irregular, not arranged in circles.
            vec2 starGrid = dustFlow * 60.0;
            vec2 cell = floor(starGrid);
            vec2 starOffset = vec2(hash(cell + 13.0), hash(cell + 29.0)) - 0.5;
            vec2 starLocal = fract(starGrid) - 0.5 - starOffset * 0.6;
            float stellarDust = exp(-dot(starLocal, starLocal) * 110.0)
                * smoothstep(0.994, 1.0, hash(cell));
            light += mix(vec3(0.72, 0.80, 0.96), vec3(1.0, 0.95, 0.80), u_opening) * stellarDust * cloudMask * 0.78 * u_detail;

            // A Gaussian glow joins the arms without a flat circular white face.
            float coreWidth = mix(0.23, u_coreRadius, u_opening);
            float core = exp(-r * r / (coreWidth * coreWidth));
            float coreBloom = exp(-r * r * 6.0);
            vec3 coreColor = mix(vec3(0.77, 0.90, 1.0),
                vec3(1.0, 0.96, 0.85), u_opening);
            light += coreColor * (core * 1.32 + coreBloom * 0.20);

            float opacity = mix(u_dormantOpacity, 0.91, u_opening);
            // One music-driven multiplier lights the complete field uniformly, including
            // the arms and dust. The core has no independent flash or rapid flicker.
            light *= opacity * u_readinessBrightness;
            if (u_dissolve > 0.0001) {
                // Cloud fragments vanish at different times; the core lasts a little longer.
                float fragments = 0.10 + plasma(p * 7.5 + vec2(u_time * 0.025, 17.3)) * 0.60
                    + exp(-r * r * 0.7) * 0.18;
                float remaining = 1.0 - smoothstep(fragments - 0.06, fragments + 0.06, u_dissolve);
                float dustEdge = exp(-pow((fragments - u_dissolve) * 22.0, 2.0))
                    * u_dissolve * (1.0 - u_dissolve);
                light *= (remaining + dustEdge * 0.8) * (1.0 - u_dissolve * 0.55);
            }
            float alpha = texture2D(u_texture, v_texCoords).a * v_color.a;
            gl_FragColor = vec4(light * v_color.rgb, alpha);
        }
        """;
}
