package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;

public class STEnemy implements Pool.Poolable {
    public enum EnemyType {
        METEOR_SMALL,
        METEOR_BIG,
        SHIP_REGULAR,
        SHIP_SPIRAL,
        BOSS
    }

    public Vector2 pos = new Vector2();
    public Vector2 vel = new Vector2();
    public float width = 48f;
    public float height = 48f;
    public float scaleX = 1f;
    public float scaleY = 1f;
    public float rotation = 0f;
    public float rotationSpeed = 0f;

    public EnemyType type;
    public int hp = 1;
    public int maxHp = 1;
    public int scoreValue = 100;
    public boolean alive = false;
    public float hitboxRadius = 20f;

    public float shootTimer = 0f;
    public float fireRate = 1.5f;
    public float spiralAngle = 0f;

    public TextureRegion region;

    @Override
    public void reset() {
        pos.set(0f, 0f);
        vel.set(0f, 0f);
        rotation = 0f;
        rotationSpeed = 0f;
        type = EnemyType.SHIP_REGULAR;
        hp = 1;
        maxHp = 1;
        scoreValue = 100;
        alive = false;
        hitboxRadius = 20f;
        shootTimer = 0f;
        fireRate = 1.5f;
        spiralAngle = 0f;
        region = null;
    }

    public static void spawnEnemy(Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
                                  float startX, float startY, float vx, float vy,
                                  EnemyType type, TextureRegion region) {
        STEnemy e = enemyPool.obtain();
        e.pos.set(startX, startY);
        e.vel.set(vx, vy);
        e.type = type;
        e.region = region;
        e.alive = true;
        e.width = region.getRegionWidth();
        e.height = region.getRegionHeight();

        switch (type) {
            case METEOR_BIG:
                e.hp = 5;
                e.scoreValue = 500;
                e.hitboxRadius = e.width * 0.4f;
                e.rotationSpeed = MathUtils.random(-90f, 90f);
                break;

            case METEOR_SMALL:
                e.hp = 1;
                e.scoreValue = 100;
                e.hitboxRadius = e.width * 0.35f;
                e.rotationSpeed = MathUtils.random(-180f, 180f);
                break;

            case SHIP_REGULAR:
                e.hp = 3;
                e.scoreValue = 300;
                e.fireRate = 1.2f;
                e.hitboxRadius = e.width * 0.35f;
                break;

            case SHIP_SPIRAL:
                e.hp = 8;
                e.scoreValue = 1000;
                e.fireRate = 0.08f;
                e.hitboxRadius = e.width * 0.4f;
                break;
        }

        activeEnemies.add(e);
    }


}
