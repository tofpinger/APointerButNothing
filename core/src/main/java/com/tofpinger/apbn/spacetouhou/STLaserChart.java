package com.tofpinger.apbn.spacetouhou;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Sinh lịch laser của phase 10–11; mọi mốc thời gian đều tính bằng giây nhạc. */
final class STLaserChart {
    // Mốc phân đoạn và kích thước pattern.
    // Thời gian tính bằng giây nhạc; độ rộng tia và biên ô giữa dùng hệ tọa độ gameplay 1280×720.

    static final float PHASE_11_START = 112.321f;
    static final float TECHNO_START = 122.719f;
    static final float FUNNEL_START = 117.346f;
    static final float PHASE_11_END = STTransitions.BOSS_START_TIME;
    static final float RIGHT_PRESSURE_END = 133.356f;
    static final float LEFT_PRESSURE_END = 137.411f;
    private static final float RIGHT_PRESSURE_START = 131.831f;
    private static final float LEFT_PRESSURE_START = 135.006f;
    private static final float BEAM_WIDTH = 26f;
    private static final float PRESSURE_WIDTH = 32f;
    private static final float DROP_BEAM_WIDTH = 36f;
    private static final float POCKET_LEFT = 512f, POCKET_BOTTOM = 232f;

    private STLaserChart() { }

    // Ghép lịch laser hoàn chỉnh.
    // Nhận cue cũ, thêm từng đoạn theo thứ tự nhạc, chuẩn hóa độ rộng đoạn drop và sắp theo thời gian cảnh báo.

    static float[][] appendPhases10And11(float[][] earlierCues) {
        List<float[]> cues = new ArrayList<>();
        for (float[] earlier : earlierCues) {
            addBeam(cues, earlier[0], earlier[1], earlier[2], earlier[3],
                earlier[4], earlier[5], earlier[6]);
        }
        appendPhase10(cues);
        appendOpeningGates(cues);
        appendOpeningRows(cues);
        appendOpeningDiagonals(cues);
        appendOpeningCrosses(cues);
        appendOpeningFunnel(cues);
        appendOpeningPocket(cues);
        appendTechnoGrid(cues);
        appendTechnoRails(cues);
        appendDiagonalLeadIn(cues);
        appendPressureSequence(cues);

        // Give the drop solid cell borders; earlier waves keep their own width.
        for (float[] cue : cues) {
            if (cue[1] >= TECHNO_START && cue[1] < PHASE_11_END) {
                cue[7] = Math.max(cue[7], DROP_BEAM_WIDTH);
            }
        }

        // Each ray previews for the same duration, even in a rapid staircase.
        cues.sort(Comparator.comparingDouble(cue -> cue[0]));
        return cues.toArray(new float[0][]);
    }

    // Phase 10: các lưới ô lớn.
    // Đặt từng đợt vào đúng nốt dưới đội tàu đang bắn xoắn, với độ lệch ô và thời gian giữ riêng.

    private static void appendPhase10(List<float[]> cues) {
        // Original six large-cell flashes under the descending spiral ships.
        float[] notes = {100.912f, 102.948f, 105.532f, 107.540f, 109.671f, 111.346f};
        float[] xOffsets = {320f, 240f, 80f, 320f, 240f, 80f};
        float[] yOffsets = {200f, 160f, 240f, 160f, 240f, 200f};
        float[] holds = {0.439f, 0.286f, 0.294f, 0.436f, 0.420f, 0.420f};
        for (int wave = 0; wave < notes.length; wave++) {
            addGrid(cues, notes[wave], holds[wave], 320f, xOffsets[wave], yOffsets[wave]);
        }
    }

    // Mốc lấy theo Melodiniq_riel; đồng hồ video CHUNITHM tham khảo = giây nhạc + 4,614.
    // Đầu phase 11: dẫn người chơi vào giữa.
    // Lần lượt tạo cổng, hàng ngang, đường chéo và sóng chữ nhật; mọi đợt đều dùng mốc nhạc cố định.

    private static void appendOpeningGates(List<float[]> cues) {
        // Mirrored gates approach the centre without closing the broad lane.
        float[] notes = {113.271f, 113.411f, 113.686f, 113.821f};
        float[] leftEdges = {96f, 208f, 320f, 432f};
        for (int wave = 0; wave < notes.length; wave++) {
            addVerticalChord(cues, notes[wave], 0.14f,
                leftEdges[wave], 1280f - 2f * leftEdges[wave], 2);
        }
    }

    private static void appendOpeningRows(List<float[]> cues) {
        float[] notes = {114.096f, 114.236f, 114.506f, 114.776f};
        float[] heights = {96f, 624f, 224f, 496f};
        for (int wave = 0; wave < notes.length; wave++) {
            addHorizontalChord(cues, notes[wave], 0.14f, heights[wave], 0f, 1);
        }
    }

    private static void appendOpeningDiagonals(List<float[]> cues) {
        // Two parallel rails tilt in alternating directions, leaving 400 px
        // between them instead of filling the screen with crossing stripes.
        float[] notes = {115.046f, 115.591f, 115.996f};
        for (int wave = 0; wave < notes.length; wave++) {
            float slope = wave % 2 == 0 ? 0.35f : -0.35f;
            for (float centreY : new float[] {160f, 560f}) {
                addBeam(cues, notes[wave], notes[wave] + 0.14f,
                    -80f, centreY - 720f * slope,
                    1360f, centreY + 720f * slope, BEAM_WIDTH);
            }
        }
    }

    private static void appendOpeningCrosses(List<float[]> cues) {
        // Move the intersection between opposite corners, away from the centre.
        addVerticalChord(cues, 116.406f, 0.14f, 320f, 0f, 1);
        addHorizontalChord(cues, 116.406f, 0.14f, 560f, 0f, 1);
        addVerticalChord(cues, 116.941f, 0.14f, 960f, 0f, 1);
        addHorizontalChord(cues, 116.941f, 0.14f, 160f, 0f, 1);
    }

    private static void appendOpeningFunnel(List<float[]> cues) {
        // Raise the floor, then light successive rays from both lower corners.
        // The 48 px pitch closes the passed lanes and guides the player above
        // y=217 and into x=505..775 before the first rectangular wave arrives.
        float releaseTime = 119.871f;
        float[] floor = {FUNNEL_START, 117.616f, 117.881f, 118.151f};
        for (int row = 0; row < floor.length; row++) {
            float y = 48f + row * 48f;
            addPulseBeam(cues, floor[row], releaseTime, -80f, y, 1360f, y);
        }
        float[] corners = {117.476f, 117.746f, 118.016f, 118.281f, 118.531f,
                           118.816f, 119.076f, 119.341f, 119.606f, 119.741f};
        for (int lane = 0; lane < corners.length; lane++) {
            float x = 48f + lane * 48f;
            addPulseBeam(cues, corners[lane], releaseTime, x, -80f, x, 800f);
            addPulseBeam(cues, corners[lane], releaseTime,
                1280f - x, -80f, 1280f - x, 800f);
        }
    }

    private static void appendOpeningPocket(List<float[]> cues) {
        // Fast attacks measured in the audio, matching the CHUNITHM note run.
        float[] notes = {120.001f, 120.136f, 120.266f, 120.401f, 120.531f,
                         120.666f, 120.796f, 120.926f, 121.056f, 121.186f,
                         121.316f, 121.446f, 121.576f, 121.706f, 121.836f,
                         121.971f, 122.111f, 122.231f, 122.361f, 122.491f, 122.616f};
        int frameCount = 12;
        int[] waveStarts = {0, 2, 6, 9};
        float innerLeft = POCKET_LEFT - PRESSURE_WIDTH / 2f;
        float innerBottom = POCKET_BOTTOM - PRESSURE_WIDTH / 2f;
        // Closely spaced fixed outlines carry short, overlapping light trails.
        // Restart outside on the third attack, then add two more musical waves.
        for (int wave = 0; wave < waveStarts.length; wave++) {
            for (int frame = 0; frame < frameCount; frame++) {
                float fireTime = notes[waveStarts[wave] + frame];
                float progress = frame / (frameCount - 1f);
                float left = 48f + (innerLeft - 48f) * progress;
                float bottom = 32f + (innerBottom - 32f) * progress;
                boolean lastPulse = wave == waveStarts.length - 1 && frame == frameCount - 1;
                float releaseTime = lastPulse ? TECHNO_START : fireTime + 0.09f;
                addRectangle(cues, fireTime, releaseTime, left, bottom);
            }
        }
    }

    // Đoạn techno: lưới, đường thẳng và ép hướng.
    // Dựng các pattern nối tiếp nhau; các hàm ép giữ tia cũ đến khi hết đoạn để chặn đường đã đi qua.

    private static void appendTechnoGrid(List<float[]> cues) {
        float[] notes = {TECHNO_START, 122.981f, 123.216f, 123.436f,
                         123.636f, 123.926f, 124.061f, 124.186f};
        for (int lane = 0; lane < 10; lane++) {
            float x = 64f + lane * 128f;
            addBeam(cues, notes[lane / 2], 124.280f, x, 800f, x, -80f, BEAM_WIDTH);
        }
        for (int row = 0; row < 6; row++) {
            float y = 40f + row * 128f;
            addBeam(cues, notes[5 + row / 2], 124.280f, -80f, y, 1360f, y, BEAM_WIDTH);
        }
    }

    private static void appendTechnoRails(List<float[]> cues) {
        float[] rows = {124.836f, 125.346f, 125.851f, 126.361f, 126.871f, 127.381f, 127.756f};
        for (int wave = 0; wave < rows.length; wave++) {
            addHorizontalChord(cues, rows[wave], 0.12f, 80f + (wave % 2) * 80f, 160f, 4);
        }
        float[] answers = {125.596f, 126.106f, 126.746f, 127.126f};
        for (float note : answers) {
            addVerticalChord(cues, note, 0.12f, 320f, 320f, 3);
        }
    }

    private static void appendDiagonalLeadIn(List<float[]> cues) {
        float[] rising = {128.776f, 129.411f, 130.051f};
        for (int wave = 0; wave < rising.length; wave++) {
            addDiagonalVolley(cues, rising[wave], 0.14f, true, wave == 1 ? 96f : 0f);
        }
        // The downward stripe accent introduces the pressure sequence.
        addDiagonalVolley(cues, 130.811f, 0.14f, false, 0f);
    }

    private static void appendPressureSequence(List<float[]> cues) {
        // The old downward-stripe passage now starts the right / left / centre
        // sequence. Pair adjacent rays on rapid attacks to accelerate the front.
        float[] right = {RIGHT_PRESSURE_START, 132.051f, 132.191f, 132.376f, 132.516f,
                         132.631f, 132.756f, 132.846f, 132.971f, 133.101f, 133.236f};
        addSidePressure(cues, right, RIGHT_PRESSURE_END, true);

        // Short accents fill the musical space while the player crosses back.
        // The previous bank has released before these active rails appear.
        addHorizontalChord(cues, 133.861f, 0.12f, 96f, 224f, 3);

        float[] left = {LEFT_PRESSURE_START, 135.256f, 135.516f, 135.771f, 136.021f,
                        136.276f, 136.531f, 136.656f, 136.911f, 137.161f, 137.291f};
        addSidePressure(cues, left, LEFT_PRESSURE_END, false);

        addVerticalChord(cues, 137.801f, 0.12f, 288f, 352f, 3);
        addHorizontalChord(cues, 138.181f, 0.12f, 144f, 224f, 3);
        addVerticalChord(cues, 138.566f, 0.12f, 448f, 384f, 2);

        float[] centre = {139.071f, 139.201f, 139.326f, 139.456f, 139.581f,
                          139.711f, 139.836f, 139.966f, 140.096f, 140.506f, 140.611f};
        for (int lane = 0; lane < centre.length; lane++) {
            addPressureRay(cues, centre[lane], 140.736f, lane * 48f);
            addPressureRay(cues, centre[lane], 140.736f, 1280f - lane * 48f);
        }
    }

    private static void addSidePressure(List<float[]> cues, float[] notes,
        float releaseTime, boolean pushRight) {
        int lane = 0;
        for (int attack = 0; attack < notes.length; attack++) {
            int rays = attack == 0 ? 1 : 2;
            for (int ray = 0; ray < rays; ray++) {
                float x = pushRight ? lane * 48f : 1280f - lane * 48f;
                addPressureRay(cues, notes[attack], releaseTime, x);
                lane++;
            }
        }
    }

    private static void addPressureRay(List<float[]> cues, float fireTime, float releaseTime, float x) {
        // The drop widens these rays to 36 px at 48 px pitch: 12 px slits
        // cannot fit the player's 18 px hitbox. Side pushes leave a quarter
        // of the screen; the last inward pair leaves a 266 px central lane.
        addBeam(cues, fireTime, releaseTime, x, 800f, x, -80f, PRESSURE_WIDTH);
    }

    // Các hình laser dùng lại trong chart.
    // Tạo khung chữ nhật, lưới ô, chùm ngang/dọc và đường chéo từ các tia kéo dài qua mép màn hình.

    private static void addRectangle(List<float[]> cues, float fireTime, float releaseTime,
        float left, float bottom) {
        float right = 1280f - left, top = 720f - bottom;
        float[][] edges = {{left, 800f, left, -80f}, {right, 800f, right, -80f},
                           {-80f, bottom, 1360f, bottom}, {-80f, top, 1360f, top}};
        for (float[] edge : edges) {
            addPulseBeam(cues, fireTime, releaseTime, edge[0], edge[1], edge[2], edge[3]);
        }
    }

    private static void addGrid(List<float[]> cues, float fireTime, float active,
        float cellSize, float offsetX, float offsetY) {
        for (float x = offsetX; x < 1280f; x += cellSize) {
            addBeam(cues, fireTime, fireTime + active, x, 800f, x, -80f, BEAM_WIDTH);
        }
        for (float y = offsetY; y <= 720f; y += cellSize) {
            addBeam(cues, fireTime, fireTime + active, -80f, y, 1360f, y, BEAM_WIDTH);
        }
    }

    private static void addVerticalChord(List<float[]> cues, float fireTime, float active,
        float firstX, float spacing, int count) {
        for (int lane = 0; lane < count; lane++) {
            float x = firstX + lane * spacing;
            if (x > 1280f) break;
            addBeam(cues, fireTime, fireTime + active, x, 800f, x, -80f, BEAM_WIDTH);
        }
    }

    private static void addHorizontalChord(List<float[]> cues, float fireTime, float active,
        float firstY, float spacing, int count) {
        for (int row = 0; row < count; row++) {
            float y = firstY + row * spacing;
            if (y > 720f) break;
            addBeam(cues, fireTime, fireTime + active, -80f, y, 1360f, y, BEAM_WIDTH);
        }
    }

    private static void addDiagonalVolley(List<float[]> cues, float fireTime, float active,
        boolean rising, float shift) {
        for (int lane = 0; lane < 11; lane++) {
            float offset = (rising ? -1240f : 40f) + lane * 192f + shift;
            float y1 = rising ? -80f + offset : 80f + offset;
            float y2 = rising ? 1360f + offset : -1360f + offset;
            addBeam(cues, fireTime, fireTime + active, -80f, y1, 1360f, y2, BEAM_WIDTH);
        }
    }

    // Đóng gói dữ liệu của một tia.
    // Mỗi dòng: thời gian cảnh báo, bật, tắt, x1, y1, x2, y2, độ rộng; cột cuối tùy chọn là thời gian mờ.

    private static void addBeam(List<float[]> cues, float fireTime, float releaseTime,
        float x1, float y1, float x2, float y2, float width) {
        cues.add(new float[] {fireTime - STLaser.WARNING_SECONDS,
            fireTime, releaseTime, x1, y1, x2, y2, width});
    }

    private static void addPulseBeam(List<float[]> cues, float fireTime, float releaseTime,
        float x1, float y1, float x2, float y2) {
        cues.add(new float[] {fireTime - STLaser.WARNING_SECONDS,
            fireTime, releaseTime, x1, y1, x2, y2, PRESSURE_WIDTH, 0.08f});
    }
}
