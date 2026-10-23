package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.viewport.*;
import com.tofpinger.apbn.APointerButNothing;

public class SpaceTouhouScreen extends ScreenAdapter {
    public final APointerButNothing game;

    // Camera & viewport decl
    private OrthographicCamera gameCamera;
    private Viewport gameViewport;

    // HUD stage decl
    private Stage hudStage;
    private Viewport hudViewport;
    private final int hudPad = 10;

    // UI elements decl
    private Image[] heartImages;
    private final int heartNum = 3;
    private final int heartSize = 32;
    private final int heartPad = 4;
    private Drawable brokenHeartDrawable;
    private Label scoreLabel;
    private int playerHealth = 3;
    private int score = 0;

    // State decl
    public enum GameState {
        PAUSED,
        PLAYING,
        GAME_OVER
    }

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
    }

    private void setupHUD() {
        Table hudTable = new Table();
        hudTable.top().left();
        hudTable.setFillParent(true);

        Texture redHeartTex = game.assets.get("textures/ui/ui_red_heart.png", Texture.class);
        Texture brokenHeartTex = game.assets.get("textures/ui/ui_broken_heart.png", Texture.class);

        brokenHeartDrawable = new TextureRegionDrawable(brokenHeartTex);

        // red hearts init
        heartImages = new Image[heartNum];
        Table heartTable = new Table();
        for (int i = 0; i < heartNum; ++i) {
            heartImages[i] = new Image(redHeartTex);
            heartTable.add(heartImages[i]).size(heartSize, heartSize).pad(heartPad);
        }

        // Score label init
        Label.LabelStyle labelStyle = new Label.LabelStyle(caviar24, Color.WHITE);
        scoreLabel = new Label("ĐIỂM: 000000", labelStyle);

        hudTable.add(heartTable).left().pad(hudPad);
        hudTable.add(scoreLabel).expandX().right().pad(hudPad);

        hudStage.addActor(hudTable);
    }

    @Override
    public void render(float delta) {
        // Clear screen
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        // Draw gameplay
        gameViewport.apply();
        game.batch.setProjectionMatrix(gameCamera.combined);
        game.batch.begin();

        // TODO: draw game elements

        game.batch.end();

        hudViewport.apply();
        hudStage.act(delta);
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
