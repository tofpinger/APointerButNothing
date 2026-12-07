package com.tofpinger.apbn.intro;

import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import java.util.Random;

/** Nền phòng và bụi dùng chung ở Chương I/V. Chỉ dựng hình, không đọc input, phát nhạc hay chạy thoại.
 * Screen nạp asset; lớp này chỉ sở hữu shader, các texture được mượn từ catalog. */
public final class LabBackdrop implements Disposable {
    /** Nền ngoài vùng hoa tối hơn khi camera vào cận. */
    public static final float CLOSEUP_BACKGROUND_BRIGHTNESS = 0.70f;
    /** Bán kính tính theo canvas hoa, nhân với scale của nhóm khi đưa vào world space. */
    public static final float CLOSEUP_LIGHT_INNER_RADIUS = 300f;
    public static final float CLOSEUP_LIGHT_OUTER_RADIUS = 540f;
    public static final float CLOSEUP_LIGHT_CENTER_OFFSET_Y = -75f;

    private final IntroVisuals visuals;
    private final Sprite[] roomSprites;
    private final Sprite flowerCloseupSprite;
    private final float[] particleX = new float[GameConfig.ROOM_PARTICLE_COUNT];
    private final float[] particleY = new float[GameConfig.ROOM_PARTICLE_COUNT];
    private final float[] particleRadius = new float[GameConfig.ROOM_PARTICLE_COUNT];
    private final float[] particleSpeeds = new float[GameConfig.ROOM_PARTICLE_COUNT];
    private final float[] particlePhases = new float[GameConfig.ROOM_PARTICLE_COUNT];
    private final ShaderProgram focusShader;

    public LabBackdrop(AssetCatalog assets, IntroVisuals visuals) {
        this.visuals = visuals;
        roomSprites = new Sprite[GameConfig.ROOM_OVERVIEW_DAMAGE_IMAGES.size() + 1];
        roomSprites[0] = new Sprite(assets.getTexture(GameConfig.ROOM_OVERVIEW_IMAGE));
        fitIntoRoomFrame(roomSprites[0]);
        for (int i = 0; i < GameConfig.ROOM_OVERVIEW_DAMAGE_IMAGES.size(); i++) {
            roomSprites[i + 1] = new Sprite(assets.getTexture(GameConfig.ROOM_OVERVIEW_DAMAGE_IMAGES.get(i)));
            fitIntoRoomFrame(roomSprites[i + 1]);
        }
        if (GameConfig.USE_FLOWER_CLOSEUP_IMAGE) {
            flowerCloseupSprite = new Sprite(assets.getFlowerCloseupTexture());
            fitIntoRoomFrame(flowerCloseupSprite);
        } else {
            flowerCloseupSprite = null;
        }
        createRoomParticles();
        focusShader = createFocusShader();
    }

    /** Khởi tạo vị trí hạt trực tiếp; RNG riêng không tác động tới ngẫu nhiên của gameplay. */
    private void createRoomParticles() {
        Random random = new Random(0x504F594EL);
        Sprite room = roomSprites[0];
        for (int i = 0; i < particleX.length; i++) {
            particleRadius[i] = MathUtils.lerp(GameConfig.ROOM_PARTICLE_MIN_RADIUS,
                    GameConfig.ROOM_PARTICLE_MAX_RADIUS, random.nextFloat());
            particleX[i] = room.getX() + random.nextFloat() * room.getWidth();
            particleY[i] = room.getY() + random.nextFloat() * room.getHeight();
            particleSpeeds[i] = MathUtils.lerp(GameConfig.ROOM_PARTICLE_MIN_SPEED,
                    GameConfig.ROOM_PARTICLE_MAX_SPEED, random.nextFloat());
            particlePhases[i] = random.nextFloat() * MathUtils.PI2;
        }
    }

    public void update(float delta) {
        Sprite room = roomSprites[0];
        float right = room.getX() + room.getWidth();
        float top = room.getY() + room.getHeight();
        for (int i = 0; i < particleX.length; i++) {
            particlePhases[i] = (particlePhases[i] + delta * (0.8f + particleSpeeds[i] * 0.04f))
                    % MathUtils.PI2;
            particleX[i] += MathUtils.sin(particlePhases[i]) * GameConfig.ROOM_PARTICLE_SWAY_SPEED * delta;
            particleY[i] += particleSpeeds[i] * delta;
            if (particleY[i] > top) particleY[i] = room.getY();
            if (particleX[i] > right) particleX[i] = room.getX();
            else if (particleX[i] < room.getX()) particleX[i] = right;
        }
    }

    /** Bụi chỉ có một màu xám ngà; độ mờ và kích thước thay đổi nhẹ theo từng hạt. */
    public void drawParticles(SpriteBatch batch, float reveal) {
        Sprite room = roomSprites[0];
        for (int i = 0; i < particleX.length; i++) {
            float edgeDistance = Math.min(Math.min(particleX[i] - room.getX(), particleY[i] - room.getY()),
                Math.min(room.getX() + room.getWidth() - particleX[i], room.getY() + room.getHeight() - particleY[i]));
            float edgeAlpha = MathUtils.clamp(edgeDistance / GameConfig.ROOM_PARTICLE_EDGE_FADE, 0f, 1f) * reveal;
            float pulse = 0.5f + 0.5f * MathUtils.sin(particlePhases[i]);
            float radius = particleRadius[i];
            float alpha = MathUtils.lerp(GameConfig.ROOM_PARTICLE_MIN_ALPHA,
                GameConfig.ROOM_PARTICLE_MAX_ALPHA, pulse) * edgeAlpha;
            visuals.drawSoftLight(batch, particleX[i], particleY[i], radius * 5f, radius * 5f,
                0.78f, 0.75f, 0.68f, alpha);
        }
    }

    /** Căn phòng nguyên vẹn có đúng ánh sáng, vùng cửa sổ và nền hoa như cảnh mở đầu. */
    public void drawRestored(SpriteBatch batch, float reveal) {
        draw(batch, 0, reveal, 0f,
            BloomLayout.centerX(GameConfig.FLOWER_COMPOSITION_CENTER_X),
            BloomLayout.centerY(GameConfig.FLOWER_COMPOSITION_CENTER_Y)
                + CLOSEUP_LIGHT_CENTER_OFFSET_Y * GameConfig.OVERVIEW_FLOWER_SCALE,
            GameConfig.OVERVIEW_FLOWER_SCALE, 0f);
    }

    public void draw(SpriteBatch batch, int damageStage, float reveal, float closeupAlpha,
                     float focusX, float focusY, float focusScale, float closeupFocus) {
        ShaderProgram previousShader = batch.getShader();
        try {
            batch.setShader(focusShader);
            focusShader.setUniformf("u_focusCenter", focusX, focusY);
            focusShader.setUniformf("u_focusRadii", CLOSEUP_LIGHT_INNER_RADIUS * focusScale,
                    CLOSEUP_LIGHT_OUTER_RADIUS * focusScale);
            focusShader.setUniformf("u_dimAmount", MathUtils.lerp(0.14f,
                1f - CLOSEUP_BACKGROUND_BRIGHTNESS, closeupFocus));
            focusShader.setUniformf("u_brightness", GameConfig.ROOM_BACKGROUND_BRIGHTNESS);
            focusShader.setUniformf("u_windowCenter", GameConfig.WINDOW_CENTER_X, GameConfig.WINDOW_CENTER_Y);
            focusShader.setUniformf("u_windowSize", GameConfig.WINDOW_WIDTH, GameConfig.WINDOW_HEIGHT);
            focusShader.setUniformf("u_roomHeight", GameConfig.WORLD_HEIGHT);
            Sprite roomSprite = roomSprites[damageStage];
            roomSprite.setColor(1f, 1f, 1f, reveal);
            roomSprite.draw(batch);
            if (flowerCloseupSprite != null && closeupAlpha > 0f) {
                flowerCloseupSprite.setColor(1f, 1f, 1f, reveal * closeupAlpha);
                flowerCloseupSprite.draw(batch);
            }
        } finally {
            // Không để shader nền tác động lên hoa, Poynting hoặc chữ vẽ sau đó.
            batch.setShader(previousShader);
        }
    }

    private static void fitIntoRoomFrame(Sprite sprite) {
        float sourceWidth = sprite.getTexture().getWidth();
        float sourceHeight = sprite.getTexture().getHeight();
        float w = GameConfig.fitWidth(sourceWidth, sourceHeight, GameConfig.ROOM_WIDTH, GameConfig.ROOM_HEIGHT);
        float h = GameConfig.fitHeight(sourceWidth, sourceHeight, GameConfig.ROOM_WIDTH, GameConfig.ROOM_HEIGHT);
        sprite.setBounds(GameConfig.ROOM_X + (GameConfig.ROOM_WIDTH - w) * 0.5f,
                GameConfig.ROOM_Y + (GameConfig.ROOM_HEIGHT - h) * 0.5f, w, h);
    }


    private static ShaderProgram createFocusShader() {
        String vertex =
                "attribute vec4 a_position;\n"
                + "attribute vec4 a_color;\n"
                + "attribute vec2 a_texCoord0;\n"
                + "uniform mat4 u_projTrans;\n"
                + "varying vec4 v_color;\n"
                + "varying vec2 v_texCoords;\n"
                + "varying vec2 v_worldPosition;\n"
                + "void main() {\n"
                + "    v_color = a_color;\n"
                + "    v_color.a *= 255.0 / 254.0;\n"
                + "    v_texCoords = a_texCoord0;\n"
                + "    v_worldPosition = a_position.xy;\n"
                + "    gl_Position = u_projTrans * a_position;\n"
                + "}\n";
        String fragment =
                "#ifdef GL_ES\nprecision mediump float;\n#endif\n"
                + "varying vec4 v_color;\n"
                + "varying vec2 v_texCoords;\n"
                + "varying vec2 v_worldPosition;\n"
                + "uniform sampler2D u_texture;\n"
                + "uniform vec2 u_focusCenter;\n"
                + "uniform vec2 u_focusRadii;\n"
                + "uniform float u_dimAmount;\n"
                + "uniform float u_brightness;\n"
                + "uniform vec2 u_windowCenter;\n"
                + "uniform vec2 u_windowSize;\n"
                + "uniform float u_roomHeight;\n"
                + "void main() {\n"
                + "    vec4 color = texture2D(u_texture, v_texCoords) * v_color;\n"
                + "    float distanceToFlower = length(v_worldPosition - u_focusCenter);\n"
                + "    float outside = smoothstep(u_focusRadii.x, u_focusRadii.y, distanceToFlower);\n"
                + "    float dimmed = u_brightness * (1.0 - u_dimAmount * outside);\n"
                + "    float highlights = smoothstep(0.18, 0.78, max(color.r, max(color.g, color.b)));\n"
                + "    vec2 windowDelta = (v_worldPosition - u_windowCenter) / u_windowSize;\n"
                + "    float windowLight = exp(-dot(windowDelta, windowDelta) * 2.0);\n"
                + "    float preserveLight = max(highlights * 0.85, windowLight * 0.95);\n"
                + "    color.rgb *= mix(dimmed, 1.0, preserveLight);\n"
                + "    float garden = 1.0 - smoothstep(u_roomHeight * 0.65, u_roomHeight * 0.88, v_worldPosition.y);\n"
                + "    color.rgb *= 1.0 - 0.20 * garden * outside * (1.0 - windowLight);\n"
                + "    gl_FragColor = color;\n"
                + "}\n";
        ShaderProgram shader = new ShaderProgram(vertex, fragment);
        if (!shader.isCompiled()) {
            String log = shader.getLog();
            shader.dispose();
            throw new IllegalStateException("LabBackdrop: không tạo được hiệu ứng tối quanh hoa: " + log);
        }
        return shader;
    }

    @Override public void dispose() { focusShader.dispose(); }
}
