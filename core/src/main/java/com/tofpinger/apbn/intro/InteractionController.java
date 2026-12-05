package com.tofpinger.apbn.intro;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.Viewport;

/**
 * Xử lý input chuột của cảnh hoa và chuyển thành sự kiện cho GameFlowController và FlowerPuzzle.
 * Vẽ lời thoại ROOM_OVERVIEW qua DialogueRenderer.
 *
 * - ROOM_OVERVIEW: sau lời dẫn, lần lượt nói POYNTING_CALL và POYNTING_SEARCH_LONG. Khi con trỏ
 *   đến gần/chọn hoa thì nói POYNTING_PETAL_PULL; chỉ nhận cú bấm xác nhận sau khi câu này kết thúc.
 *   Có thể bấm chuột để chuyển từng câu, không dùng lại cú bấm chuyển thoại để zoom vào hoa.
 * - SEARCH: báo flow.setCursorNearFlower(...) mỗi khung hình; flow tự đếm 5 giây liên tục rồi
 *   chuyển sang PETAL_RESCUE.
 * - PETAL_RESCUE: bấm chuột trái kéo từng cánh (FlowerPuzzle.beginDrag/dragTo/endDrag). Cánh cuối
 *   chuyển sang POYNTING_REVEAL sau khi cánh mờ hết và lõi lóe sáng xong.
 *
 * Thứ tự mỗi khung hình (IntroScreen): flow.update(delta); interaction.update(delta, viewport);
 * flower.update(delta); ...; vẽ nền, flower.render, poynting, rồi interaction.render(batch, viewport).
 * Texture thuộc về AssetCatalog nên class không có gì phải dispose.
 */
public final class InteractionController {

    private static final String[] OVERVIEW_DIALOGUE_IDS = {
            DialogueRenderer.POYNTING_CALL,
            DialogueRenderer.POYNTING_SEARCH_LONG,
            DialogueRenderer.POYNTING_PETAL_PULL
    };

    /** Bán kính (đơn vị thế giới) quanh tâm hoa được tính là "ở gần". */
    public static final float NEAR_RADIUS = 330f;

    private final GameFlowController flow;
    private final FlowerPuzzle flower;
    private final DialogueRenderer dialogue;
    private final Rectangle flowerClickBounds = new Rectangle();
    private final Vector2 tmp = new Vector2();

    private boolean prevDown;
    private float pointerWorldX;
    private float pointerWorldY;
    private boolean nearFlower;
    private int overviewDialogueIndex = -1;
    private float overviewDialogueTime;
    private boolean overviewApproachRequested;
    private boolean overviewDialogueComplete;

    public InteractionController(GameFlowController flow, FlowerPuzzle flower, DialogueRenderer dialogue) {
        if (flow == null || flower == null || dialogue == null) {
            throw new IllegalArgumentException("InteractionController: các tham số không được null.");
        }
        this.flow = flow;
        this.flower = flower;
        this.dialogue = dialogue;
    }

    // ------------------------------------------------------------------ truy vấn

    public boolean isNearFlower() {
        return nearFlower;
    }

    public float getPointerWorldX() {
        return pointerWorldX;
    }

    public float getPointerWorldY() {
        return pointerWorldY;
    }

    /** Bấm hiện hết chữ rồi mới sang câu tiếp; sau câu cuối vẫn cần một cú bấm riêng vào hoa. */
    public boolean advanceDialogue() {
        if (flow.getState() != GameFlowController.State.ROOM_OVERVIEW || overviewDialogueComplete) {
            return false;
        }
        if (overviewDialogueIndex == -2) {
            overviewDialogueIndex = 2;
            overviewDialogueTime = 0f;
            return true;
        }
        if (overviewDialogueIndex < 0 || overviewDialogueIndex >= OVERVIEW_DIALOGUE_IDS.length) {
            return false;
        }
        if (dialogue.revealAll(OVERVIEW_DIALOGUE_IDS[overviewDialogueIndex])) {
            return true;
        }
        finishOverviewLine(true);
        return true;
    }

    // ------------------------------------------------------------------ cập nhật

    /** Gọi sau flow.update(delta) và trước flower.update(delta). */
    public void update(float delta, Viewport viewport) {
        update(delta, viewport, false);
    }

    /** Gọi sau LabScene.update; chỉ bật vùng bấm khi lời dẫn đầu cảnh đã kết thúc. */
    public void update(float delta, Viewport viewport, boolean overviewFlowerClickEnabled) {
        update(delta, viewport, overviewFlowerClickEnabled, false);
    }

    /** Vẫn đọc trạng thái giữ/thả chuột, nhưng không nhận lại cú bấm đã dùng để chuyển thoại. */
    public void update(float delta, Viewport viewport, boolean overviewFlowerClickEnabled,
                       boolean dialogueClickConsumed) {
        if (viewport == null) {
            throw new IllegalArgumentException("InteractionController: viewport không được null.");
        }
        if (delta <= 0f) {
            return;
        }

        int pixelX = Gdx.input.getX();
        int pixelY = Gdx.input.getY();
        tmp.set(pixelX, pixelY);
        viewport.unproject(tmp);

        pointerWorldX = tmp.x;
        pointerWorldY = tmp.y;

        boolean down = Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        boolean pressedNow = down && !prevDown && !dialogueClickConsumed;
        GameFlowController.State state = flow.getState();
        updateProximity();
        flow.setCursorNearFlower(state == GameFlowController.State.SEARCH && nearFlower);

        if (state == GameFlowController.State.ROOM_OVERVIEW) {
            float clickWidth = GameConfig.FLOWER_CLICK_WIDTH * flower.getZoom();
            float clickHeight = GameConfig.FLOWER_CLICK_HEIGHT * flower.getZoom();
            flowerClickBounds.set(
                    flower.getFocusX() - clickWidth * 0.5f,
                    flower.getFocusY() - clickHeight * 0.5f,
                    clickWidth, clickHeight);
            boolean clickedFlower = pressedNow
                    && flowerClickBounds.contains(pointerWorldX, pointerWorldY);
            boolean dialogueWasComplete = overviewDialogueComplete;
            updateOverviewDialogue(delta, overviewFlowerClickEnabled, clickedFlower);
            if (overviewFlowerClickEnabled && clickedFlower && dialogueWasComplete) {
                flow.transitionTo(GameFlowController.State.FLOWER_CLOSEUP);
            }
        } else if (state == GameFlowController.State.PETAL_RESCUE) {
            handlePetalRescue(pressedNow, down);
        } else if (flower.getDraggedPetal() != -1) {
            flower.endDrag();
        }

        prevDown = down;
    }

    private void updateOverviewDialogue(float delta, boolean narrationFinished, boolean clickedFlower) {
        if (!narrationFinished || overviewDialogueComplete) {
            return;
        }
        if (nearFlower || clickedFlower) {
            overviewApproachRequested = true;
        }

        if (overviewDialogueIndex == -1) {
            overviewDialogueIndex = 0;
            overviewDialogueTime = 0f;
            return;
        }
        if (overviewDialogueIndex == -2) {
            if (overviewApproachRequested) {
                overviewDialogueIndex = 2;
                overviewDialogueTime = 0f;
            }
            return;
        }

        String lineId = OVERVIEW_DIALOGUE_IDS[overviewDialogueIndex];
        overviewDialogueTime += delta;
        if (overviewDialogueTime < dialogueDuration(lineId) || !dialogue.canAutoAdvance(lineId)) {
            return;
        }
        finishOverviewLine(false);
    }

    private void finishOverviewLine(boolean manuallyAdvanced) {
        overviewDialogueTime = 0f;
        if (overviewDialogueIndex == 0) {
            overviewDialogueIndex = 1;
        } else if (overviewDialogueIndex == 1) {
            overviewDialogueIndex = overviewApproachRequested || manuallyAdvanced ? 2 : -2;
        } else {
            overviewDialogueIndex = OVERVIEW_DIALOGUE_IDS.length;
            overviewDialogueComplete = true;
        }
    }

    private static float dialogueDuration(String lineId) {
        float seconds = EscapeSequence.LINE_BASE_SECONDS
                + DialogueRenderer.get(lineId).length() * EscapeSequence.LINE_SECONDS_PER_CHAR;
        return MathUtils.clamp(seconds, EscapeSequence.LINE_MIN_SECONDS, EscapeSequence.LINE_MAX_SECONDS);
    }

    private void updateProximity() {
        float dx = pointerWorldX - flower.getFocusX();
        float dy = pointerWorldY - flower.getFocusY();
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        nearFlower = flower.isVisible() && distance <= NEAR_RADIUS;
    }

    private void handlePetalRescue(boolean pressedNow, boolean down) {
        if (flower.isFinished()) {
            flow.transitionTo(GameFlowController.State.POYNTING_REVEAL);
            return;
        }
        if (pressedNow) {
            flower.beginDrag(pointerWorldX, pointerWorldY);
        }
        if (down) {
            flower.dragTo(pointerWorldX, pointerWorldY);
        } else if (flower.getDraggedPetal() != -1) {
            flower.endDrag();
        }
    }

    // ------------------------------------------------------------------ vẽ

    /** Vẽ lời thoại toàn cảnh sau các ảnh khác, giữa batch.begin() và batch.end(). */
    public void render(SpriteBatch batch, Viewport viewport) {
        if (batch == null || viewport == null) {
            throw new IllegalArgumentException("InteractionController: batch và viewport không được null.");
        }
        GameFlowController.State state = flow.getState();
        if (state == GameFlowController.State.ROOM_OVERVIEW
                && overviewDialogueIndex >= 0 && overviewDialogueIndex < OVERVIEW_DIALOGUE_IDS.length) {
            dialogue.drawAtBottomInRegion(batch, viewport, OVERVIEW_DIALOGUE_IDS[overviewDialogueIndex],
                    GameConfig.WORLD_WIDTH * GameConfig.ROOM_OPENING_DIALOGUE_CENTER_X_RATIO,
                    DialogueRenderer.DEFAULT_TEXT_SCALE, GameConfig.ROOM_OPENING_DIALOGUE_WIDTH_RATIO,
                    GameConfig.ROOM_OPENING_DIALOGUE_SAFE_MARGIN_X_RATIO,
                    GameConfig.ROOM_OPENING_DIALOGUE_SAFE_MARGIN_Y_RATIO);
        }
    }
}
