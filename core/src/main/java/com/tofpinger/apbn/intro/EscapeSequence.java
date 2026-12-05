package com.tofpinger.apbn.intro;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.viewport.Viewport;

/**
 * Đoạn sau khi gỡ hết ba lớp cánh và lõi lóe sáng: Poynting xuất hiện và nhìn người chơi, các lời cứu hộ,
 * thử hoán đổi con trỏ nhưng bị ACCESS DENIED, rồi lời kể về người quản trị và cái lỗ bị bịt.
 * Sau lời kể trong cảnh cận, chờ camera trở về toàn cảnh; sau câu thoại về cửa sổ ở toàn cảnh mới
 * cho phép chuyển sang thử thách cửa sổ (isWindowChallengeReady / startWindowChallenge).
 *
 * Chỉ quản lý trạng thái và thời điểm thoại; lời thoại vẽ bằng DialogueRenderer. Không thêm hình,
 * không âm thanh, không gọi bất kỳ API đổi hình con trỏ của hệ điều hành. "Hoán đổi" chỉ là một
 * đoạn thoại: bấm vào Poynting thì hệ thống từ chối.
 *
 * Hoạt động khi flow ở POYNTING_REVEAL, SWAP_DENIED, ROOM_RETURN hoặc WINDOW_INTRO.
 * Chuyển POYNTING_REVEAL -> SWAP_DENIED khi bắt đầu ACCESS DENIED, rồi SWAP_DENIED -> ROOM_RETURN
 * sau phần lời kể trong cảnh cận. Chỉ điều khiển PoyntingCursor (vị trí, lật hình) sau khi
 * FlowerPuzzle.isFinished(); việc vẽ Poynting vẫn do IntroScreen đảm nhiệm.
 *
 * Thứ tự mỗi khung hình: flow.update, interaction.update, flower.update, escape.update(delta); vẽ
 * escape.render(...) sau mọi ảnh. Class không có gì phải dispose.
 */
public final class EscapeSequence {

    public enum Step {
        /** Chờ cánh cuối mờ hẳn và lõi lóe sáng (FlowerPuzzle.isFinished). */
        WAIT_FLOWER(null, DialogueRenderer.ANCHOR_BOTTOM, 0f, false),
        /** Poynting giữ yên, nhìn người chơi, chưa có thoại. */
        TREMBLE(null, DialogueRenderer.ANCHOR_BOTTOM, EscapeSequence.TREMBLE_SECONDS, false),
        RESCUED_1(DialogueRenderer.POYNTING_RESCUED_1, DialogueRenderer.ANCHOR_BOTTOM, -1f, false),
        RESCUED_2(DialogueRenderer.POYNTING_RESCUED_2, DialogueRenderer.ANCHOR_BOTTOM, -1f, false),
        RESCUED_3(DialogueRenderer.POYNTING_RESCUED_3, DialogueRenderer.ANCHOR_BOTTOM, -1f, false),
        SWAP_PROPOSE(DialogueRenderer.POYNTING_SWAP_PROPOSE, DialogueRenderer.ANCHOR_BOTTOM, -1f, false),
        /** "Chạm vào mình đi!!": chờ người chơi bấm vào Poynting. */
        SWAP_TOUCH(DialogueRenderer.POYNTING_SWAP_TOUCH_ME, DialogueRenderer.ANCHOR_BOTTOM, 0f, true),
        ACCESS_DENIED(DialogueRenderer.SYSTEM_ACCESS_DENIED, DialogueRenderer.ANCHOR_CENTER,
                EscapeSequence.ACCESS_DENIED_SECONDS, false),
        STORY_ADMIN(DialogueRenderer.POYNTING_STORY_ADMIN, DialogueRenderer.ANCHOR_BOTTOM, -1f, false),
        STORY_HOLE(DialogueRenderer.POYNTING_STORY_HOLE, DialogueRenderer.ANCHOR_BOTTOM, -1f, false),
        STORY_SYSTEM_ALTERED(DialogueRenderer.POYNTING_STORY_SYSTEM_ALTERED,
                DialogueRenderer.ANCHOR_BOTTOM, -1f, false),
        /** Chờ camera hoàn tất zoom-out trước câu thoại dẫn sang cửa sổ. */
        WAIT_OVERVIEW(null, DialogueRenderer.ANCHOR_BOTTOM, 0f, false),
        WINDOW_IDEA(DialogueRenderer.POYNTING_WINDOW_IDEA, DialogueRenderer.ANCHOR_BOTTOM, -1f, false),
        /** Xong câu dẫn ở toàn cảnh; cho phép sang thử thách cửa sổ. */
        DONE(null, DialogueRenderer.ANCHOR_BOTTOM, 0f, false);

        private final String lineId;
        private final int anchor;
        /** -1: tự tính theo độ dài câu; 0: không đếm giờ; >0: số giây cố định. */
        private final float seconds;
        private final boolean waitsForTouch;

        Step(String lineId, int anchor, float seconds, boolean waitsForTouch) {
            this.lineId = lineId;
            this.anchor = anchor;
            this.seconds = seconds;
            this.waitsForTouch = waitsForTouch;
        }
    }

    public static final float TREMBLE_SECONDS = 2f;
    public static final float ACCESS_DENIED_SECONDS = 5f;

    /** Thời gian hiển thị một câu thoại = BASE + số ký tự * PER_CHAR, kẹp trong [MIN, MAX] (giây). */
    public static final float LINE_BASE_SECONDS = 1.125f;
    public static final float LINE_SECONDS_PER_CHAR = 0.045f;
    public static final float LINE_MIN_SECONDS = 1.875f;
    public static final float LINE_MAX_SECONDS = 7.5f;

    /** Biên độ run (0 = giữ yên Poynting) và tần số (rad/giây). */
    public static final float TREMBLE_AMPLITUDE = 0f;
    public static final float TREMBLE_FREQUENCY = 47f;
    /** Độ run còn lại sau các lời cứu hộ (0..1 so với lúc đầu). */
    public static final float TREMBLE_CALM_STRENGTH = 0.3f;
    /** Ảnh poynting_cursor.png mặc định quay mặt sang phải (đổi nếu ảnh quay sang trái). */
    public static final boolean SPRITE_FACES_RIGHT = true;

    private final GameFlowController flow;
    private final FlowerPuzzle flower;
    private final PoyntingCursor poynting;
    private final InteractionController interaction;
    private final DialogueRenderer dialogue;

    private Step step = Step.WAIT_FLOWER;
    private float stepTime;
    private float time;
    private boolean prevDown;
    private boolean homeCaptured;
    private float homeX;
    private float homeY;

    public EscapeSequence(GameFlowController flow, FlowerPuzzle flower, PoyntingCursor poynting,
                          InteractionController interaction, DialogueRenderer dialogue) {
        if (flow == null || flower == null || poynting == null || interaction == null || dialogue == null) {
            throw new IllegalArgumentException("EscapeSequence: các tham số không được null.");
        }
        this.flow = flow;
        this.flower = flower;
        this.poynting = poynting;
        this.interaction = interaction;
        this.dialogue = dialogue;
    }

    // ------------------------------------------------------------------ truy vấn

    public Step getStep() {
        return step;
    }

    /** Đoạn này đang chạy, gồm cả lúc đợi camera về toàn cảnh và câu dẫn tới cửa sổ. */
    public boolean isActive() {
        GameFlowController.State state = flow.getState();
        return state == GameFlowController.State.POYNTING_REVEAL
                || state == GameFlowController.State.SWAP_DENIED
                || state == GameFlowController.State.ROOM_RETURN
                || state == GameFlowController.State.WINDOW_INTRO;
    }

    /** ID thoại đang hiển thị, hoặc null nếu không có. */
    public String getCurrentLineId() {
        return step.lineId;
    }

    /** Hiện hết chữ rồi mới chuyển câu; giữ nguyên cảnh báo 5 giây và bước chạm đúng Poynting. */
    public boolean advanceDialogue() {
        if (!isActive() || step.lineId == null) {
            return false;
        }
        if (dialogue.revealAll(step.lineId)) {
            return true;
        }
        if (step.waitsForTouch || step == Step.ACCESS_DENIED) {
            return false;
        }
        advance();
        return true;
    }

    /** True khi câu dẫn ở toàn cảnh đã xong và được phép sang thử thách cửa sổ. */
    public boolean isWindowChallengeReady() {
        return step == Step.DONE && flow.getState() == GameFlowController.State.WINDOW_INTRO;
    }

    /** Chuyển flow sang WINDOW_LIFT. Chỉ hợp lệ khi isWindowChallengeReady(). */
    public void startWindowChallenge() {
        if (!isWindowChallengeReady()) {
            throw new IllegalStateException("EscapeSequence: chưa kể xong, chưa thể sang thử thách cửa sổ"
                    + " (bước hiện tại: " + step + ").");
        }
        flow.transitionTo(GameFlowController.State.WINDOW_LIFT);
    }

    // ------------------------------------------------------------------ cập nhật

    public void update(float delta) {
        update(delta, false);
    }

    public void update(float delta, boolean dialogueClickConsumed) {
        boolean down = Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        boolean pressedNow = down && !prevDown && !dialogueClickConsumed;
        prevDown = down;

        if (delta <= 0f || !isActive()) {
            return;
        }
        time += delta;

        if (step == Step.WAIT_FLOWER) {
            if (flower.isFinished()) {
                homeX = poynting.getX();
                homeY = poynting.getY();
                homeCaptured = true;
                poynting.setVisible(true);
                enterStep(Step.TREMBLE);
            }
        } else if (step == Step.WAIT_OVERVIEW) {
            if (flow.getState() == GameFlowController.State.WINDOW_INTRO) {
                enterStep(Step.WINDOW_IDEA);
            }
        } else if (step == Step.DONE) {
            // chờ bên ngoài gọi startWindowChallenge()
        } else if (step.waitsForTouch) {
            if (pressedNow && poynting.containsPoint(interaction.getPointerWorldX(),
                    interaction.getPointerWorldY())) {
                advance();
            }
        } else {
            stepTime += delta;
            if (stepTime >= stepDuration(step)
                    && (step.lineId == null || step == Step.ACCESS_DENIED
                    || dialogue.canAutoAdvance(step.lineId))) {
                advance();
            }
        }

        if (homeCaptured) {
            applyPoyntingPose();
        }
    }

    private void advance() {
        Step[] all = Step.values();
        enterStep(all[Math.min(step.ordinal() + 1, all.length - 1)]);
    }

    private void enterStep(Step next) {
        step = next;
        stepTime = 0f;
        if (next == Step.ACCESS_DENIED
                && flow.getState() == GameFlowController.State.POYNTING_REVEAL) {
            flow.transitionTo(GameFlowController.State.SWAP_DENIED);
        } else if (next == Step.WAIT_OVERVIEW
                && flow.getState() == GameFlowController.State.SWAP_DENIED) {
            flow.transitionTo(GameFlowController.State.ROOM_RETURN);
        }
    }

    private static float stepDuration(Step s) {
        if (s.seconds >= 0f) {
            return s.seconds;
        }
        float seconds = LINE_BASE_SECONDS + DialogueRenderer.get(s.lineId).length() * LINE_SECONDS_PER_CHAR;
        return MathUtils.clamp(seconds, LINE_MIN_SECONDS, LINE_MAX_SECONDS);
    }

    private void applyPoyntingPose() {
        float strength;
        if (step == Step.DONE) {
            strength = 0f;
        } else if (step.ordinal() <= Step.RESCUED_3.ordinal()) {
            strength = 1f;
        } else {
            strength = TREMBLE_CALM_STRENGTH;
        }
        float amplitude = TREMBLE_AMPLITUDE * strength;
        float ox = (MathUtils.sin(time * TREMBLE_FREQUENCY)
                + 0.5f * MathUtils.sin(time * TREMBLE_FREQUENCY * 1.7f)) * amplitude;
        float oy = (MathUtils.sin(time * TREMBLE_FREQUENCY * 1.3f + 1f)) * amplitude * 0.6f;
        poynting.placeAt(homeX + ox, homeY + oy);

        boolean pointerOnLeft = interaction.getPointerWorldX() < homeX;
        poynting.setFlipX(SPRITE_FACES_RIGHT ? pointerOnLeft : !pointerOnLeft);
    }

    // ------------------------------------------------------------------ vẽ

    /** Vẽ thoại của bước hiện tại. Gọi giữa batch.begin() và batch.end(), sau mọi ảnh khác. */
    public void render(SpriteBatch batch, Viewport viewport) {
        if (batch == null || viewport == null) {
            throw new IllegalArgumentException("EscapeSequence: batch và viewport không được null.");
        }
        if (!isActive() || step.lineId == null) {
            return;
        }
        dialogue.draw(batch, viewport, step.lineId, step.anchor);
    }
}
