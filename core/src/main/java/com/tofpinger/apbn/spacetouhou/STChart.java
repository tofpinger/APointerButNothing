package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.Pool;
import com.tofpinger.apbn.APointerButNothing;
import java.util.Arrays;

/** Đọc lịch nhạc để tạo đội hình, điều khiển tàu, phát đạn, laser và vật phẩm hồi máu. */
final class STChart {
    // Thông số và mã kiểu bắn dùng trong chart.
    // Tốc độ, mốc kết thúc, nhịp và khoảng nghỉ nằm ở đây; các bảng bên dưới dùng giây nhạc.

    private static final float SHIP_SPEED = 45f;
    private static final float CHART_DOCK_Y = 560f;
    private static final float CHART_RETREAT_SECONDS = 1.6f;
    private static final float CURTAIN_ROUTE_Y = 140f;
    private static final int CURTAIN_GAP_LANES = 3;
    private static final float SALVO_END = 69.833f;
    private static final float DIAMOND_END = 77.453f;
    private static final float DIAMOND_RETREAT_SECONDS = 1.2f;
    private static final float RIBBON_END = 88.496f;
    private static final float ROSETTE_END = 98.580f;
    private static final float RAID_END = 112.041f;
    private static final float RAID_SHIP_SPEED = 90f;
    private static final float RAID_LAST_ENTRY = 105.246f;
    private static final float RAID_EXIT_FIRE_END = RAID_LAST_ENTRY + 735f / RAID_SHIP_SPEED;
    private static final float BEAT_SECONDS = 60f / 193f;
    private static final float SPIRAL_TURN_BEATS = 8f;
    private static final float PATTERN_REST = BEAT_SECONDS * 3f;
    private static final float LATE_WINDOW = 0.2f;
    // Emit slightly before the note so bullets clear the overlaid ship hull on the note.
    private static final float SALVO_SHOT_LEAD = 0.085f;
    private static final float DIAMOND_SHOT_LEAD = 0.045f;
    private static final int CHART_STREAM = 0, CHART_AIMED = 1, CHART_FAN = 2,
        CHART_SPIRAL = 3, CHART_WEAVE = 4, CHART_LASER = 5, CHART_ARC = 6, CHART_CURTAIN = 7,
        CHART_BLOOM = 8, CHART_SALVO = 9, CHART_DIAMOND = 10, CHART_RIBBON = 11,
        CHART_ROSETTE = 12, CHART_ESCORT = 13, CHART_RAID = 14;
    // Phase 6: các nhóm nốt của giai điệu.
    // Mỗi dòng là các lần bắn trong một câu; cả câu giữ cùng hướng ngắm vào người chơi.

    private static final float[][] SALVO_PHRASES = {
        {61.433f, 61.583f, 61.893f, 62.053f},
        {62.373f, 62.673f, 62.833f},
        {63.138f, 63.298f, 63.623f},
        {64.543f, 64.708f, 65.008f},
        {65.163f, 65.628f, 65.788f},
        {66.108f, 66.408f, 66.563f},
        {67.488f, 67.648f, 67.803f},
        {68.118f, 68.273f, 68.593f},
        {68.893f, 69.053f, 69.513f}
    };
    private static final int RAID_TAP = 0, RAID_SLIDE = 1, RAID_STAIRS = 2,
        RAID_LEFT = 3, RAID_RIGHT = 4, RAID_LOOP = 5;
    // Phase 10: cử chỉ và các mốc bắn đo riêng theo nhạc.
    // Mỗi dòng bắt đầu bằng mã RAID_*, sau đó là giây nhạc; giữ cả nốt ba và các đoạn tăng tốc.

    private static final float[][] RAID_PHRASES = {
        {RAID_TAP, 99.160f, 99.261f, 99.361f, 99.452f,
         99.744f, 100.038f, 100.330f, 100.620f},
        {RAID_SLIDE, 100.912f, 101.061f, 101.206f, 101.351f, 101.492f, 101.641f},
        {RAID_TAP, 101.782f, 102.076f, 102.364f, 102.656f, 102.948f,
         103.234f, 103.524f, 103.810f, 104.094f, 104.196f, 104.291f,
         104.384f, 104.670f, 104.962f, 105.246f},
        {RAID_SLIDE, 105.532f, 105.681f, 105.826f, 105.966f, 106.111f, 106.256f},
        {RAID_STAIRS, 106.396f, 106.541f, 106.682f, 106.831f,
         106.971f, 107.116f, 107.261f, 107.401f},
        {RAID_LEFT, 107.540f, 107.691f, 107.831f, 107.976f,
         108.111f, 108.256f, 108.396f},
        {RAID_RIGHT, 108.674f, 108.821f, 108.961f, 109.106f,
         109.246f, 109.386f, 109.526f},
        {RAID_LOOP, 109.671f, 109.811f, 109.951f, 110.091f,
         110.221f, 110.366f, 110.506f, 110.646f, 110.786f, 110.926f,
         111.066f, 111.206f, 111.346f, 111.486f, 111.626f, 111.766f,
         111.901f, RAID_END, 112.181f, 112.321f}
    };
    // Cue suy ra từ RAID_PHRASES: [giây nhạc, mã cử chỉ, thứ tự nốt].
    // Đội hộ tống dùng các cue này, còn tàu xoắn giữa màn hình bắn liên tục.

    private static final float[][] RAID_CUES = createRaidCues();
    // Phân đoạn: [bắt đầu, kết thúc, tốc độ đạn, khoảng bắn mong muốn].
    // Phase 1 gồm bốn câu đầu; PHASE_FIRST_PHRASE quy đổi số phase người chơi sang chỉ số câu.

    private static final float[][] PHASES = {
        {3.161f, 6.371f, 190f, 0.13f},
        {6.371f, 9.691f, 150f, 0.22f},
        {9.691f, 13.261f, 160f, 0.22f},
        {13.261f, 16.841f, 160f, 0.078f},
        {16.841f, 27.401f, 180f, BEAT_SECONDS * 2f},
        {27.401f, 32.991f, 160f, BEAT_SECONDS / 2f},
        {35.633f, 44.963f, 170f, BEAT_SECONDS / 2f},
        {48.613f, 59.373f, 170f, BEAT_SECONDS / 2f},
        {60.813f, SALVO_END, 185f, BEAT_SECONDS / 2f},
        {69.833f, DIAMOND_END, 185f, BEAT_SECONDS / 2f},
        {78.694f, RIBBON_END, 185f, BEAT_SECONDS / 2f},
        {88.496f, ROSETTE_END, 185f, BEAT_SECONDS / 2f},
        {98.580f, RAID_END, 185f, BEAT_SECONDS / 2f},
        {STLaserChart.PHASE_11_START, STLaserChart.PHASE_11_END, 0f, 0f}
    };
    // Chỉ số câu đầu ứng với phase 1–11; boss là phase 12 trong STTransitions.
    private static final int[] PHASE_FIRST_PHRASE = {0, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13};
    // Các nốt nhấn của từng câu, tính bằng giây nhạc.
    // createShotTimes chia thêm nhịp giữa các nốt khi cần bắn liên tục; các câu đo riêng giữ nguyên cue.

    private static final float[][] ACCENTS = {
        {3.68f, 3.91f, 4.09f, 4.30f, 4.51f, 4.71f, 4.92f, 5.14f, 5.35f, 5.56f, 5.76f, 5.96f, 6.16f},
        {6.79f, 6.99f, 7.20f, 7.42f, 7.64f, 7.94f, 8.14f, 8.46f, 8.81f, 9.06f, 9.29f, 9.49f,
         9.691f, 10.001f, 10.301f},
        {10.316f, 10.626f, 10.946f, 11.246f, 11.566f, 11.876f, 12.186f, 12.496f, 12.806f,
         13.111f, 13.431f, 13.736f},
        {13.731f, 14.041f, 14.351f, 14.676f, 14.986f, 15.296f, 15.606f, 15.916f, 16.218f},
        {18.081f, 18.701f, 19.321f, 19.946f, 20.571f},
        {28.016f, 28.641f, 29.261f, 29.891f, 30.511f, 31.131f, 31.751f, 32.371f, 32.991f},
        {36.873f, 37.503f, 38.743f, 39.993f, 41.233f, 42.473f, 43.713f, 44.963f},
        // The rings keep an even cadence; the field lasers carry the intervening accents.
        {49.853f, 59.373f},
        // Explicit melody cues: do not interpolate extra ranks between these notes.
        flattenCues(SALVO_PHRASES),
        // Phase 7: paired TAP accents, then the changing single-TAP phrase.
        // The close 75.113/75.273 doublet is intentional. Leave the 77.5–78.6 break open.
        {70.293f, 70.613f, 70.923f, 71.233f, 71.698f, 72.163f,
         72.473f, 72.943f, 73.408f, 73.718f, 74.028f, 74.338f,
         74.803f, 75.113f, 75.273f, 75.733f, 76.043f, 76.358f,
         76.818f, 77.013f, 77.293f},
        // Phase 8: TAP staircase, then the separated HOLD attacks. The SLIDE opening
        // belongs to FIELD_LASERS; do not fill it with interpolated bullet volleys.
        {83.288f, 83.594f, 83.958f, 84.214f, 84.516f, 84.822f,
         85.122f, 85.430f, 85.736f, 85.888f, 86.348f, 86.968f,
         87.574f, 88.138f},
        // Phase 9: attacks measured in the music, with room for each SLIDE gesture.
        // The pair joins on the large central SLIDE; its final fans follow the double notes.
        {89.110f, 89.406f, 89.802f, 90.178f, 90.498f, 90.804f,
         91.102f, 91.404f, 91.706f, 92.016f, 92.472f, 92.778f,
         93.088f, 93.420f, 93.696f, 94.004f, 94.306f, 94.614f,
         94.922f, 95.226f, 95.536f, 95.838f, 96.306f, 96.758f,
         97.220f, 97.524f, 97.830f, 98.148f, 98.378f},
        cueTimes(RAID_CUES),
        {} // Phase 11 is driven entirely by field-laser cues.
    };
    // Đường khe né phase 4: [giây nhạc lúc đạn đến y=140, góc lệch so với hướng thẳng xuống].
    // Khe giữ bên phải, sang trái rồi trở về theo các mốc nhạc trong bảng.

    private static final float[][] CURTAIN_ROUTE = {
        {39.373f, 0f}, {39.993f, 10f}, {41.233f, 12f}, {42.473f, -10f},
        {43.713f, -12f}, {44.963f, 0f}, {46.203f, 8f}, {47.453f, 0f}
    };
    // Đường tàu đối xứng phase 8: [giây nhạc, khoảng cách từ mỗi tàu đến tâm màn hình].
    private static final float[][] RIBBON_ROUTE = {
        {83.288f, 280f}, {83.958f, 220f}, {84.516f, 160f},
        {85.122f, 220f}, {85.736f, 280f}, {86.348f, 210f},
        {86.968f, 260f}, {87.574f, 200f}, {88.138f, 260f}
    };
    // Đường tàu phase 9: [giây nhạc, x, y]; nội suy mượt để các họa tiết không bị tách rời.
    private static final float[][] ROSETTE_ROUTE = {
        {89.110f, 640f, 500f}, {90.022f, 720f, 500f}, {90.804f, 720f, 500f},
        {92.016f, 560f, 500f}, {92.778f, 560f, 500f}, {93.546f, 640f, 500f},
        {94.460f, 700f, 500f}, {95.226f, 580f, 500f}, {95.838f, 640f, 500f}
    };
    // Đội hình theo câu nhạc; mỗi dòng là một tàu:
    // [x, bắn đầu, hết motif, kiểu bắn, số viên, góc mở, góc lệch, HP, (tùy chọn) mỗi N nhịp].
    // Góc CHART_FAN tính cho mỗi cánh; CHART_CURTAIN tính số làn trước khi chừa khe né.
    // Spread xoắn âm đảo chiều quay; các motif đầu nghỉ ba beat trước khi lặp, tàu dừng sẽ rút ở mốc cuối.

    private static final float[][][] FORMATIONS = {
        { // Four ribbons open wide, then fold back with room to dodge between them.
            {640f, 3.68f, 6.16f, CHART_WEAVE, 4, 120f, 0f, 32}
        },
        { // Two seven-stream wings spread toward both edges, keeping a clear central corridor.
            {640f, 6.79f, 10.301f, CHART_FAN, 7, 72f, 0f, 32}
        },
        { // Three entrances follow successive accents, carrying continuous curved trails.
            {320f, 10.316f, 11.876f, CHART_STREAM, 1, 18f, 10f, 16},
            {640f, 11.566f, 13.111f, CHART_STREAM, 1, -20f, 0f, 16},
            {960f, 12.806f, 13.736f, CHART_STREAM, 1, 18f, -10f, 16}
        },
        { // One complete spiral turn, a short rest, then another complete turn.
            {640f, 13.731f, 16.218f, CHART_SPIRAL, 2, 360f, 0f, 32}
        },
        { // Two mirrored arches support three aimed volleys from the edge lasers.
            {120f, 18.081f, 27.401f, CHART_LASER, 0, 0f, 0f, 58},
            {1160f, 18.081f, 27.401f, CHART_LASER, 0, 0f, 0f, 58},
            {440f, 18.081f, 20.571f, CHART_ARC, 5, 120f, 0f, 35},
            {840f, 18.081f, 20.571f, CHART_ARC, 5, 120f, 0f, 35}
        },
        { // Phase 3: two mirrored spirals, with no additional center ship behind them.
            {400f, 28.016f, 30.961f, CHART_SPIRAL, 2, 360f, 0f, 32},
            {880f, 28.016f, 30.961f, CHART_SPIRAL, 2, -360f, 0f, 32}
        },
        { // Phase 4: twenty-two small bullets per beat; all three ships dock, then retreat together.
            {640f, 36.873f, 44.963f, CHART_CURTAIN, 25, 150f, 0f, 80, 2},
            {280f, 38.123f, 44.963f, CHART_AIMED, 1, 0f, 0f, 21, 8},
            {1000f, 39.993f, 44.963f, CHART_AIMED, 1, 0f, 0f, 21, 8}
        },
        { // Phase 5: separate, concentric sixteen-ray rings every four beats; no rotation.
            {380f, 49.853f, 59.373f, CHART_BLOOM, 16, 360f, 11.25f, 48, 8},
            {900f, 49.853f, 59.373f, CHART_BLOOM, 16, 360f, -11.25f, 48, 8}
        },
        { // Phase 6: one active attacker at a time; each arrowhead keeps the same aim for all ranks.
            {640f, 61.433f, 63.923f, CHART_SALVO, 7, 108f, 0f, 30},
            {400f, 64.543f, 66.883f, CHART_SALVO, 7, 108f, 0f, 28},
            {880f, 67.488f, SALVO_END, CHART_SALVO, 7, 108f, 0f, 28}
        },
        { // Phase 7: concentric diamond outlines expand around the stationary emitter.
            // Five dots per edge define the shape without closing the gaps between bullets.
            {640f, 70.293f, DIAMOND_END, CHART_DIAMOND, 20, 0f, 0f, 64}
        },
        { // Phase 8: the pair enters for TAP, weaving two readable four-strand ribbons.
            {360f, 83.288f, RIBBON_END, CHART_RIBBON, 4, 36f, 16f, 54},
            {920f, 83.288f, RIBBON_END, CHART_RIBBON, 4, 36f, -16f, 54}
        },
        { // Phase 9: evenly spaced rotating rings, without overlapping speed layers.
            {640f, 89.110f, 95.536f, CHART_ROSETTE, 16, 360f, 11.25f, 96},
            {400f, 95.838f, ROSETTE_END, CHART_ESCORT, 4, 60f, 14f, 34},
            {880f, 95.838f, ROSETTE_END, CHART_ESCORT, 4, 60f, -14f, 34}
        },
        { // Phase 10: the central ships use the same continuous spiral as earlier waves.
            // Escorts add only occasional single shots angled inward.
            // Ships descend throughout, continuing to shoot until they leave the playfield.
            {640f, 99.160f, 106.747f, CHART_RAID, 2, 360f, 0f, 44},
            {400f, 100.038f, 107.619f, CHART_RAID, 1, 0f, 14f, 24},
            {880f, 101.206f, 108.787f, CHART_RAID, 1, 0f, -14f, 24},
            {400f, 103.234f, 110.823f, CHART_RAID, 1, 0f, 14f, 20},
            {880f, 104.384f, 111.977f, CHART_RAID, 1, 0f, -14f, 20},
            {640f, 105.826f, RAID_EXIT_FIRE_END, CHART_RAID, 2, 360f, 0f, 32}
        },
        {} // No new ships or bullets during the laser-only section.
    };
    // Giây nhạc xuất hiện của từng tàu; thứ tự dòng và thành viên khớp với FORMATIONS.
    // Tàu mới vào đúng cue, độc lập với việc người chơi đã hạ các tàu trước hay chưa.

    private static final float[][] ENTRIES = {
        {3.161f},
        {6.371f},
        {9.691f, 10.946f, 12.186f},
        {13.261f},
        {16.841f, 16.841f, 16.841f, 16.841f},
        {27.401f, 27.401f},
        {35.633f, 37.503f, 39.373f},
        {48.613f, 48.613f},
        {60.813f, 63.923f, 66.883f},
        {69.833f},
        {82.678f, 82.678f},
        {88.496f, 95.226f, 95.226f},
        {98.580f, 99.452f, 100.620f, 102.656f, 103.810f, RAID_LAST_ENTRY},
        {}
    };
    private static final float[][] SHOT_TIMES = createShotTimes();
    private static final int LASER_FIRE = 0, LASER_EXIT = 1;
    // Laser trên tàu: [cue, câu nhạc, thành viên, lệnh, bật tia, tắt tia, độ rộng].
    // Mỗi cảnh báo ngắm lại người chơi; tàu rút sau lượt cuối theo các lệnh trong bảng.

    private static final float[][] LASER_CUES = {
        {19.321f - STLaser.WARNING_SECONDS, 4, 0, LASER_FIRE, 19.321f, 20.571f, 24f},
        {19.321f - STLaser.WARNING_SECONDS, 4, 1, LASER_FIRE, 19.321f, 20.571f, 24f},
        {22.431f - STLaser.WARNING_SECONDS, 4, 0, LASER_FIRE, 22.431f, 23.681f, 24f},
        {22.431f - STLaser.WARNING_SECONDS, 4, 1, LASER_FIRE, 22.431f, 23.681f, 24f},
        {25.541f - STLaser.WARNING_SECONDS, 4, 0, LASER_FIRE, 25.541f, 26.781f, 24f},
        {25.541f - STLaser.WARNING_SECONDS, 4, 1, LASER_FIRE, 25.541f, 26.781f, 24f},
        {27.401f, 4, 0, LASER_EXIT, 0f, 0f, 0f},
        {27.401f, 4, 1, LASER_EXIT, 0f, 0f, 0f}
    };
    // Laser toàn màn hình: [bật, tắt, x1, y1, x2, y2, độ rộng].
    // STLaserChart suy ra cảnh báo bằng STLaser.WARNING_SECONDS; dòng sinh thêm có thể chứa thời gian mờ.
    // Bảng gốc gồm các cổng phase 5 và tia ép phase 8; phase 10–11 được ghép bằng STLaserChart.

    private static final float[][] FIELD_LASERS = STLaserChart.appendPhases10And11(new float[][] {
        {52.273f, 52.893f, 200f, 800f, 200f, -80f, 32f},
        {52.273f, 52.893f, 640f, 800f, 640f, -80f, 36f},
        {52.273f, 52.893f, 1080f, 800f, 1080f, -80f, 32f},
        {52.273f, 52.893f, -80f, 430f, 1360f, 430f, 28f},
        {54.133f, 54.753f, 420f, 800f, 420f, -80f, 32f},
        {54.133f, 54.753f, 860f, 800f, 860f, -80f, 32f},
        {54.133f, 54.753f, -80f, 220f, 1360f, 220f, 28f},
        {54.133f, 54.753f, -80f, 500f, 1360f, 500f, 28f},
        {55.993f, 56.613f, 280f, 800f, 280f, -80f, 32f},
        {55.993f, 56.613f, 640f, 800f, 640f, -80f, 36f},
        {55.993f, 56.613f, 1000f, 800f, 1000f, -80f, 32f},
        {55.993f, 56.613f, -80f, 64f, 1360f, 64f, 40f},
        {57.863f, 58.483f, 420f, 800f, 420f, -80f, 32f},
        {57.863f, 58.483f, 860f, 800f, 860f, -80f, 32f},
        {57.863f, 58.483f, -80f, 180f, 1360f, 180f, 28f},
        {57.863f, 58.483f, -80f, 370f, 1360f, 370f, 28f},
        {58.793f, 59.373f, 640f, 800f, 640f, -80f, 36f},
        {58.793f, 59.373f, -80f, 140f, 1360f, 140f, 28f},
        {58.793f, 59.373f, -80f, 320f, 1360f, 320f, 28f},
        {58.793f, 59.373f, -80f, 500f, 1360f, 500f, 28f},
        // Phase 8: paired diagonal slashes answer the SLIDE gestures.
        {79.630f, 79.928f, 140f, 800f, 540f, -80f, 28f},
        {79.630f, 79.928f, 1140f, 800f, 740f, -80f, 28f},
        {80.228f, 80.534f, 440f, 800f, 840f, -80f, 28f},
        {80.228f, 80.534f, 840f, 800f, 440f, -80f, 28f},
        {80.838f, 81.146f, 740f, 800f, 1140f, -80f, 28f},
        {80.838f, 81.146f, 540f, 800f, 140f, -80f, 28f},
        // One mirrored pair activates per musical attack, from the outer edges inward.
        // Earlier pairs stay on until 83.594s, after the ships' first volley at 83.288s.
        // 80px spacing / 64px width closes the side gaps for the player's 18px hitbox;
        // the final pair leaves player centers between x=521 and x=759 (238px).
        {81.604f, 83.594f, 0f, 800f, 0f, -80f, 64f},
        {81.604f, 83.594f, 1280f, 800f, 1280f, -80f, 64f},
        {81.758f, 83.594f, 80f, 800f, 80f, -80f, 64f},
        {81.758f, 83.594f, 1200f, 800f, 1200f, -80f, 64f},
        {81.908f, 83.594f, 160f, 800f, 160f, -80f, 64f},
        {81.908f, 83.594f, 1120f, 800f, 1120f, -80f, 64f},
        {82.090f, 83.594f, 240f, 800f, 240f, -80f, 64f},
        {82.090f, 83.594f, 1040f, 800f, 1040f, -80f, 64f},
        {82.222f, 83.594f, 320f, 800f, 320f, -80f, 64f},
        {82.222f, 83.594f, 960f, 800f, 960f, -80f, 64f},
        {82.368f, 83.594f, 400f, 800f, 400f, -80f, 64f},
        {82.368f, 83.594f, 880f, 800f, 880f, -80f, 64f},
        {82.562f, 83.594f, 480f, 800f, 480f, -80f, 64f},
        {82.562f, 83.594f, 800f, 800f, 800f, -80f, 64f},
        // HOLD: keep a broad central opening below the crossing, with sparse ribbons.
        {86.348f, 87.882f, 750f, 800f, 330f, -80f, 32f},
        {86.348f, 87.882f, 530f, 800f, 950f, -80f, 32f},
    });
    // Hồi máu có lịch riêng: [giây nhạc, làn x], độc lập với vị trí người chơi và việc tàu còn sống.
    // Giữ năm item cũ, thêm ba item ở cuối phase 10 và hai mốc của trận boss; mỗi item hồi 20 HP.
    private static final float[][] HEALTH_CUES = {
        {9.691f, 640f}, {48.613f, 640f}, {60.813f, 640f},
        {69.833f, 640f}, {88.496f, 640f}, {105.826f, 640f},
        {STTransitions.BOSS_READY_TIME, 860f}, {160.363f, 420f}
    };
    // Dữ liệu tiến trình của lần chơi hiện tại.
    // Dùng pool và danh sách của screen; chỉ số next đánh dấu cue tiếp theo, ships giữ tàu theo slot.

    private final Pool<STEnemy> enemyPool;
    private final Array<STEnemy> activeEnemies;
    private final Pool<STBullet> bulletPool;
    private final Array<STBullet> activeBullets;
    private final Array<STLaser> lasers;
    private final Array<STHealthPickup> pickups;
    private final STEnemy[] ships = new STEnemy[shipCount()];
    private final int[] nextSpawn = new int[PHASES.length];
    private final int[] nextShot = new int[PHASES.length];
    private int nextLaserCue;
    private int nextFieldLaser;
    private int nextHealthCue;
    private TextureRegion straightRegion, patternRegion;

    // Khởi tạo và đặt lại tiến trình chart.
    // Nhận pool và danh sách dùng chung; khi nhảy phase thì bỏ qua các cue cũ thay vì phát lại.

    STChart(Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
        Array<STLaser> lasers, Array<STHealthPickup> pickups) {
        this.enemyPool = enemyPool;
        this.activeEnemies = activeEnemies;
        this.bulletPool = bulletPool;
        this.activeBullets = activeBullets;
        this.lasers = lasers;
        this.pickups = pickups;
    }

    void reset(TextureRegion straightRegion, TextureRegion patternRegion, float startTime) {
        this.straightRegion = straightRegion;
        this.patternRegion = patternRegion;
        Arrays.fill(ships, null);
        Arrays.fill(nextSpawn, 0);
        Arrays.fill(nextShot, 0);
        nextLaserCue = 0;
        nextFieldLaser = 0;
        nextHealthCue = 0;
        // Skip earlier phrases and warnings without replaying them or creating old enemies.
        for (int phase = 0; phase < PHASES.length; phase++) {
            if (PHASES[phase][0] < startTime) {
                nextSpawn[phase] = FORMATIONS[phase].length;
                nextShot[phase] = SHOT_TIMES[phase].length;
            }
        }
        while (nextLaserCue < LASER_CUES.length && LASER_CUES[nextLaserCue][0] < startTime) nextLaserCue++;
        while (nextFieldLaser < FIELD_LASERS.length && FIELD_LASERS[nextFieldLaser][0] < startTime) nextFieldLaser++;
        while (nextHealthCue < HEALTH_CUES.length && HEALTH_CUES[nextHealthCue][0] < startTime) nextHealthCue++;
    }

    static float phaseStartTime(int phase) {
        if (phase == 0) return 0f;
        if (phase == STTransitions.BOSS_PHASE) return STTransitions.BOSS_START_TIME;
        if (phase < 1 || phase > PHASE_FIRST_PHRASE.length) {
            throw new IllegalArgumentException("Test phase must be 0 (full song) or 1.." + STTransitions.BOSS_PHASE);
        }
        return PHASES[PHASE_FIRST_PHRASE[phase - 1]][0];
    }

    // Chạy chart theo đồng hồ bài nhạc.
    // Mỗi frame xử lý lượt vào, chuyển động, phát đạn và laser của các phase đã bắt đầu.

    // Lịch nhạc cố định: tàu cũ vẫn bắn khi đợt mới vào, việc hạ tàu không làm dời cue.
    void update(float musicSeconds, Vector2 playerPosition) {
        for (int phase = 0; phase < PHASES.length; phase++) {
            if (musicSeconds < PHASES[phase][0]) continue;
            float[][] formation = FORMATIONS[phase];
            if (formation.length == 0) continue;
            while (nextSpawn[phase] < formation.length) {
                int member = nextSpawn[phase];
                float entryTime = ENTRIES[phase][member];
                if (musicSeconds < entryTime) break;
                nextSpawn[phase]++;
                if (musicSeconds - entryTime > 1f) continue;
                spawnShip(phase, member, shipSlot(phase, member), musicSeconds);
            }
            updateMovement(phase, musicSeconds);
            updateShots(phase, musicSeconds, playerPosition);
        }
        updateShipLasers(musicSeconds, playerPosition);
        updateFieldLasers(musicSeconds);
        updateHealthPickups(musicSeconds);
    }

    // Tạo tàu từ dữ liệu đội hình.
    // Đọc một dòng FORMATIONS, chọn kiểu bắn, HP, slot và đường vào cho đúng thành viên của phase.

    private void spawnShip(int phase, int member, int slot, float chartSeconds) {
        float[] ship = FORMATIONS[phase][member];
        float x = ship[0], spread = ship[5], bulletSpeed = PHASES[phase][2];
        int pattern = (int)ship[3], count = (int)ship[4];
        float entryVelocityY = usesChartMovement(phase, pattern) ? 0f : -SHIP_SPEED;
        boolean raidSpiral = pattern == CHART_RAID && (member == 0 || member == FORMATIONS[phase].length - 1);
        STEnemy enemy;
        switch (pattern) {
            case CHART_FAN:
            case CHART_WEAVE:
            case CHART_ARC:
            case CHART_CURTAIN:
            case CHART_BLOOM:
            case CHART_SALVO:
            case CHART_DIAMOND:
            case CHART_RIBBON:
            case CHART_ROSETTE:
            case CHART_ESCORT:
                enemy = STEnemy.spawnRingEnemy(enemyPool, activeEnemies, x, 735f, 0f, entryVelocityY,
                    STEnemy.EnemyType.SHIP_RING,
                    pattern == CHART_SALVO || pattern == CHART_ESCORT ? straightRegion : patternRegion,
                    PHASES[phase][3], bulletSpeed, 1f, 1f,
                    pattern == CHART_CURTAIN ? 1 : count, spread, 0, 0f);
                break;
            case CHART_RAID:
                if (raidSpiral) {
                    float interval = BEAT_SECONDS / 4f;
                    float turn = 360f / (SPIRAL_TURN_BEATS * 4f);
                    enemy = STEnemy.spawnSpiralEnemy(enemyPool, activeEnemies, x, 735f, 0f, 0f,
                        STEnemy.EnemyType.SHIP_SPIRAL, patternRegion, interval, bulletSpeed, 1f, 1f,
                        count, turn, spread, 0, 0f);
                    // Changing the firing pattern keeps this chart ship's original reward.
                    enemy.scoreValue = STEnemy.RING_SCORE;
                    enemy.spiralAngle = 270f + ship[6];
                    // Automatic firing does not tick while the ship is above the screen.
                    float visibleAt = ENTRIES[phase][member]
                        + (735f - APointerButNothing.V_HEIGHT) / RAID_SHIP_SPEED;
                    enemy.shootTimer = interval + Math.max(chartSeconds, visibleAt) - ship[1] + SALVO_SHOT_LEAD;
                } else {
                    enemy = STEnemy.spawnRingEnemy(enemyPool, activeEnemies, x, 735f, 0f, 0f,
                        STEnemy.EnemyType.SHIP_RING, straightRegion, PHASES[phase][3], bulletSpeed,
                        1f, 1f, count, spread, 0, 0f);
                }
                break;
            case CHART_SPIRAL:
                // The first chapter rests after a complete turn; later spirals remain continuous.
                float fireRate = BEAT_SECONDS / 4f;
                float angleStep = Math.signum(spread) * 360f / (SPIRAL_TURN_BEATS * 4f);
                int volleysBeforeRest = phase < 4 ? Math.round(SPIRAL_TURN_BEATS * 4f) : 0;
                enemy = STEnemy.spawnSpiralEnemy(enemyPool, activeEnemies, x, 735f, 0f, -SHIP_SPEED,
                    STEnemy.EnemyType.SHIP_SPIRAL, patternRegion, fireRate, bulletSpeed, 1f, 1f,
                    count, angleStep, Math.abs(spread), volleysBeforeRest, phase < 4 ? PATTERN_REST : 0f);
                enemy.spiralAngle = 270f + ship[6];
                enemy.shootTimer = fireRate + chartSeconds - alignCue(phase, ship[1]);
                break;
            case CHART_LASER:
                enemy = STEnemy.spawnSingleEnemy(enemyPool, activeEnemies, x, 735f, 0f, 0f,
                    STEnemy.EnemyType.SHIP_STRAIGHT, patternRegion, 1f, bulletSpeed, 1f, 1f, 0, 0f);
                enemy.scoreValue = STEnemy.LASER_SHIP_SCORE;
                enemy.useChartLaserShip(slot, x, 560f, x < 640f ? -1f : 1f);
                break;
            default:
                enemy = STEnemy.spawnSingleEnemy(enemyPool, activeEnemies, x, 735f, 0f, entryVelocityY,
                    STEnemy.EnemyType.SHIP_STRAIGHT, straightRegion, PHASES[phase][3], bulletSpeed, 1f, 1f, 0, 0f);
                if (pattern == CHART_AIMED) enemy.useAimedFan(count, spread);
                break;
        }
        enemy.hp = (int)ship[7];
        enemy.minFireY = 0f;
        enemy.useChartShots(slot, pattern == CHART_SPIRAL || raidSpiral);
        ships[slot] = enemy;
    }

    // Di chuyển tàu theo mốc nhạc.
    // Nội suy đường vào, đường giữ vị trí hoặc rút lui; các tàu tự chạy vẫn do STEnemy cập nhật.

    private void updateMovement(int phase, float musicSeconds) {
        float[][] formation = FORMATIONS[phase];
        for (int member = 0; member < formation.length; member++) {
            float[] ship = formation[member];
            int pattern = (int)ship[3];
            if (!usesChartMovement(phase, pattern)) continue;
            int slot = shipSlot(phase, member);
            STEnemy enemy = ships[slot];
            if (enemy == null) continue;
            if (pattern == CHART_RAID) {
                float y = 735f - RAID_SHIP_SPEED * (musicSeconds - ENTRIES[phase][member]);
                enemy.moveChartShip(slot, ship[0], y);
                continue;
            }
            float entryTime = ENTRIES[phase][member];
            float arrivalTime = alignCue(phase, ship[1]) - shotLead(pattern);
            float retreatTime = alignCue(phase, ship[2]);
            float retreatDuration = pattern == CHART_DIAMOND ? DIAMOND_RETREAT_SECONDS : CHART_RETREAT_SECONDS;
            float retreatProgress = MathUtils.clamp((musicSeconds - retreatTime) / retreatDuration, 0f, 1f);
            float retreatEase = retreatProgress * retreatProgress * (3f - 2f * retreatProgress);
            // Lower the circular emitters so their upper semicircles remain visible.
            float dockY = CHART_DOCK_Y;
            if (pattern == CHART_BLOOM) dockY = 480f;
            float x = ship[0];
            if (pattern == CHART_RIBBON) {
                dockY = 540f;
                x = 640f + Math.signum(x - 640f) * routeValue(RIBBON_ROUTE, musicSeconds);
            }
            if (pattern == CHART_ROSETTE) {
                x = routeValue(ROSETTE_ROUTE, musicSeconds, 1);
                dockY = routeValue(ROSETTE_ROUTE, musicSeconds, 2);
            }
            float y = MathUtils.lerp(dockY, APointerButNothing.V_HEIGHT + 130f, retreatEase);
            if (musicSeconds < arrivalTime) {
                float progress = MathUtils.clamp((musicSeconds - entryTime) / (arrivalTime - entryTime), 0f, 1f);
                float eased = progress * progress * (3f - 2f * progress);
                y = MathUtils.lerp(735f, dockY, eased);
            }
            enemy.moveChartShip(slot, x, y);
        }
    }

    // Phát đạn theo từng cue của phase.
    // Chọn góc, số viên và kiểu họa tiết từ dữ liệu chart; giữ slot để không bắn nhầm tàu đã tái sử dụng.

    private void updateShots(int phase, float chartSeconds, Vector2 playerPosition) {
        int slotOffset = shipSlot(phase, 0);
        float[] accents = SHOT_TIMES[phase];
        float[][] formation = FORMATIONS[phase];
        // Keep the musical cue values for membership and aim groups; only advance emission.
        float shotClock = chartSeconds + shotLead((int)formation[0][3]);
        while (nextShot[phase] < accents.length && shotClock >= accents[nextShot[phase]]) {
            int shot = nextShot[phase]++;
            if (shotClock - accents[shot] > LATE_WINDOW) continue;
            for (int member = 0; member < formation.length; member++) {
                float[] ship = formation[member];
                // These ships have their own sustained stream or explicit beam cues.
                if ((int)ship[3] == CHART_SPIRAL || (int)ship[3] == CHART_LASER) continue;
                float cue = accents[shot];
                float firstShot = alignCue(phase, ship[1]);
                if (cue < firstShot) continue;
                if (usesChartMovement(phase, (int)ship[3]) && cue > alignCue(phase, ship[2])) continue;
                int shotStride = ship.length > 8 ? Math.max(1, (int)ship[8]) : 1;
                if (shotStride > 1 && Math.round((cue - firstShot) / PHASES[phase][3]) % shotStride != 0) continue;
                int slot = slotOffset + member;
                STEnemy enemy = ships[slot];
                if (enemy == null) continue;
                float duration = Math.max(0.001f, alignCue(phase, ship[2]) - firstShot);
                float elapsed = cue - firstShot;
                if (phase < 4) {
                    // Finish the shape before pausing, and start the next one at its beginning.
                    elapsed %= duration + PATTERN_REST;
                    if (elapsed > duration) continue;
                }
                float progress = elapsed / duration;
                float angle = ship[6], spread = ship[5];
                float wave = MathUtils.sin(progress * MathUtils.PI2);
                switch ((int)ship[3]) {
                    case CHART_SALVO:
                        enemy.fireChartAimedBurst(slot, salvoPhrase(cue), spread,
                            bulletPool, activeBullets, playerPosition);
                        continue;
                    case CHART_DIAMOND:
                        // Keep the outline centered on the ship and fill all four quadrants.
                        enemy.fireChartDiamond(slot, 1f, 1f,
                            bulletPool, activeBullets);
                        continue;
                    case CHART_RIBBON:
                        // Mirrored sweeps follow the moving ships; no player tracking or
                        // full-circle rotation can fold the paired fronts into a dense knot.
                        angle += Math.signum(angle) * wave * 12f;
                        break;
                    case CHART_ROSETTE:
                        // A small, constant turn per note forms clear curved spokes.
                        // Keep twelve rays after the opening, rather than dropping to six.
                        angle += shot * 5f;
                        enemy.fireChartSpread(slot, cue < 92.016f ? (int)ship[4] : 12,
                            spread, angle, bulletPool, activeBullets);
                        continue;
                    case CHART_RAID:
                        // The two central ships fire their own uninterrupted spirals.
                        if (member > 0 && member < formation.length - 1) {
                            fireRaidEscort(enemy, slot, shot, ship);
                        }
                        continue;
                    case CHART_STREAM:
                        angle += wave * spread;
                        break;
                    case CHART_WEAVE:
                        // Keep a small center gap when the ribbons fold back together.
                        spread *= 0.25f + 0.75f * Math.abs(MathUtils.cos(progress * MathUtils.PI2));
                        break;
                    case CHART_FAN:
                        float fanOpening = MathUtils.sin(progress * MathUtils.PI);
                        float wingSpread = spread * (0.85f + 0.15f * fanOpening);
                        // Anchor each inner edge 16 degrees away from the center lane.
                        float wingAngle = 16f + wingSpread / 2f;
                        enemy.fireChartVolley(slot, angle - wingAngle, wingSpread,
                            bulletPool, activeBullets, playerPosition);
                        enemy.fireChartVolley(slot, angle + wingAngle, wingSpread,
                            bulletPool, activeBullets, playerPosition);
                        continue;
                    case CHART_ARC:
                        // Equal-speed bullets form one curved front per two beats. The whole
                        // formation opens and folds together, preserving its left/right symmetry.
                        float turns = (cue - firstShot) / (BEAT_SECONDS * 8f);
                        spread *= 0.9f + 0.1f * MathUtils.cos(turns * MathUtils.PI2);
                        break;
                    case CHART_CURTAIN:
                        int lanes = (int)ship[4];
                        float laneStep = spread / (lanes - 1);
                        // Cue the gap at the lower playfield, compensating for the bullets' flight time.
                        float flightTime = Math.max(0f, enemy.pos.y - CURTAIN_ROUTE_Y) / PHASES[phase][2];
                        float gapAngle = curtainGapAngle(cue + flightTime);
                        gapAngle = curtainGapAngle(cue + flightTime / MathUtils.cosDeg(gapAngle));
                        int gapHalfWidth = CURTAIN_GAP_LANES / 2;
                        int gapLane = MathUtils.clamp(Math.round((gapAngle - angle + spread / 2f) / laneStep),
                            gapHalfWidth, lanes - 1 - gapHalfWidth);
                        // Keep the main corridor open, with room to dodge between the other streams too.
                        for (int lane = 0; lane < lanes; lane++) {
                            if (Math.abs(lane - gapLane) <= gapHalfWidth) continue;
                            enemy.fireChartVolley(slot, angle - spread / 2f + lane * laneStep, 0f,
                                bulletPool, activeBullets, playerPosition);
                        }
                        continue;
                    default:
                        break;
                }
                enemy.fireChartVolley(slot, angle, spread, bulletPool, activeBullets, playerPosition);
            }
        }
    }

    private void fireRaidEscort(STEnemy enemy, int slot, int shot, float[] ship) {
        float[] cue = RAID_CUES[shot];
        int gesture = (int)cue[1], note = (int)cue[2];
        boolean firstNote = Math.abs(cue[0] - ship[1]) < 0.001f;
        // Keep the measured musical accents, with space around the spiral trails.
        int stride = gesture == RAID_TAP ? 4 : 8;
        if (!firstNote && note % stride != 0) return;
        enemy.fireChartSpread(slot, (int)ship[4], ship[5], ship[6], bulletPool, activeBullets);
    }

    // Laser trên tàu và laser toàn màn hình.
    // Đọc lịch cảnh báo, bật tia, rút tàu và cập nhật tuổi laser theo thời gian nhạc đã trôi qua.

    private void updateShipLasers(float musicSeconds, Vector2 playerPosition) {
        while (nextLaserCue < LASER_CUES.length) {
            float[] cue = LASER_CUES[nextLaserCue];
            if (musicSeconds < cue[0]) return;
            nextLaserCue++;
            if (musicSeconds - cue[0] > LATE_WINDOW) continue;
            int slot = shipSlot((int)cue[1], (int)cue[2]);
            STEnemy enemy = ships[slot];
            if (enemy == null) continue;
            if ((int)cue[3] == LASER_EXIT) {
                enemy.exitChartLaser(slot);
            } else {
                enemy.fireChartLaser(slot, cue[6], Math.max(0f, cue[4] - musicSeconds),
                    cue[5] - cue[4], playerPosition, lasers);
            }
        }
    }

    private void updateFieldLasers(float musicSeconds) {
        while (nextFieldLaser < FIELD_LASERS.length &&
               musicSeconds >= FIELD_LASERS[nextFieldLaser][0]) {
            float[] cue = FIELD_LASERS[nextFieldLaser++];
            if (musicSeconds - cue[0] > LATE_WINDOW) continue;
            STLaser beam = new STLaser(cue[3], cue[4], cue[5], cue[6], cue[7],
                Math.max(0f, cue[1] - musicSeconds), cue[2] - cue[1],
                cue.length > 8 ? cue[8] : STLaser.DEFAULT_FADE_DURATION);
            lasers.add(beam);
        }
    }

    // Vật phẩm hồi máu từ chart.
    // Tạo item ở làn được chỉ định, có giới hạn cách mép; screen xử lý rơi, nhặt và cộng HP.

    private void updateHealthPickups(float musicSeconds) {
        while (nextHealthCue < HEALTH_CUES.length && musicSeconds >= HEALTH_CUES[nextHealthCue][0]) {
            float[] cue = HEALTH_CUES[nextHealthCue++];
            if (musicSeconds - cue[0] > LATE_WINDOW) continue;
            pickups.add(new STHealthPickup(MathUtils.clamp(cue[1], 40f, APointerButNothing.V_WIDTH - 40f),
                APointerButNothing.V_HEIGHT + 20f));
        }
    }

    // Tạo mốc bắn và đọc dữ liệu nhạc.
    // Nội suy các nhịp cần bắn dày, giữ nguyên các nốt đo riêng và tách cue theo câu nhạc.

    private static float[][] createShotTimes() {
        float[][] result = new float[ACCENTS.length][];
        for (int phase = 0; phase < ACCENTS.length; phase++) {
            float[] accents = ACCENTS[phase];
            FloatArray shots = new FloatArray();
            if (FORMATIONS[phase].length == 0) {
                result[phase] = new float[0];
                continue;
            }
            int primaryPattern = (int)FORMATIONS[phase][0][3];
            if (primaryPattern == CHART_SALVO || primaryPattern == CHART_DIAMOND
                || primaryPattern == CHART_RIBBON || primaryPattern == CHART_ROSETTE
                || primaryPattern == CHART_RAID) {
                result[phase] = accents.clone();
                continue;
            }
            for (int accent = 0; accent < accents.length - 1; accent++) {
                float start = accents[accent], end = accents[accent + 1];
                // Divide each musical interval evenly, so dense streams still land on every accent.
                int subdivisions = Math.max(1, Math.round((end - start) / PHASES[phase][3]));
                for (int step = 0; step < subdivisions; step++) {
                    addShotTime(shots, phase, MathUtils.lerp(start, end, step / (float)subdivisions));
                }
            }
            addShotTime(shots, phase, accents[accents.length - 1]);
            // Continue the stream until even an unshot ship has flown below the screen.
            float firingEnd = accents[accents.length - 1];
            for (int member = 0; member < FORMATIONS[phase].length; member++) {
                int pattern = (int)FORMATIONS[phase][member][3];
                if (pattern != CHART_LASER && pattern != CHART_SPIRAL && !usesChartMovement(phase, pattern)) {
                    float flightDuration = (735f + 100f) / SHIP_SPEED;
                    firingEnd = Math.max(firingEnd, ENTRIES[phase][member] + flightDuration);
                }
            }
            float nextShot = accents[accents.length - 1] + PHASES[phase][3];
            while (nextShot <= firingEnd) {
                addShotTime(shots, phase, nextShot);
                nextShot += PHASES[phase][3];
            }
            result[phase] = shots.toArray();
        }
        return result;
    }

    private static void addShotTime(FloatArray shots, int phase, float musicSeconds) {
        float cue = alignCue(phase, musicSeconds);
        // Two source accents can land on the same beat after retiming; fire that beat once.
        if (shots.isEmpty() || cue > shots.peek() + 0.0001f) shots.add(cue);
    }

    private static float alignCue(int phase, float musicSeconds) {
        // Preserve the accelerating intro and later measured notes, including offbeats.
        if (phase == 0 || phase >= 8) return musicSeconds;
        float tick = BEAT_SECONDS / 2f;
        float origin = PHASES[phase][0];
        return origin + Math.round((musicSeconds - origin) / tick) * tick;
    }

    private static float[][] createRaidCues() {
        Array<float[]> cues = new Array<>();
        for (float[] phrase : RAID_PHRASES) {
            for (int i = 1; i < phrase.length; i++) {
                cues.add(new float[] {phrase[i], phrase[0], i - 1});
            }
        }
        return cues.toArray(float[].class);
    }

    private static float[] cueTimes(float[][] cues) {
        float[] times = new float[cues.length];
        for (int i = 0; i < cues.length; i++) times[i] = cues[i][0];
        return times;
    }

    private static float[] flattenCues(float[][] phrases) {
        FloatArray cues = new FloatArray();
        for (float[] phrase : phrases) cues.addAll(phrase);
        return cues.toArray();
    }

    private static int salvoPhrase(float cue) {
        for (int phrase = SALVO_PHRASES.length - 1; phrase >= 0; phrase--) {
            if (cue >= SALVO_PHRASES[phrase][0]) return phrase;
        }
        return 0;
    }

    private static float shotLead(int pattern) {
        if (pattern == CHART_SALVO) return SALVO_SHOT_LEAD;
        if (pattern == CHART_DIAMOND) return DIAMOND_SHOT_LEAD;
        if (pattern == CHART_RIBBON) return SALVO_SHOT_LEAD;
        if (pattern == CHART_ROSETTE || pattern == CHART_ESCORT) return SALVO_SHOT_LEAD;
        if (pattern == CHART_RAID) return SALVO_SHOT_LEAD;
        return 0f;
    }

    // Tra cứu tàu và nội suy đường đi.
    // Xác định tàu do chart điều khiển, quy đổi phase/member sang slot và đọc giá trị giữa hai mốc đường đi.

    private static boolean usesChartMovement(int phase, int pattern) {
        return pattern == CHART_CURTAIN || pattern == CHART_BLOOM || pattern == CHART_SALVO || pattern == CHART_DIAMOND
            || pattern == CHART_RIBBON
            || pattern == CHART_ROSETTE || pattern == CHART_ESCORT
            || pattern == CHART_RAID
            || (phase == 6 && pattern == CHART_AIMED);
    }

    private static int shipCount() {
        int count = 0;
        for (float[][] formation : FORMATIONS) count += formation.length;
        return count;
    }

    private static int shipSlot(int phase, int member) {
        int slot = member;
        for (int i = 0; i < phase; i++) slot += FORMATIONS[i].length;
        return slot;
    }

    private static float curtainGapAngle(float arrivalSeconds) {
        return routeValue(CURTAIN_ROUTE, arrivalSeconds);
    }

    private static float routeValue(float[][] route, float musicSeconds) {
        return routeValue(route, musicSeconds, 1);
    }

    private static float routeValue(float[][] route, float musicSeconds, int component) {
        if (musicSeconds <= route[0][0]) return route[0][component];
        for (int cue = 1; cue < route.length; cue++) {
            float[] previous = route[cue - 1], next = route[cue];
            if (musicSeconds > next[0]) continue;
            float progress = (musicSeconds - previous[0]) / (next[0] - previous[0]);
            float eased = progress * progress * (3f - 2f * progress);
            return MathUtils.lerp(previous[component], next[component], eased);
        }
        return route[route.length - 1][component];
    }
}
