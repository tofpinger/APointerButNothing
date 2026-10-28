package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;
import com.tofpinger.apbn.APointerButNothing;

public class STBullet implements Pool.Poolable {
    public Vector2 pos = new Vector2();
    public Vector2 vel = new Vector2();
    public float angle = 0f;
    public float scaleX = 1f;
    public float scaleY = 1f;
    public boolean alive = false;
    public boolean isPlayerBullet = false;
    public TextureRegion region;

    @Override
    public void reset() {
        pos.set(0f, 0f);
        vel.set(0f, 0f);
        angle = 0f;
        scaleX = 1f;
        scaleY = 1f;
        alive = false;
        isPlayerBullet = false;
        region = null;
    }

    // Some spawning patterns
    public static void spawn5Bullets(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
                                     float startX, float startY, float scaleX, float scaleY,
                                     float speed, TextureRegion bulletRegion, boolean isPlayerBullet) {
        float angleStep = 15f;

        for (int i = 0; i < 5; ++i) {
            float angle = 60f + i * angleStep;

            STBullet b = bulletPool.obtain();
            b.pos.set(startX, startY);
            b.vel.x = speed * MathUtils.cosDeg(angle);
            b.vel.y = speed * MathUtils.sinDeg(angle);
            b.angle = angle;
            b.scaleX = scaleX;
            b.scaleY = scaleY;
            b.region = bulletRegion;
            b.isPlayerBullet = isPlayerBullet;
            b.alive = true;

            activeBullets.add(b);
        }
    }

    public static void spawnRing(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
                                 float startX, float startY, float scaleX, float scaleY,
                                 float speed, TextureRegion bulletRegion, boolean isPlayerBullet,
                                 float bulletNum, float sumAngle, float centerAngle
    ) {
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

            STBullet b = bulletPool.obtain();
            b.pos.set(startX, startY);
            b.vel.x = speed * MathUtils.cosDeg(angle);
            b.vel.y = speed * MathUtils.sinDeg(angle);
            b.angle = angle;
            b.scaleX = scaleX;
            b.scaleY = scaleY;
            b.region = bulletRegion;
            b.isPlayerBullet = isPlayerBullet;
            b.alive = true;

            activeBullets.add(b);
        }
    }

    public static float spawnSpiral(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
                                    float startX, float startY, float scaleX, float scaleY,
                                    float speed, TextureRegion bulletRegion, boolean isPlayerBullet,
                                    float sumAngle, float currentAngle, float angleStep, int armNum) {
        float armStep = sumAngle / armNum;      // sumAngle should be 360f

        for (int i = 0; i < armNum; ++i) {
            float angle = currentAngle + i * armStep;

            STBullet b = bulletPool.obtain();
            b.pos.set(startX, startY);
            b.vel.x = speed * MathUtils.cosDeg(angle);
            b.vel.y = speed * MathUtils.sinDeg(angle);
            b.angle = angle;
            b.scaleX = scaleX;
            b.scaleY = scaleY;
            b.region = bulletRegion;
            b.isPlayerBullet = isPlayerBullet;
            b.alive = true;

            activeBullets.add(b);
        }

        return (currentAngle + angleStep) % sumAngle;
    }

    public static void spawnSingle(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
                                    float startX, float startY, float scaleX, float scaleY,
                                    float speed, TextureRegion bulletRegion, boolean isPlayerBullet,
                                    float angle) {
        STBullet b = bulletPool.obtain();
        b.pos.set(startX, startY);
        b.vel.x = speed * MathUtils.cosDeg(angle);
        b.vel.y = speed * MathUtils.sinDeg(angle);
        b.angle = angle;
        b.scaleX = scaleX;
        b.scaleY = scaleY;
        b.region = bulletRegion;
        b.isPlayerBullet = isPlayerBullet;
        b.alive = true;

        activeBullets.add(b);
    }

    // Bullet handling
    public static void updateBullets(Pool<STBullet> bulletPool, Array<STBullet> activeBullets, float delta) {
        for (int i = activeBullets.size - 1; i >= 0; --i) {
            STBullet b = activeBullets.get(i);
            if (!b.alive) continue;

            b.pos.x += b.vel.x * delta;
            b.pos.y += b.vel.y * delta;

            final float epsilon = 50f;
            if (b.pos.y > APointerButNothing.V_HEIGHT + epsilon || b.pos.x < -epsilon || b.pos.x > APointerButNothing.V_WIDTH + epsilon) {
                b.alive = false;
                activeBullets.removeIndex(i);
                bulletPool.free(b);
            }
        }
    }

    public static void drawBullets(Pool<STBullet> bulletPool, Array<STBullet> activeBullets, SpriteBatch batch) {
        for (STBullet b : activeBullets) {
            if (b.region == null) continue;

            float width = b.region.getRegionWidth();
            float height = b.region.getRegionHeight();
            batch.draw(
                b.region,
                b.pos.x - width/2f, b.pos.y - height/2f,
                width/2f, height/2f,
                width, height,
                b.scaleX, b.scaleY, b.angle - 90f
            );
        }
    }
}
