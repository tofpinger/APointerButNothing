package com.tofpinger.apbn.intro;

import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;

import java.util.Random;

/**
 * Cảnh mở đầu: ảnh toàn cảnh phòng thí nghiệm; trạng thái kính là một phần của từng ảnh nền.
 *
 * Bắt đầu ở ROOM_OVERVIEW: toàn cảnh và lời dẫn hiện ngay, tiếng quạt phát qua AudioController do
 * start() bật. Lời dẫn tự kết thúc sau NARRATION_DURATION_SECONDS và khi đã hiện đủ chữ;
 * bấm lần đầu hiện hết chữ, bấm tiếp để chuyển thoại.
 *
 * Ảnh nền fit trọn vào khung phòng GameConfig.ROOM_* (1920 x 1080, giữ tỷ lệ, không crop để luôn thấy
 * trọn phòng và cửa sổ). Khi kính bị trúng, đổi toàn bộ ảnh nền sang ảnh phòng ghép sẵn kế tiếp.
 * Cảnh, hoa và nhân vật lấy từ ảnh bên ngoài. Bụi xám ngà dùng texture mềm của IntroVisuals.
 *
 * Điều phối của màn hình mỗi khung hình: audio.update(delta), flow.update(delta), labScene.update(delta);
 * rồi xóa đen, batch.begin(), renderBackground(...), các lớp ảnh khác, renderNarration(...), batch.end().
 * Texture thuộc về AssetCatalog/IntroVisuals; dispose() giải phóng shader nền của cảnh.
 */
public final class LabScene implements Disposable {

    /** Thời gian toàn cảnh hiện dần từ màn hình đen trong các luồng cũ (giây). */
    public static final float REVEAL_FADE_SECONDS = 4f;
    /** Thời gian hiển thị lời dẫn mở đầu (giây). */
    public static final float NARRATION_DURATION_SECONDS = 6f;
    /** Nền ngoài vùng hoa tối hơn khi camera vào cận. */
    public static final float CLOSEUP_BACKGROUND_BRIGHTNESS = 0.70f;
    /** Bán kính tính theo canvas hoa, nhân với scale của nhóm khi đưa vào world space. */
    public static final float CLOSEUP_LIGHT_INNER_RADIUS = 300f;
    public static final float CLOSEUP_LIGHT_OUTER_RADIUS = 540f;
    public static final float CLOSEUP_LIGHT_CENTER_OFFSET_Y = -75f;

    private final DialogueRenderer dialogue;
    private final AudioController audio;
    private final GameFlowController flow;
    private final IntroVisuals visuals;
    private final Sprite[] roomSprites;
    private final Sprite flowerCloseupSprite;
    private final float[] particleX = new float[GameConfig.ROOM_PARTICLE_COUNT];
    private final float[] particleY = new float[GameConfig.ROOM_PARTICLE_COUNT];
    private final float[] particleRadius = new float[GameConfig.ROOM_PARTICLE_COUNT];
    private final float[] particleSpeeds = new float[GameConfig.ROOM_PARTICLE_COUNT];
    private final float[] particlePhases = new float[GameConfig.ROOM_PARTICLE_COUNT];
    private final ShaderProgram focusShader;
    private int windowDamageStage;
    private float closeupFocus;
    private float focusX, focusY;
    private float focusScale = GameConfig.OVERVIEW_FLOWER_SCALE;

    private boolean started;
    private boolean disposed;
    private float narrationTime;
    private boolean narrationFinished;

    public LabScene(AssetCatalog assets, DialogueRenderer dialogue,
                    AudioController audio, GameFlowController flow, IntroVisuals visuals) {
        if (assets == null || dialogue == null || audio == null || flow == null || visuals == null) {
            throw new IllegalArgumentException("LabScene: các tham số không được null.");
        }
        this.dialogue = dialogue;
        this.audio = audio;
        this.flow = flow;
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

    private void updateRoomParticles(float delta) {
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
    public void renderRoomParticles(SpriteBatch batch) {
        requireActive();
        if (!started || !isRoomVisible(flow)) return;

        Sprite room = roomSprites[0];
        float reveal = revealAlpha(flow);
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

    /** Toàn cảnh đã được phép hiện ở trạng thái flow hiện tại chưa. */
    public static boolean isRoomVisible(GameFlowController flow) {
        return GameConfig.ROOM_VISIBLE_FROM_START
                || flow.getState() != GameFlowController.State.INTRO_BLACK;
    }

    /**
     * Độ hiện (0..1) của toàn cảnh theo flow. Luôn 1 nếu ROOM_VISIBLE_FROM_START; ngược lại 0 ở
     * INTRO_BLACK, tăng mượt trong LAB_REVEAL, 1 sau đó.
     */
    public static float revealAlpha(GameFlowController flow) {
        if (GameConfig.ROOM_VISIBLE_FROM_START) {
            return 1f;
        }
        GameFlowController.State state = flow.getState();
        if (state == GameFlowController.State.INTRO_BLACK) {
            return 0f;
        }
        if (state == GameFlowController.State.LAB_REVEAL) {
            float t = MathUtils.clamp(flow.getStateTime() / REVEAL_FADE_SECONDS, 0f, 1f);
            return t * t * (3f - 2f * t);
        }
        return 1f;
    }

    private float flowerCloseupAlpha() {
        if (flowerCloseupSprite == null) {
            return 0f;
        }
        GameFlowController.State state = flow.getState();
        if (state == GameFlowController.State.FLOWER_CLOSEUP) {
            float t = MathUtils.clamp(flow.getStateTime() / GameConfig.FLOWER_CLOSEUP_DURATION_SECONDS, 0f, 1f);
            return t * t * (3f - 2f * t);
        }
        if (state == GameFlowController.State.SEARCH
                || state == GameFlowController.State.PETAL_RESCUE
                || state == GameFlowController.State.POYNTING_REVEAL
                || state == GameFlowController.State.SWAP_DENIED) {
            return 1f;
        }
        if (state == GameFlowController.State.ROOM_RETURN) {
            float t = MathUtils.clamp(flow.getStateTime() / GameConfig.ROOM_RETURN_DURATION_SECONDS,
                    0f, 1f);
            float eased = t * t * (3f - 2f * t);
            return 1f - eased;
        }
        return 0f;
    }

    /**
     * Đặt sprite nền vào khung phòng GameConfig.ROOM_* bằng cách fit TRỌN ảnh (giữ nguyên tỷ lệ,
     * căn giữa, không crop). Kích thước lấy từ khung layout; ảnh chỉ cung cấp tỷ lệ.
     */
    private static void fitIntoRoomFrame(Sprite sprite) {
        float sourceWidth = sprite.getTexture().getWidth();
        float sourceHeight = sprite.getTexture().getHeight();
        float w = GameConfig.fitWidth(sourceWidth, sourceHeight, GameConfig.ROOM_WIDTH, GameConfig.ROOM_HEIGHT);
        float h = GameConfig.fitHeight(sourceWidth, sourceHeight, GameConfig.ROOM_WIDTH, GameConfig.ROOM_HEIGHT);
        sprite.setBounds(GameConfig.ROOM_X + (GameConfig.ROOM_WIDTH - w) * 0.5f,
                GameConfig.ROOM_Y + (GameConfig.ROOM_HEIGHT - h) * 0.5f, w, h);
    }

    /** Bắt đầu cảnh toàn phòng và bật tiếng quạt. */
    public void start() {
        requireActive();
        if (started) {
            throw new IllegalStateException("LabScene: start() đã được gọi.");
        }
        if (flow.getState() != GameFlowController.State.ROOM_OVERVIEW
                && flow.getState() != GameFlowController.State.INTRO_BLACK) {
            throw new IllegalStateException("LabScene: start() chỉ hợp lệ ở ROOM_OVERVIEW, hiện là "
                    + flow.getState() + ".");
        }
        started = true;
        audio.startFan();
    }

    /** Gọi sau flow.update(delta) trong cùng khung hình. */
    public void update(float delta) {
        requireActive();
        if (!started || delta <= 0f) {
            return;
        }
        if (isRoomVisible(flow)) {
            updateRoomParticles(delta);
        }
        if (isRoomVisible(flow) && !narrationFinished) {
            narrationTime += delta;
            narrationFinished = narrationTime >= NARRATION_DURATION_SECONDS
                    && dialogue.canAutoAdvance(DialogueRenderer.NARRATOR_INTRO);
        }
    }

    /** True khi lời dẫn đã kết thúc tự động hoặc do người chơi chuyển câu. */
    public boolean isNarrationFinished() {
        return started && narrationFinished;
    }

    /** Bấm hiện hết chữ trước, bấm tiếp mới kết thúc; không dùng lại cú bấm cho thao tác với hoa. */
    public boolean advanceNarration() {
        requireActive();
        if (!started || !isRoomVisible(flow) || isNarrationFinished()) {
            return false;
        }
        if (dialogue.revealAll(DialogueRenderer.NARRATOR_INTRO)) {
            return true;
        }
        narrationTime = NARRATION_DURATION_SECONDS;
        narrationFinished = true;
        return true;
    }

    /** Chọn nền nguyên vẹn hoặc nền ghép tương ứng với số lần kính bị trúng (0..3). */
    public void setWindowDamageStage(int hitCount) {
        requireActive();
        windowDamageStage = MathUtils.clamp(hitCount, 0, GameConfig.WINDOW_REQUIRED_HITS);
    }

    /** Vùng sáng bám theo cụm hoa trong world space, không bám theo tâm màn hình. */
    public void setCloseupFocus(float progress, float flowerX, float flowerY, float flowerScale) {
        requireActive();
        closeupFocus = MathUtils.clamp(progress, 0f, 1f);
        focusX = flowerX;
        focusY = flowerY + CLOSEUP_LIGHT_CENTER_OFFSET_Y * flowerScale;
        focusScale = flowerScale;
    }

    /** Vẽ nền rồi lời dẫn (tiện dụng khi không cần xen lớp khác vào giữa). */
    public void render(SpriteBatch batch, Viewport viewport) {
        renderBackground(batch, viewport);
        renderNarration(batch, viewport);
    }

    /**
     * Vẽ riêng ảnh toàn cảnh (không có chữ). Gọi giữa batch.begin() và batch.end(), sau khi canvas
     * đã xóa đen. Đặt projection của batch theo camera của viewport.
     */
    public void renderBackground(SpriteBatch batch, Viewport viewport) {
        requireActive();
        if (batch == null || viewport == null) {
            throw new IllegalArgumentException("LabScene: batch và viewport không được null.");
        }
        if (!started || !isRoomVisible(flow)) {
            return; // màn hình đen mở đầu: không vẽ ảnh nào
        }
        batch.setProjectionMatrix(viewport.getCamera().combined);
        float reveal = revealAlpha(flow);
        float closeupAlpha = flowerCloseupAlpha();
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
            Sprite roomSprite = roomSprites[windowDamageStage];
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

    /** Vẽ riêng lời dẫn (chữ trắng, không hộp nền) qua DialogueRenderer; gọi sau mọi ảnh. */
    public void renderNarration(SpriteBatch batch, Viewport viewport) {
        requireActive();
        if (batch == null || viewport == null) {
            throw new IllegalArgumentException("LabScene: batch và viewport không được null.");
        }
        if (!started || !isRoomVisible(flow)) {
            return;
        }
        if (!isNarrationFinished()) {
            dialogue.drawAtBottomInRegion(batch, viewport, DialogueRenderer.NARRATOR_INTRO,
                    GameConfig.WORLD_WIDTH * GameConfig.ROOM_OPENING_DIALOGUE_CENTER_X_RATIO,
                    DialogueRenderer.DEFAULT_TEXT_SCALE, GameConfig.ROOM_OPENING_DIALOGUE_WIDTH_RATIO,
                    GameConfig.ROOM_OPENING_DIALOGUE_SAFE_MARGIN_X_RATIO,
                    GameConfig.ROOM_OPENING_DIALOGUE_SAFE_MARGIN_Y_RATIO);
        }
    }

    @Override
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        focusShader.dispose();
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
            throw new IllegalStateException("LabScene: không tạo được hiệu ứng tối quanh hoa: " + log);
        }
        return shader;
    }

    private void requireActive() {
        if (disposed) {
            throw new IllegalStateException("LabScene: đã dispose.");
        }
    }
}
