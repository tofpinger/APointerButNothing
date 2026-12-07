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
import com.badlogic.gdx.utils.viewport.Viewport;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.audio.GameAudio.Clip;
import com.tofpinger.apbn.audio.RhythmMusic;
import com.tofpinger.apbn.progress.Chapter;
import com.tofpinger.apbn.ui.GameMenu;
import com.tofpinger.apbn.ui.MenuView;
import com.tofpinger.apbn.ui.ControlHints;
import space.earlygrey.shapedrawer.DefaultSideEstimator;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Điều phối vòng đời màn chơi, đồng hồ nhạc, chiến đấu, HUD và các lớp hiển thị. */
public class SpaceTouhouScreen extends ScreenAdapter {
    // Thiết lập màn chơi và thông số có thể chỉnh.
    // Gồm trạng thái, phase thử, thời gian hướng dẫn, pool, asset, vũ khí và quy tắc tính điểm.

    public enum GameState { RUNNING, ENDING, GAME_OVER, FAILED, COMPLETE }
    // 0 = cả bài; 1..12 = nhảy đến phase tương ứng; phase 12 là đoạn boss xuất hiện.
    private int testStartPhase = 0;
    private static final float INTRO_END = 3f;
    private static final float ENTRY_FADE_SECONDS = 2f;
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
    private final Viewport edgeViewport = new FitViewport(APointerButNothing.V_WIDTH, APointerButNothing.V_HEIGHT);
    private final Stage hudStage;
    private ShapeDrawer shapes;
    private ShaderProgram deathShader;
    private final BitmapFont caviar24;
    private Texture hudPixel;
    private final GameMenu gameMenu;
    private float failureDelay;
    private float entryFadeTime;
    private boolean entryFramePending;

    // Trạng thái đang chạy, đồng hồ nhạc và combo.
    // Kết quả nhạc và tiến độ chuỗi bắn trúng; GameMenu quản lý tạm dừng và màn thua.

    private GameState state;
    private Music bgm;
    private RhythmMusic rhythmMusic;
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
    // STTransitions quản lý cả intro/outro; bossDefeated ghi nhận boss đã thực sự bị hạ hay chưa.

    private final STTransitions transitions = new STTransitions();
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
    private ProgressBar healthBar;
    private SpriteDrawable healthFill;
    private ControlHints controlsPanel;

    // Nền sao, hố trắng và hiệu ứng toàn màn hình.
    // STBackground giữ sao, lớp phủ và lịch hiệu ứng; STWhiteHole cùng nhóm quản lý galaxy.

    private final STWhiteHole whiteHole = new STWhiteHole();
    private STBackground background;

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
        gameMenu = new GameMenu(game, Chapter.SPACE_TOUHOU, this::restartLevel,
                () -> rhythmMusic.pause(), () -> rhythmMusic.resume());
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
        background.resetStars();
        score = 0;
        addScore(0);
        resetHitCombo();
        bossDefeated = false;
        whiteHole.reset();
        failureDelay = 0f;
        playerShootTimer = 0f;
        state = GameState.RUNNING;
        stageTime = STChart.phaseStartTime(testStartPhase);
        entryFadeTime = stageTime >= INTRO_END ? ENTRY_FADE_SECONDS : 0f;
        entryFramePending = entryFadeTime < ENTRY_FADE_SECONDS;
        background.reset(stageTime);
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
        transitions.reset(bossRegion);
        chart.reset(
            new TextureRegion(game.assets.get("textures/ships/enemies/enemyBlue2.png", Texture.class)),
            new TextureRegion(game.assets.get("textures/ships/enemies/enemyBlack1.png", Texture.class)),
            stageTime);

        // Phát nhạc và nhảy đến mốc thử nếu có.
        bgm = game.assets.get("audio/melodiniq_riel.mp3", Music.class);
        if (rhythmMusic != null) rhythmMusic.dispose();
        rhythmMusic = new RhythmMusic(bgm, game.audio, game.settings, Clip.TOUHOU);
        rhythmMusic.play(stageTime);

        gameMenu.attach(hudStage, null);
    }

    @Override
    public void render(float delta) {
        if (gameMenu.renderIfOpen(delta)) return;
        delta = gameMenu.gameplayDelta(delta);
        // Giữ khung đầu đen hoàn toàn; thời gian nạp cảnh không làm mất đoạn mờ dần.
        if (entryFramePending) entryFramePending = false;
        else entryFadeTime = Math.min(ENTRY_FADE_SECONDS,
            entryFadeTime + MathUtils.clamp(delta, 0f, 0.1f));
        float outroVolume = 1f - MathUtils.clamp((stageTime - (STTransitions.TRACK_DURATION - 1.5f)) / 1.5f, 0f, 1f);
        rhythmMusic.setLevel(outroVolume);
        delta = Math.min(delta, 1f / 30f);
        if (state == GameState.RUNNING || state == GameState.ENDING) {
            stageTime = Math.min(STTransitions.TRACK_DURATION, Math.max(stageTime, rhythmMusic.update(delta)));
        }
        if (state == GameState.RUNNING) updateGameplay(delta);
        else if (state == GameState.ENDING) updateEnding(delta);
        else if (state == GameState.GAME_OVER) background.update(delta, stageTime, 0f);
        updateDeathEffects(delta);
        updateHUD();
        drawGameplay();
        drawHUD();
        drawScreenEffects();
        transitions.drawLight(game.batch, shapes, gameViewport, edgeViewport);
        drawEntryFade();
        updateFailureMenu(delta);
        gameMenu.afterRender();
        if (state == GameState.COMPLETE) game.completeChapter(Chapter.SPACE_TOUHOU);
    }

    @Override
    public void pause() {
        gameMenu.requestPause();
    }

    @Override
    public void hide() {
        gameMenu.hide();
        if (rhythmMusic != null) rhythmMusic.stop();
    }

    @Override
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        gameViewport.update(width, height, true);
        hudViewport.update(width, height, true);
        edgeViewport.update(width, height, true);
        gameMenu.resize(width, height);
    }

    @Override
    public void dispose() {
        gameMenu.dispose();
        if (rhythmMusic != null) rhythmMusic.dispose();
        hudPixel.dispose();
        background.dispose();
        deathShader.dispose();
        transitions.dispose();
        whiteHole.dispose();
        hudStage.dispose();
    }

    public void queueAssets() {
        MenuView.queueAssets(game);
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
        background = new STBackground();
        deathShader = STShaders.createSilhouette();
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

        controlsPanel = new ControlHints(caviar24, hudPixel)
            .addHint("WASD / ARROWS", "Di chuyển")
            .addHint("SPACE / CLICK", "Bắn")
            .addHint("SHIFT", "Tăng tốc")
            .addHint("P", "Tạm dừng")
            .addHint("R", "Chơi lại");
        Table anchor = new Table();
        anchor.setFillParent(true);
        anchor.top().padTop(70f);
        anchor.add(controlsPanel);
        hudStage.addActor(anchor);
    }

    // Điều khiển và cập nhật chiến đấu.
    // Đọc phím, lấy thời gian nhạc rồi cập nhật tàu, đạn, va chạm, laser và hồi máu.

    private void restartLevel() {
        show();
    }

    private void updateGameplay(float delta) {
        updateHitCombo(delta);

        // background update
        background.updateStars(delta);
        whiteHole.update(delta, score, bossDefeated, stageTime);
        background.updateChart(stageTime);
        updateBossEntrance();
        background.update(delta, stageTime, whiteHole.musicPulse());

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
        if (state == GameState.RUNNING && transitions.beginEnding(stageTime, score, bossDefeated, player)) beginEnding();
    }

    private void handlePlayerShooting(float delta) {
        playerShootTimer += delta;

        boolean isShooting = Gdx.input.isKeyPressed(Input.Keys.SPACE) || Gdx.input.isTouched();

        if (isShooting && playerShootTimer >= PLAYER_FIRE_RATE) {
            playerShootTimer = 0f;
            STBullet.spawn5Bullets(bulletPool, activeBullets, player.pos.x, player.pos.y + player.height/2f,
                                    PLAYER_BULLET_SIZE, PLAYER_BULLET_SIZE,
                                    PLAYER_SHOOT_SPEED, true);
            playerShootSFX.play(game.audio.volume(Clip.PLAYER_SHOT), 1f, 0f);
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
    // Đọc cue của STTransitions, phát các hiệu ứng nền và tạo boss đúng lúc bóng sáng kết thúc.

    private void updateBossEntrance() {
        transitions.updateEntrance(stageTime);
        if (transitions.takeBossStartCue()) {
            background.clear(0.25f);
            background.setLayer(STBackground.VIGNETTE, 0.55f, 0.4f);
            background.setLayer(STBackground.DARKEN, 0.25f, 0.4f);
            background.setLayer(STBackground.LIGHT_BANDS, 0.55f, 0.5f);
            background.setLayer(STBackground.BEAT_GLOW, 0.65f, 0.5f);
            background.setLayer(STBackground.GRAIN, 0.25f, 0.4f);
        }
        if (transitions.takeBossRevealCue()) {
            background.flash(0.75f, STTransitions.BOSS_READY_TIME - STTransitions.BOSS_REVEAL_TIME);
            background.shake(0.4f, 0.28f);
        }
        if (transitions.isBossVisible()) {
            // Glitch xuyên suốt lúc tạo hình, cường độ dao động nhưng không tắt giữa chừng.
            float distortion = 0.46f + 0.1f * MathUtils.sin((stageTime - STTransitions.BOSS_START_TIME) * 37f);
            background.setLayer(STBackground.GLITCH, distortion, 0f);
        }
        if (transitions.takeBossReadyCue()) {
            spawnBoss();
            background.clear(0.6f);
            background.setLayer(STBackground.GLITCH, 0f, 0f);
        }
    }

    private void spawnBoss() {
        STEnemy boss = STEnemy.spawnRingEnemy(enemyPool, activeEnemies,
            STTransitions.BOSS_X, STTransitions.BOSS_Y, 0f, 0f, STEnemy.EnemyType.BOSS, bossRegion,
            0.55f, 155f, 1.1f, 1.1f, 24, 360f, 4, 1.25f);
        boss.scoreValue = 10000;
        boss.scaleX = STTransitions.BOSS_SIZE / boss.width;
        boss.scaleY = STTransitions.BOSS_SIZE / boss.height;
        boss.hitboxRadius *= 1.45f;
        boss.useBoss();
    }

    // Đoạn kết theo nhạc.
    // Dừng chiến đấu, giữ đạn cũ bay tiếp, giao chuyển động cho STTransitions và giữ khung trắng để nối cảnh sau.

    private void beginEnding() {
        state = GameState.ENDING;
        resetHitCombo();
        lasers.clear();
        pickups.clear();
        background.clear(0.45f);
        updateEnding(0f);
    }

    private void updateEnding(float delta) {
        transitions.updateEnding(stageTime, player);
        background.updateStars(delta);
        // Đạn giữ nguyên vận tốc và tự về pool khi ra ngoài màn hình; đoạn kết không kiểm tra va chạm.
        STBullet.updateBullets(bulletPool, activeBullets, delta);
        whiteHole.update(delta, score, bossDefeated, stageTime);
        whiteHole.setDissolve(transitions.dissolveProgress());
        background.update(delta, stageTime, whiteHole.musicPulse());
        updateHUDAnimations(delta);
        if (transitions.isFinished()) {
            state = transitions.isSuccessful() ? GameState.COMPLETE : GameState.FAILED;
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
            // Để bóng tàu tan rõ ràng, cho bộ lọc đang chạy dịu xuống dù nhạc đã dừng.
            background.clear(0.3f);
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

    // Chờ tàu tan hết khi hết HP; thất bại cuối bài chỉ mở menu sau khi hố đã tan.
    private void updateFailureMenu(float delta) {
        if (state == GameState.GAME_OVER) {
            failureDelay += delta;
            if (failureDelay >= 1.5f) gameMenu.requestFailure("Điểm: " + String.format("%07d", score));
        } else if (state == GameState.FAILED) {
            String reason = score < STWhiteHole.SCORE_TARGET
                ? "Vẫn còn gì đấy đang cản chúng ta...? Hố trắng sao?!"
                : "Cánh cổng vẫn còn bị phong ấn bởi...";
            gameMenu.requestFailure(reason);
        }
    }

    // Điểm và chuỗi bắn trúng.
    // Cộng điểm mỗi hit, thưởng hạ tàu và duy trì hoặc đặt lại hệ số combo.

    public void addScore(int amount) {
        this.score += amount;
        // 7 là số chữ số tối thiểu; điểm lớn hơn tự mở rộng, không thêm số 0 ở đầu sớm.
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
    // Nội suy HP, cập nhật hướng dẫn rồi vẽ thế giới, HUD và bộ lọc toàn màn hình.

    private void updateHUDAnimations(float delta) {
        displayedHealth = MathUtils.lerp(displayedHealth, player.getHealth(), Math.min(1f, delta * 10f));
        healFlash = Math.max(0f, healFlash - delta);
        healthPulseTime += delta;
        hudStage.act(delta);
    }

    private void updateHUD() {
        int playerHealth = player.getHealth();
        controlsPanel.updateVisibility(stageTime, INTRO_END);
        controlsPanel.setVisible(controlsPanel.isVisible() && state == GameState.RUNNING);
        healthBar.setValue(playerHealth == 0 ? 0f : displayedHealth);
        STPlayerShip.healthColor(healthColor, playerHealth, healthPulseTime);
        healthFill.getSprite().setColor(healthColor);
        healthLabel.setColor(healthColor);
        healthLabel.setText(playerHealth + "%" + (healFlash > 0f && playerHealth > 0 ? "  +" + healedAmount + "%" : ""));
    }

    private float trackProgress() {
        return MathUtils.clamp(stageTime / STTransitions.TRACK_DURATION, 0f, 1f);
    }

    private void drawGameplay() {
        Gdx.gl.glClearColor(0.015f, 0.02f, 0.03f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        gameViewport.apply();
        game.batch.setProjectionMatrix(gameCamera.combined);
        float shakeX = background.shakeX();
        float shakeY = background.shakeY();
        whiteHole.draw(game.batch, hudPixel, player.width, player.height, gameViewport, shakeX, shakeY);
        // Move the view without changing gameplay positions or collision geometry.
        gameCamera.position.add(shakeX, shakeY, 0f);
        gameCamera.update();
        game.batch.setProjectionMatrix(gameCamera.combined);

        // Scene2D can leave a faded tint in the shared batch after the intro.
        game.batch.setColor(Color.WHITE);
        game.batch.begin();
        shapes.update();
        background.drawStars(shapes);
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
        if (transitions.isEnding()) transitions.drawPlayer(game.batch, playerRegion, player);
        else player.draw(game.batch);
        game.batch.setColor(1f, 1f, 1f, transitions.combatOpacity());
        STEnemy.drawEnemies(activeEnemies, game.batch);
        game.batch.setColor(Color.WHITE);
        transitions.drawBossEntrance(game.batch, deathShader);
        if (!transitions.isEnding()) player.drawHitbox(shapes);
        game.batch.end();
        gameCamera.position.sub(shakeX, shakeY, 0f);
        gameCamera.update();
    }

    private void drawHUD() {
        hudViewport.apply();
        float shakeX = background.shakeX(), shakeY = background.shakeY();
        hudViewport.getCamera().position.add(shakeX, shakeY, 0f);
        hudViewport.getCamera().update();
        hudStage.draw();
        hudViewport.getCamera().position.sub(shakeX, shakeY, 0f);
        hudViewport.getCamera().update();
        game.batch.setColor(Color.WHITE);
        // Thanh thời gian bám mép dưới của cùng khung 16:9 với HUD và gameplay.
        edgeViewport.apply();
        float pixelShakeX = shakeX;
        float pixelShakeY = shakeY;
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
        if (!background.hasScreenEffect()) return;
        edgeViewport.apply();
        game.batch.setProjectionMatrix(edgeViewport.getCamera().combined);
        float width = edgeViewport.getWorldWidth(), height = edgeViewport.getWorldHeight();
        background.applyScreenFilters(game.batch, width, height);
        game.batch.begin();
        shapes.update();
        background.draw(game.batch, shapes, width, height);
        game.batch.end();
        game.batch.setColor(Color.WHITE);
    }

    /** Lớp đen mờ dần trong khoảng nghỉ đầu bài, phủ cả cảnh chơi và HUD. */
    private void drawEntryFade() {
        if (entryFadeTime >= ENTRY_FADE_SECONDS) return;
        float progress = entryFadeTime / ENTRY_FADE_SECONDS;
        float alpha = 1f - progress * progress * (3f - 2f * progress);
        edgeViewport.apply();
        game.batch.setProjectionMatrix(edgeViewport.getCamera().combined);
        game.batch.begin();
        shapes.update();
        shapes.setColor(0f, 0f, 0f, alpha);
        shapes.filledRectangle(0f, 0f, edgeViewport.getWorldWidth(), edgeViewport.getWorldHeight());
        game.batch.end();
        game.batch.setColor(Color.WHITE);
    }

}
