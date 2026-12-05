package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreetypeFontLoader;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ProgressBar;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.SpriteDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.tofpinger.apbn.APointerButNothing;
import space.earlygrey.shapedrawer.DefaultSideEstimator;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Điều phối vòng đời màn chơi, đồng hồ nhạc, chiến đấu, HUD và các lớp hiển thị. */
public class SpaceTouhouScreen extends ScreenAdapter {
    // Thiết lập màn chơi và thông số có thể chỉnh.
    // Gồm trạng thái, phase thử, thời gian hướng dẫn, pool, asset, vũ khí và quy tắc tính điểm.

    public enum GameState { PAUSED, RUNNING, ENDING, GAME_OVER, FAILED, COMPLETE }
    // 0 = cả bài; 1..12 = nhảy đến phase tương ứng; phase 12 là đoạn boss xuất hiện.
    private int testStartPhase = 0;
    private static final float INTRO_END = 3f;
    private static final int BULLET_POOL_CAPACITY = 10000;
    private static final int ENEMY_POOL_CAPACITY = 10000;
    private static final String PLAYER_SHIP_TEXTURE = "textures/ships/Gradient-Space-Cursor-Ship.png";
    private static final String BOSS_SHIP_TEXTURE = "textures/ships/enemies/enemyBlack2.png";
    private static final float PLAYER_FIRE_RATE = 0.075f;
    private static final float PLAYER_SHOOT_SPEED = 900f;
    private static final float PLAYER_BULLET_SIZE = 1.45f;
    private static final int BASE_HIT_SCORE = 1673;
    private static final int MAX_HIT_COMBO = 10;
    private static final float HIT_COMBO_STEP_SECONDS = 4.5f;
    private static final float HIT_COMBO_WINDOW = 4.5f;
    private static final float HIT_SCORE_FEEDBACK_DURATION = 0.6f;

    // Tài nguyên vẽ của screen.
    // Batch và asset dùng chung qua game; camera, viewport, Stage, ShapeDrawer và shader do screen quản lý.

    public final APointerButNothing game;
    private final OrthographicCamera gameCamera;
    private final Viewport gameViewport;
    private final Viewport hudViewport;
    private final Viewport edgeViewport = new ScreenViewport();
    private final Stage hudStage;
    private ShapeDrawer shapes;
    private ShaderProgram deathShader;
    private final BitmapFont caviar24;
    private Texture hudPixel;

    // Trạng thái đang chạy, đồng hồ nhạc và combo.
    // Lưu trạng thái để pause/resume, kết quả nhạc và tiến độ chuỗi bắn trúng giữa các frame.

    private GameState state;
    private boolean transitioned;
    private GameState pausedState;
    private Music bgm;
    private boolean musicFinished;
    private float stageTime;
    private int score;
    private int hitCombo;
    private float hitComboRemaining;
    private float hitComboElapsed;
    private boolean hadComboTarget;
    private float hitScoreFeedbackRemaining;

    // Đối tượng chiến đấu và dữ liệu chart.
    // Giữ người chơi, tàu địch, đạn dùng pool, laser và hiệu ứng chết đang hoạt động.

    private STPlayerShip player;
    private TextureRegion playerRegion, bossRegion;
    private float playerShootTimer;
    private Sound playerShootSFX;
    private final Array<STBullet> activeBullets;
    private final Pool<STBullet> bulletPool;
    private final Array<STEnemy> activeEnemies;
    private final Pool<STEnemy> enemyPool;
    private final STChart chart;
    private final Array<STLaser> lasers = new Array<>();
    private final Array<STDeathEffect> deathEffects = new Array<>();

    // Đoạn xuất hiện boss và đoạn kết.
    // Tách phần trình diễn khỏi chiến đấu; bossDefeated ghi nhận boss đã thực sự bị hạ hay chưa.

    private final STBossEntrance bossEntrance = new STBossEntrance();
    private final STEnding ending = new STEnding();
    private boolean bossDefeated;

    // HP, vật phẩm hồi máu và các thành phần HUD.
    // Tách HP thực khỏi giá trị hiển thị để thanh máu chuyển mượt, kèm nhãn điểm, combo và hướng dẫn.

    private final Array<STHealthPickup> pickups = new Array<>();
    private float displayedHealth;
    private float healthPulseTime;
    private float healFlash;
    private int healedAmount;
    private final Color healthColor = new Color();
    private Label scoreLabel;
    private Label comboLabel;
    private Label hitScoreLabel;
    private Label healthLabel;
    private Label statusLabel;
    private ProgressBar healthBar;
    private SpriteDrawable healthFill;
    private Table controlsPanel;

    // Nền sao, hố trắng và hiệu ứng toàn màn hình.
    // Nền sao dùng dữ liệu vị trí riêng; STWhiteHole và STBackgroundEffects quản lý các lớp vẽ tương ứng.

    private final float[][] stars = new float[85][3];
    private final STWhiteHole whiteHole = new STWhiteHole();
    private STBackgroundEffects backgroundEffects;

    // Vòng đời màn chơi và asset.
    // Khởi tạo, bắt đầu lại, tạm dừng, đổi kích thước và giải phóng tài nguyên của screen.

    public SpaceTouhouScreen(APointerButNothing game) {
        this.game = game;

        // Queue only this screen's assets in the shared manager.
        queueAssets();

        // Camera và vùng vẽ gameplay.
        gameCamera = new OrthographicCamera();
        gameViewport = new FitViewport(APointerButNothing.V_WIDTH, APointerButNothing.V_HEIGHT, gameCamera);

        // Font chung của HUD.
        caviar24 = game.assets.get("caviar_24.ttf", BitmapFont.class);

        // Stage và tài nguyên vẽ riêng của screen.
        hudViewport = new FitViewport(APointerButNothing.V_WIDTH, APointerButNothing.V_HEIGHT);
        hudStage = new Stage(hudViewport, game.batch);
        createRenderResources();
        setupHUD();

        // Pool và danh sách đạn đang hoạt động.
        activeBullets = new Array<>();
        bulletPool = new Pool<STBullet>(BULLET_POOL_CAPACITY) {
            @Override
            protected STBullet newObject() {
                return new STBullet();
            }
        };

        // Pool và danh sách tàu địch đang hoạt động.
        activeEnemies = new Array<>();
        enemyPool = new Pool<STEnemy>(ENEMY_POOL_CAPACITY) {
            @Override
            protected STEnemy newObject() {
                return new STEnemy();
            }
        };

        chart = new STChart(enemyPool, activeEnemies, bulletPool, activeBullets, lasers, pickups);
    }

    @Override
    public void show() {
        Texture playerTex = game.assets.get(PLAYER_SHIP_TEXTURE, Texture.class);
        playerTex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        // The centered square removes the wide canvas margins without stretching the ship.
        int regionSize = Math.min(playerTex.getWidth(), playerTex.getHeight());
        playerRegion = new TextureRegion(playerTex, (playerTex.getWidth() - regionSize) / 2,
            (playerTex.getHeight() - regionSize) / 2, regionSize, regionSize);
        player = new STPlayerShip(APointerButNothing.V_WIDTH/2f, 10f, playerRegion);
        player.pos.y += player.height / 2f;

        // Đặt lại HUD, điểm, trạng thái và đồng hồ bài nhạc.
        displayedHealth = player.getHealth();
        healthBar.setValue(displayedHealth);
        healthPulseTime = 0f;
        pickups.clear();
        healFlash = 0f;
        resetStars();
        score = 0;
        addScore(0);
        resetHitCombo();
        bossDefeated = false;
        whiteHole.reset();
        ending.reset();
        backgroundEffects.reset();
        playerShootTimer = 0f;
        state = GameState.RUNNING;
        pausedState = GameState.RUNNING;
        musicFinished = false;
        stageTime = STChart.phaseStartTime(testStartPhase);
        controlsPanel.setVisible(stageTime < INTRO_END);

        // Âm thanh vũ khí của người chơi.
        playerShootSFX = game.assets.get("audio/touhou_graze.mp3", Sound.class);

        // Thu hồi đối tượng cũ, rồi đặt lại chart và đoạn xuất hiện boss.
        bulletPool.freeAll(activeBullets);
        activeBullets.clear();
        enemyPool.freeAll(activeEnemies);
        activeEnemies.clear();
        lasers.clear();
        deathEffects.clear();

        bossRegion = new TextureRegion(game.assets.get(BOSS_SHIP_TEXTURE, Texture.class));
        bossEntrance.reset(bossRegion);
        chart.reset(
            new TextureRegion(game.assets.get("textures/ships/enemies/enemyBlue2.png", Texture.class)),
            new TextureRegion(game.assets.get("textures/ships/enemies/enemyBlack1.png", Texture.class)),
            stageTime);

        // Phát nhạc và nhảy đến mốc thử nếu có.
        bgm = game.assets.get("audio/melodiniq_riel.mp3", Music.class);
        bgm.stop();
        bgm.setLooping(false);
        // Audio completion advances the closing animation; it never awards a win itself.
        bgm.setOnCompletionListener(music -> musicFinished = true);
        // Open the audio source before seeking; mute its initial buffer during the jump.
        bgm.setVolume(stageTime > 0f ? 0f : 0.7f);
        bgm.play();
        if (stageTime > 0f) {
            bgm.setPosition(stageTime);
            bgm.setVolume(0.7f);
        }

        Gdx.input.setInputProcessor(hudStage);
    }

    @Override
    public void render(float delta) {
        if (transitioned) return;
        handleInput();
        delta = Math.min(delta, 1f / 30f);
        if (state == GameState.RUNNING) updateGameplay(delta);
        else if (state == GameState.ENDING) updateEnding(delta);
        if (state != GameState.PAUSED) updateDeathEffects(delta);
        updateHUD();
        drawGameplay();
        drawHUD();
        drawScreenEffects();
        ending.drawLight(game.batch, shapes, gameViewport, edgeViewport);

        // Continue only after the successful portal sequence and track have finished.
        if (state == GameState.COMPLETE) {
            transitioned = true;
            game.showEpilogue();
        }
    }

    @Override
    public void pause() {
        if (state == GameState.RUNNING || state == GameState.ENDING) {
            pausedState = state;
            state = GameState.PAUSED;
            bgm.pause();
        }
    }

    @Override
    public void hide() {
        if (bgm != null) bgm.stop();
        Gdx.input.setInputProcessor(null);
    }

    @Override
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        gameViewport.update(width, height, true);
        hudViewport.update(width, height, true);
        edgeViewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        if (bgm != null) {
            bgm.stop();
            bgm.setOnCompletionListener(null);
        }
        hudPixel.dispose();
        backgroundEffects.dispose();
        deathShader.dispose();
        ending.dispose();
        whiteHole.dispose();
        hudStage.dispose();
    }

    public void queueAssets() {
        game.assets.load(PLAYER_SHIP_TEXTURE, Texture.class);
        game.assets.load(BOSS_SHIP_TEXTURE, Texture.class);
        game.assets.load("textures/ships/enemies/enemyBlue2.png", Texture.class);
        game.assets.load("textures/ships/enemies/enemyBlack1.png", Texture.class);

        game.assets.load("audio/touhou_graze.mp3", Sound.class);
        game.assets.load("audio/melodiniq_riel.mp3", Music.class);

        FreetypeFontLoader.FreeTypeFontLoaderParameter boldFont = new FreetypeFontLoader.FreeTypeFontLoaderParameter();
        boldFont.fontFileName = "fonts/caviar_dreams_vi.ttf";
        boldFont.fontParameters.size = 26;
        boldFont.fontParameters.color = Color.WHITE;
        boldFont.fontParameters.borderColor = Color.WHITE;
        boldFont.fontParameters.borderWidth = 0.8f;
        boldFont.fontParameters.characters = "0123456789%+ ĐIỂM:";
        game.assets.load("caviar_26_bold.ttf", BitmapFont.class, boldFont);

        game.assets.finishLoading();
    }

    // Chuẩn bị tài nguyên vẽ và bố cục HUD.
    // Tạo pixel trắng, ShapeDrawer, shader và các nhãn, thanh HP, bảng hướng dẫn.

    private void createRenderResources() {
        Pixmap pixel = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixel.setColor(Color.WHITE);
        pixel.fill();
        hudPixel = new Texture(pixel);
        pixel.dispose();
        DefaultSideEstimator circleDetail = new DefaultSideEstimator();
        circleDetail.setMinimumSides(16);
        shapes = new ShapeDrawer(game.batch, new TextureRegion(hudPixel), circleDetail);
        shapes.setDefaultSnap(false);
        backgroundEffects = new STBackgroundEffects();
        deathShader = STDeathEffect.createShader();
    }

    private void setupHUD() {
        caviar24.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        Label.LabelStyle style = new Label.LabelStyle(caviar24, Color.WHITE);
        BitmapFont boldFont = game.assets.get("caviar_26_bold.ttf", BitmapFont.class);
        boldFont.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        Label.LabelStyle boldStyle = new Label.LabelStyle(boldFont, Color.WHITE);
        Table top = new Table();
        top.setFillParent(true);
        top.top().pad(18f);
        healthLabel = new Label("100%", boldStyle);
        scoreLabel = new Label("", boldStyle);
        comboLabel = new Label("", new Label.LabelStyle(caviar24, new Color(0.65f, 0.95f, 1f, 1f)));
        hitScoreLabel = new Label("", new Label.LabelStyle(caviar24, new Color(1f, 0.92f, 0.65f, 1f)));
        comboLabel.setFontScale(0.75f);
        hitScoreLabel.setFontScale(0.8f);
        comboLabel.setVisible(false);
        hitScoreLabel.setVisible(false);
        Drawable track = new TextureRegionDrawable(hudPixel).tint(new Color(0.08f, 0.15f, 0.2f, 1f));
        healthFill = new SpriteDrawable(new Sprite(hudPixel));
        Drawable fill = healthFill;
        track.setMinHeight(26f);
        fill.setMinHeight(22f);
        fill.setMinWidth(0f);
        ProgressBar.ProgressBarStyle barStyle = new ProgressBar.ProgressBarStyle(track, null);
        barStyle.knobBefore = fill;
        healthBar = new ProgressBar(0f, STPlayerShip.MAX_HEALTH, 0.001f, false, barStyle);
        top.add(new Label("HP", style)).padRight(14f);
        top.add(healthBar).width(340f).height(32f).padRight(14f);
        top.add(healthLabel).width(180f).left();
        Table scorePanel = new Table();
        scorePanel.add(scoreLabel).right().row();
        Table hitFeedback = new Table();
        hitFeedback.add(comboLabel).right().padRight(10f);
        hitFeedback.add(hitScoreLabel).right();
        scorePanel.add(hitFeedback).right().padTop(3f);
        top.add(scorePanel).expandX().right().top();
        hudStage.addActor(top);

        Table status = new Table();
        status.setFillParent(true);
        status.center();
        statusLabel = new Label("", style);
        status.add(statusLabel).center();
        hudStage.addActor(status);

        controlsPanel = new Table();
        controlsPanel.setBackground(new TextureRegionDrawable(hudPixel).tint(new Color(0.025f, 0.04f, 0.07f, 0.7f)));
        controlsPanel.pad(7f, 11f, 7f, 1f);
        addControl("WASD", "Di chuyển");
        addControl("SPACE", "Bắn");
        addControl("SHIFT", "Tăng tốc");
        addControl("P", "Tạm dừng");
        addControl("R", "Chơi lại");
        Table anchor = new Table();
        anchor.setFillParent(true);
        anchor.top().padTop(70f);
        anchor.add(controlsPanel);
        hudStage.addActor(anchor);

        resetStars();
    }

    private void addControl(String key, String description) {
        Label.LabelStyle keyStyle = new Label.LabelStyle(caviar24, new Color(0.75f, 0.95f, 1f, 1f));
        keyStyle.background = new TextureRegionDrawable(hudPixel).tint(new Color(0.12f, 0.19f, 0.25f, 1f));
        Label cap = new Label(key, keyStyle);
        cap.setAlignment(com.badlogic.gdx.utils.Align.center);
        cap.setFontScale(0.8f);
        controlsPanel.add(cap).minWidth(key.length() > 2 ? 64f : 26f).height(26f).padRight(5f);
        Label text = new Label(description, new Label.LabelStyle(caviar24, Color.WHITE));
        text.setFontScale(0.78f);
        controlsPanel.add(text).padRight(10f);
    }

    // Điều khiển và cập nhật chiến đấu.
    // Đọc phím, lấy thời gian nhạc rồi cập nhật tàu, đạn, va chạm, laser và hồi máu.

    private void handleInput() {
        if (Gdx.input.isKeyJustPressed(Input.Keys.R)) show();
        if (Gdx.input.isKeyJustPressed(Input.Keys.P) || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if (state == GameState.RUNNING || state == GameState.ENDING) pause();
            else if (state == GameState.PAUSED) {
                state = pausedState;
                bgm.play();
            }
        }
        handleBackgroundPreview();
    }

    private void handleBackgroundPreview() {
        if (state != GameState.RUNNING || stageTime < INTRO_END) return;
        if (Gdx.input.isKeyJustPressed(Input.Keys.F1)) backgroundEffects.toggleLayer(STBackgroundEffects.DARKEN, 0.65f, 0.8f);
        if (Gdx.input.isKeyJustPressed(Input.Keys.F2)) backgroundEffects.toggleLayer(STBackgroundEffects.GRAIN, 0.65f, 0.5f);
        if (Gdx.input.isKeyJustPressed(Input.Keys.F3)) backgroundEffects.toggleLayer(STBackgroundEffects.VIGNETTE, 0.75f, 0.8f);
        if (Gdx.input.isKeyJustPressed(Input.Keys.F4)) backgroundEffects.toggleLayer(STBackgroundEffects.SCANLINES, 0.6f, 0.5f);
        if (Gdx.input.isKeyJustPressed(Input.Keys.F5)) backgroundEffects.toggleLayer(STBackgroundEffects.LIGHT_BANDS, 0.8f, 1.2f);
        if (Gdx.input.isKeyJustPressed(Input.Keys.F6)) backgroundEffects.toggleLayer(STBackgroundEffects.BEAT_GLOW, 0.75f, 1f);
        if (Gdx.input.isKeyJustPressed(Input.Keys.F7)) backgroundEffects.toggleLayer(STBackgroundEffects.GLITCH, 0.5f, 0.4f);
        if (Gdx.input.isKeyJustPressed(Input.Keys.F8)) backgroundEffects.flash(0.7f, 0.5f);
        if (Gdx.input.isKeyJustPressed(Input.Keys.F9)) backgroundEffects.clear(0.6f);
        if (Gdx.input.isKeyJustPressed(Input.Keys.F10)) backgroundEffects.shake(0.7f, 0.4f);
        if (Gdx.input.isKeyJustPressed(Input.Keys.F11)) backgroundEffects.toggleLayer(STBackgroundEffects.MONO, 1f, 0.5f);
        if (Gdx.input.isKeyJustPressed(Input.Keys.F12)) backgroundEffects.toggleLayer(STBackgroundEffects.COOL_FILTER, 0.8f, 0.5f);
    }

    private void updateGameplay(float delta) {
        updateMusicClock();
        updateHitCombo(delta);

        // background update
        updateStars(delta);
        whiteHole.update(delta, score, bossDefeated, stageTime);
        updateBossEntrance();
        backgroundEffects.update(delta, stageTime, whiteHole.musicPulse());

        // player update
        player.update(delta);

        chart.update(stageTime, player.pos);
        handlePlayerShooting(delta);
        STBullet.updateBullets(bulletPool, activeBullets, delta);
        STEnemy.updateEnemies(enemyPool, activeEnemies, bulletPool, activeBullets, delta, player.pos);
        updateLasers(delta);

        STCollision.checkAllCollisions(player, bulletPool, activeBullets,
                                        enemyPool, activeEnemies, this);

        if (state == GameState.RUNNING) updatePickups(delta);
        updateHUDAnimations(delta);
        if (state == GameState.RUNNING && ending.begin(stageTime, score, bossDefeated, player)) beginEnding();
    }

    private void updateMusicClock() {
        stageTime = musicFinished ? STEnding.TRACK_DURATION
            : Math.min(STEnding.TRACK_DURATION, Math.max(stageTime, bgm.getPosition()));
    }

    private void handlePlayerShooting(float delta) {
        playerShootTimer += delta;

        boolean isShooting = Gdx.input.isKeyPressed(Input.Keys.SPACE) || Gdx.input.isTouched();

        if (isShooting && playerShootTimer >= PLAYER_FIRE_RATE) {
            playerShootTimer = 0f;
            STBullet.spawn5Bullets(bulletPool, activeBullets, player.pos.x, player.pos.y + player.height/2f,
                                    PLAYER_BULLET_SIZE, PLAYER_BULLET_SIZE,
                                    PLAYER_SHOOT_SPEED, true);
            playerShootSFX.play(0.12f, 1f, 0f);
        }
    }

    private void updatePickups(float delta) {
        for (int i = pickups.size - 1; i >= 0; i--) {
            STHealthPickup pickup = pickups.get(i);
            pickup.update(delta);
            if (pickup.overlaps(player.pos.x, player.pos.y, player.hitboxRadius)) {
                int restored = player.heal(STPlayerShip.HEAL_AMOUNT);
                if (restored > 0) {
                    healedAmount = restored;
                    healFlash = 1.2f;
                }
                pickups.removeIndex(i);
            } else if (pickup.y < -30f) pickups.removeIndex(i);
        }
    }

    private void updateLasers(float delta) {
        for (int i = lasers.size - 1; i >= 0; i--) {
            STLaser laser = lasers.get(i);
            laser.update(delta);
            if (laser.isFinished()) {
                lasers.removeIndex(i);
            } else if (!player.isInvincible() && laser.hits(player.pos.x, player.pos.y, player.hitboxRadius)) {
                takeDamage(STLaser.DAMAGE);
                player.triggerInvincibility();
            }
        }
    }

    // Giới thiệu boss và chuyển sang chiến đấu.
    // Đọc cue của STBossEntrance, phát các hiệu ứng nền và tạo boss đúng lúc bóng sáng kết thúc.

    private void updateBossEntrance() {
        bossEntrance.update(stageTime);
        if (bossEntrance.takeStartCue()) {
            backgroundEffects.clear(0.25f);
            backgroundEffects.setLayer(STBackgroundEffects.VIGNETTE, 0.55f, 0.4f);
            backgroundEffects.setLayer(STBackgroundEffects.DARKEN, 0.25f, 0.4f);
            backgroundEffects.setLayer(STBackgroundEffects.LIGHT_BANDS, 0.55f, 0.5f);
            backgroundEffects.setLayer(STBackgroundEffects.BEAT_GLOW, 0.65f, 0.5f);
            backgroundEffects.setLayer(STBackgroundEffects.GRAIN, 0.25f, 0.4f);
        }
        if (bossEntrance.takeRevealCue()) {
            backgroundEffects.flash(0.75f, STBossEntrance.READY_TIME - STBossEntrance.REVEAL_TIME);
            backgroundEffects.shake(0.4f, 0.28f);
        }
        if (bossEntrance.isVisible() && stageTime >= STBossEntrance.REVEAL_TIME) {
            float accent = MathUtils.clamp(1f - (stageTime - STBossEntrance.REVEAL_TIME) / 0.28f, 0f, 1f);
            backgroundEffects.setLayer(STBackgroundEffects.GLITCH, accent * 0.3f, 0f);
        }
        if (bossEntrance.takeFinishCue()) {
            spawnBoss();
            backgroundEffects.clear(0.6f);
        }
    }

    private void spawnBoss() {
        STEnemy boss = STEnemy.spawnRingEnemy(enemyPool, activeEnemies,
            STBossEntrance.X, STBossEntrance.Y, 0f, 0f, STEnemy.EnemyType.BOSS, bossRegion,
            0.55f, 155f, 1.1f, 1.1f, 24, 360f, 4, 1.25f);
        boss.scoreValue = 10000;
        boss.scaleX = STBossEntrance.SIZE / boss.width;
        boss.scaleY = STBossEntrance.SIZE / boss.height;
        boss.hitboxRadius *= 1.45f;
        boss.useBoss();
    }

    // Đoạn kết theo nhạc.
    // Dừng chiến đấu, giao chuyển động cho STEnding và giữ khung trắng để nối cảnh sau.

    private void beginEnding() {
        state = GameState.ENDING;
        resetHitCombo();
        bulletPool.freeAll(activeBullets);
        activeBullets.clear();
        lasers.clear();
        pickups.clear();
        backgroundEffects.clear(0.45f);
        updateEnding(0f);
    }

    private void updateEnding(float delta) {
        updateMusicClock();
        ending.update(stageTime, player);
        updateStars(delta);
        whiteHole.update(delta, score, bossDefeated, stageTime);
        whiteHole.setDissolve(ending.dissolveProgress());
        backgroundEffects.update(delta, stageTime, whiteHole.musicPulse());
        updateHUDAnimations(delta);
        if (ending.isFinished()) {
            state = ending.isSuccessful() ? GameState.COMPLETE : GameState.FAILED;
            bgm.stop();
        }
    }

    // Sát thương và hiệu ứng chết.
    // Trừ HP, ghi nhận boss bị hạ và cập nhật các bản sao hình tàu đang tan đi.

    public void takeDamage(int amount) {
        if (state != GameState.RUNNING || amount <= 0) return;
        player.takeDamage(amount);
        resetHitCombo();
        if (player.getHealth() == 0) {
            deathEffects.add(new STDeathEffect(playerRegion, player.pos.x, player.pos.y,
                player.width, player.height, 1f, 1f, 0f, 1.5f));
            displayedHealth = 0f;
            healthBar.setValue(0f);
            state = GameState.GAME_OVER;
            bgm.pause();
        }
    }

    void onEnemyDestroyed(STEnemy enemy) {
        if (enemy.type == STEnemy.EnemyType.BOSS) bossDefeated = true;
        if (enemy.enemyRegion != null) {
            deathEffects.add(new STDeathEffect(enemy.enemyRegion, enemy.pos.x, enemy.pos.y,
                enemy.width, enemy.height, enemy.scaleX, enemy.scaleY, enemy.rotation,
                enemy.type == STEnemy.EnemyType.BOSS ? 1.9f : 1.4f));
        }
    }

    private void updateDeathEffects(float delta) {
        for (int i = deathEffects.size - 1; i >= 0; i--) {
            STDeathEffect effect = deathEffects.get(i);
            effect.update(delta);
            if (effect.isFinished()) deathEffects.removeIndex(i);
        }
    }

    // Điểm và chuỗi bắn trúng.
    // Cộng điểm mỗi hit, thưởng hạ tàu và duy trì hoặc đặt lại hệ số combo.

    public void addScore(int amount) {
        this.score = Math.min(this.score + amount, 9999999);
        scoreLabel.setText(String.format("ĐIỂM: %07d", score));
    }

    void scorePlayerHit(int killBonus) {
        if (hitCombo == 0) hitCombo = 1;
        hitCombo = Math.min(1 + (int)(hitComboElapsed / HIT_COMBO_STEP_SECONDS), MAX_HIT_COMBO);
        hitComboRemaining = HIT_COMBO_WINDOW;
        int hitScore = BASE_HIT_SCORE * hitCombo;
        int gainedScore = hitScore + killBonus;
        addScore(gainedScore);
        comboLabel.setText("COMBO x" + hitCombo);
        comboLabel.setVisible(true);
        hitScoreLabel.setText("+" + gainedScore);
        hitScoreLabel.getColor().a = 1f;
        hitScoreLabel.setVisible(true);
        hitScoreFeedbackRemaining = HIT_SCORE_FEEDBACK_DURATION;
    }

    private void updateHitCombo(float delta) {
        if (hitScoreFeedbackRemaining > 0f) {
            hitScoreFeedbackRemaining = Math.max(0f, hitScoreFeedbackRemaining - delta);
            hitScoreLabel.getColor().a = hitScoreFeedbackRemaining / HIT_SCORE_FEEDBACK_DURATION;
            if (hitScoreFeedbackRemaining == 0f) hitScoreLabel.setVisible(false);
        }
        if (hitComboRemaining > 0f && !hasVisibleComboTarget()) {
            // Neither the timeout nor combo growth runs between waves.
            hadComboTarget = false;
        } else if (hitComboRemaining > 0f) {
            // Give the player a full window when a new target arrives.
            if (!hadComboTarget) hitComboRemaining = HIT_COMBO_WINDOW;
            hadComboTarget = true;
            hitComboElapsed += Math.min(delta, hitComboRemaining);
            hitComboRemaining = Math.max(0f, hitComboRemaining - delta);
            if (hitComboRemaining == 0f) resetHitCombo();
        }
    }

    private boolean hasVisibleComboTarget() {
        for (STEnemy enemy : activeEnemies) {
            if (enemy.alive && enemy.pos.x >= 0f && enemy.pos.x <= APointerButNothing.V_WIDTH &&
                enemy.pos.y >= 0f && enemy.pos.y <= APointerButNothing.V_HEIGHT) return true;
        }
        return false;
    }

    private void resetHitCombo() {
        hitCombo = 0;
        hitComboRemaining = 0f;
        hitComboElapsed = 0f;
        hadComboTarget = false;
        hitScoreFeedbackRemaining = 0f;
        comboLabel.setVisible(false);
        hitScoreLabel.setVisible(false);
    }

    // Cập nhật HUD và vẽ khung hình.
    // Nội suy HP, đổi nhãn trạng thái rồi vẽ thế giới, HUD và bộ lọc toàn màn hình.

    private void updateHUDAnimations(float delta) {
        displayedHealth = MathUtils.lerp(displayedHealth, player.getHealth(), Math.min(1f, delta * 10f));
        healFlash = Math.max(0f, healFlash - delta);
        healthPulseTime += delta;
        hudStage.act(delta);
    }

    private void updateHUD() {
        int playerHealth = player.getHealth();
        controlsPanel.setVisible(stageTime < INTRO_END && state == GameState.RUNNING);
        controlsPanel.getColor().a = 0.82f * MathUtils.clamp((INTRO_END - stageTime) / 0.6f, 0f, 1f);
        healthBar.setValue(playerHealth == 0 ? 0f : displayedHealth);
        STPlayerShip.healthColor(healthColor, playerHealth, healthPulseTime);
        healthFill.getSprite().setColor(healthColor);
        healthLabel.setColor(healthColor);
        healthLabel.setText(playerHealth + "%" + (healFlash > 0f && playerHealth > 0 ? "  +" + healedAmount + "%" : ""));
        String message = state == GameState.PAUSED ? "Tạm dừng - P để tiếp tục"
            : state == GameState.GAME_OVER ? "Hết máu - R để thử lại"
            : state == GameState.FAILED ? "Chưa mở được lối thoát - R để thử lại" : "";
        statusLabel.setText(message);
        statusLabel.setVisible(!message.isEmpty());
    }

    private float trackProgress() {
        return MathUtils.clamp(stageTime / STEnding.TRACK_DURATION, 0f, 1f);
    }

    private void drawGameplay() {
        Gdx.gl.glClearColor(0.015f, 0.02f, 0.03f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        gameViewport.apply();
        game.batch.setProjectionMatrix(gameCamera.combined);
        float shakeX = backgroundEffects.shakeX();
        float shakeY = backgroundEffects.shakeY();
        whiteHole.draw(game.batch, hudPixel, player.width, player.height, gameViewport, shakeX, shakeY);
        // Move the view without changing gameplay positions or collision geometry.
        gameCamera.position.add(shakeX, shakeY, 0f);
        gameCamera.update();
        game.batch.setProjectionMatrix(gameCamera.combined);

        // Scene2D can leave a faded tint in the shared batch after the intro.
        game.batch.setColor(Color.WHITE);
        game.batch.begin();
        shapes.update();
        for (float[] star : stars) {
            shapes.setColor(1f, 1f, 1f, 0.25f + star[2] * 0.3f);
            shapes.filledCircle(star[0], star[1], star[2]);
        }
        // Draw white silhouettes with the original sprite alpha, then restore the world shader.
        if (deathEffects.notEmpty()) {
            ShaderProgram previousShader = game.batch.getShader();
            game.batch.setShader(deathShader);
            for (STDeathEffect effect : deathEffects) effect.draw(game.batch);
            game.batch.setShader(previousShader);
        }
        for (STLaser laser : lasers) laser.draw(shapes);
        for (STHealthPickup pickup : pickups) pickup.draw(shapes);
        STBullet.drawParticles(activeBullets, shapes);
        game.batch.setColor(Color.WHITE);
        if (ending.isStarted()) ending.drawPlayer(game.batch, playerRegion, player);
        else player.draw(game.batch);
        game.batch.setColor(1f, 1f, 1f, ending.combatOpacity());
        STEnemy.drawEnemies(activeEnemies, game.batch);
        game.batch.setColor(Color.WHITE);
        bossEntrance.draw(game.batch, deathShader);
        if (!ending.isStarted()) player.drawHitbox(shapes);
        game.batch.end();
        gameCamera.position.sub(shakeX, shakeY, 0f);
        gameCamera.update();
    }

    private void drawHUD() {
        hudViewport.apply();
        float shakeX = backgroundEffects.shakeX(), shakeY = backgroundEffects.shakeY();
        hudViewport.getCamera().position.add(shakeX, shakeY, 0f);
        hudViewport.getCamera().update();
        hudStage.draw();
        hudViewport.getCamera().position.sub(shakeX, shakeY, 0f);
        hudViewport.getCamera().update();
        game.batch.setColor(Color.WHITE);
        // Include the letterboxing so the timeline touches the actual window edge.
        edgeViewport.apply();
        float pixelShakeX = shakeX * gameViewport.getScreenWidth() / APointerButNothing.V_WIDTH;
        float pixelShakeY = shakeY * gameViewport.getScreenHeight() / APointerButNothing.V_HEIGHT;
        edgeViewport.getCamera().position.add(pixelShakeX, pixelShakeY, 0f);
        edgeViewport.getCamera().update();
        game.batch.setProjectionMatrix(edgeViewport.getCamera().combined);
        game.batch.begin();
        shapes.update();
        shapes.setColor(0.14f, 0.14f, 0.14f, 1f);
        shapes.filledRectangle(0f, 0f, edgeViewport.getWorldWidth(), 6f);
        shapes.setColor(Color.WHITE);
        shapes.filledRectangle(0f, 0f, edgeViewport.getWorldWidth() * trackProgress(), 6f);
        game.batch.end();
        edgeViewport.getCamera().position.sub(pixelShakeX, pixelShakeY, 0f);
        edgeViewport.getCamera().update();
        game.batch.setColor(Color.WHITE);
    }

    private void drawScreenEffects() {
        if (!backgroundEffects.hasScreenEffect()) return;
        edgeViewport.apply();
        game.batch.setProjectionMatrix(edgeViewport.getCamera().combined);
        float width = edgeViewport.getWorldWidth(), height = edgeViewport.getWorldHeight();
        backgroundEffects.applyScreenFilters(game.batch, width, height);
        game.batch.begin();
        shapes.update();
        backgroundEffects.draw(game.batch, shapes, width, height);
        game.batch.end();
        game.batch.setColor(Color.WHITE);
    }

    // Nền sao chuyển động liên tục.
    // Tạo vị trí sao ban đầu và cuộn vòng qua mép màn hình để nền không bị reset giật.

    private void resetStars() {
        java.util.Random random = new java.util.Random(2026);
        for (float[] star : stars) {
            star[0] = random.nextFloat() * APointerButNothing.V_WIDTH;
            star[1] = random.nextFloat() * APointerButNothing.V_HEIGHT;
            star[2] = 0.5f + random.nextFloat();
        }
    }

    private void updateStars(float delta) {
        for (float[] star : stars) {
            float radius = star[2];
            float wrapSpan = APointerButNothing.V_HEIGHT + radius * 2f;
            star[1] -= 12f * radius * delta;
            while (star[1] < -radius) star[1] += wrapSpan;
        }
    }

}
