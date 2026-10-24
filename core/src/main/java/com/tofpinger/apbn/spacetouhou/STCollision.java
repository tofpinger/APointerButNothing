package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;

public class STCollision {
    public static boolean isCircleColliding(float x1, float y1, float r1, float x2, float y2, float r2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        float dist2 = dx*dx + dy*dy;
        float minRadiusSum = r1 + r2;
        return dist2 <= (minRadiusSum * minRadiusSum);
    }

    // SLAVE (???) checkAllCollision
    public static void checkAllCollisions(STPlayerShip player,
                                          Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
                                          Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
                                          SpaceTouhouScreen screen) {
        checkPlayerBulletsVsEnemies(bulletPool, activeBullets, enemyPool, activeEnemies, screen);
        checkEnemyBulletsVsPlayer(player, bulletPool, activeBullets, screen);
        checkEnemiesVsPlayer(player, enemyPool, activeEnemies, screen);
    }

    // player bullets vs. enemies
    public static void checkPlayerBulletsVsEnemies(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
                                                   Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
                                                   SpaceTouhouScreen screen) {
        for (int i = activeBullets.size - 1; i >= 0; --i) {
            STBullet b = activeBullets.get(i);
            if (!b.alive || !b.isPlayerBullet) continue;

            float bulletRadius = Math.min(b.region.getRegionWidth()*b.scaleX, b.region.getRegionHeight()*b.scaleY)/2f;
            for (int j = activeEnemies.size - 1; j >= 0; --j) {
                STEnemy e = activeEnemies.get(j);
                if (!e.alive) continue;
                if (isCircleColliding(b.pos.x, b.pos.y, bulletRadius, e.pos.x, e.pos.y, e.hitboxRadius)) {
                    // retrieve bullet
                    b.alive = false;
                    activeBullets.removeIndex(i);
                    bulletPool.free(b);

                    // take out enemy's health
                    boolean destroyed = e.takeDamage(1);
                    // TODO: particle

                    // if enemy dies
                    if (destroyed) {
                        screen.addScore(e.scoreValue);
                        activeEnemies.removeIndex(j);
                        enemyPool.free(e);
                        // TODO: particle
                    }
                    break;
                }
            }
        }

    }

    // enemy bullets vs. player
    private static void checkEnemyBulletsVsPlayer(STPlayerShip player,
                                                Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
                                                SpaceTouhouScreen screen) {
        if (player.isInvincible()) return;

        for (int i = activeBullets.size - 1; i >= 0; --i) {
            STBullet b = activeBullets.get(i);
            if (!b.alive || b.isPlayerBullet) continue;

            float bulletRadius = Math.min(b.region.getRegionWidth() * b.scaleX, b.region.getRegionHeight() * b.scaleY)/2f;

            if (isCircleColliding(b.pos.x, b.pos.y, bulletRadius, player.pos.x, player.pos.y, player.hitboxRadius)) {
                b.alive = false;
                activeBullets.removeIndex(i);
                bulletPool.free(b);

                screen.takeDamage();
                player.triggerInvincibility();

                // TODO: particle
            }
        }
    }

    // enemy vs. player
    private static void checkEnemiesVsPlayer(STPlayerShip player,
                                            Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
                                            SpaceTouhouScreen screen) {
        if (player.isInvincible()) return;

        for (int i = activeEnemies.size - 1; i >= 0; --i) {
            STEnemy e = activeEnemies.get(i);
            if (!e.alive) continue;

            if (isCircleColliding(e.pos.x, e.pos.y, e.hitboxRadius, player.pos.x, player.pos.y, player.hitboxRadius)) {
                screen.takeDamage();
                player.triggerInvincibility();
                // TODO: particle

                if (e.type == STEnemy.EnemyType.METEOR_SMALL) {
                    e.alive = false;
                    activeEnemies.removeIndex(i);
                    enemyPool.free(e);
                }

                break;
            }
        }
    }
}
