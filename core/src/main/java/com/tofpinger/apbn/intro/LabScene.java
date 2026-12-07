package com.tofpinger.apbn.intro;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;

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
 * Texture thuộc về AssetCatalog/IntroVisuals; dispose() giải phóng bộ vẽ nền dùng chung.
 */
public final class LabScene implements Disposable {

    /** Thời gian toàn cảnh hiện dần từ màn hình đen trong các luồng cũ (giây). */
    public static final float REVEAL_FADE_SECONDS = 4f;
    /** Thời gian hiển thị lời dẫn mở đầu (giây). */
    public static final float NARRATION_DURATION_SECONDS = 6f;
    private final DialogueRenderer dialogue;
    private final AudioController audio;
    private final GameFlowController flow;
    private final LabBackdrop backdrop;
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

        backdrop = new LabBackdrop(assets, visuals);
    }

    /** Bụi xám ngà của cùng nền phòng được dùng lại ở màn kết. */
    public void renderRoomParticles(SpriteBatch batch) {
        requireActive();
        if (started && isRoomVisible(flow)) backdrop.drawParticles(batch, revealAlpha(flow));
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
        if (!GameConfig.USE_FLOWER_CLOSEUP_IMAGE) {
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
            backdrop.update(delta);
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
        focusY = flowerY + LabBackdrop.CLOSEUP_LIGHT_CENTER_OFFSET_Y * flowerScale;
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
        backdrop.draw(batch, windowDamageStage, reveal, closeupAlpha,
            focusX, focusY, focusScale, closeupFocus);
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
        backdrop.dispose();
    }

    private void requireActive() {
        if (disposed) {
            throw new IllegalStateException("LabScene: đã dispose.");
        }
    }
}
