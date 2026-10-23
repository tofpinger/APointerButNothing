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
    private final int hudPad = 10;
    private float stageTime;

    // UI elements decl
    private Image[] heartImages;
    private final int heartNum = 3;
    private final int heartSize = 32;
    private final int heartPad = 4;
    private Drawable brokenHeartDrawable;
    private Label scoreLabel;
    private int playerHealth = 3;
    private int score = 0;

    // Background decl&init
    private Texture bgTile;
    private float bgScrollY = 0f;
    private float bgScrollSpeed = 15f;

    // Bullet pool decl
    private final int MAX_BULLET_NUM = 1000;
    private Array<STBullet> activeBullets;
    private Pool<STBullet> bulletPool;
    private TextureRegion bulletRegion;

    // playerShip decl
    private Texture playerTex;
    private STPlayerShip player;
    private float playerFireRate = 0.075f;
    private float playerShootTimer = 0f;
    private float playerShootSpeed = 900f;
    private TextureRegion playerLaserRegion;
    private Sound playerShootSFX;

    // Bgm decl
    private Music bgm;

    // Font decl
    private BitmapFont caviar24;

    public SpaceTouhouScreen(APointerButNothing game) {
        this.game = game;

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
    }

    private void setupHUD() {
        Table hudTable = new Table();
        hudTable.top().left();
        hudTable.setFillParent(true);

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
        playerHealth = 3;
        score = 0;
        state = GameState.RUNNING;
        stageTime = 0f;

        // Reset bullet pool
        // TODO: reset enemy pool
        activeBullets.clear();

        // Background init
        bgTile = game.assets.get("textures/background/starry_pattern.png", Texture.class);
        bgTile.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);

        // player init
        playerTex = game.assets.get("textures/ships/playerShip1_red.png", Texture.class);
        player = new STPlayerShip(APointerButNothing.V_WIDTH/2f,
            playerTex.getHeight()/2f + 10f, playerTex);
        playerLaserRegion = new TextureRegion(game.assets.get("textures/ships/lasers/laserBlue01.png", Texture.class));
        playerShootSFX = game.assets.get("audio/touhou_graze.mp3", Sound.class);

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

            // background update
            bgScrollY += bgScrollSpeed * delta;
            if (bgScrollY >= bgTile.getHeight()) bgScrollY %= bgTile.getHeight();

            // ship update
            player.update(delta);

            handlePlayerShooting(delta);
            STBullet.updateBullets(bulletPool, activeBullets, delta);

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

        // Draw playerShip
        player.draw(game.batch);
        STBullet.drawBullets(bulletPool, activeBullets, game.batch);

        game.batch.end();

        // Draw HUD
        hudViewport.apply();
        hudStage.draw();
    }

    // METHODS

    public void takeDamage() {
        if (playerHealth > 0) {
//            heartImages[--playerHealth].setVisible(false);
            heartImages[--playerHealth].setDrawable(brokenHeartDrawable);
        } else {
            // TODO: trigger game over
        }
    }

    public void addScore(int amount) {
        this.score += amount; // NEED HANDLING FOR OVERFLOW!!!!!!!!
        scoreLabel.setText(String.format("ĐIỂM: %07d", score));
    }

    private void handlePlayerShooting(float delta) {
        playerShootTimer += delta;

        boolean isShooting = Gdx.input.isKeyPressed(Input.Keys.SPACE) || Gdx.input.isTouched();

        if (isShooting && playerShootTimer >= playerFireRate) {
            playerShootTimer = 0f;
            STBullet.spawn5Bullets(bulletPool, activeBullets, player.pos.x, player.pos.y, playerShootSpeed, playerLaserRegion, true);
            playerShootSFX.play(0.5f, 1f, 1f);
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
