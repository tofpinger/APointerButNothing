package com.tofpinger.apbn.intro;

import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;

/**
 * Poynting: nhân vật con trỏ trong game, biểu diễn bằng sprite từ poynting_cursor.png.
 * Đây KHÔNG phải con trỏ chuột của hệ điều hành và class này không đụng tới con trỏ thật.
 *
 * Quản lý vị trí (tâm sprite, toạ độ thế giới), kích thước, trạng thái (RESTING, HELD, FALLING,
 * THROWN), va chạm theo bounds của sprite và chuyển động đơn giản (trọng lực, nảy, ma sát nền).
 * Không đọc input, không phát âm thanh, không vẽ gì ngoài chính sprite ảnh.
 *
 * Dùng cho:
 * - FlowerPuzzle: placeAt, setSize, setVisible, setFlipX, containsPoint, render.
 * - InteractionController: grab, setHoldTarget, release, consumeDropped, getMode.
 * - EscapeSequence: setHoldTimeLimitEnabled, collideWith, launch, setGravityEnabled, stop,
 *   getBounds, getVelocityX/Y.
 *
 * Texture thuộc về AssetCatalog nên class không có gì phải dispose.
 */
public final class PoyntingCursor {

    public enum Mode {
        /** Đứng yên (hoặc chưa tương tác). */
        RESTING,
        /** Đang được nhấc/kéo theo con trỏ thật. */
        HELD,
        /** Đang rơi (thả nhẹ hoặc giữ quá lâu). */
        FALLING,
        /** Đang bay sau khi bị ném. */
        THROWN
    }

    // Vật lý theo thế giới 1920 x 1080 (các tốc độ/gia tốc đã nhân 1.5 so với bản 1280 x 720).
    public static final float GRAVITY = -2700f;
    /** Tốc độ bám theo con trỏ khi đang bị giữ (càng lớn càng sát). */
    public static final float HOLD_FOLLOW_RATE = 25f;
    /** Tốc độ thả tối thiểu để tính là ném; thấp hơn thì chỉ rơi. */
    public static final float THROW_MIN_SPEED = 225f;
    public static final float THROW_MAX_SPEED = 3300f;
    public static final float WALL_RESTITUTION = 0.45f;
    public static final float GROUND_RESTITUTION = 0.35f;
    /** Ma sát ngang khi chạm nền (1/giây). */
    public static final float GROUND_DRAG = 6f;
    /** Dưới tốc độ này coi như đã dừng. */
    public static final float REST_SPEED = 60f;
    /** Tốc độ va chạm tối thiểu để collideWith() báo là một lần va chạm. */
    public static final float MIN_IMPACT_SPEED = 375f;
    /** Bước thời gian tối đa mỗi lần update để chuyển động ổn định. */
    public static final float MAX_STEP_SECONDS = 1f / 30f;

    private static final float VELOCITY_SMOOTHING = 0.35f;

    private final Sprite sprite;
    /** Kích thước ảnh gốc, CHỈ dùng để lấy tỷ lệ khi fit vào khung; không phải kích thước hiển thị. */
    private final float sourceWidth;
    private final float sourceHeight;
    private final Rectangle bounds = new Rectangle();

    private float centerX;
    private float centerY;
    private float width;
    private float height;
    private float velocityX;
    private float velocityY;

    private float worldLeft = 0f;
    private float worldBottom = 0f;
    private float worldRight = GameConfig.WORLD_WIDTH;
    private float worldTop = GameConfig.WORLD_HEIGHT;

    private Mode mode = Mode.RESTING;
    private boolean visible = true;
    private boolean gravityEnabled = true;
    private boolean holdLimitEnabled = true;
    private float heldTime;
    private float grabOffsetX;
    private float grabOffsetY;
    private float holdTargetX;
    private float holdTargetY;
    private boolean dropped;

    public PoyntingCursor(AssetCatalog assets) {
        if (assets == null) {
            throw new IllegalArgumentException("PoyntingCursor: AssetCatalog không được null.");
        }
        Texture texture = assets.getTexture(GameConfig.POYNTING_CURSOR_IMAGE);
        sprite = new Sprite(texture);
        sourceWidth = texture.getWidth();
        sourceHeight = texture.getHeight();
        setFrame(GameConfig.POYNTING_CLOSE_WIDTH, GameConfig.POYNTING_CLOSE_HEIGHT);
    }

    // ------------------------------------------------------------------ vị trí, kích thước, hiển thị

    /** Đặt tâm sprite tại (x, y), xóa vận tốc và về RESTING. */
    public void placeAt(float x, float y) {
        centerX = x;
        centerY = y;
        velocityX = 0f;
        velocityY = 0f;
        mode = Mode.RESTING;
        heldTime = 0f;
        refreshBounds();
    }

    /**
     * Đặt kích thước bằng cách fit ảnh vào khung (giữ nguyên tỷ lệ, không kéo méo). Dùng
     * GameConfig.POYNTING_CLOSE_* ở cảnh cận và GameConfig.POYNTING_WIDE_* ở toàn cảnh.
     */
    public void setFrame(float frameWidth, float frameHeight) {
        if (frameWidth <= 0f || frameHeight <= 0f) {
            throw new IllegalArgumentException("PoyntingCursor: khung phải > 0.");
        }
        width = GameConfig.fitWidth(sourceWidth, sourceHeight, frameWidth, frameHeight);
        height = GameConfig.fitHeight(sourceWidth, sourceHeight, frameWidth, frameHeight);
        refreshBounds();
    }

    public void setSize(float newWidth, float newHeight) {
        if (newWidth <= 0f || newHeight <= 0f) {
            throw new IllegalArgumentException("PoyntingCursor: kích thước phải > 0.");
        }
        width = newWidth;
        height = newHeight;
        refreshBounds();
    }

    /** Vùng di chuyển của Poynting; cạnh dưới là mặt nền. Mặc định là toàn bộ thế giới GameConfig. */
    public void setWorldBounds(float left, float bottom, float right, float top) {
        if (right <= left || top <= bottom) {
            throw new IllegalArgumentException("PoyntingCursor: vùng thế giới không hợp lệ.");
        }
        worldLeft = left;
        worldBottom = bottom;
        worldRight = right;
        worldTop = top;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public boolean isVisible() {
        return visible;
    }

    public void setFlipX(boolean flip) {
        sprite.setFlip(flip, false);
    }

    public boolean isFlipX() {
        return sprite.isFlipX();
    }

    public float getX() {
        return centerX;
    }

    public float getY() {
        return centerY;
    }

    public float getWidth() {
        return width;
    }

    public float getHeight() {
        return height;
    }

    public float getVelocityX() {
        return velocityX;
    }

    public float getVelocityY() {
        return velocityY;
    }

    /** Bounds hiện tại của sprite (đối tượng nội bộ, chỉ đọc; không sửa). */
    public Rectangle getBounds() {
        return bounds;
    }

    // ------------------------------------------------------------------ trạng thái và tương tác

    public Mode getMode() {
        return mode;
    }

    /** Điểm (toạ độ thế giới) có nằm trong bounds của sprite không; luôn false khi sprite đang ẩn. */
    public boolean containsPoint(float x, float y) {
        return visible && bounds.contains(x, y);
    }

    public boolean overlaps(Rectangle other) {
        return visible && other != null && bounds.overlaps(other);
    }

    /**
     * Bắt đầu nhấc/kéo tại điểm con trỏ thật. Chỉ thành công khi đang hiện, không đang HELD
     * và con trỏ nằm trong bounds. Giữ nguyên độ lệch để sprite không bị giật.
     */
    public boolean grab(float pointerX, float pointerY) {
        if (!visible || mode == Mode.HELD || !bounds.contains(pointerX, pointerY)) {
            return false;
        }
        mode = Mode.HELD;
        heldTime = 0f;
        velocityX = 0f;
        velocityY = 0f;
        grabOffsetX = centerX - pointerX;
        grabOffsetY = centerY - pointerY;
        holdTargetX = centerX;
        holdTargetY = centerY;
        return true;
    }

    /** Cập nhật vị trí con trỏ thật khi đang HELD; sprite bám theo trong update(). */
    public void setHoldTarget(float pointerX, float pointerY) {
        if (mode != Mode.HELD) {
            return;
        }
        holdTargetX = pointerX + grabOffsetX;
        holdTargetY = pointerY + grabOffsetY;
    }

    /**
     * Thả Poynting đang HELD: đủ nhanh thì THROWN với vận tốc của con trỏ, ngược lại FALLING.
     * Không làm gì nếu không ở HELD. Trả về trạng thái sau khi thả.
     */
    public Mode release() {
        if (mode != Mode.HELD) {
            return mode;
        }
        float speed = (float) Math.sqrt(velocityX * velocityX + velocityY * velocityY);
        if (speed >= THROW_MIN_SPEED) {
            if (speed > THROW_MAX_SPEED) {
                float k = THROW_MAX_SPEED / speed;
                velocityX *= k;
                velocityY *= k;
            }
            mode = Mode.THROWN;
        } else {
            velocityX = 0f;
            velocityY = 0f;
            mode = Mode.FALLING;
        }
        return mode;
    }

    /** Phóng Poynting với vận tốc cho trước (ví dụ khi bị hất ra cửa sổ). Hủy việc đang giữ. */
    public void launch(float vx, float vy) {
        velocityX = vx;
        velocityY = vy;
        heldTime = 0f;
        mode = Mode.THROWN;
    }

    /** Dừng hẳn: vận tốc 0, về RESTING. */
    public void stop() {
        velocityX = 0f;
        velocityY = 0f;
        heldTime = 0f;
        mode = Mode.RESTING;
    }

    /** Bật/tắt trọng lực (tắt để Poynting lơ lửng một nhịp). */
    public void setGravityEnabled(boolean enabled) {
        this.gravityEnabled = enabled;
    }

    /**
     * Bật/tắt giới hạn thời gian nhấc (GameConfig.POYNTING_MAX_LIFT_SECONDS). Mặc định bật;
     * tắt khi người chơi cần giữ lâu để kéo và ném.
     */
    public void setHoldTimeLimitEnabled(boolean enabled) {
        this.holdLimitEnabled = enabled;
    }

    /** True đúng một lần sau khi Poynting bị rơi vì bị giữ quá lâu. */
    public boolean consumeDropped() {
        boolean result = dropped;
        dropped = false;
        return result;
    }

    // ------------------------------------------------------------------ va chạm

    /**
     * Va chạm với một hình chữ nhật (ví dụ bounds logic cửa sổ). Chỉ xét khi FALLING hoặc THROWN.
     * Nếu chồng lấn thì đẩy ra theo trục xuyên ít nhất và phản xạ vận tốc theo WALL_RESTITUTION.
     *
     * @return true nếu đó là một cú va chạm thật (tốc độ va >= MIN_IMPACT_SPEED); chạm nhẹ
     *         hoặc đang tựa vào thì chỉ bị đẩy ra và trả false
     */
    public boolean collideWith(Rectangle wall) {
        if (!visible || wall == null || (mode != Mode.FALLING && mode != Mode.THROWN)
                || !bounds.overlaps(wall)) {
            return false;
        }
        float overlapX = Math.min(bounds.x + bounds.width, wall.x + wall.width) - Math.max(bounds.x, wall.x);
        float overlapY = Math.min(bounds.y + bounds.height, wall.y + wall.height) - Math.max(bounds.y, wall.y);
        float impact;
        if (overlapX < overlapY) {
            float dir = (bounds.x + bounds.width * 0.5f) < (wall.x + wall.width * 0.5f) ? -1f : 1f;
            centerX += dir * overlapX;
            impact = velocityX * dir < 0f ? Math.abs(velocityX) : 0f;
            if (impact > 0f) {
                velocityX = -velocityX * WALL_RESTITUTION;
            }
        } else {
            float dir = (bounds.y + bounds.height * 0.5f) < (wall.y + wall.height * 0.5f) ? -1f : 1f;
            centerY += dir * overlapY;
            impact = velocityY * dir < 0f ? Math.abs(velocityY) : 0f;
            if (impact > 0f) {
                velocityY = -velocityY * WALL_RESTITUTION;
            }
        }
        refreshBounds();
        return impact >= MIN_IMPACT_SPEED;
    }

    // ------------------------------------------------------------------ cập nhật và vẽ

    public void update(float delta) {
        if (delta <= 0f) {
            return;
        }
        float dt = Math.min(delta, MAX_STEP_SECONDS);
        switch (mode) {
            case HELD:
                updateHeld(dt);
                break;
            case FALLING:
            case THROWN:
                updateFlight(dt);
                break;
            default:
                break;
        }
        refreshBounds();
    }

    /** Vẽ sprite nếu đang hiện. Gọi giữa batch.begin() và batch.end(). */
    public void render(SpriteBatch batch) {
        render(batch, 0f);
    }

    /** Tăng sáng ngay trên PNG nhân vật; không đổi kích thước, bounds hay con trỏ hệ điều hành. */
    public void render(SpriteBatch batch, float glowAlpha) {
        if (!visible) {
            return;
        }
        sprite.setBounds(bounds.x, bounds.y, bounds.width, bounds.height);
        sprite.setAlpha(1f);
        sprite.draw(batch);
        if (glowAlpha <= 0f) {
            return;
        }
        int src = batch.getBlendSrcFunc();
        int dst = batch.getBlendDstFunc();
        int srcAlpha = batch.getBlendSrcFuncAlpha();
        int dstAlpha = batch.getBlendDstFuncAlpha();
        try {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            sprite.setAlpha(MathUtils.clamp(glowAlpha, 0f, 1f));
            sprite.draw(batch);
        } finally {
            batch.setBlendFunctionSeparate(src, dst, srcAlpha, dstAlpha);
            sprite.setAlpha(1f);
        }
    }

    // ------------------------------------------------------------------ nội bộ

    private void updateHeld(float dt) {
        float k = 1f - (float) Math.exp(-HOLD_FOLLOW_RATE * dt);
        float newX = centerX + (holdTargetX - centerX) * k;
        float newY = centerY + (holdTargetY - centerY) * k;
        float halfW = width * 0.5f;
        float halfH = height * 0.5f;
        newX = MathUtils.clamp(newX, worldLeft + halfW, worldRight - halfW);
        newY = MathUtils.clamp(newY, worldBottom + halfH, worldTop - halfH);

        velocityX = MathUtils.lerp(velocityX, (newX - centerX) / dt, VELOCITY_SMOOTHING);
        velocityY = MathUtils.lerp(velocityY, (newY - centerY) / dt, VELOCITY_SMOOTHING);
        centerX = newX;
        centerY = newY;

        heldTime += dt;
        if (holdLimitEnabled && heldTime >= GameConfig.POYNTING_MAX_LIFT_SECONDS) {
            velocityX = 0f;
            velocityY = 0f;
            heldTime = 0f;
            mode = Mode.FALLING;
            dropped = true;
        }
    }

    private void updateFlight(float dt) {
        if (gravityEnabled) {
            velocityY += GRAVITY * dt;
        }
        centerX += velocityX * dt;
        centerY += velocityY * dt;

        float halfW = width * 0.5f;
        float halfH = height * 0.5f;

        if (centerX - halfW < worldLeft) {
            centerX = worldLeft + halfW;
            velocityX = -velocityX * WALL_RESTITUTION;
        } else if (centerX + halfW > worldRight) {
            centerX = worldRight - halfW;
            velocityX = -velocityX * WALL_RESTITUTION;
        }
        if (centerY + halfH > worldTop) {
            centerY = worldTop - halfH;
            velocityY = -velocityY * WALL_RESTITUTION;
        }

        boolean onGround = false;
        if (centerY - halfH <= worldBottom) {
            centerY = worldBottom + halfH;
            if (velocityY < 0f) {
                velocityY = -velocityY * GROUND_RESTITUTION;
            }
            if (Math.abs(velocityY) < REST_SPEED) {
                velocityY = 0f;
            }
            onGround = true;
        }
        if (onGround) {
            velocityX -= velocityX * Math.min(1f, GROUND_DRAG * dt);
            if (velocityY == 0f && Math.abs(velocityX) < REST_SPEED) {
                velocityX = 0f;
                mode = Mode.RESTING;
            }
        }
    }

    private void refreshBounds() {
        bounds.set(centerX - width * 0.5f, centerY - height * 0.5f, width, height);
    }
}
