package com.tofpinger.apbn.intro;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.viewport.Viewport;

/**
 * Cảnh cửa sổ: nhấc Poynting, kéo và ném vào cửa sổ cho tới khi kính vỡ, rồi ánh sáng trắng và END.
 *
 * - WINDOW_LIFT: người chơi nhấc Poynting (bấm giữ chuột trái vào sprite). Giữ quá
 *   GameConfig.POYNTING_MAX_LIFT_SECONDS thì Poynting báo đã rơi; lần đầu như vậy (hoặc sau
 *   LIFT_ATTEMPTS_BEFORE_IDEA lần thả) thì flow sang WINDOW_THROW.
 * - WINDOW_THROW: không còn giới hạn thời gian giữ; kéo và ném Poynting vào cửa sổ nhiều lần. Mỗi cú va
 *   chạm thật (PoyntingCursor.collideWith) phát glass_crack.ogg ngay qua AudioController và hiện thoại
 *   tương ứng; sau một nhịp ngắn mới đổi nền phòng sang trạng thái kính kế tiếp. Va chạm thứ ba làm vỡ hẳn.
 * - WINDOW_BROKEN: Poynting ẩn ngay khi kính vỡ; chuyển động thoát vẫn quyết định lúc tiếng quạt dừng,
 *   ánh sáng lan từ cửa sổ và phủ trắng màn hình trong 5 giây rồi flow sang END.
 *
 * Nền phòng chứa sẵn ảnh kính cho từng trạng thái; bounds cửa sổ chỉ dùng logic va chạm.
 * IntroVisuals vẽ ánh sáng phía trên cảnh phòng và sở hữu tài nguyên hiệu ứng.
 *
 * Thứ tự mỗi khung hình: flow.update, interaction.update, poynting.update(delta),
 * window.update(delta). Vẽ: lab.renderBackground (gồm cửa sổ), hoa, poynting.render(batch),
 * window.renderOverlay(batch, viewport).
 */
public final class WindowEscapePuzzle {

    // Bounds va chạm dùng GameConfig.WINDOW_*; không có sprite cửa sổ riêng.
    // Mặt nền của Poynting lấy từ GameConfig.FLOOR_Y.

    /** Số lần thả (khi chưa rơi) để chuyển sang ném nếu người chơi không giữ đủ lâu. */
    public static final int LIFT_ATTEMPTS_BEFORE_IDEA = 3;
    /** Ba va chạm: vỡ nhẹ, vỡ mạnh, rồi vỡ hẳn. */
    public static final int REQUIRED_HITS = GameConfig.WINDOW_REQUIRED_HITS;
    /** Giữ tiếng kính đi trước ảnh kính ở cả ba lần va chạm (giây). */
    public static final float GLASS_VISUAL_DELAY_SECONDS = 0.05f;
    /** Tốc độ Poynting bị hất ra ngoài khi kính vỡ (đơn vị thế giới/giây). */
    public static final float EXIT_SPEED = 900f;
    /** Tối đa bao lâu sau khi vỡ thì tiếng quạt dừng nếu chưa thấy Poynting đi qua bounds cửa sổ. */
    public static final float EXIT_FALLBACK_SECONDS = 1.2f;
    public static final float LIGHT_FILL_SECONDS = 5f;
    private static final float RETURN_HOME_BELOW_DISTANCE = 90f;
    private static final float RETURN_HOME_DURATION_SECONDS = 0.24f;

    private final GameFlowController flow;
    private final PoyntingCursor poynting;
    private final InteractionController interaction;
    private final AudioController audio;
    private final DialogueRenderer dialogue;
    private final IntroVisuals visuals;
    private final Rectangle windowBounds = new Rectangle(GameConfig.WINDOW_X, GameConfig.WINDOW_Y,
            GameConfig.WINDOW_WIDTH, GameConfig.WINDOW_HEIGHT);

    private GameFlowController.State lastState;
    private boolean prevDown;
    private int hits;
    private boolean pendingGlassHit;
    private float pendingGlassTime;
    private int liftAttempts;
    private float brokenTime;
    private boolean fanStopped;
    private boolean enteredWindow;
    private float hoverTime;
    private float homeX;
    private float homeY;
    private float returnStartX;
    private float returnStartY;
    private float returnTimeLeft;

    private String currentLineId;
    private float lineTimeLeft;

    public WindowEscapePuzzle(GameFlowController flow, PoyntingCursor poynting,
                              InteractionController interaction, AudioController audio,
                              DialogueRenderer dialogue, IntroVisuals visuals) {
        if (flow == null || poynting == null || interaction == null
                || audio == null || dialogue == null || visuals == null) {
            throw new IllegalArgumentException("WindowEscapePuzzle: các tham số không được null.");
        }
        this.flow = flow;
        this.poynting = poynting;
        this.interaction = interaction;
        this.audio = audio;
        this.dialogue = dialogue;
        this.visuals = visuals;
        this.lastState = flow.getState();
    }

    // ------------------------------------------------------------------ cấu hình, truy vấn

    public void setWindowBounds(float x, float y, float width, float height) {
        if (Float.isNaN(width) || Float.isInfinite(width)
                || Float.isNaN(height) || Float.isInfinite(height)
                || Math.abs(width - GameConfig.WINDOW_WIDTH) > 0.001f
                || Math.abs(height - GameConfig.WINDOW_HEIGHT) > 0.001f) {
            throw new IllegalArgumentException("WindowEscapePuzzle: khung cửa sổ luôn là "
                    + GameConfig.WINDOW_WIDTH + " x " + GameConfig.WINDOW_HEIGHT + " đơn vị logic.");
        }
        setWindowPosition(x, y);
    }

    /** Đặt góc dưới trái bằng tọa độ logic; kích thước khung vẫn theo GameConfig.WINDOW_*. */
    public void setWindowPosition(float x, float y) {
        if (Float.isNaN(x) || Float.isInfinite(x) || Float.isNaN(y) || Float.isInfinite(y)
                || x < 0f || y < 0f
                || x + GameConfig.WINDOW_WIDTH > GameConfig.WORLD_WIDTH
                || y + GameConfig.WINDOW_HEIGHT > GameConfig.WORLD_HEIGHT) {
            throw new IllegalArgumentException("WindowEscapePuzzle: vị trí cửa sổ phải nằm trong "
                    + "không gian logic của căn phòng.");
        }
        windowBounds.set(x, y, GameConfig.WINDOW_WIDTH, GameConfig.WINDOW_HEIGHT);
    }

    /**
     * Đặt góc dưới trái theo tỷ lệ vùng đặt được trong phòng logic: (0, 0) là góc dưới trái,
     * (1, 1) là góc trên phải. Tọa độ không phụ thuộc kích thước pixel của ảnh hay màn hình thật.
     */
    public void setWindowAnchor(float anchorX, float anchorY) {
        if (Float.isNaN(anchorX) || Float.isInfinite(anchorX)
                || Float.isNaN(anchorY) || Float.isInfinite(anchorY)
                || anchorX < 0f || anchorX > 1f || anchorY < 0f || anchorY > 1f) {
            throw new IllegalArgumentException("WindowEscapePuzzle: anchor phải nằm trong khoảng 0..1.");
        }
        float x = anchorX * (GameConfig.WORLD_WIDTH - GameConfig.WINDOW_WIDTH);
        float y = anchorY * (GameConfig.WORLD_HEIGHT - GameConfig.WINDOW_HEIGHT);
        setWindowPosition(x, y);
    }

    /** Bản sao bounds logic; sửa bản sao không đổi va chạm nội bộ. */
    public Rectangle getWindowBounds() {
        return new Rectangle(windowBounds);
    }

    /** Số cú trúng đã hiện trên ảnh nền; cú đang chờ tiếng đi trước chưa được tính vào đây. */
    public int getHitCount() {
        return hits;
    }

    public int getRequiredHits() {
        return REQUIRED_HITS;
    }

    public boolean isFinished() {
        return flow.getState() == GameFlowController.State.END;
    }

    /** Bấm hiện hết chữ rồi mới đóng câu; câu sau vẫn xuất hiện theo lần nhấc/ném hoặc va chạm. */
    public boolean advanceDialogue() {
        GameFlowController.State state = flow.getState();
        if ((state != GameFlowController.State.WINDOW_LIFT && state != GameFlowController.State.WINDOW_THROW)
                || currentLineId == null) {
            return false;
        }
        if (dialogue.revealAll(currentLineId)) {
            return true;
        }
        currentLineId = null;
        lineTimeLeft = 0f;
        return true;
    }

    // ------------------------------------------------------------------ cập nhật

    /** Gọi sau poynting.update(delta). */
    public void update(float delta) {
        update(delta, false);
    }

    public void update(float delta, boolean dialogueClickConsumed) {
        boolean down = Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        boolean pressedNow = down && !prevDown && !dialogueClickConsumed;
        prevDown = down;

        GameFlowController.State state = flow.getState();
        if (state != lastState) {
            onEnter(state);
            lastState = state;
        }
        if (delta <= 0f) {
            return;
        }
        updateLine(delta);
        hoverTime += delta;

        if (pendingGlassHit) {
            updatePendingGlassHit(delta);
            return;
        }

        if (returnTimeLeft > 0f && (state == GameFlowController.State.WINDOW_LIFT
                || state == GameFlowController.State.WINDOW_THROW)) {
            updateReturnToBud(delta);
            return;
        }

        switch (state) {
            case WINDOW_LIFT:
            case WINDOW_THROW:
                updateHandling(state, pressedNow, down);
                break;
            case WINDOW_BROKEN:
                updateBroken(delta);
                break;
            default:
                break;
        }
    }

    private void onEnter(GameFlowController.State state) {
        switch (state) {
            case WINDOW_LIFT:
                homeX = poynting.getX();
                homeY = poynting.getY();
                poynting.setWorldBounds(0f, GameConfig.FLOOR_Y, GameConfig.WORLD_WIDTH, GameConfig.WORLD_HEIGHT);
                poynting.setFrame(GameConfig.POYNTING_WIDE_WIDTH, GameConfig.POYNTING_WIDE_HEIGHT); // toàn cảnh
                poynting.setGravityEnabled(false);
                poynting.setHoldTimeLimitEnabled(true);
                poynting.stop(); // giữ Poynting ở đúng vị trí trên nụ khi bắt đầu nhấc
                returnTimeLeft = 0f;
                showLine(DialogueRenderer.POYNTING_WINDOW_LIFT);
                break;
            case WINDOW_THROW:
                poynting.placeAt(homeX, homeY);
                poynting.setGravityEnabled(false);
                poynting.setHoldTimeLimitEnabled(false);
                returnTimeLeft = 0f;
                showLine(DialogueRenderer.POYNTING_WINDOW_THROW);
                break;
            case WINDOW_BROKEN:
                poynting.setVisible(false);
                brokenTime = 0f;
                fanStopped = false;
                enteredWindow = false;
                poynting.setWorldBounds(-1500f, -1500f,
                        GameConfig.WORLD_WIDTH + 1500f, GameConfig.WORLD_HEIGHT + 1500f);
                poynting.setGravityEnabled(false);
                launchOutThroughWindow();
                currentLineId = null;
                break;
            case END:
                poynting.setVisible(false);
                currentLineId = null;
                break;
            default:
                break;
        }
    }

    private void updateHandling(GameFlowController.State state, boolean pressedNow, boolean down) {
        float px = interaction.getPointerWorldX();
        float py = interaction.getPointerWorldY();

        if (poynting.getMode() == PoyntingCursor.Mode.RESTING) {
            poynting.placeAt(homeX + MathUtils.sin(hoverTime * 0.85f) * 1.4f,
                homeY + MathUtils.sin(hoverTime * 1.7f) * 5f);
        }

        if (pressedNow) {
            poynting.grab(px, py);
        }
        if (poynting.getMode() == PoyntingCursor.Mode.HELD) {
            if (down) {
                poynting.setHoldTarget(px, py);
            } else {
                poynting.release();
                poynting.setGravityEnabled(true);
                if (state == GameFlowController.State.WINDOW_LIFT) {
                    liftAttempts++;
                }
            }
        }

        boolean dropped = poynting.consumeDropped();
        if (dropped) poynting.setGravityEnabled(true);
        boolean impact = poynting.collideWith(windowBounds);

        if (state == GameFlowController.State.WINDOW_LIFT) {
            if (dropped || liftAttempts >= LIFT_ATTEMPTS_BEFORE_IDEA) {
                flow.transitionTo(GameFlowController.State.WINDOW_THROW);
            }
        } else if (impact) {
            registerHit();
            return;
        }

        if (flow.getState() == state && poynting.getMode() != PoyntingCursor.Mode.HELD
                && poynting.getY() <= Math.max(GameConfig.FLOOR_Y + poynting.getHeight() * 0.5f + 1f,
                homeY - RETURN_HOME_BELOW_DISTANCE)) {
            beginReturnToBud();
        }
    }

    private void beginReturnToBud() {
        returnStartX = poynting.getX();
        returnStartY = poynting.getY();
        poynting.stop();
        poynting.setGravityEnabled(false);
        returnTimeLeft = RETURN_HOME_DURATION_SECONDS;
    }

    private void updateReturnToBud(float delta) {
        returnTimeLeft = Math.max(0f, returnTimeLeft - delta);
        float progress = 1f - returnTimeLeft / RETURN_HOME_DURATION_SECONDS;
        float eased = progress * progress * (3f - 2f * progress);
        poynting.placeAt(MathUtils.lerp(returnStartX, homeX, eased),
                MathUtils.lerp(returnStartY, homeY, eased));
    }

    private void registerHit() {
        // Phát ngay trong khung hình phát hiện va chạm; chỉ trì hoãn ảnh nền và trạng thái kính.
        audio.onGlassCollision();
        pendingGlassHit = true;
        pendingGlassTime = 0f;
        poynting.stop();
        if (hits == 0) {
            showLine(DialogueRenderer.POYNTING_WINDOW_CRACKED);
        } else if (hits == 1) {
            showLine(DialogueRenderer.POYNTING_WINDOW_ALMOST);
        }
    }

    private void updatePendingGlassHit(float delta) {
        pendingGlassTime += delta;
        if (pendingGlassTime < GLASS_VISUAL_DELAY_SECONDS) return;
        pendingGlassHit = false;
        pendingGlassTime = 0f;
        hits++;
        if (hits >= REQUIRED_HITS) {
            flow.transitionTo(GameFlowController.State.WINDOW_BROKEN);
            poynting.setVisible(false);
            currentLineId = null;
        } else {
            beginReturnToBud();
        }
    }

    private void launchOutThroughWindow() {
        float dx = windowBounds.x + windowBounds.width * 0.5f - poynting.getX();
        float dy = windowBounds.y + windowBounds.height * 0.5f - poynting.getY();
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 1f) {
            dx = 1f;
            dy = 0f;
            length = 1f;
        }
        poynting.launch(dx / length * EXIT_SPEED, dy / length * EXIT_SPEED);
    }

    private void updateBroken(float delta) {
        brokenTime += delta;
        // Tiếp tục theo dõi bounds logic khi sprite đã ẩn để giữ thời điểm dừng tiếng quạt.
        boolean inside = poynting.getBounds().overlaps(windowBounds);
        if (inside) {
            enteredWindow = true;
        }
        // Quạt dừng khi Poynting đã đi vào rồi rời khỏi bounds cửa sổ (thoát qua cửa sổ).
        if (!fanStopped && ((enteredWindow && !inside) || brokenTime >= EXIT_FALLBACK_SECONDS)) {
            fanStopped = true;
            audio.onWindowExit();
        }
        if (brokenTime >= LIGHT_FILL_SECONDS) {
            flow.transitionTo(GameFlowController.State.END);
        }
    }

    // ------------------------------------------------------------------ thoại

    private void showLine(String id) {
        currentLineId = id;
        lineTimeLeft = lineDuration(id);
    }

    private void updateLine(float delta) {
        if (currentLineId == null) {
            return;
        }
        lineTimeLeft -= delta;
        if (lineTimeLeft <= 0f && dialogue.canAutoAdvance(currentLineId)) {
            currentLineId = null;
        }
    }

    private static float lineDuration(String id) {
        float seconds = EscapeSequence.LINE_BASE_SECONDS
                + DialogueRenderer.get(id).length() * EscapeSequence.LINE_SECONDS_PER_CHAR;
        return MathUtils.clamp(seconds, EscapeSequence.LINE_MIN_SECONDS, EscapeSequence.LINE_MAX_SECONDS);
    }

    // ------------------------------------------------------------------ vẽ

    /** Ánh sáng lạnh tràn từ tâm kính vỡ; giữ trắng 0,25 giây cuối trước khi sang DL. */
    public void renderOverlay(SpriteBatch batch, Viewport viewport) {
        if (batch == null || viewport == null) {
            throw new IllegalArgumentException("WindowEscapePuzzle: batch và viewport không được null.");
        }
        if (flow.isState(GameFlowController.State.WINDOW_BROKEN) || flow.isState(GameFlowController.State.END)) {
            float progress = flow.isState(GameFlowController.State.END) ? 1f
                : MathUtils.clamp(brokenTime / (LIGHT_FILL_SECONDS - 0.25f), 0f, 1f);
            visuals.drawWindowLight(batch, viewport, windowBounds, progress);
        }
        if (currentLineId != null) {
            dialogue.draw(batch, viewport, currentLineId, DialogueRenderer.ANCHOR_BOTTOM);
        }
    }
}
