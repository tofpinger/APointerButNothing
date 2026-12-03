package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.math.MathUtils;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Một tia laser cố định gồm cảnh báo, gây sát thương và tắt dần. */
final class STLaser {
    // Thông số và dữ liệu hình học của tia.
    // Hai đầu tia và độ rộng cố định; tuổi tia quyết định đang cảnh báo, hoạt động hay tắt dần.

    public static final int DAMAGE = 15;
    static final float WARNING_SECONDS = 0.8f;
    static final float DEFAULT_FADE_DURATION = 0.35f;

    public final float x1, y1, x2, y2;
    public final float width;
    private final float warningDuration, activeDuration, fadeDuration;
    private float age;

    // Khởi tạo và vòng đời tia laser.
    // Lưu hai đầu tia, độ rộng và thời lượng cảnh báo, hoạt động, tắt dần; update chỉ tăng tuổi tia.

    public STLaser(float x1, float y1, float x2, float y2, float width,
        float warningDuration, float activeDuration) {
        this(x1, y1, x2, y2, width, warningDuration, activeDuration, DEFAULT_FADE_DURATION);
    }

    STLaser(float x1, float y1, float x2, float y2, float width,
        float warningDuration, float activeDuration, float fadeDuration) {
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
        this.width = width;
        this.warningDuration = warningDuration;
        this.activeDuration = activeDuration;
        this.fadeDuration = fadeDuration;
    }

    public void update(float delta) {
        age += delta;
    }

    public void cancel() {
        age = warningDuration + activeDuration + fadeDuration;
    }

    public boolean isActive() {
        return age >= warningDuration && age < warningDuration + activeDuration;
    }

    public boolean isFinished() {
        return age >= warningDuration + activeDuration + fadeDuration;
    }

    // Va chạm khi tia đang hoạt động.
    // Tìm điểm gần nhất trên đoạn laser và so khoảng cách với nửa độ rộng cộng bán kính người chơi.

    public boolean hits(float x, float y, float radius) {
        if (!isActive()) return false;
        float dx = x2 - x1, dy = y2 - y1;
        float length2 = dx * dx + dy * dy;
        float t = length2 == 0f ? 0f : Math.max(0f, Math.min(1f,
            ((x - x1) * dx + (y - y1) * dy) / length2));
        float distanceX = x - (x1 + t * dx), distanceY = y - (y1 + t * dy);
        float reach = width / 2f + radius;
        return distanceX * distanceX + distanceY * distanceY <= reach * reach;
    }

    // Vẽ cảnh báo và tia thật bằng ShapeDrawer.
    // Cảnh báo là vùng mờ; tia thật ghép các lớp sáng và đầu tròn để không lộ đường nối ở giữa.

    public void draw(ShapeDrawer shapes) {
        if (age < warningDuration) {
            float pulse = 0.22f + 0.12f * (float)Math.sin(age * 15f);
            // Many rapid wave previews overlap; keep the lit front readable.
            if (activeDuration <= 0.12f && fadeDuration < DEFAULT_FADE_DURATION) pulse *= 0.25f;
            drawLayer(shapes, width, 1f, 0.08f, 0.08f, pulse);
        } else {
            float alpha = isActive() ? 1f : Math.max(0f,
                1f - (age - warningDuration - activeDuration) / fadeDuration);
            // Each layer has a bright core and thin outer glow with matching round ends.
            drawLayer(shapes, width + 6f, 1f, 0.02f, 0.02f, alpha * 0.16f);
            drawLayer(shapes, width, 0.82f, 0.015f, 0.02f, alpha);
            drawLayer(shapes, width * 0.72f, 1f, 0.34f, 0.28f, alpha);
            drawLayer(shapes, width * 0.34f, 1f, 0.94f, 0.9f, alpha);
        }
    }

    private void drawLayer(ShapeDrawer shapes, float layerWidth,
        float red, float green, float blue, float alpha) {
        shapes.setColor(red, green, blue, alpha);
        float radius = layerWidth / 2f;
        if (x1 == x2 && y1 == y2) {
            shapes.filledCircle(x1, y1, radius);
            return;
        }
        shapes.line(x1, y1, x2, y2, layerWidth);
        float direction = MathUtils.atan2(y2 - y1, x2 - x1);
        // Only the outward semicircles are filled, so transparent caps never
        // overlap the beam and leave a darker seam during warning or fade.
        shapes.sector(x1, y1, radius, direction + MathUtils.HALF_PI, MathUtils.PI);
        shapes.sector(x2, y2, radius, direction - MathUtils.HALF_PI, MathUtils.PI);
    }
}
