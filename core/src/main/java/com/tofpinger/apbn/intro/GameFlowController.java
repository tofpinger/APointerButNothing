package com.tofpinger.apbn.intro;

/**
 * Quản lý trạng thái và chuyển cảnh của game "A Pointer But Nothing" theo kịch bản.
 *
 * Không render, không đọc input, không phát âm thanh: bên ngoài báo sự kiện qua API
 * (transitionTo, setCursorNearFlower) và gọi update(delta) mỗi khung hình.
 *
 * Chuyển cảnh theo thời gian (mốc từ GameConfig):
 * - ROOM_OVERVIEW chờ lời dẫn và cú bấm của người chơi; không tự vào cảnh hoa.
 * - FLOWER_CLOSEUP -> PETAL_RESCUE ngay khi hoạt ảnh zoom vào kết thúc.
 * Các chuyển cảnh còn lại do bên ngoài gọi transitionTo(...) khi sự kiện kịch bản xảy ra.
 *
 * Thứ tự hợp lệ:
 * ROOM_OVERVIEW -> FLOWER_CLOSEUP -> PETAL_RESCUE
 *   SEARCH -> PETAL_RESCUE (nếu một luồng cũ đi qua SEARCH)
 *   PETAL_RESCUE -> POYNTING_REVEAL -> SWAP_DENIED -> ROOM_RETURN -> WINDOW_INTRO -> WINDOW_LIFT
 *   WINDOW_LIFT -> WINDOW_THROW
 *   -> WINDOW_BROKEN -> END
 * Mọi chuyển cảnh khác bị từ chối bằng IllegalStateException.
 */
public final class GameFlowController {

    public enum State {
        INTRO_BLACK,
        LAB_REVEAL,
        ROOM_OVERVIEW,
        FLOWER_CLOSEUP,
        SEARCH,
        PETAL_RESCUE,
        POYNTING_REVEAL,
        SWAP_DENIED,
        ROOM_RETURN,
        WINDOW_INTRO,
        WINDOW_LIFT,
        WINDOW_THROW,
        WINDOW_BROKEN,
        END
    }

    private State state = State.ROOM_OVERVIEW;
    private State previousState;
    private float stateTime;
    private float flowerHoverTime;
    private boolean cursorNearFlower;
    private boolean stateChangedFlag;

    // ------------------------------------------------------------------ truy vấn

    public State getState() {
        return state;
    }

    /** Trạng thái ngay trước đó; null nếu chưa chuyển lần nào. */
    public State getPreviousState() {
        return previousState;
    }

    public boolean isState(State candidate) {
        return state == candidate;
    }

    /** Số giây đã ở trong trạng thái hiện tại. */
    public float getStateTime() {
        return stateTime;
    }

    /** Tiến độ 0..1 của đoạn mở đầu (chỉ khác 0 khi đang INTRO_BLACK). */
    public float getIntroProgress() {
        if (state != State.INTRO_BLACK) {
            return state.ordinal() > State.INTRO_BLACK.ordinal() ? 1f : 0f;
        }
        return clamp01(stateTime / GameConfig.INTRO_DURATION_SECONDS);
    }

    /** Tiến độ 0..1 của việc giữ con trỏ gần bông hoa (khi SEARCH). */
    public float getFlowerHoverProgress() {
        return clamp01(flowerHoverTime / GameConfig.FLOWER_HOVER_HOLD_SECONDS);
    }

    /**
     * Trả true đúng một lần sau mỗi lần đổi trạng thái, để bên ngoài (âm thanh, cảnh) phản ứng
     * rồi đọc getState() và getPreviousState().
     */
    public boolean consumeStateChanged() {
        boolean changed = stateChangedFlag;
        stateChangedFlag = false;
        return changed;
    }

    public boolean canTransitionTo(State next) {
        return next != null && isAllowed(state, next);
    }

    // ------------------------------------------------------------------ báo sự kiện

    /**
     * Đổi trạng thái theo sự kiện kịch bản.
     *
     * @throws IllegalArgumentException nếu next null
     * @throws IllegalStateException    nếu chuyển sai thứ tự
     */
    public void transitionTo(State next) {
        if (next == null) {
            throw new IllegalArgumentException("GameFlowController: trạng thái đích không được null.");
        }
        if (!isAllowed(state, next)) {
            throw new IllegalStateException("GameFlowController: không thể chuyển từ " + state
                    + " sang " + next + ".");
        }
        previousState = state;
        state = next;
        stateTime = 0f;
        flowerHoverTime = 0f;
        stateChangedFlag = true;
    }

    /** Báo con trỏ thật có đang ở gần bông hoa hay không (chỉ có tác dụng ở SEARCH). */
    public void setCursorNearFlower(boolean near) {
        this.cursorNearFlower = near;
    }

    /** Cập nhật đồng hồ và áp dụng các chuyển cảnh theo thời gian; gọi mỗi khung hình. */
    public void update(float delta) {
        if (delta <= 0f) {
            return;
        }
        stateTime += delta;

        switch (state) {
            case INTRO_BLACK:
                if (stateTime >= GameConfig.INTRO_DURATION_SECONDS) {
                    transitionTo(State.LAB_REVEAL);
                }
                break;
            case SEARCH:
                flowerHoverTime = cursorNearFlower ? flowerHoverTime + delta : 0f;
                if (flowerHoverTime >= GameConfig.FLOWER_HOVER_HOLD_SECONDS) {
                    transitionTo(State.PETAL_RESCUE);
                }
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------------ nội bộ

    private static boolean isAllowed(State from, State to) {
        switch (from) {
            case INTRO_BLACK:
                return to == State.LAB_REVEAL;
            case LAB_REVEAL:
                return to == State.SEARCH;
            case ROOM_OVERVIEW:
                return to == State.FLOWER_CLOSEUP;
            case FLOWER_CLOSEUP:
                return to == State.PETAL_RESCUE;
            case SEARCH:
                return to == State.PETAL_RESCUE;
            case PETAL_RESCUE:
                return to == State.POYNTING_REVEAL;
            case POYNTING_REVEAL:
                return to == State.SWAP_DENIED;
            case SWAP_DENIED:
                return to == State.ROOM_RETURN;
            case ROOM_RETURN:
                return to == State.WINDOW_INTRO;
            case WINDOW_INTRO:
                return to == State.WINDOW_LIFT;
            case WINDOW_LIFT:
                return to == State.WINDOW_THROW;
            case WINDOW_THROW:
                return to == State.WINDOW_BROKEN;
            case WINDOW_BROKEN:
                return to == State.END;
            default:
                return false;
        }
    }

    private static float clamp01(float value) {
        return value < 0f ? 0f : (value > 1f ? 1f : value);
    }
}
