package com.tofpinger.apbn.interlude;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import space.earlygrey.shapedrawer.ShapeDrawer;
import java.nio.ByteBuffer;
import java.util.Arrays;

/** Hình ảnh của Chương III: glow, mép trời bị xé, cảnh báo và khoảng không cuối cảnh.
 * ShapeDrawer dùng chung batch; framebuffer chỉ được dùng khi cảnh báo hoặc hồi phục. */
final class HorizonVisuals implements Disposable {
    private final ShapeDrawer shapes;
    private final Texture glow;
    private final ShaderProgram warningShader;
    private final Texture crackTexture;
    private final Texture crackGrowth;
    private final ShaderProgram crackShader;
    private final ShaderProgram darkFloodShader;
    private final Matrix4 screenProjection = new Matrix4().setToOrtho2D(0, 0, 1, 1);
    private final Matrix4 previousProjection = new Matrix4();
    private FrameBuffer warningFrame;
    private TextureRegion warningRegion;

    HorizonVisuals(SpriteBatch batch, Texture pixel, Texture crackTexture, String crackPath) {
        shapes = new ShapeDrawer(batch, new TextureRegion(pixel));
        glow = createGlow();
        this.crackTexture = crackTexture;
        crackTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        warningShader = new ShaderProgram("""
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
            uniform sampler2D u_texture;
            uniform float u_time;
            uniform float u_strength;
            uniform float u_pulse;
            uniform vec2 u_resolution;
            float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
            void main() {
                float tick = floor(u_time * 32.0);
                float row = floor(v_uv.y * 42.0);
                float slice = step(0.50, hash(vec2(row, tick))) * u_pulse * u_strength;
                float tracking = (1.0 - smoothstep(0.012, 0.065,
                    abs(v_uv.y - fract(u_time * 0.57 + 0.12)))) * u_pulse * u_strength;
                float offset = (hash(vec2(row + 3.0, tick)) - 0.5) * slice * 0.22;
                offset += sin(tick * 1.7) * tracking * 0.07;
                vec2 uv = clamp(v_uv + vec2(offset, sin(tick * 2.17) * 0.009 * slice), 0.001, 0.999);
                float split = (slice + tracking) * 7.0 / u_resolution.x;
                vec3 color = texture2D(u_texture, uv).rgb;
                color.r = texture2D(u_texture, clamp(uv + vec2(split, 0.0), 0.001, 0.999)).r;
                color.b = texture2D(u_texture, clamp(uv - vec2(split, 0.0), 0.001, 0.999)).b;
                float edge = smoothstep(0.2, 0.7, length((v_uv - 0.5) * vec2(1.15, 1.0)));
                float scan = 0.5 + 0.5 * sin(v_uv.y * u_resolution.y * 1.57);
                color *= 1.0 - u_strength * (0.20 + edge * 0.30 + scan * u_pulse * 0.14);
                color *= 1.0 - slice * step(0.76, hash(vec2(row + 21.0, tick))) * 0.85;
                color.gb *= 1.0 - 0.42 * u_strength;
                // Hồi phục không còn xé/nhiễu; chỉ nền đỏ rút dần như Chương I.
                color += vec3(0.68, 0.006, 0.025) * edge * edge * u_strength * (0.40 + 0.60 * u_pulse);
                color += vec3(0.12, 0.002, 0.006) * tracking;
                color += (hash(floor(v_uv * u_resolution / 2.0) + tick) - 0.5)
                    * (0.025 + 0.22 * slice + 0.12 * tracking) * u_pulse * u_strength;
                gl_FragColor = vec4(color, 1.0);
            }
            """);
        if (!warningShader.isCompiled()) {
            String log = warningShader.getLog();
            warningShader.dispose();
            glow.dispose();
            throw new IllegalStateException("Horizon warning shader: " + log);
        }
        crackGrowth = createBranchGrowth(crackPath);
        crackShader = new ShaderProgram("""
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
            uniform sampler2D u_texture;
            uniform sampler2D u_growth;
            uniform float u_progress;
            void main() {
                vec4 crack = texture2D(u_texture, v_uv);
                float arrival = texture2D(u_growth, v_uv).r;
                crack.a *= smoothstep(arrival, arrival + 0.025, u_progress);
                gl_FragColor = crack;
            }
            """);
        if (!crackShader.isCompiled()) {
            String log = crackShader.getLog();
            crackShader.dispose();
            crackGrowth.dispose();
            warningShader.dispose();
            glow.dispose();
            throw new IllegalStateException("Horizon crack shader: " + log);
        }
        darkFloodShader = new ShaderProgram("""
            attribute vec4 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projTrans;
            varying vec2 v_world;
            varying vec2 v_uv;
            void main() {
                v_world = a_position.xy; v_uv = a_texCoord0;
                gl_Position = u_projTrans * a_position;
            }
            """, """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec2 v_world;
            varying vec2 v_uv;
            uniform sampler2D u_texture;
            uniform vec2 u_source;
            uniform float u_progress;
            void main() {
                vec2 point = (v_world - u_source) / 1080.0;
                float distance = length(point);
                float p = u_progress * u_progress * (3.0 - 2.0 * u_progress);
                float radius = p * 1.65;
                // Mép tối mềm và trơn, lan đều từ đúng tâm lỗ.
                float core = 1.0 - smoothstep(radius - 0.10, radius + 0.13, distance);
                float haze = (1.0 - smoothstep(radius + 0.06, radius + 0.26, distance)) * 0.25;
                float alpha = max(core, haze) * smoothstep(0.0, 0.07, u_progress);
                alpha = mix(alpha, 1.0, smoothstep(0.88, 1.0, u_progress));
                gl_FragColor = vec4(0.012, 0.014, 0.025, alpha) * texture2D(u_texture, v_uv);
            }
            """);
        if (!darkFloodShader.isCompiled()) {
            String log = darkFloodShader.getLog();
            dispose();
            throw new IllegalStateException("Horizon dark flood shader: " + log);
        }
    }

    // Nhân vật chỉ lơ lửng; quầng sáng luôn theo đúng vị trí và alpha của ảnh.
    void drawPoynting(SpriteBatch batch, Sprite cursor, float alpha) {
        if (alpha <= 0f) return;
        float x = cursor.getX() + cursor.getWidth() * 0.5f;
        float y = cursor.getY() + cursor.getHeight() * 0.5f;
        int src = batch.getBlendSrcFunc(), dst = batch.getBlendDstFunc();
        int srcAlpha = batch.getBlendSrcFuncAlpha(), dstAlpha = batch.getBlendDstFuncAlpha();
        float color = batch.getPackedColor();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        light(batch, x, y, cursor.getWidth() * 3.8f, cursor.getHeight() * 3f,
            0.55f, 0.67f, 1f, 0.48f * alpha);
        light(batch, x, y, cursor.getWidth() * 1.9f, cursor.getHeight() * 1.7f,
            0.82f, 0.72f, 1f, 0.24f * alpha);
        batch.setBlendFunctionSeparate(src, dst, srcAlpha, dstAlpha);
        cursor.setColor(1f, 1f, 1f, alpha);
        cursor.draw(batch);
        cursor.setColor(Color.WHITE);
        batch.setPackedColor(color);
    }

    /** Giữ nguyên ảnh nứt cũ, chỉ thay thời điểm lộ từng phần theo đường đi của nhánh. */
    void drawSkyCrack(SpriteBatch batch, float x, float y, float width, float height, float progress) {
        if (progress <= 0f) return;
        ShaderProgram previous = batch.getShader();
        float color = batch.getPackedColor();
        batch.setShader(crackShader);
        crackGrowth.bind(1);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        crackShader.setUniformi("u_growth", 1);
        crackShader.setUniformf("u_progress", progress);
        batch.setColor(Color.WHITE);
        batch.draw(crackTexture, x, y, width, height);
        batch.setShader(previous);
        batch.setPackedColor(color);
    }

    /** Luồng tối phát ra đúng tâm khe, cùng hệ tọa độ với ảnh nứt kể cả khi camera rung. */
    void drawDarkFlood(SpriteBatch batch, Texture pixel, float sourceX, float sourceY, float progress) {
        if (progress <= 0f) return;
        ShaderProgram previous = batch.getShader();
        float color = batch.getPackedColor();
        batch.setShader(darkFloodShader);
        darkFloodShader.setUniformf("u_source", sourceX, sourceY);
        darkFloodShader.setUniformf("u_progress", progress);
        batch.draw(pixel, -80f, -80f, 2080f, 1240f);
        batch.setShader(previous);
        batch.setPackedColor(color);
    }

    void drawSpaceStars(SpriteBatch batch, float alpha) {
        if (alpha <= 0f) return;
        shapes.update();
        for (int i = 0; i < 64; i++) {
            float x = 16f + (i * 719f % 1888f), y = 16f + (i * 433f % 1048f);
            float size = i % 9 == 0 ? 2.8f : 1.5f;
            shapes.setColor(0.85f, 0.88f, 1f, alpha * (0.20f + (i % 5) * 0.10f));
            shapes.filledRectangle(x, y, size, size);
        }
        batch.setColor(Color.WHITE);
    }

    static float warningPulse(float time) {
        float phase = time % 0.96f;
        float main = MathUtils.clamp(phase / 0.035f, 0f, 1f)
            * MathUtils.clamp((0.46f - phase) / 0.06f, 0f, 1f);
        float echo = 0.85f * MathUtils.clamp((phase - 0.60f) / 0.025f, 0f, 1f)
            * MathUtils.clamp((0.80f - phase) / 0.04f, 0f, 1f);
        return Math.max(main, echo);
    }

    // Chỉ chụp cảnh phía sau; ảnh cảnh báo được vẽ riêng để chữ không bị nhiễu.
    void beginWarning() {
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

    void endWarning(SpriteBatch batch, float time, float strength, float pulse) {
        warningFrame.end();
        previousProjection.set(batch.getProjectionMatrix());
        ShaderProgram previousShader = batch.getShader();
        batch.setProjectionMatrix(screenProjection);
        batch.setShader(warningShader);
        batch.begin();
        warningShader.setUniformf("u_time", time);
        warningShader.setUniformf("u_strength", strength);
        warningShader.setUniformf("u_pulse", pulse);
        warningShader.setUniformf("u_resolution", warningFrame.getWidth(), warningFrame.getHeight());
        batch.setColor(Color.WHITE);
        batch.draw(warningRegion, 0f, 0f, 1f, 1f);
        batch.end();
        batch.setShader(previousShader);
        batch.setProjectionMatrix(previousProjection);
    }

    private void light(SpriteBatch batch, float x, float y, float w, float h,
                       float r, float g, float b, float alpha) {
        batch.setColor(r, g, b, alpha);
        batch.draw(glow, x - w * 0.5f, y - h * 0.5f, w, h);
    }

    /** Tạo bản đồ thời điểm một lần khi nạp cảnh: lan trong vùng alpha của ảnh, không đo bán kính.
     * Lưới nhỏ lấy mẫu cực đại giữ các nét mảnh; mỗi nhóm nhánh có một khoảng trễ riêng. */
    private static Texture createBranchGrowth(String path) {
        Pixmap source = new Pixmap(Gdx.files.internal(path));
        try {
            if (source.getFormat() != Pixmap.Format.RGBA8888) {
                Pixmap rgba = new Pixmap(source.getWidth(), source.getHeight(), Pixmap.Format.RGBA8888);
                rgba.setBlending(Pixmap.Blending.None);
                rgba.drawPixmap(source, 0, 0);
                source.dispose();
                source = rgba;
            }
            int width = (source.getWidth() + 3) / 4, height = (source.getHeight() + 3) / 4;
            int count = width * height;
            boolean[] ink = new boolean[count];
            ByteBuffer pixels = source.getPixels();
            for (int y = 0; y < source.getHeight(); y++) for (int x = 0; x < source.getWidth(); x++) {
                if ((pixels.get((y * source.getWidth() + x) * 4 + 3) & 255) > 4) {
                    ink[(y / 4) * width + x / 4] = true;
                }
            }
            int[] distance = new int[count], queue = new int[count];
            Arrays.fill(distance, -1);
            boolean[] core = new boolean[count];
            // Phần thân lấy theo bề dày thật của nét ảnh, không cắt thành một dải chữ nhật.
            for (int y = Math.round(height * 0.15f); y < height * 0.46f; y++) {
                for (int x = Math.round(width * 0.44f); x < width * 0.57f; x++) {
                    boolean thick = true;
                    for (int dy = -2; dy <= 2 && thick; dy++) for (int dx = -2; dx <= 2; dx++) {
                        if (!ink[(y + dy) * width + x + dx]) { thick = false; break; }
                    }
                    if (!thick) continue;
                    for (int dy = -3; dy <= 3; dy++) for (int dx = -3; dx <= 3; dx++) {
                        int next = (y + dy) * width + x + dx;
                        if (ink[next]) core[next] = true;
                    }
                }
            }
            int head = 0, tail = 0;
            for (int index = 0; index < count; index++) {
                if (core[index]) {
                    distance[index] = 0;
                    queue[tail++] = index;
                }
            }
            int longest = 1;
            while (head < tail) {
                int current = queue[head++], cx = current % width, cy = current / width;
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    int nx = cx + dx, ny = cy + dy;
                    if (nx < 0 || nx >= width || ny < 0 || ny >= height) continue;
                    int next = ny * width + nx;
                    if (!ink[next] || distance[next] >= 0) continue;
                    distance[next] = distance[current] + 1;
                    longest = Math.max(longest, distance[next]);
                    queue[tail++] = next;
                }
            }
            int[] branches = new int[count];
            Arrays.fill(branches, -1);
            // Một nhánh liên thông chỉ nhận một lượt hiện, kể cả khi nó uốn qua nhiều hướng.
            // Nhờ vậy thân nhánh luôn hiện trước ngọn, không bị chia bởi các đường cắt theo góc.
            for (int start = 0; start < count; start++) {
                if (!ink[start] || core[start] || branches[start] != -1) continue;
                head = 0;
                tail = 1;
                queue[0] = start;
                branches[start] = -2;
                int tip = start;
                while (head < tail) {
                    int current = queue[head++], cx = current % width, cy = current / width;
                    if (distance[current] > distance[tip]) tip = current;
                    for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                        int nx = cx + dx, ny = cy + dy;
                        if (nx < 0 || nx >= width || ny < 0 || ny >= height) continue;
                        int next = ny * width + nx;
                        if (!ink[next] || core[next] || branches[next] != -1) continue;
                        branches[next] = -2;
                        queue[tail++] = next;
                    }
                }
                float dx = (tip % width) / (float)width - 0.5f;
                float dy = (tip / width) / (float)height - 0.28f;
                int branch = Math.abs(dx) < 0.045f ? 0 : dx > 0f && dy < -0.025f ? 1
                    : dx < 0f && dy < 0.025f ? 2 : dx > 0f ? 3 : 4;
                for (int i = 0; i < tail; i++) branches[queue[i]] = branch;
            }
            Pixmap timing = new Pixmap(width, height, Pixmap.Format.RGBA8888);
            timing.setBlending(Pixmap.Blending.None);
            try {
                for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
                    int index = y * width + x;
                    int branch = Math.max(0, branches[index]);
                    float arrival = distance[index] < 0 ? 0.94f
                        : Math.min(0.94f, branch * 0.18f + distance[index] / (float)longest * 0.21f);
                    timing.setColor(arrival, arrival, arrival, 1f);
                    timing.drawPixel(x, y);
                }
                Texture result = new Texture(timing);
                result.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
                return result;
            } finally {
                timing.dispose();
            }
        } finally {
            source.dispose();
        }
    }

    private static Texture createGlow() {
        Pixmap map = new Pixmap(128, 128, Pixmap.Format.RGBA8888);
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
            float dx = (x + 0.5f) / 64f - 1f, dy = (y + 0.5f) / 64f - 1f;
            float d = dx * dx + dy * dy;
            map.setColor(1f, 1f, 1f, (float)Math.exp(-d * 5.5f) * MathUtils.clamp((1f - d) * 4f, 0f, 1f));
            map.drawPixel(x, y);
        }
        Texture result = new Texture(map);
        result.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        map.dispose();
        return result;
    }

    @Override public void dispose() {
        if (warningFrame != null) warningFrame.dispose();
        warningShader.dispose();
        crackShader.dispose();
        darkFloodShader.dispose();
        crackGrowth.dispose();
        glow.dispose();
    }
}
