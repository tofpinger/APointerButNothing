package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;

/** Giữ một bản sao hình tàu để vẽ hiệu ứng chết độc lập với tàu đã trả về pool. */
final class STDeathEffect {
    // Hình tàu và tiến độ tan.
    // Sprite giữ hình dáng lúc chết; tỷ lệ, thời lượng và tuổi hiệu ứng độc lập với đối tượng gốc.

    private static final float FADE_START = 0.15f;
    private final Sprite silhouette;
    private final float scaleX, scaleY, duration;
    private float age;

    // Khởi tạo bản sao và theo dõi thời lượng.
    // Chụp texture, vị trí, tỷ lệ, góc xoay của tàu; tuổi hiệu ứng chạy riêng sau khi tàu đã chết.

    STDeathEffect(TextureRegion region, float x, float y, float width, float height,
        float scaleX, float scaleY, float rotation, float duration) {
        silhouette = new Sprite(region);
        silhouette.setSize(width, height);
        silhouette.setOriginCenter();
        silhouette.setPosition(x - width / 2f, y - height / 2f);
        silhouette.setRotation(rotation);
        this.scaleX = scaleX;
        this.scaleY = scaleY;
        this.duration = duration;
    }

    void update(float delta) {
        age = Math.min(duration, age + Math.max(0f, delta));
    }

    boolean isFinished() {
        return age >= duration;
    }

    // Vẽ tàu trắng mờ dần.
    // Giữ nguyên hình tàu, thêm một bản quầng sáng rất nhẹ và giảm alpha theo tiến độ hiệu ứng.

    void draw(SpriteBatch batch) {
        if (isFinished()) return;
        float progress = age / duration;
        float fade = 1f - MathUtils.clamp((progress - FADE_START) / (1f - FADE_START), 0f, 1f);
        float opacity = fade * fade;

        // A faint, slightly expanding copy softens the edge of the white flash.
        float glowScale = 1.04f + progress * 0.06f;
        silhouette.setScale(scaleX * glowScale, scaleY * glowScale);
        silhouette.setColor(0.88f, 0.95f, 1f, opacity * 0.1f);
        silhouette.draw(batch);
        silhouette.setScale(scaleX, scaleY);
        silhouette.setColor(1f, 1f, 1f, opacity);
        silhouette.draw(batch);
    }

    // Shader chuyển hình tàu thành bóng trắng.
    // Giữ alpha gốc của texture, lấy màu từ batch và báo lỗi nếu shader biên dịch thất bại.

    static ShaderProgram createShader() {
        ShaderProgram shader = new ShaderProgram("""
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
            void main() {
                float alpha = texture2D(u_texture, v_texCoords).a;
                gl_FragColor = vec4(v_color.rgb, v_color.a * alpha);
            }
            """);
        if (!shader.isCompiled()) {
            String log = shader.getLog();
            shader.dispose();
            throw new IllegalStateException("Touhou silhouette shader: " + log);
        }
        return shader;
    }
}
