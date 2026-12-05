package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.tofpinger.apbn.APointerButNothing;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Quản lý di chuyển, HP, bất tử tạm thời và hiển thị tàu cùng hitbox người chơi. */
public class STPlayerShip {
    // Thông số người chơi và trạng thái hiện tại.
    // Gồm HP tối đa, hồi máu, tốc độ, kích thước hình, bán kính hitbox và đồng hồ bất tử.

    public static final int MAX_HEALTH = 100;
    public static final int HEAL_AMOUNT = 20;
    public static final float BOOST_MULTIPLIER = 1.6f;
    private static final float INVINCIBLE_DURATION = 1.5f;

    public Vector2 pos = new Vector2();
    public float speed = 260f;
    public float width = 80f;
    public float height = 80f;
    public float hitboxRadius = 9f;
    private final TextureRegion region;
    private int health = MAX_HEALTH;
    private float invincibleTimer = 0f;

    // Khởi tạo và di chuyển.
    // Đọc WASD hoặc phím mũi tên, áp Shift tăng tốc, chuẩn hóa đường chéo và giới hạn trong màn hình.

    public STPlayerShip(float startX, float startY, TextureRegion region) {
        this.pos.set(startX, startY);
        this.region = region;
    }

    public void update(float delta) {
        float dx = 0f, dy = 0f;
        if (Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT)) dx--;
        if (Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) dx++;
        if (Gdx.input.isKeyPressed(Input.Keys.W) || Gdx.input.isKeyPressed(Input.Keys.UP)) dy++;
        if (Gdx.input.isKeyPressed(Input.Keys.S) || Gdx.input.isKeyPressed(Input.Keys.DOWN)) dy--;
        float moveSpeed = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)
            || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT) ? speed * BOOST_MULTIPLIER : speed;
        if (dx != 0f && dy != 0f) moveSpeed *= 0.70710678f;
        pos.add(dx * moveSpeed * delta, dy * moveSpeed * delta);

        // avoid getting out of screen
        pos.x = MathUtils.clamp(pos.x, width/2f, (float) APointerButNothing.V_WIDTH - width/2f);
        pos.y = MathUtils.clamp(pos.y, height/2f, (float) APointerButNothing.V_HEIGHT - height/2f);

        if (invincibleTimer > 0f) {
            invincibleTimer = Math.max(invincibleTimer - delta, 0f);
        }
    }

    // HP và bất tử tạm thời.
    // Giới hạn máu trong thang 0–100, xử lý hồi máu và đếm khoảng bảo vệ sau khi trúng đòn.

    public int getHealth() {
        return health;
    }

    public int takeDamage(int amount) {
        int lost = Math.min(health, Math.max(0, amount));
        health -= lost;
        return lost;
    }

    public int heal(int amount) {
        int restored = Math.min(MAX_HEALTH - health, Math.max(0, amount));
        health += restored;
        return restored;
    }

    public boolean isInvincible() {
        return invincibleTimer > 0f;
    }

    public void triggerInvincibility() {
        invincibleTimer = INVINCIBLE_DURATION;
    }

    // Hiển thị tàu, hitbox và màu HP.
    // Chọn màu thanh máu, nhấp nháy tàu khi bất tử và vẽ vòng neon quanh hitbox thực.

    public static Color healthColor(Color out, int health, float time) {
        if (health >= 70) return out.set(0.25f, 0.95f, 0.5f, 1f);
        if (health >= 40) return out.set(1f, 0.82f, 0.18f, 1f);
        if (health > 10) return out.set(1f, 0.4f, 0.08f, 1f);
        float brightness = health > 0 ? 0.65f + 0.35f * (float)Math.cos(time * Math.PI * 4) : 1f;
        return out.set(brightness, 0.06f, 0.08f, 1f);
    }

    public void draw(SpriteBatch batch) {
        if (health == 0) return;
        if (isInvincible() && (int)(invincibleTimer * 15) % 2 == 0) {
            return;
        }
        batch.draw(region, pos.x - width/2f, pos.y - height/2f, width, height);
    }

    public void drawHitbox(ShapeDrawer shapes) {
        if (health == 0) return;
        // A neon ring with a soft glow keeps the center hollow.
        shapes.setColor(0.85f, 0.2f, 1f, 0.25f);
        shapes.circle(pos.x, pos.y, hitboxRadius, 6f);
        shapes.setColor(1f, 0.6f, 0.95f, 1f);
        shapes.circle(pos.x, pos.y, hitboxRadius, 3f);
    }
}

/** Vật phẩm hồi máu dùng cùng screen; HP thực tế vẫn do STPlayerShip quản lý. */
final class STHealthPickup {
    // Dữ liệu và chuyển động của vật phẩm.
    // Lưu vị trí, rơi xuống theo delta và kiểm tra khoảng cách với hitbox người chơi.

    public final float x;
    public float y;

    public STHealthPickup(float x, float y) {
        this.x = x;
        this.y = y;
    }

    public void update(float delta) {
        y -= 85f * delta;
    }

    public boolean overlaps(float playerX, float playerY, float playerRadius) {
        float dx = x - playerX, dy = y - playerY;
        float reach = 18f + playerRadius;
        return dx * dx + dy * dy <= reach * reach;
    }

    // Vẽ biểu tượng hồi máu.
    // Ghép quầng sáng, vòng tròn và dấu cộng; chỉ dùng ShapeDrawer, không cần texture riêng.

    public void draw(ShapeDrawer shapes) {
        shapes.setColor(0.2f, 1f, 0.6f, 0.15f);
        shapes.filledCircle(x, y, 23f);
        shapes.setColor(0.3f, 1f, 0.65f, 0.9f);
        shapes.circle(x, y, 17f, 2f);
        shapes.setColor(0.8f, 1f, 0.9f, 1f);
        shapes.filledRectangle(x - 9f, y - 2.5f, 18f, 5f);
        shapes.filledRectangle(x - 2.5f, y - 9f, 5f, 18f);
    }
}
