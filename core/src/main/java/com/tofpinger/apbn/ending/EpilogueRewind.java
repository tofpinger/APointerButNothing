package com.tofpinger.apbn.ending;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.dancingline.DLRewindSource;
import com.tofpinger.apbn.interlude.HorizonRewindSource;
import com.tofpinger.apbn.spacetouhou.STRewindSource;
import com.tofpinger.apbn.ui.GameFrame;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Ký ức được dựng ngược bằng renderer gốc, rồi phủ hiệu ứng tín hiệu đang tua.
 * Không ghi input, đổi tiến trình hay chạy âm thanh của các màn được nhớ lại. */
final class EpilogueRewind implements Disposable {
    // Cắt cảnh ngắn dần: khoảng không → biển → ba đoạn đường, tổng vẫn là 9,7 giây.
    private static final float[] SHOT_SECONDS = {2.7f, 2.6f, 1.8f, 1.45f, 1.15f};
    private static final float[][] SPACE_WINDOWS = {{174f, 170f}};
    private static final float[][] ROUTE_WINDOWS = {
        {0.725f, 0.695f}, {0.49f, 0.46f}, {0.03f, 0f}
    };
    private static final float MEMORY_FPS = 30f;
    static final float DURATION = 9.7f;

    private final FitViewport viewport = new FitViewport(1280, 720);
    private final Texture pixel;
    private final ShapeDrawer shapes;
    private ShaderProgram signal;
    private STRewindSource space;
    private DLRewindSource line;
    private HorizonRewindSource horizon;
    private Texture current, previous;
    private TextureRegion currentImage;
    private int sampledFrame = -1, sampledShot = -1;
    private boolean hasHistory;

    EpilogueRewind(APointerButNothing game) {
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        pixel = new Texture(pixmap);
        pixmap.dispose();
        shapes = new ShapeDrawer(game.batch, new TextureRegion(pixel));
        try {
            signal = createSignalShader();
            space = new STRewindSource(game, SPACE_WINDOWS);
            line = new DLRewindSource(game, ROUTE_WINDOWS);
            horizon = new HorizonRewindSource(game);
            resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        } catch (RuntimeException failure) {
            dispose();
            throw failure;
        }
    }

    // Vòng đời: chỉ hai ảnh GPU cho khung hiện tại/khung trước; thay khi đổi độ phân giải.
    void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        viewport.update(width, height, true);
        if (space != null) space.resize(width, height);
        if (line != null) line.resize(width, height);
        if (horizon != null) horizon.resize(width, height);
    }

    private void ensureImages() {
        int width = GameFrame.width(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        int height = GameFrame.height(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        if (current != null && current.getWidth() == width && current.getHeight() == height) return;
        if (current != null) current.dispose();
        if (previous != null) previous.dispose();
        current = image(width, height);
        previous = image(width, height);
        currentImage = new TextureRegion(current);
        currentImage.flip(false, true);
        sampledFrame = sampledShot = -1;
        hasHistory = false;
    }

    private static Texture image(int width, int height) {
        Texture texture = new Texture(width, height, Pixmap.Format.RGBA8888);
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        return texture;
    }

    // Đồng hồ chỉ lấy từ screen: đứng hình khi pause, không chạy ngược đồng hồ thật hay seek nhạc.
    void draw(SpriteBatch batch, float seconds) {
        ensureImages();
        float time = MathUtils.clamp(seconds, 0f, DURATION);
        int frame = (int)Math.floor(time * MEMORY_FPS);
        float sampled = frame / MEMORY_FPS;
        int shot = 0;
        float elapsed = sampled;
        while (shot < SHOT_SECONDS.length - 1 && elapsed >= SHOT_SECONDS[shot]) {
            elapsed -= SHOT_SECONDS[shot++];
        }
        float local = MathUtils.clamp(elapsed / SHOT_SECONDS[shot], 0f, 1f);
        if (frame != sampledFrame) captureMemory(batch, frame, shot, local);
        drawSignal(batch, time);
        drawPlaybackMark(batch, time);
    }

    private void captureMemory(SpriteBatch batch, int frame, int shot, float progress) {
        hasHistory = sampledFrame >= 0 && frame > sampledFrame && frame - sampledFrame <= 3
            && sampledShot == shot;
        Texture swap = previous;
        previous = current;
        current = swap;
        // Tăng tốc nhẹ trong mỗi ký ức; thời gian nguồn luôn giảm, không nhảy tiến trở lại.
        float reverse = progress * (0.68f + 0.32f * progress);
        if (shot == 0) {
            space.draw(batch, 0, MathUtils.lerp(SPACE_WINDOWS[0][0], SPACE_WINDOWS[0][1], reverse));
        } else if (shot == 1) {
            horizon.draw(batch, reverse);
        } else {
            float[] window = ROUTE_WINDOWS[shot - 2];
            line.draw(batch, shot - 2, MathUtils.lerp(window[0], window[1], reverse));
        }
        // Sao chép GPU sau khi renderer gốc hoàn tất. Không đọc pixel về CPU, không lồng
        // framebuffer vào framebuffer của galaxy (libGDX không tự khôi phục FBO cha).
        int left = (Gdx.graphics.getBackBufferWidth() - current.getWidth()) / 2;
        int bottom = (Gdx.graphics.getBackBufferHeight() - current.getHeight()) / 2;
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        current.bind();
        Gdx.gl.glCopyTexSubImage2D(GL20.GL_TEXTURE_2D,
            0, 0, 0, left, bottom, current.getWidth(), current.getHeight());
        currentImage.setTexture(current);
        sampledFrame = frame;
        sampledShot = shot;
    }

    // Một bộ lọc cho toàn cảnh: dải tracking chạy ngược, lệch tín hiệu và lưu ảnh rất nhẹ.
    // Tham khảo nguyên lý VHS của pend00/hailyn, Godot Shaders (CC0); GLSL viết cho SpriteBatch.
    // https://godotshaders.com/shader/vhs-and-crt-monitor-effect/
    // https://godotshaders.com/shader/vhs-scanline-glitch/
    private static ShaderProgram createSignalShader() {
        ShaderProgram shader = new ShaderProgram("""
            attribute vec4 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projTrans;
            varying vec2 v_uv;
            void main() { v_uv = a_texCoord0; gl_Position = u_projTrans * a_position; }
            """, """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec2 v_uv;
            uniform sampler2D u_texture, u_previous;
            uniform vec2 u_resolution;
            uniform float u_time, u_cut, u_history, u_entry, u_fade;
            float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
            vec2 bounded(vec2 uv) { return clamp(uv, 0.001, 0.999); }
            void main() {
                float tick = floor(u_time * 30.0);
                float row = floor(v_uv.y * 58.0);
                float bandA = 1.0 - smoothstep(0.008, 0.036,
                    abs(v_uv.y - fract(0.93 - u_time * 0.73)));
                float bandB = 1.0 - smoothstep(0.005, 0.017,
                    abs(v_uv.y - fract(0.34 - u_time * 0.73)));
                float tracking = max(bandA, bandB * 0.68);
                float tear = step(0.88 - u_cut * 0.30, hash(vec2(row, tick)));
                float offset = (hash(vec2(row + 4.0, tick)) - 0.5) * tear * (0.002 + u_cut * 0.018);
                offset += (0.008 + sin(tick * 1.7) * 0.006) * tracking;
                vec2 uv = bounded(v_uv + vec2(offset, 0.0));
                float split = (0.55 + tracking * 3.0 + u_cut * 4.0) / u_resolution.x;
                vec3 color = texture2D(u_texture, uv).rgb;
                color.r = texture2D(u_texture, bounded(uv + vec2(split, 0.0))).r;
                color.b = texture2D(u_texture, bounded(uv - vec2(split, 0.0))).b;
                vec3 echo = texture2D(u_previous, bounded(uv + vec2(0.002 + tracking * 0.003, 0.0))).rgb;
                color = mix(color, echo, u_history * 0.13);
                float luminance = dot(color, vec3(0.2126, 0.7152, 0.0722));
                color = mix(color, vec3(luminance) * vec3(0.94, 0.98, 1.04), 0.18);
                float scan = 0.5 + 0.5 * sin(v_uv.y * u_resolution.y * 1.5708);
                float edge = smoothstep(0.2, 0.72, length((v_uv - 0.5) * vec2(1.0, 1.13)));
                color *= 1.0 - scan * 0.045 - edge * 0.16 - tracking * 0.14;
                float grain = hash(floor(v_uv * u_resolution / 2.0) + tick) - 0.5;
                color += grain * (0.014 + tracking * 0.16 + u_cut * 0.11);
                color += vec3(0.69, 0.78, 0.88) * tracking * 0.08;
                // Cú cắt chỉ lệch tín hiệu ngắn, không nháy trắng toàn màn liên tục.
                color = mix(color, vec3(0.84, 0.88, 0.93), u_cut * 0.16);
                gl_FragColor = vec4(mix(color, vec3(1.0), u_fade) * u_entry, 1.0);
            }
            """);
        if (!shader.isCompiled()) {
            String log = shader.getLog();
            shader.dispose();
            throw new IllegalStateException("Rewind signal shader: " + log);
        }
        return shader;
    }

    private void drawSignal(SpriteBatch batch, float time) {
        float cut = 0f, boundary = 0f;
        for (int i = 0; i < SHOT_SECONDS.length - 1; i++) {
            boundary += SHOT_SECONDS[i];
            cut = Math.max(cut, 1f - smooth(Math.abs(time - boundary) / 0.14f));
        }
        float fade = smooth((time - DURATION + 0.35f) / 0.35f);
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        ShaderProgram oldShader = batch.getShader();
        float oldColor = batch.getPackedColor();
        batch.setShader(signal);
        batch.setColor(Color.WHITE);
        batch.begin();
        previous.bind(1);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        signal.setUniformi("u_previous", 1);
        signal.setUniformf("u_resolution", current.getWidth(), current.getHeight());
        signal.setUniformf("u_time", time);
        signal.setUniformf("u_cut", cut);
        signal.setUniformf("u_history", hasHistory ? 1f : 0f);
        signal.setUniformf("u_entry", smooth(time / 0.55f));
        signal.setUniformf("u_fade", fade);
        batch.draw(currentImage, 0, 0, 1280, 720);
        batch.end();
        batch.setShader(oldShader);
        batch.setPackedColor(oldColor);
    }

    private void drawPlaybackMark(SpriteBatch batch, float time) {
        float alpha = smooth(time / 0.55f) * (1f - smooth((time - DURATION + 0.5f) / 0.5f));
        float color = batch.getPackedColor();
        batch.begin();
        shapes.update();
        // Dấu tua ngược nhỏ, tránh vùng thông báo khôi phục ở phía trên.
        shapes.setColor(0.87f, 0.94f, 1f, alpha * 0.70f);
        shapes.filledTriangle(64, 49, 74, 56, 74, 42);
        shapes.filledTriangle(76, 49, 86, 56, 86, 42);
        batch.end();
        batch.setPackedColor(color);
    }

    private static float smooth(float value) {
        float t = MathUtils.clamp(value, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    @Override
    public void dispose() {
        if (space != null) space.dispose();
        if (line != null) line.dispose();
        if (horizon != null) horizon.dispose();
        if (signal != null) signal.dispose();
        if (current != null) current.dispose();
        if (previous != null) previous.dispose();
        pixel.dispose();
    }
}
