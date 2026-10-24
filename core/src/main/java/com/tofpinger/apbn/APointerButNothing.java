package com.tofpinger.apbn;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.FileHandleResolver;
import com.badlogic.gdx.assets.loaders.resolvers.InternalFileHandleResolver;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGeneratorLoader;
import com.badlogic.gdx.graphics.g2d.freetype.FreetypeFontLoader;
import com.tofpinger.apbn.dancingline.*;
import com.tofpinger.apbn.spacetouhou.SpaceTouhouScreen;

public class APointerButNothing extends Game {
    public static final int V_WIDTH = 1280;
    public static final int V_HEIGHT = 720;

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

        this.safeSetScreen(new SpaceTouhouScreen(this));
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
        // General load

        // Load freetypefont
        initFonts();

        // Load DancingLineScreen assets
        assets.load("audio/intro.ogg", Music.class);
        assets.load("audio/die_sound.wav", Sound.class);

        // Load SpaceTouhouScreen assets
        assets.load("textures/ui/ui_red_heart.png", Texture.class);
        assets.load("textures/ui/ui_broken_heart.png", Texture.class);
        assets.load("textures/background/starry_pattern.png", Texture.class);
        assets.load("textures/ships/playerShip1_red.png", Texture.class);
        assets.load("textures/ships/lasers/laserBlue01.png", Texture.class);

        assets.load("textures/ships/meteors/meteorBrown_big1.png", Texture.class);
        assets.load("textures/ships/enemies/enemyBlack1.png", Texture.class);
        assets.load("textures/ships/enemies/enemyRed1.png", Texture.class);
        assets.load("textures/ships/lasers/laserRed06.png", Texture.class);

        assets.load("audio/touhou_graze.mp3", Sound.class);
        assets.load("audio/touhou_bad_apple.mp3", Music.class);

        assets.finishLoading();
    }

    private void initFonts() {
        FileHandleResolver resolver = new InternalFileHandleResolver();
        assets.setLoader(FreeTypeFontGenerator.class, new FreeTypeFontGeneratorLoader(resolver));
        assets.setLoader(BitmapFont.class, ".ttf", new FreetypeFontLoader(resolver));

        FreetypeFontLoader.FreeTypeFontLoaderParameter caviar24Params = new FreetypeFontLoader.FreeTypeFontLoaderParameter();
        caviar24Params.fontFileName = "fonts/caviar_dreams_vi.ttf";
        caviar24Params.fontParameters.size = 24;
        caviar24Params.fontParameters.color = Color.WHITE;

        final String VI_LOWER_CHARS = "àáảãạăằắẳẵặâầấẩẫậèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵđ";
        final String VI_UPPER_CHARS = "ÀÁẢÃẠĂẰẮẲẴẶÂẦẤẨẪẬÈÉẺẼẸÊỀẾỂỄỆÌÍỈĨỊÒÓỎÕỌÔỒỐỔỖỘƠỜỚỞỠỢÙÚỦŨỤƯỪỨỬỮỰỲÝỶỸỴĐ";
        caviar24Params.fontParameters.characters = FreeTypeFontGenerator.DEFAULT_CHARS + VI_LOWER_CHARS + VI_UPPER_CHARS;

        assets.load("caviar_24.ttf", BitmapFont.class, caviar24Params);
    }

    public void safeSetScreen(final Screen newScreen) {
        Screen oldScreen = this.getScreen();
        this.setScreen(newScreen);
        if (oldScreen != null) {
            oldScreen.dispose();
        }
    }
}
