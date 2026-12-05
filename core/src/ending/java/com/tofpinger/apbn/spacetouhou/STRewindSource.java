package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.viewport.FillViewport;
import space.earlygrey.shapedrawer.ShapeDrawer;

import java.util.Arrays;
import java.util.Random;

/** Epilogue-only simulation. Uses the real chart, weapons, lasers and galaxy renderer.
 * No game screen, input, audio, collision results or shared asset manager is changed. */
public final class STRewindSource implements Disposable {
    private static final float STEP = 1f / 120f;
    private final FillViewport viewport = new FillViewport(1280, 720);
    private final Array<Texture> textures = new Array<>();
    private final Array<Frame>[] cuts;
    private final STWhiteHole whiteHole = new STWhiteHole();
    private final STPlayerShip player;
    private final TextureRegion playerRegion;
    private final Texture pixel;
    private final ShapeDrawer shapes;
    private final Array<STBullet> drawBullets = new Array<>();
    private final float[][] stars = new float[85][3];

    private static final class Frame {
        float time;
        float[] bullets;
        Array<STEnemy> enemies = new Array<>();
        Array<float[]> laserVertices = new Array<>();
    }

    // Save native laser geometry while simulating. A ship may cancel its live beam later;
    // that must not change an earlier memory's warning, bright core or fade.
    private static final class LaserRecorder extends SpriteBatch {
        Array<float[]> vertices;
        @Override public void draw(Texture texture, float[] data, int offset, int count) {
            vertices.add(Arrays.copyOfRange(data, offset, offset + count));
        }
    }

    @SuppressWarnings("unchecked")
    public STRewindSource(SpriteBatch batch, float[][] windows) {
        cuts = new Array[windows.length];
        for (int i = 0; i < cuts.length; i++) cuts[i] = new Array<>();
        Pixmap map = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        map.setColor(Color.WHITE);
        map.fill();
        pixel = new Texture(map);
        map.dispose();
        shapes = new ShapeDrawer(batch, new TextureRegion(pixel));
        Texture ship = texture("textures/ships/Gradient-Space-Cursor-Ship.png");
        int size = Math.min(ship.getWidth(), ship.getHeight());
        playerRegion = new TextureRegion(ship, (ship.getWidth() - size) / 2,
                (ship.getHeight() - size) / 2, size, size);
        player = new STPlayerShip(640, 90, playerRegion);
        try {
            capture(windows);
            Random random = new Random(2026);
            for (float[] star : stars) {
                star[0] = random.nextFloat() * 1280;
                star[1] = random.nextFloat() * 720;
                star[2] = 0.5f + random.nextFloat();
            }
            resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        } catch (RuntimeException failure) {
            dispose();
            throw failure;
        }
    }

    private Texture texture(String path) {
        Texture texture = new Texture(Gdx.files.internal(path));
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        textures.add(texture);
        return texture;
    }

    private void capture(float[][] windows) {
        Pool<STBullet> bulletsPool = new Pool<STBullet>() {
            protected STBullet newObject() { return new STBullet(); }
        };
        Pool<STEnemy> enemiesPool = new Pool<STEnemy>() {
            protected STEnemy newObject() { return new STEnemy(); }
        };
        Array<STBullet> bullets = new Array<>();
        Array<STEnemy> enemies = new Array<>();
        Array<STLaser> lasers = new Array<>();
        Array<STHealthPickup> pickups = new Array<>();
        STChart chart = new STChart(enemiesPool, enemies, bulletsPool, bullets, lasers, pickups);
        chart.reset(new TextureRegion(texture("textures/ships/enemies/enemyBlue2.png")),
                new TextureRegion(texture("textures/ships/enemies/enemyBlack1.png")), 0f);
        TextureRegion bossRegion = new TextureRegion(texture("textures/ships/enemies/enemyBlack2.png"));
        boolean bossSpawned = false;
        float fireTimer = 0f;
        LaserRecorder recorder = new LaserRecorder();
        ShapeDrawer laserShapes = new ShapeDrawer(recorder, new TextureRegion(pixel));
        laserShapes.update();
        try {
        for (int tick = 0; tick <= Math.ceil(174f / STEP); tick++) {
                float time = tick * STEP;
                if (!bossSpawned && time >= STBossEntrance.READY_TIME) {
                    STEnemy boss = STEnemy.spawnRingEnemy(enemiesPool, enemies, STBossEntrance.X,
                            STBossEntrance.Y, 0, 0, STEnemy.EnemyType.BOSS, bossRegion,
                            0.55f, 155f, 1.1f, 1.1f, 24, 360f, 4, 1.25f);
                    boss.scaleX = STBossEntrance.SIZE / boss.width;
                    boss.scaleY = STBossEntrance.SIZE / boss.height;
                    boss.useBoss();
                    bossSpawned = true;
                }
                chart.update(time, player.pos);
                fireTimer += STEP;
                if (fireTimer >= 0.075f) {
                    fireTimer = 0f;
                    STBullet.spawn5Bullets(bulletsPool, bullets, player.pos.x, player.pos.y + player.height / 2,
                            1.45f, 1.45f, 900, true);
                }
                STBullet.updateBullets(bulletsPool, bullets, STEP);
                STEnemy.updateEnemies(enemiesPool, enemies, bulletsPool, bullets, STEP, player.pos);
                for (int i = lasers.size - 1; i >= 0; i--) {
                    STLaser laser = lasers.get(i);
                    laser.update(STEP);
                    if (laser.isFinished()) lasers.removeIndex(i);
                }
                pickups.clear();
            for (int cut = 0; cut < windows.length; cut++) {
                    if (time < windows[cut][1] - STEP || time > windows[cut][0] + STEP) continue;
                    Frame frame = new Frame();
                    frame.time = time;
                    frame.bullets = new float[bullets.size * 7];
                    int offset = 0;
                    for (STBullet bullet : bullets) {
                        frame.bullets[offset++] = bullet.pos.x;
                        frame.bullets[offset++] = bullet.pos.y;
                        frame.bullets[offset++] = bullet.vel.x;
                        frame.bullets[offset++] = bullet.vel.y;
                        frame.bullets[offset++] = bullet.scaleX;
                        frame.bullets[offset++] = bullet.scaleY;
                        frame.bullets[offset++] = bullet.isPlayerBullet ? 1 : bullet.isBossBullet ? 2 : 0;
                    }
                    for (STEnemy enemy : enemies) {
                        STEnemy copy = new STEnemy();
                        copy.pos.set(enemy.pos);
                        copy.width = enemy.width;
                        copy.height = enemy.height;
                        copy.scaleX = enemy.scaleX;
                        copy.scaleY = enemy.scaleY;
                        copy.rotation = enemy.rotation;
                        copy.enemyRegion = enemy.enemyRegion;
                        copy.alive = enemy.alive;
                        frame.enemies.add(copy);
                    }
                    recorder.vertices = frame.laserVertices;
                    for (STLaser laser : lasers) laser.draw(laserShapes);
                    cuts[cut].add(frame);
                }
            }
        } finally {
            recorder.dispose();
        }
    }

    public void resize(int width, int height) {
        if (width > 0 && height > 0) viewport.update(width, height, true);
    }

    public void draw(SpriteBatch batch, int cut, float sourceTime) {
        viewport.apply();
        // The whole star field and its objects recede as the system rolls this scene back.
        float retreat = MathUtils.clamp((174f - sourceTime) / 4f, 0f, 1f);
        ((OrthographicCamera) viewport.getCamera()).zoom = 1f + 0.8f * retreat * retreat;
        viewport.getCamera().update();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        Gdx.gl.glClearColor(0.015f, 0.02f, 0.03f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        whiteHole.reset();
        whiteHole.update(sourceTime, STWhiteHole.SCORE_TARGET, true, sourceTime);
        whiteHole.draw(batch, pixel, player.width, player.height, viewport, 0, 0);
        batch.setColor(Color.WHITE);
        batch.begin();
        shapes.update();
        for (float[] star : stars) {
            float span = 720 + 2 * star[2];
            float y = ((star[1] - 12 * star[2] * sourceTime + star[2]) % span + span) % span - star[2];
            shapes.setColor(1, 1, 1, 0.25f + star[2] * 0.3f);
            shapes.filledCircle(star[0], y, star[2]);
        }
        player.pos.set(640, 90);
        {
            Array<Frame> frames = cuts[cut];
            int index = MathUtils.clamp(Math.round((sourceTime - frames.first().time) / STEP), 0, frames.size - 1);
            Frame frame = frames.get(index);
            for (float[] vertices : frame.laserVertices) batch.draw(pixel, vertices, 0, vertices.length);
            int count = frame.bullets.length / 7;
            while (drawBullets.size < count) drawBullets.add(new STBullet());
            drawBullets.truncate(count);
            for (int i = 0; i < count; i++) {
                int p = i * 7;
                STBullet bullet = drawBullets.get(i);
                bullet.pos.set(frame.bullets[p], frame.bullets[p + 1]);
                bullet.pos.add(frame.bullets[p + 2] * (sourceTime - frame.time),
                        frame.bullets[p + 3] * (sourceTime - frame.time));
                bullet.scaleX = frame.bullets[p + 4];
                bullet.scaleY = frame.bullets[p + 5];
                bullet.isPlayerBullet = frame.bullets[p + 6] == 1;
                bullet.isBossBullet = frame.bullets[p + 6] == 2;
            }
            STBullet.drawParticles(drawBullets, shapes);
            batch.setColor(Color.WHITE);
            player.draw(batch);
            STEnemy.drawEnemies(frame.enemies, batch);
            player.drawHitbox(shapes);
        }
        batch.end();
        batch.setColor(Color.WHITE);
    }

    public void dispose() {
        whiteHole.dispose();
        pixel.dispose();
        for (Texture texture : textures) texture.dispose();
        textures.clear();
        for (Array<Frame> cut : cuts) cut.clear();
        drawBullets.clear();
    }
}
