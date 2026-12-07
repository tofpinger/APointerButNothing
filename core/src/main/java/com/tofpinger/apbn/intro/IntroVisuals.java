package com.tofpinger.apbn.intro;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;

/** Hiệu ứng riêng Chương I: quầng sáng mềm, ánh sáng phủ màn và cảnh báo lỗi.
 * Screen sở hữu tài nguyên này; chỉ dùng framebuffer lúc cảnh báo và hồi phục.
 */
public final class IntroVisuals implements Disposable {
    private static final String VERTEX = """
        attribute vec4 a_position;
        attribute vec4 a_color;
        attribute vec2 a_texCoord0;
        uniform mat4 u_projTrans;
        varying vec4 v_color;
        varying vec2 v_uv;
        void main() {
            v_color = a_color;
            v_color.a *= 255.0 / 254.0;
            v_uv = a_texCoord0;
            gl_Position = u_projTrans * a_position;
        }
        """;

    private final Texture glow = createGlowTexture();
    private final Texture pixel = createPixel();
    private final ShaderProgram silhouetteShader = createShader("glow hoa", """
        #ifdef GL_ES
        precision mediump float;
        #endif
        varying vec4 v_color;
        varying vec2 v_uv;
        uniform sampler2D u_texture;
        uniform vec2 u_radius;
        float alphaAt(vec2 uv) {
            if (uv.x < 0.0 || uv.y < 0.0 || uv.x > 1.0 || uv.y > 1.0) return 0.0;
            return texture2D(u_texture, uv).a;
        }
        void main() {
            vec2 uv = (v_uv - 0.5) * 1.25 + 0.5;
            float alpha = alphaAt(uv) * 0.20;
            alpha += alphaAt(uv + vec2(u_radius.x, 0.0)) * 0.12;
            alpha += alphaAt(uv - vec2(u_radius.x, 0.0)) * 0.12;
            alpha += alphaAt(uv + vec2(0.0, u_radius.y)) * 0.12;
            alpha += alphaAt(uv - vec2(0.0, u_radius.y)) * 0.12;
            alpha += alphaAt(uv + u_radius) * 0.08;
            alpha += alphaAt(uv - u_radius) * 0.08;
            alpha += alphaAt(uv + vec2(u_radius.x, -u_radius.y)) * 0.08;
            alpha += alphaAt(uv + vec2(-u_radius.x, u_radius.y)) * 0.08;
            gl_FragColor = vec4(v_color.rgb, alpha * v_color.a);
        }
        """);
    private final ShaderProgram floodShader = createShader("ánh sáng", """
        #ifdef GL_ES
        precision mediump float;
        #endif
        varying vec4 v_color;
        varying vec2 v_uv;
        uniform sampler2D u_texture;
        uniform vec2 u_source;
        uniform float u_aspect;
        uniform float u_progress;
        uniform vec2 u_aperture;
        void main() {
            vec2 uv = vec2(v_uv.x, 1.0 - v_uv.y);
            vec2 delta = max(abs(uv - u_source) - u_aperture, 0.0) * vec2(u_aspect, 1.0);
            float distance = length(delta);
            float farthest = length(max(u_source, 1.0 - u_source) * vec2(u_aspect, 1.0));
            float p = smoothstep(0.0, 1.0, u_progress);
            float radius = mix(0.025, farthest + 0.4, p);
            float softness = mix(0.08, 0.48, p);
            float front = 1.0 - smoothstep(radius - softness, radius + softness, distance);
            float pointSource = 1.0 - step(0.001, u_aperture.x);
            float core = exp(-distance * distance / (0.035 + 0.10 * p)) * pointSource;
            float light = front * mix(0.18, 1.0, smoothstep(0.02, 0.68, p));
            light = clamp(light + core * 0.65, 0.0, 1.0);
            light = mix(light, 1.0, smoothstep(0.88, 1.0, u_progress));
            vec3 tint = mix(vec3(0.88, 0.94, 1.0), vec3(1.0), smoothstep(0.35, 0.8, p));
            gl_FragColor = vec4(tint, light * v_color.a) * texture2D(u_texture, v_uv);
        }
        """);
    private final ShaderProgram warningShader = createShader("cảnh báo", """
        #ifdef GL_ES
        precision mediump float;
        #endif
        varying vec2 v_uv;
        uniform sampler2D u_texture;
        uniform float u_time;
        uniform float u_strength;
        uniform float u_burst;
        uniform vec2 u_resolution;
        float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
        void main() {
            float tick = floor(u_time * 32.0);
            float row = floor(v_uv.y * 42.0);
            float tear = step(0.50, hash(vec2(row, tick))) * u_burst * u_strength;
            // Dải mất đồng bộ chạy qua màn hình, cộng với các lát hình bị lệch ngang.
            float tracking = 1.0 - smoothstep(0.012, 0.065,
                abs(v_uv.y - fract(u_time * 0.57 + 0.12)));
            tracking *= u_burst * u_strength;
            float offset = (hash(vec2(row + 8.0, tick)) - 0.5) * tear * 0.22;
            offset += sin(tick * 1.7) * tracking * 0.07;
            vec2 uv = clamp(v_uv + vec2(offset, sin(tick * 2.17) * 0.009 * tear), 0.001, 0.999);
            float split = (tear + tracking) * 7.0 / u_resolution.x;
            vec3 color;
            color.r = texture2D(u_texture, clamp(uv + vec2(split, 0.0), 0.001, 0.999)).r;
            color.g = texture2D(u_texture, uv).g;
            color.b = texture2D(u_texture, clamp(uv - vec2(split, 0.0), 0.001, 0.999)).b;
            float luminance = dot(color, vec3(0.2126, 0.7152, 0.0722));
            color = mix(color, vec3(luminance) * vec3(1.0, 0.25, 0.30), 0.55 * u_strength);
            float grain = hash(floor(v_uv * u_resolution / 2.0) + tick) - 0.5;
            float scan = 0.5 + 0.5 * sin(v_uv.y * u_resolution.y * 1.57);
            float edge = smoothstep(0.18, 0.70, length((v_uv - 0.5) * vec2(1.15, 1.0)));
            color *= 1.0 - u_strength * (0.18 + edge * 0.30 + scan * u_burst * 0.14);
            color *= 1.0 - tear * step(0.76, hash(vec2(row + 21.0, tick))) * 0.85;
            // Hồi phục có burst = 0: hết nhiễu ngay, chỉ sắc đỏ và độ tối nhạt dần.
            color += grain * (0.025 + 0.22 * tear + 0.12 * tracking) * u_strength * u_burst;
            // Đỏ sẫm ở viền, dâng lên cùng cơn nhiễu; tâm vẫn đủ tối để đọc cảnh báo.
            color += vec3(0.68, 0.006, 0.025) * edge * edge * u_strength * (0.40 + 0.60 * u_burst);
            color += vec3(0.12, 0.002, 0.006) * tracking;
            gl_FragColor = vec4(color, 1.0);
        }
        """);
    private final Matrix4 screenProjection = new Matrix4().setToOrtho2D(0, 0, 1, 1);
    private final Matrix4 previousProjection = new Matrix4();
    private FrameBuffer warningFrame;
    private TextureRegion warningRegion;
    private float time;

    public void update(float delta) { time = (time + Math.max(0f, delta)) % 10000f; }

    // Quầng mờ dùng cùng một texture mềm cho bụi, hoa và nhân vật; không đổi vùng tương tác.
    public void drawSoftLight(SpriteBatch batch, float x, float y, float width, float height,
                              float r, float g, float b, float alpha) {
        float previous = batch.getPackedColor();
        batch.setColor(r, g, b, alpha);
        batch.draw(glow, x - width * 0.5f, y - height * 0.5f, width, height);
        batch.setPackedColor(previous);
    }

    public void drawFlowerAura(SpriteBatch batch, FlowerPuzzle flower) {
        if (!flower.isVisible() || flower.isFinished()) return;
        float pulse = 0.94f + 0.06f * MathUtils.sin(time * 1.5f);
        float scale = flower.getZoom();
        int src = batch.getBlendSrcFunc(), dst = batch.getBlendDstFunc();
        int srcAlpha = batch.getBlendSrcFuncAlpha(), dstAlpha = batch.getBlendDstFuncAlpha();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        drawSoftLight(batch, flower.getFocusX(), flower.getFocusY(), 1050f * scale, 1000f * scale,
            0.72f, 0.48f, 1f, 0.24f * pulse);
        drawSoftLight(batch, flower.getFocusX(), flower.getFocusY(), 560f * scale, 650f * scale,
            0.9f, 0.77f, 1f, 0.22f * pulse);
        batch.setBlendFunctionSeparate(src, dst, srcAlpha, dstAlpha);
    }

    public void drawPoyntingAura(SpriteBatch batch, PoyntingCursor poynting) {
        if (!poynting.isVisible()) return;
        int src = batch.getBlendSrcFunc(), dst = batch.getBlendDstFunc();
        int srcAlpha = batch.getBlendSrcFuncAlpha(), dstAlpha = batch.getBlendDstFuncAlpha();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        // Giữ glow rõ cả khi nói chuyện, kéo/ném và bay về; không phụ thuộc flash cứu khỏi hoa.
        drawSoftLight(batch, poynting.getX(), poynting.getY(), poynting.getWidth() * 3.2f,
            poynting.getHeight() * 3.2f, 0.35f, 0.70f, 1f, 0.48f);
        drawSoftLight(batch, poynting.getX(), poynting.getY(), poynting.getWidth() * 1.7f,
            poynting.getHeight() * 1.7f, 0.52f, 0.80f, 1f, 0.26f);
        batch.setBlendFunctionSeparate(src, dst, srcAlpha, dstAlpha);
    }

    /** Làm mềm alpha của cánh, vẽ phía sau ảnh gốc bằng phép cộng sáng. */
    public void drawSpriteGlow(SpriteBatch batch, Sprite sprite, float alpha) {
        if (alpha <= 0f) return;
        ShaderProgram previousShader = batch.getShader();
        float x = sprite.getX(), y = sprite.getY(), width = sprite.getWidth(), height = sprite.getHeight();
        float originX = sprite.getOriginX(), originY = sprite.getOriginY();
        float previousColor = sprite.getPackedColor();
        float radius = Math.max(width, height) * 0.035f;
        batch.setShader(silhouetteShader);
        silhouetteShader.setUniformf("u_radius", radius / width, radius / height);
        sprite.setBounds(x - width * 0.125f, y - height * 0.125f, width * 1.25f, height * 1.25f);
        sprite.setOrigin(originX + width * 0.125f, originY + height * 0.125f);
        sprite.setColor(0.85f, 0.72f, 1f, alpha * 0.55f);
        sprite.draw(batch);
        sprite.setBounds(x, y, width, height);
        sprite.setOrigin(originX, originY);
        sprite.setPackedColor(previousColor);
        batch.setShader(previousShader);
    }

    /** Lớp đen để Screen điều khiển fade; dùng pixel sẵn có và giữ lại màu/shader của batch. */
    public void drawBlackCover(SpriteBatch batch, Viewport viewport, float alpha) {
        if (alpha <= 0f) return;
        Camera camera = viewport.getCamera();
        float zoom = camera instanceof OrthographicCamera ? ((OrthographicCamera)camera).zoom : 1f;
        float width = viewport.getWorldWidth() * zoom, height = viewport.getWorldHeight() * zoom;
        ShaderProgram previousShader = batch.getShader();
        float previousColor = batch.getPackedColor();
        batch.setShader(null);
        batch.setColor(0f, 0f, 0f, MathUtils.clamp(alpha, 0f, 1f));
        batch.draw(pixel, camera.position.x - width * 0.5f, camera.position.y - height * 0.5f, width, height);
        batch.setPackedColor(previousColor);
        batch.setShader(previousShader);
    }

    // Ánh sáng bắt đầu đúng tại vật thể, lan tới mép khung nhìn và có thể phủ trắng hoàn toàn.
    public void drawLightFlood(SpriteBatch batch, Viewport viewport, float sourceX, float sourceY,
                               float progress, float alpha) {
        drawLightFlood(batch, viewport, sourceX, sourceY, progress, alpha, 0f, 0f);
    }

    /** Ánh sáng mềm xuất phát từ cả khung cửa, không có lõi tròn hay tia tỏa. */
    public void drawWindowLight(SpriteBatch batch, Viewport viewport, Rectangle window, float progress) {
        drawLightFlood(batch, viewport, window.x + window.width * 0.5f, window.y + window.height * 0.5f,
            progress, 1f, window.width * 0.5f, window.height * 0.5f);
    }

    private void drawLightFlood(SpriteBatch batch, Viewport viewport, float sourceX, float sourceY,
                                float progress, float alpha, float apertureWidth, float apertureHeight) {
        if (alpha <= 0f) return;
        Camera camera = viewport.getCamera();
        float zoom = camera instanceof OrthographicCamera ortho ? ortho.zoom : 1f;
        float width = viewport.getWorldWidth() * zoom, height = viewport.getWorldHeight() * zoom;
        float left = camera.position.x - width * 0.5f, bottom = camera.position.y - height * 0.5f;
        ShaderProgram previousShader = batch.getShader();
        float previousColor = batch.getPackedColor();
        batch.setShader(floodShader);
        floodShader.setUniformf("u_source", (sourceX - left) / width, (sourceY - bottom) / height);
        floodShader.setUniformf("u_aspect", width / height);
        floodShader.setUniformf("u_progress", MathUtils.clamp(progress, 0f, 1f));
        floodShader.setUniformf("u_aperture", apertureWidth / width, apertureHeight / height);
        batch.setColor(1f, 1f, 1f, MathUtils.clamp(alpha, 0f, 1f));
        batch.draw(pixel, left, bottom, width, height);
        batch.setPackedColor(previousColor);
        batch.setShader(previousShader);
    }

    // Chỉ xử lý hình nền; Screen vẽ hộp ACCESS DENIED sau bước này để chữ không bị xé.
    public void beginWarningFrame() {
        int width = Gdx.graphics.getBackBufferWidth(), height = Gdx.graphics.getBackBufferHeight();
        if (warningFrame == null || warningFrame.getWidth() != width || warningFrame.getHeight() != height) {
            if (warningFrame != null) warningFrame.dispose();
            warningFrame = new FrameBuffer(Pixmap.Format.RGBA8888, width, height, false);
            warningFrame.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            warningRegion = new TextureRegion(warningFrame.getColorBufferTexture());
            warningRegion.flip(false, true);
        }
        warningFrame.begin();
    }

    public static float warningStrength(float elapsed) {
        return MathUtils.clamp(elapsed / 0.12f, 0f, 1f);
    }

    /** Cùng một nhịp lỗi cho xé hình, rung camera và ngắt nhạc, có khoảng yên giữa các cơn. */
    public static float warningBurst(float elapsed) {
        float phase = elapsed % 1.12f;
        float main = MathUtils.clamp((phase - 0.025f) / 0.025f, 0f, 1f)
            * MathUtils.clamp((0.56f - phase) / 0.06f, 0f, 1f);
        float echo = 0.85f * MathUtils.clamp((phase - 0.66f) / 0.02f, 0f, 1f)
            * MathUtils.clamp((0.88f - phase) / 0.04f, 0f, 1f);
        return Math.max(main, echo);
    }

    public void endWarningFrame(SpriteBatch batch, float elapsed, float strength, float burst) {
        warningFrame.end();
        previousProjection.set(batch.getProjectionMatrix());
        ShaderProgram previousShader = batch.getShader();
        batch.setProjectionMatrix(screenProjection);
        batch.setShader(warningShader);
        batch.setColor(Color.WHITE);
        batch.begin();
        warningShader.setUniformf("u_time", elapsed);
        warningShader.setUniformf("u_strength", strength);
        warningShader.setUniformf("u_burst", burst);
        warningShader.setUniformf("u_resolution", warningFrame.getWidth(), warningFrame.getHeight());
        batch.draw(warningRegion, 0f, 0f, 1f, 1f);
        batch.end();
        batch.setShader(previousShader);
        batch.setProjectionMatrix(previousProjection);
    }

    private static Texture createPixel() {
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        return texture;
    }

    private static Texture createGlowTexture() {
        int size = 128;
        Pixmap pixmap = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float nx = (x + 0.5f) * 2f / size - 1f, ny = (y + 0.5f) * 2f / size - 1f;
            float radius = nx * nx + ny * ny;
            float alpha = (float)Math.exp(-radius * 5.5f) * MathUtils.clamp((1f - radius) * 4f, 0f, 1f);
            pixmap.setColor(1f, 1f, 1f, alpha);
            pixmap.drawPixel(x, y);
        }
        Texture texture = new Texture(pixmap);
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pixmap.dispose();
        return texture;
    }

    private static ShaderProgram createShader(String name, String fragment) {
        ShaderProgram shader = new ShaderProgram(VERTEX, fragment);
        if (!shader.isCompiled()) {
            String log = shader.getLog();
            shader.dispose();
            throw new IllegalStateException("Intro: không tạo được shader " + name + ": " + log);
        }
        return shader;
    }

    @Override public void dispose() {
        if (warningFrame != null) warningFrame.dispose();
        floodShader.dispose();
        warningShader.dispose();
        silhouetteShader.dispose();
        glow.dispose();
        pixel.dispose();
    }
}
