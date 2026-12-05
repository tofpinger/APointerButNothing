package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;

/** Xử lý va chạm, báo điểm và sát thương cho màn chơi, rồi trả đối tượng về pool. */
public class STCollision {
    // Sát thương khi hai tàu chạm nhau.
    // Đạn lấy damage từ STBullet; laser có mức sát thương riêng và được screen kiểm tra.

    private static final int CONTACT_DAMAGE = 20;

    // Thứ tự kiểm tra va chạm mỗi frame.
    // Xét đạn người chơi với tàu địch, đạn địch với người chơi, rồi va chạm giữa hai tàu.

    public static void checkAllCollisions(STPlayerShip player,
        Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        SpaceTouhouScreen screen) {
        checkPlayerBulletsVsEnemies(bulletPool, activeBullets, enemyPool, activeEnemies, screen);
        checkEnemyBulletsVsPlayer(player, bulletPool, activeBullets, screen);
        checkEnemiesVsPlayer(player, enemyPool, activeEnemies, screen);
    }

    // Đạn người chơi trúng tàu địch.
    // Mỗi viên chỉ tính một hit; báo điểm, hiệu ứng hạ tàu và trả đối tượng chết về pool.

    public static void checkPlayerBulletsVsEnemies(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        SpaceTouhouScreen screen) {
        for (int i = activeBullets.size - 1; i >= 0; --i) {
            STBullet b = activeBullets.get(i);
            if (!b.alive || !b.isPlayerBullet) continue;

            float bulletRadius = b.hitRadius();
            for (int j = activeEnemies.size - 1; j >= 0; --j) {
                STEnemy e = activeEnemies.get(j);
                if (!e.alive) continue;
                if (isCircleColliding(b.pos.x, b.pos.y, bulletRadius, e.pos.x, e.pos.y, e.hitboxRadius)) {
                    // A bullet scores one hit and returns to the pool.
                    b.alive = false;
                    activeBullets.removeIndex(i);
                    bulletPool.free(b);

                    boolean destroyed = e.takeDamage(1);
                    screen.scorePlayerHit(destroyed ? e.scoreValue : 0);

                    if (destroyed) {
                        screen.onEnemyDestroyed(e);
                        activeEnemies.removeIndex(j);
                        enemyPool.free(e);
                    }
                    break;
                }
            }
        }
    }

    // Đạn địch trúng hitbox người chơi.
    // Lấy sát thương trước khi trả đạn về pool, rồi kích hoạt khoảng bất tử để tránh trừ liên tiếp.

    private static void checkEnemyBulletsVsPlayer(STPlayerShip player,
        Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
        SpaceTouhouScreen screen) {
        if (player.isInvincible()) return;

        for (int i = activeBullets.size - 1; i >= 0; --i) {
            STBullet b = activeBullets.get(i);
            if (!b.alive || b.isPlayerBullet) continue;

            float bulletRadius = b.hitRadius();

            if (isCircleColliding(b.pos.x, b.pos.y, bulletRadius, player.pos.x, player.pos.y, player.hitboxRadius)) {
                int damage = b.damage;
                b.alive = false;
                activeBullets.removeIndex(i);
                bulletPool.free(b);

                screen.takeDamage(damage);
                player.triggerInvincibility();

                break; // One hit per invincibility window, even inside a dense volley.
            }
        }
    }

    // Người chơi va vào tàu địch.
    // Trừ sát thương tiếp xúc; thiên thạch nhỏ bị phá, còn các tàu khác tiếp tục tồn tại.

    private static void checkEnemiesVsPlayer(STPlayerShip player,
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        SpaceTouhouScreen screen) {
        if (player.isInvincible()) return;

        for (int i = activeEnemies.size - 1; i >= 0; --i) {
            STEnemy e = activeEnemies.get(i);
            if (!e.alive) continue;

            if (isCircleColliding(e.pos.x, e.pos.y, e.hitboxRadius, player.pos.x, player.pos.y, player.hitboxRadius)) {
                screen.takeDamage(CONTACT_DAMAGE);
                player.triggerInvincibility();

                if (e.type == STEnemy.EnemyType.METEOR_SMALL) {
                    e.alive = false;
                    screen.onEnemyDestroyed(e);
                    activeEnemies.removeIndex(i);
                    enemyPool.free(e);
                }

                break;
            }
        }
    }

    // Phép kiểm tra hai hitbox tròn.
    // So sánh bình phương khoảng cách tâm với tổng bán kính để tránh phải lấy căn bậc hai.

    public static boolean isCircleColliding(float x1, float y1, float r1, float x2, float y2, float r2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        float dist2 = dx*dx + dy*dy;
        float minRadiusSum = r1 + r2;
        return dist2 <= (minRadiusSum * minRadiusSum);
    }
}
