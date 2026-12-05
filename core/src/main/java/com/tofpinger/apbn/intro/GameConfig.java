package com.tofpinger.apbn.intro;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Hằng số cấu hình cho game "A Pointer But Nothing".
 *
 * Chỉ chứa giá trị, đường dẫn và vài hàm toán fit-khung thuần túy; không tải asset, không vẽ hình.
 * Đường dẫn asset là đường dẫn internal của libGDX, tính từ thư mục assets của project
 * (tức "textures/story/room_overview.png" ứng với assets/textures/story/room_overview.png).
 * Thời gian tính bằng giây, tốc độ tính bằng đơn vị thế giới trên giây.
 */
public final class GameConfig {

    private GameConfig() {
    }

    // ---- Thế giới 2D ảo 1920 x 1080 (đơn vị thế giới), hiển thị bằng FitViewport ----
    public static final float WORLD_WIDTH = 1920f;
    public static final float WORLD_HEIGHT = 1080f;

    /** Lề vùng kính trong bộ nền Original_Lab hiện tại, neo từ cạnh phải và cạnh trên. */
    public static final float WINDOW_RIGHT_MARGIN_RATIO = 0.022f;
    public static final float WINDOW_TOP_MARGIN_RATIO = 0.02f;
    /** Tâm canvas bông Poynting trên khoảng sàn giữa phòng, theo tỉ lệ world space. */
    public static final float FLOWER_COMPOSITION_CENTER_X_RATIO = 0.50f;
    public static final float FLOWER_COMPOSITION_CENTER_Y_RATIO = 0.41f;
    public static final float FLOWER_COMPOSITION_CENTER_X = WORLD_WIDTH * FLOWER_COMPOSITION_CENTER_X_RATIO;
    public static final float FLOWER_COMPOSITION_CENTER_Y = WORLD_HEIGHT * FLOWER_COMPOSITION_CENTER_Y_RATIO;
    /** Tỉ lệ cố định của bông Poynting trong phòng; cảnh cận chỉ phóng bằng camera. */
    public static final float OVERVIEW_FLOWER_SCALE = 0.50f;
    /** Offset cố định ở cả hai cảnh; Y đã gồm 13.65 đơn vị bù chân lá của bố cục toàn cảnh cũ. */
    public static final float OVERVIEW_FLOWER_OFFSET_X = 25f;
    public static final float OVERVIEW_FLOWER_OFFSET_Y = 38.65f;
    /** Bố cục riêng cho lời dẫn và ba câu Poynting đầu trong ROOM_OVERVIEW. */
    public static final float ROOM_OPENING_DIALOGUE_CENTER_X_RATIO = 0.50f;
    public static final float ROOM_OPENING_DIALOGUE_WIDTH_RATIO = 0.70f;
    public static final float ROOM_OPENING_DIALOGUE_SAFE_MARGIN_X_RATIO = 0.10f;
    public static final float ROOM_OPENING_DIALOGUE_SAFE_MARGIN_Y_RATIO = 0.06f;

    // ---- Bố cục: kích thước logic của từng sprite (đơn vị thế giới) ----
    // Đây là KÍCH THƯỚC HIỂN THỊ trong game, không phụ thuộc pixel gốc của ảnh. Ảnh được fit vào
    // khung bằng GameConfig.fitWidth/fitHeight (giữ nguyên tỷ lệ, không kéo méo; chỉ đọc tỷ lệ ảnh).
    // Vị trí là góc dưới trái của khung, trừ khi ghi chú khác.

    /** true: toàn cảnh phòng và lời dẫn hiện ngay từ khung hình đầu tiên ở ROOM_OVERVIEW. */
    public static final boolean ROOM_VISIBLE_FROM_START = true;

    /** Nền phòng: khung phủ toàn thế giới; ảnh được fit trọn khung (không crop cửa sổ). */
    public static final float ROOM_X = 0f;
    public static final float ROOM_Y = 0f;
    public static final float ROOM_WIDTH = WORLD_WIDTH;
    public static final float ROOM_HEIGHT = WORLD_HEIGHT;
    /** Độ sáng riêng ảnh nền phòng; các sprite, chữ và nhân vật giữ nguyên màu. */
    public static final float ROOM_BACKGROUND_BRIGHTNESS = 1f;

    /** Hạt sáng trang trí trong phòng: kích thước và tốc độ đều theo world space. */
    public static final int ROOM_PARTICLE_COUNT = 48;
    public static final float ROOM_PARTICLE_MIN_RADIUS = 6f;
    public static final float ROOM_PARTICLE_MAX_RADIUS = 12f;
    public static final float ROOM_PARTICLE_MIN_SPEED = 4f;
    public static final float ROOM_PARTICLE_MAX_SPEED = 12f;
    public static final float ROOM_PARTICLE_SWAY_SPEED = 10f;
    public static final float ROOM_PARTICLE_MIN_ALPHA = 0.45f;
    public static final float ROOM_PARTICLE_MAX_ALPHA = 0.9f;
    public static final float ROOM_PARTICLE_HUE_SHIFT_DEGREES = 14f;
    public static final float ROOM_PARTICLE_EDGE_FADE = 40f;

    /**
     * Khung va chạm kính trong toàn cảnh (424 x 332, tọa độ thế giới 1920 x 1080).
     * Chỉnh WINDOW_X/WINDOW_Y cho trùng vị trí khung cửa sổ trong room_overview.png. Cũng là bounds
     * va chạm khi ném Poynting.
     */
    public static final float WINDOW_WIDTH = 424f;
    public static final float WINDOW_HEIGHT = 332f;
    public static final int WINDOW_REQUIRED_HITS = 3;
    public static final float WINDOW_X = WORLD_WIDTH * (1f - WINDOW_RIGHT_MARGIN_RATIO) - WINDOW_WIDTH;
    public static final float WINDOW_Y = WORLD_HEIGHT * (1f - WINDOW_TOP_MARGIN_RATIO) - WINDOW_HEIGHT;
    public static final float WINDOW_CENTER_X = WINDOW_X + WINDOW_WIDTH * 0.5f;
    public static final float WINDOW_CENTER_Y = WINDOW_Y + WINDOW_HEIGHT * 0.5f;

    /** Canvas logic theo metadata 600 x 650, nhân với scale cố định khi đặt hoa trong phòng. */
    public static final float FLOWER_COMPOSITION_WIDTH = 600f;
    public static final float FLOWER_COMPOSITION_HEIGHT = 650f;
    public static final float FLOWER_CLOSEUP_DURATION_SECONDS = 0.7f;
    public static final float ROOM_RETURN_DURATION_SECONDS = 0.7f;
    public static final float FLOWER_CLOSEUP_CAMERA_MARGIN = 1.50f;
    /** Hạ tâm camera cận để giữ khoảng trống cho thoại phía dưới; không dịch bông hoa. */
    public static final float FLOWER_CLOSEUP_FOCUS_OFFSET_Y = -75f;
    public static final float FLOWER_CLOSEUP_CAMERA_ZOOM = Math.max(
            FLOWER_COMPOSITION_WIDTH / WORLD_WIDTH,
            FLOWER_COMPOSITION_HEIGHT / WORLD_HEIGHT) * OVERVIEW_FLOWER_SCALE * FLOWER_CLOSEUP_CAMERA_MARGIN;

    /** Poynting ở cảnh cận (trong hoa) và ở toàn cảnh (ngoài phòng). */
    public static final float POYNTING_CLOSE_WIDTH = 72f;
    public static final float POYNTING_CLOSE_HEIGHT = 96f;
    public static final float POYNTING_WIDE_WIDTH = 56f;
    public static final float POYNTING_WIDE_HEIGHT = 76f;

    /** Mặt nền (toạ độ Y) mà Poynting rơi xuống/nằm lên trong toàn cảnh. */
    public static final float FLOOR_Y = 60f;

    /**
     * Khung bấm hoa, đi theo tâm nhóm và tỉ lệ hiện tại trong FlowerPuzzle.
     * Va chạm cửa sổ dùng trực tiếp WINDOW_X/Y/WIDTH/HEIGHT.
     */
    public static final float FLOWER_CLICK_WIDTH = FLOWER_COMPOSITION_WIDTH;
    public static final float FLOWER_CLICK_HEIGHT = FLOWER_COMPOSITION_HEIGHT;

    // ---- Thời gian (giây) ----
    /** Màn hình đen mở đầu kèm tiếng quạt tản nhiệt. */
    public static final float INTRO_DURATION_SECONDS = 5f;
    /** Giữ con trỏ gần bông hoa trước khi góc nhìn phóng vào. */
    public static final float FLOWER_HOVER_HOLD_SECONDS = 5f;
    /** Thời gian tối đa nhấc Poynting trước khi nó rơi xuống. */
    public static final float POYNTING_MAX_LIFT_SECONDS = 3f;

    // ---- Bông Poynting: 3 lớp, mỗi lớp 4 cánh ----
    public static final int PETAL_COUNT = 12;

    // Thứ tự chỉ số: lớp trong cùng đến lớp ngoài cùng; mỗi lớp back, left, right, front.
    public static final String BLOOM_BASE_BACK_IMAGE = "textures/story/poynting_bloom/Base_Leaves_Back.png";
    public static final String BLOOM_BASE_FRONT_IMAGE = "textures/story/poynting_bloom/Base_Leaves_Front.png";
    public static final String BLOOM_CORE_IMAGE = "textures/story/poynting_bloom/Core_Cyan.png";
    public static final List<String> PETAL_IMAGE_PATHS = Collections.unmodifiableList(Arrays.asList(
            "textures/story/poynting_bloom/Layer_3_back.png",
            "textures/story/poynting_bloom/Layer_3_left.png",
            "textures/story/poynting_bloom/Layer_3_right.png",
            "textures/story/poynting_bloom/Layer_3_front.png",
            "textures/story/poynting_bloom/Layer_2_back.png",
            "textures/story/poynting_bloom/Layer_2_left.png",
            "textures/story/poynting_bloom/Layer_2_right.png",
            "textures/story/poynting_bloom/Layer_2_front.png",
            "textures/story/poynting_bloom/Layer_1_back.png",
            "textures/story/poynting_bloom/Layer_1_left.png",
            "textures/story/poynting_bloom/Layer_1_right.png",
            "textures/story/poynting_bloom/Layer_1_front.png"));

    // ---- Đường dẫn asset: ảnh nền toàn cảnh phòng thí nghiệm ----
    // Ba nền trạng thái được ghép sẵn từ room_overview.png và ảnh kính; runtime chỉ đổi ảnh nền.
    public static final String ROOM_OVERVIEW_IMAGE = "textures/story/room_overview.png";
    public static final String ROOM_OVERVIEW_CRACK_01_IMAGE = "textures/story/room_overview_crack_01.png";
    public static final String ROOM_OVERVIEW_CRACK_02_IMAGE = "textures/story/room_overview_crack_02.png";
    public static final String ROOM_OVERVIEW_BROKEN_IMAGE = "textures/story/room_overview_broken.png";
    public static final List<String> ROOM_OVERVIEW_DAMAGE_IMAGES = Collections.unmodifiableList(
            Arrays.asList(ROOM_OVERVIEW_CRACK_01_IMAGE, ROOM_OVERVIEW_CRACK_02_IMAGE,
                    ROOM_OVERVIEW_BROKEN_IMAGE));

    /** Tuỳ chọn nền cận cảnh độ phân giải cao; cần cung cấp file ngoài và bật cờ bên dưới. */
    public static final String FLOWER_CLOSEUP_IMAGE = "textures/story/flower_closeup.png";
    public static final boolean USE_FLOWER_CLOSEUP_IMAGE = false;

    /** Lớp phủ kết thúc toàn màn hình. */
    public static final String WHITE_FLASH_IMAGE = "textures/story/white_flash.png";

    // ---- Đường dẫn asset: nhân vật Poynting ----
    public static final String POYNTING_CURSOR_IMAGE = "textures/story/poynting_cursor.png";

    // ---- Đường dẫn asset: font ----
    public static final String FONT_TTF = "fonts/caviar_dreams_vi.ttf";

    // ---- Đường dẫn asset: âm thanh ----
    public static final String SOUND_FAN = "audio/story/fan.ogg";
    public static final String SOUND_GLASS_CRACK = "audio/story/glass_crack.ogg";

    public static final List<String> AUDIO_PATHS = Collections.unmodifiableList(
            Arrays.asList(SOUND_FAN, SOUND_GLASS_CRACK));

    /** Toàn bộ asset đã thống nhất, để class nạp asset kiểm tra và báo đường dẫn còn thiếu. */
    public static final List<String> ALL_REQUIRED_ASSET_PATHS = Collections.unmodifiableList(
            Arrays.asList(
                    BLOOM_BASE_BACK_IMAGE, BLOOM_BASE_FRONT_IMAGE, BLOOM_CORE_IMAGE,
                    PETAL_IMAGE_PATHS.get(0), PETAL_IMAGE_PATHS.get(1), PETAL_IMAGE_PATHS.get(2),
                    PETAL_IMAGE_PATHS.get(3), PETAL_IMAGE_PATHS.get(4), PETAL_IMAGE_PATHS.get(5),
                    PETAL_IMAGE_PATHS.get(6), PETAL_IMAGE_PATHS.get(7), PETAL_IMAGE_PATHS.get(8),
                    PETAL_IMAGE_PATHS.get(9), PETAL_IMAGE_PATHS.get(10), PETAL_IMAGE_PATHS.get(11),
                    ROOM_OVERVIEW_IMAGE, ROOM_OVERVIEW_CRACK_01_IMAGE, ROOM_OVERVIEW_CRACK_02_IMAGE,
                    ROOM_OVERVIEW_BROKEN_IMAGE, WHITE_FLASH_IMAGE,
                    POYNTING_CURSOR_IMAGE,
                    FONT_TTF,
                    SOUND_FAN, SOUND_GLASS_CRACK));

    // ---- Fit ảnh vào khung (giữ nguyên tỷ lệ) ----
    // sourceWidth/sourceHeight chỉ dùng để lấy TỶ LỆ ảnh (ví dụ texture.getWidth()/getHeight());
    // kích thước hiển thị luôn lấy từ khung layout, không từ pixel gốc.

    /** Chiều rộng hiển thị khi fit TRỌN ảnh vào khung (contain): lọt hoàn toàn trong khung. */
    public static float fitWidth(float sourceWidth, float sourceHeight, float frameWidth, float frameHeight) {
        return Math.min(frameWidth, frameHeight * sourceWidth / sourceHeight);
    }

    /** Chiều cao hiển thị khi fit TRỌN ảnh vào khung (contain). */
    public static float fitHeight(float sourceWidth, float sourceHeight, float frameWidth, float frameHeight) {
        return Math.min(frameHeight, frameWidth * sourceHeight / sourceWidth);
    }

    /** Chiều rộng khi phủ KÍN khung (cover, giữ tỷ lệ): dùng cho lớp phủ toàn màn hình. */
    public static float coverWidth(float sourceWidth, float sourceHeight, float frameWidth, float frameHeight) {
        return Math.max(frameWidth, frameHeight * sourceWidth / sourceHeight);
    }

    /** Chiều cao khi phủ KÍN khung (cover, giữ tỷ lệ). */
    public static float coverHeight(float sourceWidth, float sourceHeight, float frameWidth, float frameHeight) {
        return Math.max(frameHeight, frameWidth * sourceHeight / sourceWidth);
    }
}
