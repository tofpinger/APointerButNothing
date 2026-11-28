package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.viewport.*;
import com.tofpinger.apbn.APointerButNothing;

public class SpaceTouhouScreen extends ScreenAdapter {
    public final APointerButNothing game;

    // State decl
    public enum GameState {
        READY,
        PAUSED,
        RUNNING,
        GAME_OVER
    }
    private GameState state;

    // Camera & viewport decl
    private OrthographicCamera gameCamera;
    private Viewport gameViewport;

    // HUD stage decl
    private Stage hudStage;
    private Viewport hudViewport;
    private int hudPad;
    private float stageTime;

    // UI elements decl
    private final int MAX_HEART_NUM = 10;
    private Image[] heartImages;
    private int heartNum;
    private int heartSize;
    private int heartPad;
    private Drawable brokenHeartDrawable;
    private Label scoreLabel;
    private int playerHealth;
    private int score;

    // Background decl&init
    private Texture bgTile;
    private float bgScrollY = 0f;
    private float bgScrollSpeed = 15f;

    // player decl
    private Texture playerTex;
    private STPlayerShip player;
    private float playerFireRate = 0.075f;
    private float playerShootTimer = 0f;
    private float playerShootSpeed = 900f;
    private TextureRegion playerLaserRegion;
    private Sound playerShootSFX;

    // Bullet pool decl
    private final int MAX_BULLET_NUM = 10000;
    private Array<STBullet> activeBullets;
    private Pool<STBullet> bulletPool;
    private TextureRegion bulletRegion;

    // Enemy pool decl
    private final int MAX_ENEMY_NUM = 10000;
    private Array<STEnemy> activeEnemies;
    private Pool<STEnemy> enemyPool;
    private TextureRegion meteorRegion;
    private TextureRegion shipStraightRegion;
    private TextureRegion shipSpiralRegion;
    private TextureRegion enemyBulletRegion;

    // wave test flags
    private boolean waveMeteorDone = false;
    private boolean waveStraightDone = false;
    private boolean waveRingDone = false;
    private boolean waveSpiralDone = false;
    private float meteorTimer = 0f;

    // Bgm decl
    private Music bgm;

    // Font decl
    private BitmapFont caviar24;

    public SpaceTouhouScreen(APointerButNothing game) {
        this.game = game;

        // Load all assets
        queueAssets();

        // Camera & viewport init
        gameCamera = new OrthographicCamera();
        gameViewport = new FitViewport(APointerButNothing.V_WIDTH, APointerButNothing.V_HEIGHT, gameCamera);

        // Font init
        caviar24 = game.assets.get("caviar_24.ttf", BitmapFont.class);

        // HUD stage init
        hudViewport = new FitViewport(APointerButNothing.V_WIDTH, APointerButNothing.V_HEIGHT);
        hudStage = new Stage(hudViewport, game.batch);
        setupHUD();

        // Bullet pool init
        activeBullets = new Array<>();
        bulletPool = new Pool<STBullet>(MAX_BULLET_NUM) {
            @Override
            protected STBullet newObject() {
                return new STBullet();
            }
        };

        // Enemy pool init
        activeEnemies = new Array<>();
        enemyPool = new Pool<STEnemy>(MAX_ENEMY_NUM) {
            @Override
            protected STEnemy newObject() {
                return new STEnemy();
            }
        };
    }

    private void setupHUD() {
        Table hudTable = new Table();
        hudTable.top().left();
        hudTable.setFillParent(true);

        hudPad = 10;

        heartNum = MAX_HEART_NUM;
        heartSize = 32;
        heartPad = 4;

        // red & broken hearts init
        Texture redHeartTex = game.assets.get("textures/ui/ui_red_heart.png", Texture.class);
        Texture brokenHeartTex = game.assets.get("textures/ui/ui_broken_heart.png", Texture.class);

        brokenHeartDrawable = new TextureRegionDrawable(brokenHeartTex);

        heartImages = new Image[heartNum];
        Table heartTable = new Table();
        for (int i = 0; i < heartNum; ++i) {
            heartImages[i] = new Image(redHeartTex);
            heartTable.add(heartImages[i]).size(heartSize, heartSize).pad(heartPad);
        }

        // Score label init
        Label.LabelStyle labelStyle = new Label.LabelStyle(caviar24, Color.WHITE);
        scoreLabel = new Label("ĐIỂM: 0000000", labelStyle);

        hudTable.add(heartTable).left().pad(hudPad);
        hudTable.add(scoreLabel).expandX().right().pad(hudPad);

        hudStage.addActor(hudTable);
    }

    @Override
    public void show() {
        // UI elements init
        playerHealth = MAX_HEART_NUM;
        score = 0;
        state = GameState.RUNNING;
        stageTime = 0f;

        Texture redHeartTex = game.assets.get("textures/ui/ui_red_heart.png", Texture.class);
        TextureRegionDrawable redHeartDrawable = new TextureRegionDrawable(redHeartTex);
        for (int i = 0; i < MAX_HEART_NUM; i++) {
            if (heartImages[i] != null) {
                heartImages[i].setDrawable(redHeartDrawable);
            }
        }

        // Background init
        bgTile = game.assets.get("textures/background/starry_pattern.png", Texture.class);
        bgTile.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);

        // player init
        playerTex = game.assets.get("textures/ships/playerShip1_red.png", Texture.class);
        player = new STPlayerShip(APointerButNothing.V_WIDTH/2f,
            playerTex.getHeight()/2f + 10f, playerTex);
        playerLaserRegion = new TextureRegion(game.assets.get("textures/ships/lasers/laserBlue01.png", Texture.class));
        playerShootSFX = game.assets.get("audio/touhou_graze.mp3", Sound.class);

        // Bullets & enemies init (cont.)
        activeBullets.clear();

        activeEnemies.clear();
        waveMeteorDone = false;
        waveStraightDone = false;
        waveRingDone = false;
        waveSpiralDone = false;
        meteorTimer = 0f;

        meteorRegion = new TextureRegion(game.assets.get("textures/ships/meteors/meteorBrown_big1.png", Texture.class));
        shipStraightRegion = new TextureRegion(game.assets.get("textures/ships/enemies/enemyBlack1.png", Texture.class));
        shipSpiralRegion = new TextureRegion(game.assets.get("textures/ships/enemies/enemyRed1.png", Texture.class));
        enemyBulletRegion = new TextureRegion(game.assets.get("textures/ships/lasers/laserRed06.png", Texture.class));

        // Bgm init
        bgm = game.assets.get("audio/touhou_bad_apple.mp3", Music.class);
        bgm.setLooping(true);
        bgm.setVolume(1f);

        bgm.play();

        Gdx.input.setInputProcessor(hudStage);
    }

    @Override
    public void render(float delta) {
        if (state == GameState.RUNNING) {
            stageTime += delta;

            // background updateSkin
            bgScrollY += bgScrollSpeed * delta;
            if (bgScrollY >= bgTile.getHeight()) bgScrollY %= bgTile.getHeight();

            // player updateSkin
            player.update(delta);

            updateWaveTest(delta);

            handlePlayerShooting(delta);
            STBullet.updateBullets(bulletPool, activeBullets, delta);
            STEnemy.updateEnemies(enemyPool, activeEnemies, bulletPool, activeBullets, delta);

            STCollision.checkAllCollisions(player, bulletPool, activeBullets,
                                            enemyPool, activeEnemies, this);

            hudStage.act(delta);
        }

        // Clear screen
        Gdx.gl.glClearColor(29f/255f, 25f/255f, 35f/255f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        // Draw gameplay
        gameViewport.apply();
        game.batch.setProjectionMatrix(gameCamera.combined);
        game.batch.begin();

        // TODO: draw game elements
        // Draw background
        game.batch.draw(
            bgTile,
            0, 0,                                                  // position on screen
            APointerButNothing.V_WIDTH, APointerButNothing.V_HEIGHT,    // viewport resolution
            0, (int) bgScrollY,                                         // cut start point
            APointerButNothing.V_WIDTH, APointerButNothing.V_HEIGHT,     // cut size (??)
            false, false    // flipX, flipY
        );

        // Draw player & bullets & enemies
        player.draw(game.batch);
        STBullet.drawBullets(bulletPool, activeBullets, game.batch);
        STEnemy.drawEnemies(activeEnemies, game.batch);

        game.batch.end();

        // Draw HUD
        hudViewport.apply();
        hudStage.draw();
    }

    // METHODS

    public void queueAssets() {
        // Load OldDancingLineScreen assets
        // Load SpaceTouhouScreen assets
        game.assets.load("textures/ui/ui_red_heart.png", Texture.class);
        game.assets.load("textures/ui/ui_broken_heart.png", Texture.class);
        game.assets.load("textures/background/starry_pattern.png", Texture.class);
        game.assets.load("textures/ships/playerShip1_red.png", Texture.class);
        game.assets.load("textures/ships/lasers/laserBlue01.png", Texture.class);

        game.assets.load("textures/ships/meteors/meteorBrown_big1.png", Texture.class);
        game.assets.load("textures/ships/enemies/enemyBlack1.png", Texture.class);
        game.assets.load("textures/ships/enemies/enemyRed1.png", Texture.class);
        game.assets.load("textures/ships/lasers/laserRed06.png", Texture.class);

        game.assets.load("audio/touhou_graze.mp3", Sound.class);
        game.assets.load("audio/touhou_bad_apple.mp3", Music.class);

        game.assets.finishLoading();
    }

    public void takeDamage() {
        if (playerHealth > 0) {
//            heartImages[--playerHealth].setVisible(false);
            heartImages[--playerHealth].setDrawable(brokenHeartDrawable);
        } else {
            // TODO: trigger game over
        }
    }

    public void addScore(int amount) {
        this.score = Math.min(this.score + amount, 9999999);
        scoreLabel.setText(String.format("ĐIỂM: %07d", score));
    }

    private void handlePlayerShooting(float delta) {
        playerShootTimer += delta;

        boolean isShooting = Gdx.input.isKeyPressed(Input.Keys.SPACE) || Gdx.input.isTouched();

        if (isShooting && playerShootTimer >= playerFireRate) {
            playerShootTimer = 0f;
            STBullet.spawn5Bullets(bulletPool, activeBullets, player.pos.x, player.pos.y + player.height/2f,
                                    0.5f, 0.5f, playerShootSpeed, playerLaserRegion, true);
            playerShootSFX.play(0.5f, 1f, 0f);
        }
    }

    // TODO: updateWaveTest properly
    private void updateWaveTest(float delta) {
        // -------------------------------------------------------------------------
        // CƠ CHẾ 1: METEOR (Rơi ngẫu nhiên và tự xoay tròn)
        // Liên tục rơi 1 quả mỗi 1.5 giây từ giây thứ 1 đến giây thứ 10
        // -------------------------------------------------------------------------
        if (stageTime >= 1.0f && stageTime <= 10.0f) {
            meteorTimer += delta;
            if (meteorTimer >= 1.5f) {
                meteorTimer = 0f;
                float randomX = MathUtils.random(60f, APointerButNothing.V_WIDTH - 60f);

                STEnemy.spawnEnemy(
                    enemyPool, activeEnemies,
                    randomX, APointerButNothing.V_HEIGHT + 50f, // Xuất phát trên mép màn hình
                    MathUtils.random(-20f, 20f), -150f,         // Vận tốc (vx chao nhẹ, vy rơi xuống)
                    STEnemy.EnemyType.METEOR_BIG,
                    meteorRegion, null                          // Thiên thạch không có đạn
                );
            }
        }

        // -------------------------------------------------------------------------
        // CƠ CHẾ 2: SHIP_STRAIGHT (Bắn đạn đơn cắm thẳng xuống)
        // Giây thứ 2: Sinh dàn 3 tàu xả đạn đơn
        // -------------------------------------------------------------------------
        if (stageTime >= 2.0f && !waveStraightDone) {
            waveStraightDone = true;

            for (int i = 0; i < 3; i++) {
                float spawnX = 200f + i * 200f; // Tọa độ X: 200, 400, 600

                STEnemy.spawnSingleEnemy(
                    enemyPool, activeEnemies,
                    spawnX, APointerButNothing.V_HEIGHT + 50f,
                    0f, -100f,                                  // Bay chậm từ trên xuống
                    STEnemy.EnemyType.SHIP_STRAIGHT,
                    shipStraightRegion, enemyBulletRegion,
                    1.0f,                                       // fireRate: 1 giây / 1 viên
                    300f,                                       // bulletSpeed
                    0.5f, 0.5f                                  // bulletScaleX, bulletScaleY (Đạn thon)
                );
            }
        }

        // -------------------------------------------------------------------------
        // CƠ CHẾ 3: SHIP_RING / BOSS (Bắn đạn vòng tròn tỏa 360 độ)
        // Giây thứ 7: Sinh 1 tàu dạng Ring giữa màn hình
        // -------------------------------------------------------------------------
        if (stageTime >= 7.0f && !waveRingDone) {
            waveRingDone = true;

            STEnemy.spawnRingEnemy(
                enemyPool, activeEnemies,
                APointerButNothing.V_WIDTH / 2f, APointerButNothing.V_HEIGHT + 60f,
                0f, -40f,                                       // Bay rất chậm
                STEnemy.EnemyType.BOSS,
                meteorRegion, enemyBulletRegion,
                1.0f,                                           // fireRate: 1.8 giây / 1 đợt Ring
                280f,                                           // bulletSpeed
                0.5f, 0.5f,                                     // bulletScaleX, bulletScaleY
                50,                                             // bulletNum: 12 viên tỏa đều
                360f                                            // bulletSumAngle: Tỏa đủ 360 độ
            );
        }

        // -------------------------------------------------------------------------
        // CƠ CHẾ 4: SHIP_SPIRAL (Bắn đạn xoắn ốc Touhou liên tục)
        // Giây thứ 12: Sinh 1 tàu bay góc xéo xả đạn xoáy 3 cánh
        // -------------------------------------------------------------------------
        if (stageTime >= 12.0f && !waveSpiralDone) {
            waveSpiralDone = true;

            STEnemy.spawnSpiralEnemy(
                enemyPool, activeEnemies,
                150f, APointerButNothing.V_HEIGHT + 60f,
                30f, -30f,                                      // Bay chéo nhẹ sang phải
                STEnemy.EnemyType.SHIP_SPIRAL,
                shipSpiralRegion, enemyBulletRegion,
                0.06f,                                          // fireRate: Xả đạn cực nhanh
                220f,                                           // bulletSpeed
                0.5f, 0.5f,                                     // bulletScaleX, bulletScaleY
                6,                                              // bulletArmNum: Xoáy 3 cánh
                4f,                                            // bulletAngleStep: Bước xoay nòng
                360f                                            // bulletSumAngle
            );
        }
    }

    @Override
    public void resize(int width, int height) {
        gameViewport.update(width, height, true);
        hudViewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        hudStage.dispose();
    }
}
