package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;
import com.tofpinger.apbn.APointerButNothing;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Tạo đạn từ pool, sinh họa tiết, cập nhật chuyển động và vẽ bằng ShapeDrawer. */
public class STBullet implements Pool.Poolable {
    // Thông số đạn và dữ liệu từng viên.
    // Bán kính vẽ khác bán kính va chạm; vị trí, vận tốc và cờ phân loại được reset khi trả về pool.

    public static final int DEFAULT_DAMAGE = 10;
    private static final float PLAYER_RADIUS = 3.5f;
    private static final float ENEMY_RADIUS = 9f;
    private static final float ENEMY_HITBOX_SCALE = 0.75f;

    public Vector2 pos = new Vector2();
    public Vector2 vel = new Vector2();
    public float scaleX = 1f;
    public float scaleY = 1f;
    public boolean alive = false;
    public boolean isPlayerBullet = false;
    // Boss tint is visual only; collision rules still use isPlayerBullet.
    public boolean isBossBullet = false;
    public int damage = DEFAULT_DAMAGE;

    // Vòng đời trong pool.
    // Reset vị trí, vận tốc, loại đạn và sát thương trước khi tái sử dụng đối tượng.

    @Override
    public void reset() {
        pos.set(0f, 0f);
        vel.set(0f, 0f);
        scaleX = 1f;
        scaleY = 1f;
        alive = false;
        isPlayerBullet = false;
        isBossBullet = false;
        damage = DEFAULT_DAMAGE;
    }

    // Tạo đạn và họa tiết.
    // Dùng vận tốc hoặc góc để sinh đạn đơn, loạt của người chơi, vòng tròn, xoắn và hình thoi.

    static void spawnVelocity(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
        float startX, float startY, float scaleX, float scaleY,
        float vx, float vy, boolean isPlayerBullet) {
        STBullet b = bulletPool.obtain();
        b.pos.set(startX, startY);
        b.vel.set(vx, vy);
        b.scaleX = scaleX;
        b.scaleY = scaleY;
        b.isPlayerBullet = isPlayerBullet;
        b.isBossBullet = false;
        b.damage = DEFAULT_DAMAGE;
        b.alive = true;

        activeBullets.add(b);
    }

    public static void spawnSingle(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
        float startX, float startY, float scaleX, float scaleY,
        float speed, boolean isPlayerBullet,
        float angle) {
        spawnVelocity(bulletPool, activeBullets, startX, startY, scaleX, scaleY,
            speed * MathUtils.cosDeg(angle), speed * MathUtils.sinDeg(angle), isPlayerBullet);
    }

    public static void spawn5Bullets(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
        float startX, float startY, float scaleX, float scaleY,
        float speed, boolean isPlayerBullet) {
        float angleStep = 15f;

        for (int i = 0; i < 5; ++i) {
            float angle = 60f + i * angleStep;

            spawnSingle(bulletPool, activeBullets, startX, startY, scaleX, scaleY,
                speed, isPlayerBullet, angle);
        }
    }

    public static void spawnRing(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
        float startX, float startY, float scaleX, float scaleY,
        float speed, boolean isPlayerBullet,
        float bulletNum, float sumAngle, float centerAngle) {
        float startAngle;
        float angleStep;

        if (sumAngle >= 360f) {
            angleStep = 360f/bulletNum;
            startAngle = centerAngle;
        } else {
            angleStep = (bulletNum > 1) ? sumAngle/(bulletNum - 1) : 0f;
            startAngle = centerAngle - sumAngle/2f;
        }

        for (int i = 0; i < bulletNum; ++i) {
            float angle = startAngle + i * angleStep;

            spawnSingle(bulletPool, activeBullets, startX, startY, scaleX, scaleY,
                speed, isPlayerBullet, angle);
        }
    }

    public static float spawnSpiral(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
        float startX, float startY, float scaleX, float scaleY,
        float speed, boolean isPlayerBullet,
        float sumAngle, float currentAngle, float angleStep, int armNum) {
        float armStep = sumAngle / armNum;      // sumAngle should be 360f

        for (int i = 0; i < armNum; ++i) {
            float angle = currentAngle + i * armStep;

            spawnSingle(bulletPool, activeBullets, startX, startY, scaleX, scaleY,
                speed, isPlayerBullet, angle);
        }

        return (currentAngle + angleStep) % sumAngle;
    }

    // Sample four straight edges in velocity space. Each outline expands in all directions
    // around the ship's center, so successive notes form concentric hollow diamonds.

    static void spawnDiamond(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
        float startX, float startY, float scaleX, float scaleY,
        float speed, int count, float width, float height) {
        for (int i = 0; i < count; i++) {
            float perimeter = i * 4f / count;
            // The horizontal coordinate follows 0, 1, 0, -1, 0 around the outline.
            float x = perimeter < 2f ? 1f - Math.abs(perimeter - 1f)
                : Math.abs(perimeter - 3f) - 1f;
            float y = Math.abs(perimeter - 2f) - 1f;
            float vx = x * speed * width;
            float vy = y * speed * height;
            spawnVelocity(bulletPool, activeBullets, startX, startY, scaleX, scaleY, vx, vy, false);
        }
    }

    // Chuyển động và kích thước va chạm.
    // Cập nhật vị trí, trả đạn ra ngoài màn hình về pool và suy ra hitbox từ kích thước vẽ.

    public static void updateBullets(Pool<STBullet> bulletPool, Array<STBullet> activeBullets, float delta) {
        for (int i = activeBullets.size - 1; i >= 0; --i) {
            STBullet b = activeBullets.get(i);
            if (!b.alive) continue;

            b.pos.mulAdd(b.vel, delta);

            final float epsilon = 50f;
            if (b.pos.y < -epsilon || b.pos.y > APointerButNothing.V_HEIGHT + epsilon || b.pos.x < -epsilon || b.pos.x > APointerButNothing.V_WIDTH + epsilon) {
                b.alive = false;
                activeBullets.removeIndex(i);
                bulletPool.free(b);
            }
        }
    }

    public float hitRadius() {
        return visualRadius() * (isPlayerBullet ? 1f : ENEMY_HITBOX_SCALE);
    }

    private float visualRadius() {
        float baseRadius = isPlayerBullet ? PLAYER_RADIUS : ENEMY_RADIUS;
        return baseRadius * Math.max(Math.abs(scaleX), Math.abs(scaleY));
    }

    // Vẽ hạt đạn bằng ShapeDrawer.
    // Ghép quầng sáng, viền màu và lõi sáng theo loại đạn của người chơi, tàu thường hoặc boss.

    public static void drawParticles(Array<STBullet> bullets, ShapeDrawer shapes) {
        for (STBullet bullet : bullets) {
            float r = bullet.visualRadius();
            float green = bullet.isPlayerBullet ? 0.85f : bullet.isBossBullet ? 0.72f : 0.12f;
            float blue = bullet.isPlayerBullet ? 1f : bullet.isBossBullet ? 0.22f : 0.08f;
            float red = bullet.isPlayerBullet ? 0.3f : 1f;
            shapes.setColor(red, green, blue, 0.12f);
            shapes.filledCircle(bullet.pos.x, bullet.pos.y, r + 3f);
            shapes.setColor(red, green, blue, 1f);
            shapes.filledCircle(bullet.pos.x, bullet.pos.y, r);
            float coreGreen = bullet.isPlayerBullet ? 1f : bullet.isBossBullet ? 0.95f : 0.65f;
            float coreBlue = bullet.isPlayerBullet ? 1f : bullet.isBossBullet ? 0.7f : 0.5f;
            shapes.setColor(1f, coreGreen, coreBlue, 1f);
            // The enemy's bright core marks the collision area; its colored rim and halo are visual.
            shapes.filledCircle(bullet.pos.x, bullet.pos.y, r * (bullet.isPlayerBullet ? 0.55f : ENEMY_HITBOX_SCALE));
        }
    }
}
