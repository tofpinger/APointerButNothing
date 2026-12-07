package com.tofpinger.apbn.ending;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.tofpinger.apbn.intro.GameConfig;
import com.tofpinger.apbn.intro.PoyntingCursor;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Hình ảnh đoạn đầu Chương V: khoảng trắng không biên, bụi mờ và bóng lưu ảnh của Poynting.
 * Dùng cùng batch/asset của screen; chỉ sở hữu shader và texture quầng sáng tự tạo. */
final class EpilogueVisuals implements Disposable {
    private static final String VERTEX = """
        attribute vec4 a_position;
        attribute vec4 a_color;
        attribute vec2 a_texCoord0;
        uniform mat4 u_projTrans;
        varying vec2 v_uv;
        varying vec2 v_world;
        varying vec4 v_color;
        void main() {
            v_uv = a_texCoord0; v_world = a_position.xy; v_color = a_color;
            gl_Position = u_projTrans * a_position;
        }
        """;
    private final ShapeDrawer shapes;
    private final Texture pixel, cursor, glow;
    private final ShaderProgram voidShader, echoShader;

    EpilogueVisuals(SpriteBatch batch, Texture pixel, Texture cursor) {
        this.pixel = pixel;
        this.cursor = cursor;
        shapes = new ShapeDrawer(batch, new TextureRegion(pixel));
        voidShader = shader("void", """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec2 v_uv;
            varying vec2 v_world;
            uniform sampler2D u_texture;
            uniform float u_time, u_error, u_warning;
            float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
            void main() {
                vec2 uv = v_world / vec2(1920.0, 1080.0);
                vec2 p = uv - vec2(0.5, 0.54);
                float edge = smoothstep(0.08, 0.83, length(p * vec2(0.90, 1.20)));
                float mist = sin(p.x * 3.3 + u_time * 0.025 + sin(p.y * 3.0));
                mist += sin(p.y * 4.1 - u_time * 0.018 + p.x * 1.4) * 0.45;
                vec3 color = mix(vec3(0.970, 0.964, 0.956), vec3(0.77, 0.79, 0.84), edge);
                color += vec3(0.010, 0.011, 0.017) * mist;
                // Khi thế giới lỗi, các lát nền hụt sáng; không tạo thêm cảnh vật hay đường biên.
                float tick = floor(u_time * 28.0);
                float row = floor(uv.y * 36.0);
                float tear = step(0.88, hash(vec2(row, tick))) * u_error;
                float sweep = (1.0 - smoothstep(0.008, 0.045,
                    abs(uv.y - fract(u_time * 0.31)))) * u_error;
                color *= 1.0 - tear * 0.22 - sweep * 0.12;
                // Sau cảnh báo, tâm hồi sáng để nói chuyện nhưng viền đỏ và nhiễu vẫn tồn tại.
                float alarm = smoothstep(0.56, 1.0, u_warning);
                color = mix(color, color * vec3(0.30, 0.18, 0.24), alarm * 0.90);
                float rim = smoothstep(0.25, 0.58, max(abs(p.x) * 1.20, abs(p.y) * 1.85));
                color = mix(color, vec3(0.38, 0.012, 0.035), rim * min(1.0, u_warning * 1.4));
                float grain = hash(floor(v_world / 2.0) + tick) - 0.5;
                color += grain * (0.003 + u_error * 0.10);
                color *= 1.0 - (0.5 + 0.5 * sin(v_world.y * 1.57)) * u_error * 0.06;
                gl_FragColor = vec4(color, 1.0) * texture2D(u_texture, v_uv);
            }
            """);
        try {
            echoShader = shader("echo", """
                #ifdef GL_ES
                precision mediump float;
                #endif
                varying vec2 v_uv;
                varying vec4 v_color;
                uniform sampler2D u_texture;
                void main() {
                    float alpha = texture2D(u_texture, v_uv).a;
                    gl_FragColor = vec4(v_color.rgb, v_color.a * alpha);
                }
                """);
        } catch (RuntimeException failure) {
            voidShader.dispose();
            throw failure;
        }
        glow = createGlow();
    }

    // Nền và bụi dùng tọa độ thế giới, dư mép để camera rung không lộ viền đen.
    void drawVoid(SpriteBatch batch, float time, float error, float warning) {
        ShaderProgram previous = batch.getShader();
        float color = batch.getPackedColor();
        batch.setShader(voidShader);
        voidShader.setUniformf("u_time", time);
        voidShader.setUniformf("u_error", error);
        voidShader.setUniformf("u_warning", warning);
        batch.setColor(Color.WHITE);
        batch.draw(pixel, -80f, -80f, GameConfig.WORLD_WIDTH + 160f, GameConfig.WORLD_HEIGHT + 160f);
        batch.setShader(previous);
        shapes.update();
        for (int i = 0; i < 22; i++) {
            float x = 50f + (i * 719f % 1820f) + MathUtils.sin(time * 0.10f + i) * 12f;
            float y = 50f + (i * 433f % 980f) + MathUtils.cos(time * 0.08f + i * 1.7f) * 10f;
            shapes.setColor(0.53f, 0.58f, 0.68f, 0.14f * (1f - warning * 0.5f));
            shapes.filledCircle(x, y, i % 5 == 0 ? 2f : 1.1f);
        }
        batch.setPackedColor(color);
    }

    void drawPoynting(SpriteBatch batch, PoyntingCursor poynting) {
        drawPoynting(batch, poynting, 0f, 0f);
    }

    /** Vài khung bị xé lệch theo dải ngay trên nhân vật, cùng nhịp giữ/giật của vị trí. */
    void drawPoynting(SpriteBatch batch, PoyntingCursor poynting, float time, float error) {
        float color = batch.getPackedColor();
        batch.setColor(0.68f, 0.64f, 0.88f, 0.11f);
        float size = poynting.getWidth() * 2.7f;
        batch.draw(glow, poynting.getX() - size * 0.5f, poynting.getY() - size * 0.5f, size, size);
        int tick = (int)(time * 12f);
        boolean torn = error > 0f && (tick % 9 < 2 || tick % 13 == 4);
        if (torn) {
            float width = poynting.getWidth(), height = poynting.getHeight();
            for (int i = 0; i < 8; i++) {
                float shift = i % 3 == tick % 3 ? MathUtils.sin(tick * 7.3f + i) * 18f * error : 0f;
                batch.setColor(1f, 1f, 1f, i % 4 == tick % 4 ? 0.65f : 1f);
                batch.draw(cursor, poynting.getX() - width * 0.5f + shift,
                    poynting.getY() - height * 0.5f + i * height / 8f, width, height / 8f,
                    0f, 1f - (i + 1f) / 8f, 1f, 1f - i / 8f);
            }
        } else poynting.render(batch, 0.08f);
        batch.setPackedColor(color);
    }

    /** Đuôi chuyển động là vệt mềm, không nhân thêm các hình mũi tên. */
    void drawTrail(SpriteBatch batch, float x, float y, float size, float alpha) {
        float color = batch.getPackedColor();
        batch.setColor(0.45f, 0.48f, 0.60f, alpha);
        batch.draw(glow, x - size * 0.5f, y - size * 0.5f, size, size);
        batch.setPackedColor(color);
    }

    /** Bóng lưu ảnh giữ đúng hình và vị trí cũ; sắc xám tím để phân biệt với con trỏ thật. */
    void drawEcho(SpriteBatch batch, float x, float y, float width, float height, float alpha) {
        if (alpha <= 0f) return;
        float color = batch.getPackedColor();
        ShaderProgram previous = batch.getShader();
        batch.setShader(echoShader);
        batch.setColor(0.40f, 0.44f, 0.57f, alpha);
        batch.draw(cursor, x - width * 0.5f, y - height * 0.5f, width, height);
        batch.setShader(previous);
        batch.setPackedColor(color);
    }

    private static ShaderProgram shader(String name, String fragment) {
        ShaderProgram shader = new ShaderProgram(VERTEX, fragment);
        if (shader.isCompiled()) return shader;
        String log = shader.getLog();
        shader.dispose();
        throw new IllegalStateException("Epilogue " + name + " shader: " + log);
    }

    private static Texture createGlow() {
        Pixmap map = new Pixmap(96, 96, Pixmap.Format.RGBA8888);
        for (int y = 0; y < 96; y++) for (int x = 0; x < 96; x++) {
            float dx = (x + 0.5f) / 48f - 1f, dy = (y + 0.5f) / 48f - 1f;
            float d = dx * dx + dy * dy;
            map.setColor(1f, 1f, 1f, (float)Math.exp(-d * 5f) * MathUtils.clamp((1f - d) * 4f, 0f, 1f));
            map.drawPixel(x, y);
        }
        Texture result = new Texture(map);
        result.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        map.dispose();
        return result;
    }

    @Override public void dispose() {
        voidShader.dispose();
        echoShader.dispose();
        glow.dispose();
    }
}
