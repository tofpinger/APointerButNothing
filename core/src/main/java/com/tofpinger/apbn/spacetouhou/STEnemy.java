package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;
import com.tofpinger.apbn.APointerButNothing;

public class STEnemy implements Pool.Poolable {
    private static final int DEFAULT_MAX_BURST = 50;
    private static final float DEFAULT_REST_DURATION = 2f;

    public enum EnemyType {
        METEOR_SMALL,
        METEOR_BIG,
        SHIP_SPIRAL,
        SHIP_RING,
        SHIP_STRAIGHT,
        BOSS
    }

    private enum FiringPattern {
        NONE,
        SINGLE,
        RING,
        SPIRAL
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
    private FiringPattern firingPattern = FiringPattern.NONE;

    public TextureRegion enemyRegion;

    // The bullet type associated with that enemy
    public float bulletSpeed = 100f;
    public TextureRegion bulletRegion;
    public float bulletScaleX = 1f;
    public float bulletScaleY = 1f;
    public int bulletNum = 15;            // FOR RING ONLY
    public int bulletArmNum = 4;            // FOR SPIRAL ONLY
    public float bulletAngleStep = 15f;     // FOR SPIRAL ONLY
    public float bulletAngle = 0f;
    public float bulletSumAngle = 360f;

    public int burstCount = 0;
    public int maxBurst = DEFAULT_MAX_BURST;
    public float restTimer = 0f;
    public float restDuration = DEFAULT_REST_DURATION;

    @Override
    public void reset() {
        pos.set(0f, 0f);
        vel.set(0f, 0f);
        scaleX = 1f;
        scaleY = 1f;
        rotation = 0f;
        rotationSpeed = 0f;
        type = EnemyType.SHIP_STRAIGHT;
        hp = 1;
        maxHp = 1;
        scoreValue = 100;
        alive = false;
        hitboxRadius = 20f;
        shootTimer = 0f;
        fireRate = 1.5f;
        spiralAngle = 0f;
        firingPattern = FiringPattern.NONE;
        enemyRegion = null;

        bulletSpeed = 100f;
        bulletRegion = null;
        bulletScaleX = 1f;
        bulletScaleY = 1f;
        bulletNum = 15;            // FOR RING ONLY
        bulletArmNum = 4;            // FOR SPIRAL ONLY
        bulletAngleStep = 15f;     // FOR SPIRAL ONLY
        bulletAngle = 0f;
        bulletSumAngle = 360f;

        burstCount = 0;
        maxBurst = DEFAULT_MAX_BURST;
        restTimer = 0f;
        restDuration = DEFAULT_REST_DURATION;
    }

    // !!! MASTER spawnEnemy
    public static STEnemy spawnEnemy(
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        float startX, float startY, float vx, float vy,
        EnemyType type, TextureRegion enemyRegion, TextureRegion bulletRegion,
        int hp, int scoreValue, float hitboxRadius,
        float scaleX, float scaleY, float rotation, float rotationSpeed,
        float fireRate, float bulletSpeed,
        float bulletScaleX, float bulletScaleY,
        int bulletNum, int bulletArmNum, float bulletAngleStep, float bulletSumAngle, float bulletAngle,
        int burstCount, int maxBurst, float restTimer, float restDuration
    ) {
        STEnemy e = enemyPool.obtain();

        e.pos.set(startX, startY);
        e.vel.set(vx, vy);
        e.type = type;
        e.enemyRegion = enemyRegion;
        e.bulletRegion = bulletRegion;
        e.alive = true;

        e.width = (enemyRegion != null) ? enemyRegion.getRegionWidth() : 48f;
        e.height = (enemyRegion != null) ? enemyRegion.getRegionHeight() : 48f;

        e.hp = hp;
        e.maxHp = hp;
        e.scoreValue = scoreValue;
        e.hitboxRadius = hitboxRadius;

        e.scaleX = scaleX;
        e.scaleY = scaleY;
        e.rotation = rotation;
        e.rotationSpeed = rotationSpeed;

        e.fireRate = fireRate;
        e.shootTimer = 0f;
        e.spiralAngle = 0f;
        e.firingPattern = defaultFiringPattern(type);

        e.bulletSpeed = bulletSpeed;
        e.bulletScaleX = bulletScaleX;
        e.bulletScaleY = bulletScaleY;
        e.bulletNum = bulletNum;
        e.bulletArmNum = bulletArmNum;
        e.bulletAngleStep = bulletAngleStep;
        e.bulletSumAngle = bulletSumAngle;
        e.bulletAngle = bulletAngle;

        e.burstCount = burstCount;
        e.maxBurst = maxBurst;
        e.restTimer = restTimer;
        e.restDuration = restDuration;

        activeEnemies.add(e);
        return e;
    }

    private static FiringPattern defaultFiringPattern(EnemyType type) {
        switch (type) {
            case SHIP_STRAIGHT:
                return FiringPattern.SINGLE;
            case SHIP_RING:
            case BOSS:
                return FiringPattern.RING;
            case SHIP_SPIRAL:
                return FiringPattern.SPIRAL;
            default:
                return FiringPattern.NONE;
        }
    }

    // spawnEnemy overloads
    public static STEnemy spawnEnemy(Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
                                    float startX, float startY, float vx, float vy,
                                    EnemyType type, TextureRegion enemyRegion, TextureRegion bulletRegion) {
        return spawnEnemy(
            enemyPool, activeEnemies, startX, startY, vx, vy, type, enemyRegion, bulletRegion,
            DEFAULT_MAX_BURST, DEFAULT_REST_DURATION
        );
    }

    public static STEnemy spawnEnemy(Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
                                    float startX, float startY, float vx, float vy,
                                    EnemyType type, TextureRegion enemyRegion, TextureRegion bulletRegion,
                                    int maxBurst, float restDuration) {
        float width = (enemyRegion != null) ? enemyRegion.getRegionWidth() : 48f;

        // default
        int hp = 1;
        int score = 100;
        float hitbox = width * 0.35f;
        float rotSpeed = 0f;
        float fireRate = 1.5f;
        float bulletSpeed = 200f;
        int armNum = 4;
        float angleStep = 15f;

        switch (type) {
            case METEOR_BIG:
                hp = 50;
                score = 500;
                hitbox = width * 0.4f;
                rotSpeed = MathUtils.random(-90f, 90f);
                break;

            case METEOR_SMALL:
                hp = 10;
                score = 100;
                hitbox = width * 0.35f;
                rotSpeed = MathUtils.random(-180f, 180f);
                break;

            case SHIP_STRAIGHT:
                hp = 30;
                score = 300;
                fireRate = 1.2f;
                bulletSpeed = 250f;
                break;

            case SHIP_RING:
                hp = 30;
                score = 500;
                fireRate = 1.5f;
                bulletSpeed = 220f;
                break;

            case SHIP_SPIRAL:
                hp = 8000;
                score = 1000;
                fireRate = 0.08f;
                bulletSpeed = 200f;
                armNum = 4;
                angleStep = 15f;
                break;

            case BOSS:
                hp = 100;
                score = 10000;
                fireRate = 0.05f;
                bulletSpeed = 220f;
                armNum = 6;
                angleStep = 10f;
                break;
        }

        return spawnEnemy(
            enemyPool, activeEnemies,
            startX, startY, vx, vy,
            type, enemyRegion, bulletRegion,
            hp, score, hitbox,
            1f, 1f, 0f, rotSpeed,          // scaleX, scaleY, rotation, rotationSpeed
            fireRate, bulletSpeed,
            0.6f, 0.6f,                     // bulletScaleX, bulletScaleY
            15, armNum, angleStep, 360f, 0f, // bulletNum, bulletArmNum, bulletAngleStep, bulletSumAngle, bulletAngle
            0, maxBurst, 0f, restDuration
        );
    }

    // Override enemy scale and bullet speed.
    public static STEnemy spawnEnemy(Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
                                    float startX, float startY, float vx, float vy,
                                    EnemyType type, TextureRegion enemyRegion, TextureRegion bulletRegion,
                                    float scaleX, float scaleY, float bulletSpeed) {
        return spawnEnemy(
            enemyPool, activeEnemies, startX, startY, vx, vy, type, enemyRegion, bulletRegion,
            scaleX, scaleY, bulletSpeed, DEFAULT_MAX_BURST, DEFAULT_REST_DURATION
        );
    }

    public static STEnemy spawnEnemy(Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
                                    float startX, float startY, float vx, float vy,
                                    EnemyType type, TextureRegion enemyRegion, TextureRegion bulletRegion,
                                    float scaleX, float scaleY, float bulletSpeed,
                                    int maxBurst, float restDuration) {
        STEnemy e = spawnEnemy(
            enemyPool, activeEnemies, startX, startY, vx, vy, type, enemyRegion, bulletRegion,
            maxBurst, restDuration
        );
        e.scaleX = scaleX;
        e.scaleY = scaleY;
        e.bulletSpeed = bulletSpeed;
        return e;
    }

    // single/straight
    public static STEnemy spawnSingleEnemy(
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        float startX, float startY, float vx, float vy,
        EnemyType type, TextureRegion enemyRegion, TextureRegion bulletRegion,
        float fireRate, float bulletSpeed, float bulletScaleX, float bulletScaleY
    ) {
        return spawnSingleEnemy(
            enemyPool, activeEnemies, startX, startY, vx, vy, type, enemyRegion, bulletRegion,
            fireRate, bulletSpeed, bulletScaleX, bulletScaleY, DEFAULT_MAX_BURST, DEFAULT_REST_DURATION
        );
    }

    public static STEnemy spawnSingleEnemy(
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        float startX, float startY, float vx, float vy,
        EnemyType type, TextureRegion enemyRegion, TextureRegion bulletRegion,
        float fireRate, float bulletSpeed, float bulletScaleX, float bulletScaleY,
        int maxBurst, float restDuration
    ) {
        float width = (enemyRegion != null) ? enemyRegion.getRegionWidth() : 48f;

        STEnemy e = spawnEnemy(
            enemyPool, activeEnemies,
            startX, startY, vx, vy,
            type, enemyRegion, bulletRegion,
            3, 300, width * 0.35f,           // hp, scoreValue, hitboxRadius
            1f, 1f, 0f, 0f,                  // scaleX, scaleY, rotation, rotationSpeed
            fireRate, bulletSpeed,
            bulletScaleX, bulletScaleY,
            1, 1, 0f, 360f, 0f,              // bulletNum, bulletArmNum, bulletAngleStep, bulletSumAngle, bulletAngle
            0, maxBurst, 0f, restDuration
        );
        e.firingPattern = FiringPattern.SINGLE;
        return e;
    }

    // ring
    public static STEnemy spawnRingEnemy(
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        float startX, float startY, float vx, float vy,
        EnemyType type, TextureRegion enemyRegion, TextureRegion bulletRegion,
        float fireRate, float bulletSpeed, float bulletScaleX, float bulletScaleY,
        int bulletNum, float bulletSumAngle
    ) {
        return spawnRingEnemy(
            enemyPool, activeEnemies, startX, startY, vx, vy, type, enemyRegion, bulletRegion,
            fireRate, bulletSpeed, bulletScaleX, bulletScaleY, bulletNum, bulletSumAngle,
            DEFAULT_MAX_BURST, DEFAULT_REST_DURATION
        );
    }

    public static STEnemy spawnRingEnemy(
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        float startX, float startY, float vx, float vy,
        EnemyType type, TextureRegion enemyRegion, TextureRegion bulletRegion,
        float fireRate, float bulletSpeed, float bulletScaleX, float bulletScaleY,
        int bulletNum, float bulletSumAngle, int maxBurst, float restDuration
    ) {
        float width = (enemyRegion != null) ? enemyRegion.getRegionWidth() : 48f;

        STEnemy e = spawnEnemy(
            enemyPool, activeEnemies,
            startX, startY, vx, vy,
            type, enemyRegion, bulletRegion,
            5, 500, width * 0.4f,            // hp, scoreValue, hitboxRadius
            1f, 1f, 0f, 0f,                  // scaleX, scaleY, rotation, rotationSpeed
            fireRate, bulletSpeed,
            bulletScaleX, bulletScaleY,
            bulletNum, 1, 0f, bulletSumAngle, 0f, // bulletNum, bulletArmNum, bulletAngleStep, bulletSumAngle, bulletAngle
            0, maxBurst, 0f, restDuration
        );
        e.firingPattern = FiringPattern.RING;
        return e;
    }

    // spiral
    public static STEnemy spawnSpiralEnemy(
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        float startX, float startY, float vx, float vy,
        EnemyType type, TextureRegion enemyRegion, TextureRegion bulletRegion,
        float fireRate, float bulletSpeed, float bulletScaleX, float bulletScaleY,
        int bulletArmNum, float bulletAngleStep, float bulletSumAngle
    ) {
        return spawnSpiralEnemy(
            enemyPool, activeEnemies, startX, startY, vx, vy, type, enemyRegion, bulletRegion,
            fireRate, bulletSpeed, bulletScaleX, bulletScaleY,
            bulletArmNum, bulletAngleStep, bulletSumAngle,
            DEFAULT_MAX_BURST, DEFAULT_REST_DURATION
        );
    }

    public static STEnemy spawnSpiralEnemy(
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        float startX, float startY, float vx, float vy,
        EnemyType type, TextureRegion enemyRegion, TextureRegion bulletRegion,
        float fireRate, float bulletSpeed, float bulletScaleX, float bulletScaleY,
        int bulletArmNum, float bulletAngleStep, float bulletSumAngle,
        int maxBurst, float restDuration
    ) {
        float width = (enemyRegion != null) ? enemyRegion.getRegionWidth() : 48f;

        STEnemy e = spawnEnemy(
            enemyPool, activeEnemies,
            startX, startY, vx, vy,
            type, enemyRegion, bulletRegion,
            8, 1000, width * 0.4f,           // hp, scoreValue, hitboxRadius
            1f, 1f, 0f, 0f,                  // scaleX, scaleY, rotation, rotationSpeed
            fireRate, bulletSpeed,
            bulletScaleX, bulletScaleY,
            15, bulletArmNum, bulletAngleStep, bulletSumAngle, 0f, // bulletNum, bulletArmNum, bulletAngleStep, bulletSumAngle, bulletAngle
            0, maxBurst, 0f, restDuration
        );
        e.firingPattern = FiringPattern.SPIRAL;
        return e;
    }



    public static void updateEnemies(Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
                                     Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
                                     float delta) {
        for (int i = activeEnemies.size - 1; i >= 0; --i) {
            STEnemy e = activeEnemies.get(i);
            if (!e.alive) continue;

            e.pos.x += e.vel.x * delta;
            e.pos.y += e.vel.y * delta;
            e.rotation += e.rotationSpeed * delta;

            if (e.firingPattern != FiringPattern.NONE) {
                if (e.restTimer > 0f) {
                    e.restTimer = Math.max(0f, e.restTimer - delta);
                    if (e.restTimer == 0f) {
                        e.burstCount = 0;
                        e.shootTimer = 0f;
                    }
                } else {
                    e.shootTimer += delta;
                    if (e.shootTimer >= e.fireRate) {
                        e.shootTimer = 0f;

                        switch (e.firingPattern) {
                            case SINGLE:
                                STBullet.spawnSingle(
                                    bulletPool, activeBullets, e.pos.x, e.pos.y - e.height / 2f,
                                    e.bulletScaleX, e.bulletScaleY, e.bulletSpeed, e.bulletRegion, false,
                                    e.rotation + 270f
                                );
                                break;
                            case RING:
                                STBullet.spawnRing(
                                    bulletPool, activeBullets, e.pos.x, e.pos.y - e.height / 2f,
                                    e.bulletScaleX, e.bulletScaleY, e.bulletSpeed, e.bulletRegion, false,
                                    e.bulletNum, e.bulletSumAngle, e.rotation + 270f + e.bulletAngle
                                );
                                break;
                            case SPIRAL:
                                e.spiralAngle = STBullet.spawnSpiral(
                                    bulletPool, activeBullets, e.pos.x, e.pos.y,
                                    e.bulletScaleX, e.bulletScaleY, e.bulletSpeed, e.bulletRegion, false,
                                    e.bulletSumAngle, e.spiralAngle, e.bulletAngleStep, e.bulletArmNum
                                );
                                break;
                            default:
                                break;
                        }

                        e.burstCount++;
                        if (e.maxBurst > 0 && e.burstCount >= e.maxBurst) {
                            if (e.restDuration > 0f) {
                                e.restTimer = e.restDuration;
                            } else {
                                e.burstCount = 0;
                            }
                        }
                    }
                }
            }

            final float epsilon = 100f;
            if (e.pos.y < -epsilon || e.pos.y > APointerButNothing.V_HEIGHT + epsilon ||
                e.pos.x < -epsilon || e.pos.x > APointerButNothing.V_WIDTH + epsilon) {
                e.alive = false;
                activeEnemies.removeIndex(i);
                enemyPool.free(e);
            }
        }
    }

    public static void drawEnemies(Array<STEnemy> activeEnemies, SpriteBatch batch) {
        for (STEnemy e : activeEnemies) {
            if (!e.alive || e.enemyRegion == null) continue;

            batch.draw(e.enemyRegion,
                e.pos.x - e.width/2f, e.pos.y - e.height/2f,
                e.width/2, e.height/2,
                e.width, e.height,
                e.scaleX, e.scaleY,
                e.rotation);
        }
    }

    public boolean takeDamage(int amount) {
        hp -= amount;
        if (hp <= 0) {
            alive = false;
            return true;
        }
        return false;
    }
}
