package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.Viewport;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Điều khiển đoạn kết theo nhạc: vào hố khi đủ điều kiện hoặc làm hố tan biến. */
final class STEnding {
    // Lịch đoạn kết và trạng thái đã chốt.
    // Mốc tính bằng giây nhạc; lưu vị trí xuất phát, kết quả thắng/thua và boss còn sống ở đầu đoạn kết.

    static final float START_TIME = 174.25f;
    static final float BOSS_FADE_DURATION = 1.2f;
    static final float ARRIVAL_TIME = 175.67f;
    static final float SHRINK_END_TIME = 178.25f;
    static final float WHITE_TIME = 178.9f;
    static final float DISSOLVE_END_TIME = 178.65f;
    static final float TRACK_DURATION = 180.096f;

    private final Vector2 departure = new Vector2();
    private boolean started, successful, bossRemaining;
    private float musicSeconds;
    private ShaderProgram lightShader;

    // Vòng đời đoạn kết.
    // Xóa kết quả, vị trí xuất phát và đồng hồ khi chơi lại; chỉ hủy shader khi screen dispose.

    void reset() {
        departure.setZero();
        started = successful = bossRemaining = false;
        musicSeconds = 0f;
    }

    void dispose() {
        if (lightShader != null) lightShader.dispose();
        lightShader = null;
    }

    // Chốt kết quả và điều khiển đường bay.
    // Kiểm tra điểm, boss, HP ở đầu đoạn kết; nếu thắng thì đưa tàu nguyên kích thước đến tâm hố.

    boolean begin(float seconds, int score, boolean bossDefeated, STPlayerShip player) {
        if (started || seconds < START_TIME) return false;
        started = true;
        bossRemaining = !bossDefeated;
        successful = score >= STWhiteHole.SCORE_TARGET && bossDefeated && player.getHealth() > 0;
        departure.set(player.pos);
        update(seconds, player);
        return true;
    }

    void update(float seconds, STPlayerShip player) {
        if (!started) return;
        musicSeconds = Math.max(START_TIME, seconds);
        if (successful) {
            float travel = smooth((musicSeconds - START_TIME) / (ARRIVAL_TIME - START_TIME));
            player.pos.set(MathUtils.lerp(departure.x, STWhiteHole.X, travel),
                MathUtils.lerp(departure.y, STWhiteHole.Y, travel));
        }
    }

    // Trạng thái và tiến độ các hiệu ứng.
    // Tính alpha của boss, tiến độ tan hố khi thua và ánh sáng khi thắng từ cùng một đồng hồ nhạc.

    boolean isStarted() {
        return started;
    }

    boolean isSuccessful() {
        return started && successful;
    }

    boolean isFinished() {
        return started && musicSeconds >= TRACK_DURATION;
    }

    float combatOpacity() {
        float fadeDuration = bossRemaining ? BOSS_FADE_DURATION : 0.55f;
        return started ? 1f - smooth((musicSeconds - START_TIME) / fadeDuration) : 1f;
    }

    float dissolveProgress() {
        // Let the surviving boss fade away before the portal starts to dissolve.
        float start = START_TIME + (bossRemaining ? BOSS_FADE_DURATION : 0f);
        return started && !successful
            ? smooth((musicSeconds - start) / (DISSOLVE_END_TIME - start)) : 0f;
    }

    float lightProgress() {
        return isSuccessful()
            ? MathUtils.clamp((musicSeconds - ARRIVAL_TIME) / (WHITE_TIME - ARRIVAL_TIME), 0f, 1f) : 0f;
    }

    // Vẽ tàu và ánh sáng của đoạn thắng.
    // Đến tâm trước, rồi thu nhỏ chậm; ánh sáng vàng nhạt lan từ tâm và kết thúc bằng toàn màn trắng.

    void drawPlayer(SpriteBatch batch, TextureRegion region, STPlayerShip player) {
        float intake = successful
            ? MathUtils.clamp((musicSeconds - ARRIVAL_TIME) / (SHRINK_END_TIME - ARRIVAL_TIME), 0f, 1f) : 0f;
        float opacity = 1f - smooth((intake - 0.7f) / 0.3f);
        if (opacity <= 0f) return;
        float scale = 1f - smooth(intake) * 0.94f;
        float width = player.width * scale, height = player.height * scale;
        float previousColor = batch.getPackedColor();
        batch.setColor(1f, 1f, 1f, opacity);
        batch.draw(region, player.pos.x - width / 2f, player.pos.y - height / 2f, width, height);
        batch.setPackedColor(previousColor);
    }

    void drawLight(SpriteBatch batch, ShapeDrawer shapes, Viewport world, Viewport screen) {
        float progress = lightProgress();
        if (progress <= 0f) return;
        ensureLightShader();
        float originX = (world.getScreenX() + STWhiteHole.X / world.getWorldWidth() * world.getScreenWidth())
            / Gdx.graphics.getWidth();
        float originY = (world.getScreenY() + STWhiteHole.Y / world.getWorldHeight() * world.getScreenHeight())
            / Gdx.graphics.getHeight();
        ShaderProgram previousShader = batch.getShader();
        float previousColor = batch.getPackedColor();
        screen.apply();
        batch.setProjectionMatrix(screen.getCamera().combined);
        batch.setShader(lightShader);
        batch.begin();
        lightShader.setUniformf("u_resolution", Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        lightShader.setUniformf("u_origin", originX, originY);
        lightShader.setUniformf("u_progress", progress);
        shapes.update();
        shapes.setColor(1f, 1f, 1f, 1f);
        shapes.filledRectangle(0f, 0f, screen.getWorldWidth(), screen.getWorldHeight());
        batch.end();
        batch.setShader(previousShader);
        batch.setPackedColor(previousColor);
    }

    // Shader lan sáng từ tâm hố.
    // Khởi tạo khi cần vẽ lần đầu, kiểm tra lỗi biên dịch và tính quầng sáng theo vị trí trong cửa sổ.

    private void ensureLightShader() {
        if (lightShader != null) return;
        lightShader = new ShaderProgram("""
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
            """, """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec4 v_color;
            varying vec2 v_texCoords;
            uniform sampler2D u_texture;
            uniform vec2 u_resolution;
            uniform vec2 u_origin;
            uniform float u_progress;
            void main() {
                vec2 offset = gl_FragCoord.xy / u_resolution - u_origin;
                offset.x *= u_resolution.x / u_resolution.y;
                // A slightly longer lower falloff carries the light down from the portal.
                offset.y *= offset.y < 0.0 ? 0.82 : 1.0;
                float eased = u_progress * u_progress * (3.0 - 2.0 * u_progress);
                float reach = 0.06 + 2.10 * pow(eased, 1.6);
                float bloom = 1.0 - smoothstep(0.0, reach, length(offset));
                // Keep the ship visible while it shrinks into the growing light.
                bloom *= smoothstep(0.0, 0.82, u_progress);
                float completion = smoothstep(0.82, 1.0, u_progress);
                float opacity = mix(bloom, 1.0, completion);
                vec3 lightColor = mix(vec3(1.0, 0.94, 0.80), vec3(1.0), smoothstep(0.45, 1.0, u_progress));
                float textureAlpha = texture2D(u_texture, v_texCoords).a;
                gl_FragColor = vec4(lightColor, opacity * textureAlpha * v_color.a);
            }
            """);
        if (!lightShader.isCompiled()) {
            String log = lightShader.getLog();
            lightShader.dispose();
            lightShader = null;
            throw new IllegalStateException("Ending light shader failed: " + log);
        }
    }

    // Nội suy chuyển tiếp.
    // Đường cong 0–1 dùng chung cho di chuyển, thu nhỏ và các hiệu ứng tăng giảm độ mờ.

    private static float smooth(float value) {
        float t = MathUtils.clamp(value, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
