package com.tofpinger.apbn;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.tofpinger.apbn.dancingline.*;

public class APointerButNothing extends Game {
    public SpriteBatch batch;
    public AssetManager assets;
    public BitmapFont font;

    @Override
    public void create() {
        batch = new SpriteBatch();
        font = new BitmapFont();
        assets = new AssetManager();

        queueAssets();

//        DLLevelConverter.convertOldLevelToTiled("levels/level1.json", "levels/level1_tiled.json");

        this.safeSetScreen(new DancingLineScreen(this));
    }

    @Override
    public void dispose() {
        super.dispose();

        batch.dispose();
        assets.dispose();
        if (this.getScreen() != null) {
            this.getScreen().dispose();
        }
    }

    public void queueAssets() {
        assets.load("audio/intro.ogg", Music.class);
        assets.load("audio/die_sound.wav", Sound.class);

        assets.finishLoading();
    }

    public void safeSetScreen(final Screen newScreen) {
        Screen oldScreen = this.getScreen();
        this.setScreen(newScreen);
        if (oldScreen != null) {
            oldScreen.dispose();
        }
    }
}
