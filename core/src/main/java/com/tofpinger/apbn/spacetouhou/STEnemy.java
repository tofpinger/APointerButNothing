package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;
import com.tofpinger.apbn.APointerButNothing;
import java.util.Random;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Quản lý tàu địch dùng pool: cấu hình, di chuyển, bắn đạn, laser và hành vi boss. */
public class STEnemy implements Pool.Poolable {
    // Các loại tàu và trạng thái hành vi.
    // EnemyType chọn cấu hình ban đầu; các enum còn lại chọn kiểu bắn, lượt boss và giai đoạn tàu laser.

    public enum EnemyType {
        SHIP_SPIRAL,
        SHIP_RING,
        SHIP_STRAIGHT,
        BOSS
    }

    private enum FiringPattern {
        NONE,
        SINGLE,
        RING,
        SPIRAL,
        AIMED_FAN
    }

    private enum BossAttack { SPIRAL, RINGS, FAN_WHEEL, DOUBLE_SPIRAL, DOUBLE_RINGS, SPIRAL_FANS }
    private enum LaserPhase { ENTERING, FIRING, EXITING }

    // HP, điểm thưởng và thông số mặc định.
    // Một viên đạn người chơi gây 1 HP; điểm hạ tàu được cộng thêm ngoài điểm từng hit.

    static final int STRAIGHT_HP = 24, STRAIGHT_SCORE = 30_000;
    static final int RING_HP = 40, RING_SCORE = 60_000;
    static final int SPIRAL_HP = 45, SPIRAL_SCORE = 70_000;
    static final int LASER_SHIP_SCORE = 100_000;
    static final int BOSS_HP = 220;

    private static final int DEFAULT_MAX_BURST = 50;
    private static final float DEFAULT_REST_DURATION = 2f;
    private static final float BOSS_REVEAL_HOLD_SECONDS = 0.55f;
    private static final float BOSS_MIN_X = 280f, BOSS_MAX_X = 1000f;
    private static final float BOSS_MIN_Y = 460f, BOSS_MAX_Y = 610f;

    // Vị trí, hình dáng và trạng thái chiến đấu.
    // Gồm vận tốc, tỷ lệ hình, HP, điểm thưởng, hitbox và trạng thái bắn dùng chung cho các loại tàu.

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
    public int scoreValue = 100;
    public boolean alive = false;
    public float hitboxRadius = 20f;

    public float shootTimer = 0f;
    public float fireRate = 1.5f;
    // Charted ships can stop firing before reaching the player's space.
    public float minFireY = Float.NEGATIVE_INFINITY;
    private int chartSlot = -1;
    private boolean chartAutomaticShots;
    private int chartAimBurst = -1;
    public float spiralAngle = 0f;
    private FiringPattern firingPattern = FiringPattern.NONE;

    public TextureRegion enemyRegion;

    // Cấu hình viên đạn: tốc độ, tỷ lệ, số viên, số nhánh và các góc của họa tiết.
    public float bulletSpeed = 100f;
    public float bulletScaleX = 1f;
    public float bulletScaleY = 1f;
    public int bulletNum = 15;            // Ring and aimed fan
    public int bulletArmNum = 4;            // Spiral
    public float bulletAngleStep = 15f;     // Spiral
    public float bulletAngle = 0f;
    public float bulletSumAngle = 360f;

    public int burstCount = 0;
    // Set maxBurst to 0 for a continuous stream with no scheduled rest.
    public int maxBurst = DEFAULT_MAX_BURST;
    public float restTimer = 0f;
    public float restDuration = DEFAULT_REST_DURATION;

    // Trạng thái riêng của boss: kiểu bắn, bộ ngẫu nhiên và đường đi giữa hai điểm.
    private BossAttack bossAttack;
    private Random bossRandom;
    private Vector2 bossMoveStart;
    private Vector2 bossWaypoint;
    private float bossMoveTime, bossMoveDuration, bossAttackTime, bossRevealRemaining;

    // Trạng thái tàu laser: giai đoạn, điểm dừng, hướng rút và tia thuộc về tàu.
    private LaserPhase laserPhase;
    private float laserDockX, laserDockY, laserExitDirection;
    private STLaser laserBeam;

    // Reset và các hàm tạo tàu.
    // Khởi tạo toàn bộ trạng thái dùng pool, rồi áp cấu hình đạn đơn, vòng tròn hoặc xoắn.

    @Override
    public void reset() {
        cancelLaserBeam();
        laserPhase = null;
        bossAttack = null;
        bossRandom = null;
        bossMoveStart = null;
        bossWaypoint = null;
        bossMoveTime = bossMoveDuration = bossAttackTime = bossRevealRemaining = 0f;
        pos.set(0f, 0f);
        vel.set(0f, 0f);
        scaleX = 1f;
        scaleY = 1f;
        rotation = 0f;
        rotationSpeed = 0f;
        type = EnemyType.SHIP_STRAIGHT;
        hp = 1;
        scoreValue = 100;
        alive = false;
        hitboxRadius = 20f;
        shootTimer = 0f;
        fireRate = 1.5f;
        minFireY = Float.NEGATIVE_INFINITY;
        chartSlot = -1;
        chartAutomaticShots = false;
        chartAimBurst = -1;
        spiralAngle = 0f;
        firingPattern = FiringPattern.NONE;
        enemyRegion = null;

        bulletSpeed = 100f;
        bulletScaleX = 1f;
        bulletScaleY = 1f;
        bulletNum = 15;            // Ring and aimed fan
        bulletArmNum = 4;            // Spiral
        bulletAngleStep = 15f;     // Spiral
        bulletAngle = 0f;
        bulletSumAngle = 360f;

        burstCount = 0;
        maxBurst = DEFAULT_MAX_BURST;
        restTimer = 0f;
        restDuration = DEFAULT_REST_DURATION;
    }

    // Khởi tạo chung cho ba kiểu tàu; các hàm bên dưới đặt họa tiết bắn tương ứng.
    private static STEnemy spawnEnemy(
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        float startX, float startY, float vx, float vy,
        EnemyType type, TextureRegion enemyRegion,
        int hp, int scoreValue, float hitboxScale,
        float fireRate, float bulletSpeed,
        float bulletScaleX, float bulletScaleY,
        int bulletNum, int bulletArmNum, float bulletAngleStep, float bulletSumAngle,
        int maxBurst, float restDuration) {
        STEnemy e = enemyPool.obtain();

        e.pos.set(startX, startY);
        e.vel.set(vx, vy);
        e.type = type;
        e.enemyRegion = enemyRegion;
        e.alive = true;

        e.width = (enemyRegion != null) ? enemyRegion.getRegionWidth() : 48f;
        e.height = (enemyRegion != null) ? enemyRegion.getRegionHeight() : 48f;

        e.hp = hp;
        e.scoreValue = scoreValue;
        e.hitboxRadius = e.width * hitboxScale;

        e.scaleX = e.scaleY = 1f;
        e.rotation = e.rotationSpeed = 0f;

        e.fireRate = fireRate;
        e.shootTimer = 0f;
        e.spiralAngle = 0f;

        e.bulletSpeed = bulletSpeed;
        e.bulletScaleX = bulletScaleX;
        e.bulletScaleY = bulletScaleY;
        e.bulletNum = bulletNum;
        e.bulletArmNum = bulletArmNum;
        e.bulletAngleStep = bulletAngleStep;
        e.bulletSumAngle = bulletSumAngle;
        e.bulletAngle = 0f;

        e.burstCount = 0;
        e.maxBurst = maxBurst;
        e.restTimer = 0f;
        e.restDuration = restDuration;

        activeEnemies.add(e);
        return e;
    }

    // Tàu bắn đơn.
    public static STEnemy spawnSingleEnemy(
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        float startX, float startY, float vx, float vy,
        EnemyType type, TextureRegion enemyRegion,
        float fireRate, float bulletSpeed, float bulletScaleX, float bulletScaleY,
        int maxBurst, float restDuration) {
        STEnemy e = spawnEnemy(
            enemyPool, activeEnemies,
            startX, startY, vx, vy,
            type, enemyRegion,
            STRAIGHT_HP, STRAIGHT_SCORE, 0.35f,
            fireRate, bulletSpeed,
            bulletScaleX, bulletScaleY,
            1, 1, 0f, 360f,
            maxBurst, restDuration
        );
        e.firingPattern = FiringPattern.SINGLE;
        return e;
    }

    // Tàu bắn vòng và quạt.
    public static STEnemy spawnRingEnemy(
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        float startX, float startY, float vx, float vy,
        EnemyType type, TextureRegion enemyRegion,
        float fireRate, float bulletSpeed, float bulletScaleX, float bulletScaleY,
        int bulletNum, float bulletSumAngle, int maxBurst, float restDuration) {
        STEnemy e = spawnEnemy(
            enemyPool, activeEnemies,
            startX, startY, vx, vy,
            type, enemyRegion,
            RING_HP, RING_SCORE, 0.4f,
            fireRate, bulletSpeed,
            bulletScaleX, bulletScaleY,
            bulletNum, 1, 0f, bulletSumAngle,
            maxBurst, restDuration
        );
        e.firingPattern = FiringPattern.RING;
        return e;
    }

    // Tàu bắn xoắn.
    public static STEnemy spawnSpiralEnemy(
        Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        float startX, float startY, float vx, float vy,
        EnemyType type, TextureRegion enemyRegion,
        float fireRate, float bulletSpeed, float bulletScaleX, float bulletScaleY,
        int bulletArmNum, float bulletAngleStep, float bulletSumAngle,
        int maxBurst, float restDuration) {
        STEnemy e = spawnEnemy(
            enemyPool, activeEnemies,
            startX, startY, vx, vy,
            type, enemyRegion,
            SPIRAL_HP, SPIRAL_SCORE, 0.4f,
            fireRate, bulletSpeed,
            bulletScaleX, bulletScaleY,
            15, bulletArmNum, bulletAngleStep, bulletSumAngle,
            maxBurst, restDuration
        );
        e.firingPattern = FiringPattern.SPIRAL;
        return e;
    }

    // Cấu hình quạt đạn ngắm vào người chơi.
    // Chọn số viên và góc mở; bộ bắn tự động sẽ dùng cấu hình này khi đến lượt.

    public void useAimedFan(int count, float spread) {
        firingPattern = FiringPattern.AIMED_FAN;
        bulletNum = count;
        bulletSumAngle = spread;
    }

    // Sát thương và cập nhật mỗi frame.
    // Đánh dấu tàu chết, hủy laser liên quan, rồi cập nhật chuyển động và bắn của tàu còn sống.

    public boolean takeDamage(int amount) {
        hp -= amount;
        if (hp <= 0) {
            alive = false;
            cancelLaserBeam();
            bossAttack = null;
            return true;
        }
        return false;
    }

    public static void updateEnemies(Pool<STEnemy> enemyPool, Array<STEnemy> activeEnemies,
        Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
        float delta, Vector2 target) {
        for (int i = activeEnemies.size - 1; i >= 0; --i) {
            STEnemy e = activeEnemies.get(i);
            if (!e.alive) continue;

            float shootingDelta = delta;
            if (e.laserPhase != null) {
                e.updateLaserShip(delta);
            } else if (e.bossAttack != null) {
                shootingDelta = e.updateBoss(delta);
            } else {
                e.pos.x += e.vel.x * delta;
                e.pos.y += e.vel.y * delta;
            }
            e.rotation += e.rotationSpeed * delta;

            e.updateShooting(bulletPool, activeBullets, shootingDelta, target);

            final float epsilon = 100f;
            if (e.pos.y < -epsilon || e.pos.y > APointerButNothing.V_HEIGHT + epsilon ||
                e.pos.x < -epsilon || e.pos.x > APointerButNothing.V_WIDTH + epsilon) {
                e.alive = false;
                activeEnemies.removeIndex(i);
                enemyPool.free(e);
            }
        }
    }

    // Bộ bắn tự động của tàu.
    // Theo dõi thời gian bắn và khoảng nghỉ, sau đó phát loại đạn đã cấu hình cho tàu.

    private void updateShooting(Pool<STBullet> bulletPool, Array<STBullet> activeBullets,
        float delta, Vector2 target) {
        if ((chartSlot >= 0 && !chartAutomaticShots) ||
            (bossAttack == null && firingPattern == FiringPattern.NONE) ||
            pos.y < minFireY || pos.y > APointerButNothing.V_HEIGHT) return;
        if (restTimer > 0f) {
            restTimer -= delta;
            if (restTimer <= 0f) {
                burstCount = 0;
                // Preserve the fraction of this frame after the rest, so repeated turns stay on beat.
                shootTimer = -restTimer;
                restTimer = 0f;
            }
        } else {
            shootTimer += delta;
            if (shootTimer >= fireRate) {
                // Keep the fractional frame remainder so a continuous volley stays on time.
                shootTimer -= fireRate;

                fireBulletPattern(bulletPool, activeBullets, target);

                burstCount++;
                if (maxBurst > 0 && burstCount >= maxBurst) {
                    if (restDuration > 0f) {
                        restTimer = restDuration;
                    } else {
                        burstCount = 0;
                    }
                }
            }
        }
    }

    private void fireBulletPattern(Pool<STBullet> bulletPool, Array<STBullet> activeBullets, Vector2 target) {
        if (bossAttack != null) {
            fireBossPattern(bulletPool, activeBullets);
            return;
        }
        switch (firingPattern) {
            case AIMED_FAN:
                // A single aimed shot comes from the ship's muzzle. Wider
                // patterns radiate from the ship's visual center.
                float aimedOriginY = bulletNum == 1
                    ? pos.y - height / 2f
                    : pos.y;
                float aim = MathUtils.atan2(target.y - aimedOriginY, target.x - pos.x)
                    * MathUtils.radiansToDegrees;
                STBullet.spawnRing(bulletPool, activeBullets, pos.x, aimedOriginY,
                    bulletScaleX, bulletScaleY, bulletSpeed,
                    false, bulletNum, bulletSumAngle, aim);
                break;
            case SINGLE:
                STBullet.spawnSingle(
                    bulletPool, activeBullets, pos.x, pos.y,
                    bulletScaleX, bulletScaleY, bulletSpeed, false,
                    rotation + 270f + bulletAngle
                );
                break;
            case RING:
                STBullet.spawnRing(
                    bulletPool, activeBullets, pos.x, pos.y,
                    bulletScaleX, bulletScaleY, bulletSpeed, false,
                    bulletNum, bulletSumAngle, rotation + 270f + bulletAngle
                );
                break;
            case SPIRAL:
                spiralAngle = STBullet.spawnSpiral(
                    bulletPool, activeBullets, pos.x, pos.y,
                    bulletScaleX, bulletScaleY, bulletSpeed, false,
                    bulletSumAngle, spiralAngle, bulletAngleStep, bulletArmNum
                );
                break;
            default:
                break;
        }
    }

    // Lệnh di chuyển và bắn từ chart.
    // Kiểm tra slot để tránh điều khiển nhầm tàu tái sử dụng, rồi phát volley theo mốc nhạc.

    void useChartShots(int slot, boolean automatic) {
        chartSlot = slot;
        chartAutomaticShots = automatic;
        chartAimBurst = -1;
    }

    // Music-timed movement must not move another ship that has reused this pooled object.
    void moveChartShip(int slot, float x, float y) {
        if (alive && chartSlot == slot) {
            pos.set(x, y);
            vel.setZero();
        }
    }

    // The slot check rejects stale references when a destroyed ship is reused by the pool.
    void fireChartVolley(int slot, float angle, float spread, Pool<STBullet> bulletPool,
        Array<STBullet> activeBullets, Vector2 target) {
        if (alive && chartSlot == slot && pos.y >= minFireY && pos.y <= APointerButNothing.V_HEIGHT) {
            bulletAngle = angle;
            bulletSumAngle = spread;
            fireBulletPattern(bulletPool, activeBullets, target);
        }
    }

    // Capture the player's position once, so a short salvo stays a readable, coherent shape.
    void fireChartAimedBurst(int slot, int burst, float spread, Pool<STBullet> bulletPool,
        Array<STBullet> activeBullets, Vector2 target) {
        if (!alive || chartSlot != slot) return;
        if (chartAimBurst != burst) {
            bulletAngle = MathUtils.atan2(target.y - pos.y, target.x - pos.x)
                * MathUtils.radiansToDegrees - rotation - 270f;
            chartAimBurst = burst;
        }
        fireChartVolley(slot, bulletAngle, spread, bulletPool, activeBullets, target);
    }

    void fireChartDiamond(int slot, float width, float height, Pool<STBullet> bulletPool,
        Array<STBullet> activeBullets) {
        if (alive && chartSlot == slot && pos.y >= minFireY && pos.y <= APointerButNothing.V_HEIGHT) {
            STBullet.spawnDiamond(bulletPool, activeBullets, pos.x, pos.y,
                bulletScaleX, bulletScaleY, bulletSpeed, bulletNum, width, height);
        }
    }

    // Chart gestures can change the number of strands without changing the
    // ship's pooled firing configuration. All strands start at its center.

    void fireChartSpread(int slot, int count, float spread, float angle,
        Pool<STBullet> bulletPool, Array<STBullet> activeBullets) {
        if (alive && chartSlot == slot && pos.y >= minFireY && pos.y <= APointerButNothing.V_HEIGHT) {
            STBullet.spawnRing(bulletPool, activeBullets, pos.x, pos.y,
                bulletScaleX, bulletScaleY, bulletSpeed, false, count, spread, rotation + 270f + angle);
        }
    }

    // Tàu laser: vào vị trí, bắn và rút lui.
    // Chart quản lý lượt bắn; tàu sở hữu tia hiện tại và vẫn bắn đạn thường khi rời màn hình.

    void useChartLaserShip(int slot, float dockX, float dockY, float exitDirection) {
        cancelLaserBeam();
        chartSlot = slot;
        bossAttack = null;
        firingPattern = FiringPattern.NONE;
        vel.setZero();
        laserPhase = LaserPhase.ENTERING;
        laserDockX = dockX;
        laserDockY = dockY;
        laserExitDirection = exitDirection;
    }

    boolean fireChartLaser(int slot, float width, float warningDuration, float activeDuration,
        Vector2 target, Array<STLaser> lasers) {
        if (!alive || chartSlot != slot || laserPhase != LaserPhase.FIRING ||
            (laserBeam != null && !laserBeam.isFinished())) return false;
        beginLaser(width, warningDuration, activeDuration, target, lasers);
        return true;
    }

    void exitChartLaser(int slot) {
        if (alive && chartSlot == slot && laserPhase != null) beginLaserRetreat();
    }

    // Laser ships enter, stop to fire, then retreat while shooting regular bullets.
    private void updateLaserShip(float delta) {
        if (laserPhase == LaserPhase.ENTERING) {
            float dx = laserDockX - pos.x, dy = laserDockY - pos.y;
            float distance = (float)Math.sqrt(dx * dx + dy * dy);
            float travel = 170f * delta;
            if (distance <= travel) {
                pos.set(laserDockX, laserDockY);
                laserPhase = LaserPhase.FIRING;
            } else {
                pos.add(dx / distance * travel, dy / distance * travel);
            }
            return;
        }
        if (laserPhase == LaserPhase.EXITING) {
            pos.add(laserExitDirection * 170f * delta, 100f * delta);
            return;
        }
        // While docked, firing and retreat are driven only by the chart's music cues.
    }

    private void beginLaser(float width, float warningDuration, float activeDuration,
        Vector2 target, Array<STLaser> lasers) {
        float muzzleY = pos.y - height / 2f;
        float angle = MathUtils.atan2(target.y - muzzleY, target.x - pos.x);
        laserBeam = new STLaser(pos.x, muzzleY,
            pos.x + MathUtils.cos(angle) * 1500f,
            muzzleY + MathUtils.sin(angle) * 1500f, width, warningDuration, activeDuration);
        lasers.add(laserBeam);
    }

    private void beginLaserRetreat() {
        cancelLaserBeam();
        laserPhase = LaserPhase.EXITING;
        chartSlot = -1;
        useAimedFan(3, 36f);
        fireRate = 0.85f;
        bulletSpeed = 180f;
        shootTimer = fireRate;
    }

    private void cancelLaserBeam() {
        if (laserBeam != null) laserBeam.cancel();
        laserBeam = null;
    }

    // Boss: khởi tạo và di chuyển.
    // Giữ tàu sau khi hiện hình, chọn điểm đến ngẫu nhiên và đếm thời gian chuyển kiểu bắn.

    public void useBoss() {
        cancelLaserBeam();
        laserPhase = null;
        type = EnemyType.BOSS;
        hp = BOSS_HP;
        vel.setZero();
        bossRandom = new Random();
        bossMoveStart = new Vector2();
        bossWaypoint = new Vector2();
        bossAttack = BossAttack.SPIRAL;
        bossAttackTime = 0f;
        bossRevealRemaining = BOSS_REVEAL_HOLD_SECONDS;
        pos.x = MathUtils.clamp(pos.x, BOSS_MIN_X, BOSS_MAX_X);
        pos.y = MathUtils.clamp(pos.y, BOSS_MIN_Y, BOSS_MAX_Y);
        chooseBossWaypoint();
        applyBossAttack();
    }

    // Let the revealed ship remain still before movement and firing start.
    // Return only active time so a frame crossing the hold does not fire early.

    private float updateBoss(float delta) {
        float hold = Math.min(delta, bossRevealRemaining);
        bossRevealRemaining -= hold;
        delta -= hold;
        if (delta <= 0f) return 0f;
        float remaining = delta;
        while (remaining > 0f) {
            float step = Math.min(remaining, bossMoveDuration - bossMoveTime);
            bossMoveTime += step;
            remaining -= step;
            float progress = MathUtils.clamp(bossMoveTime / bossMoveDuration, 0f, 1f);
            // Ease in and out when changing the movement direction.
            float smooth = progress * progress * (3f - 2f * progress);
            pos.set(bossMoveStart).lerp(bossWaypoint, smooth);
            if (bossMoveTime >= bossMoveDuration) chooseBossWaypoint();
        }

        bossAttackTime += delta;
        while (bossAttackTime >= bossAttackDuration()) {
            bossAttackTime -= bossAttackDuration();
            chooseNextBossAttack();
        }
        return delta;
    }

    private void chooseBossWaypoint() {
        bossMoveStart.set(pos);
        float nextX = MathUtils.clamp(pos.x + bossRandomBetween(-240f, 240f), BOSS_MIN_X, BOSS_MAX_X);
        // Avoid selecting an almost identical point and appearing motionless.
        if (Math.abs(nextX - pos.x) < 110f) {
            nextX = MathUtils.clamp(pos.x + (pos.x < 640f ? 180f : -180f),
                BOSS_MIN_X, BOSS_MAX_X);
        }
        bossWaypoint.set(nextX, bossRandomBetween(BOSS_MIN_Y, BOSS_MAX_Y));
        bossMoveTime = 0f;
        bossMoveDuration = bossRandomBetween(1.8f, 2.4f);
    }

    private float bossRandomBetween(float min, float max) {
        return min + bossRandom.nextFloat() * (max - min);
    }

    // Chuỗi họa tiết của boss.
    // Chọn thời lượng và cấu hình từng lượt, sau đó phát xoắn, vòng tròn hoặc quạt theo thứ tự cố định.

    private float bossAttackDuration() {
        switch (bossAttack) {
            case SPIRAL: return 4f;
            case RINGS: return 3.3f;
            case DOUBLE_SPIRAL: return 4.2f;
            case DOUBLE_RINGS: return 4f;
            default: return 3.6f;
        }
    }

    // Keep a fixed attack order so the player can learn the sequence.
    private void chooseNextBossAttack() {
        BossAttack[] attacks = BossAttack.values();
        bossAttack = attacks[(bossAttack.ordinal() + 1) % attacks.length];
        applyBossAttack();
    }

    private void applyBossAttack() {
        maxBurst = 0;
        restTimer = 0f;
        burstCount = 0;
        shootTimer = 0f;
        spiralAngle = -90f;
        firingPattern = FiringPattern.NONE;
        bulletSumAngle = 360f;
        switch (bossAttack) {
            case SPIRAL:
                fireRate = 0.11f;
                bulletSpeed = 165f;
                bulletArmNum = 8;
                bulletAngleStep = 8f;
                bulletScaleX = bulletScaleY = 1.1f;
                break;
            case RINGS:
                fireRate = 0.48f;
                bulletSpeed = 150f;
                bulletNum = 32;
                bulletScaleX = bulletScaleY = 1.4f;
                break;
            case DOUBLE_SPIRAL:
                fireRate = 0.12f;
                bulletSpeed = 165f;
                bulletArmNum = 5;
                bulletAngleStep = 7.5f;
                bulletScaleX = bulletScaleY = 1.1f;
                break;
            case DOUBLE_RINGS:
                fireRate = 1f;
                bulletSpeed = 170f;
                bulletNum = 36;
                bulletScaleX = bulletScaleY = 1.2f;
                break;
            case FAN_WHEEL:
                fireRate = 0.6f;
                bulletSpeed = 180f;
                bulletNum = 7;
                bulletArmNum = 4;
                bulletSumAngle = 56f;
                bulletAngleStep = 11f;
                bulletScaleX = bulletScaleY = 1.15f;
                break;
            case SPIRAL_FANS:
                fireRate = 0.24f;
                bulletSpeed = 165f;
                bulletNum = 4;
                bulletArmNum = 5;
                bulletSumAngle = 18f;
                bulletAngleStep = 6f;
                bulletScaleX = bulletScaleY = 1.05f;
                break;
        }
    }

    // Rotate successive volleys to build circular arcs and spiral ribbons.
    // Every bullet still starts at the ship's center and travels straight.

    private void fireBossPattern(Pool<STBullet> bulletPool, Array<STBullet> activeBullets) {
        int firstBullet = activeBullets.size;
        switch (bossAttack) {
            case SPIRAL:
                spiralAngle = STBullet.spawnSpiral(bulletPool, activeBullets, pos.x, pos.y,
                    bulletScaleX, bulletScaleY, bulletSpeed, false,
                    360f, spiralAngle, bulletAngleStep, bulletArmNum);
                break;
            case RINGS:
                STBullet.spawnRing(bulletPool, activeBullets, pos.x, pos.y,
                    bulletScaleX, bulletScaleY, bulletSpeed, false,
                    bulletNum, 360f, -90f + burstCount * 14f);
                break;
            case DOUBLE_SPIRAL:
                float turn = burstCount * bulletAngleStep;
                STBullet.spawnSpiral(bulletPool, activeBullets, pos.x, pos.y,
                    bulletScaleX, bulletScaleY, bulletSpeed, false,
                    360f, -90f + turn, 0f, bulletArmNum);
                STBullet.spawnSpiral(bulletPool, activeBullets, pos.x, pos.y,
                    bulletScaleX, bulletScaleY, bulletSpeed, false,
                    360f, -90f - turn + 180f / bulletArmNum, 0f, bulletArmNum);
                break;
            case DOUBLE_RINGS:
                float angle = -90f + burstCount * 7f;
                STBullet.spawnRing(bulletPool, activeBullets, pos.x, pos.y,
                    bulletScaleX, bulletScaleY, bulletSpeed, false, bulletNum, 360f, angle);
                STBullet.spawnRing(bulletPool, activeBullets, pos.x, pos.y,
                    bulletScaleX, bulletScaleY, bulletSpeed * 0.8f, false,
                    bulletNum, 360f, angle + 180f / bulletNum);
                break;
            case FAN_WHEEL:
            case SPIRAL_FANS:
                for (int arm = 0; arm < bulletArmNum; arm++) {
                    STBullet.spawnRing(bulletPool, activeBullets, pos.x, pos.y,
                        bulletScaleX, bulletScaleY, bulletSpeed, false, bulletNum, bulletSumAngle,
                        -90f + arm * 360f / bulletArmNum + burstCount * bulletAngleStep);
                }
                break;
        }
        for (int i = firstBullet; i < activeBullets.size; i++) {
            activeBullets.get(i).isBossBullet = true;
        }
    }

    // Vẽ các tàu đang sống.
    // Dùng texture, vị trí, tỷ lệ và góc xoay; màu và độ mờ được màn chơi truyền qua batch.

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
}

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
