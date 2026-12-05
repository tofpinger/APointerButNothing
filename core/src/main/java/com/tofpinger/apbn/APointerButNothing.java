package com.tofpinger.apbn;

import com.badlogic.gdx.Gdx;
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
import com.tofpinger.apbn.dancingline.DancingLineScreen;
import com.tofpinger.apbn.ending.EpilogueScreen;
import com.tofpinger.apbn.interlude.HorizonInterludeScreen;
import com.tofpinger.apbn.spacetouhou.SpaceTouhouScreen;

import java.util.Locale;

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

//        DLLevelConverter.convertOldLevelToTiled("levels/sunnyrain.json", "levels/sunnyrain_tiled.json");

        String requestedScreen = System.getProperty("apbn.screen", "")
                .trim().toLowerCase(Locale.ROOT);
        if (requestedScreen.isEmpty() && Boolean.getBoolean("apbn.previewEnding")) {
            safeSetScreen(new EpilogueScreen(true));
        } else if (requestedScreen.isEmpty() && Boolean.getBoolean("apbn.previewInterlude")) {
            safeSetScreen(new HorizonInterludeScreen(true, this::startSpaceTouhou));
        } else {
            switch (requestedScreen.isEmpty() ? "intro" : requestedScreen) {
                case "intro":
                case "opening":
                    safeSetScreen(new SplashScreen(this));
                    break;
                case "dancingline":
                case "dancing-line":
                    startDancingLine();
                    break;
                case "interlude":
                    safeSetScreen(new HorizonInterludeScreen(true, null));
                    break;
                case "spacetouhou":
                case "space-touhou":
                    startSpaceTouhou();
                    break;
                default:
                    Gdx.app.error("APBN", "Màn khởi chạy không hợp lệ: " + requestedScreen
                            + ". Dùng intro, dancingline, interlude hoặc spacetouhou.");
                    safeSetScreen(new SplashScreen(this));
                    break;
            }
        }
    }

    @Override
    public void dispose() {
        super.dispose();

        if (getScreen() != null) getScreen().dispose();
        if (font != null) font.dispose();
        if (batch != null) batch.dispose();
        if (assets != null) assets.dispose();
    }

    public void queueAssets() {
        // General load

        // Load freetypefont
        initFonts();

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

    public void startDancingLine() {
        safeSetScreen(new DancingLineScreen(this));
    }

    public void showHorizonInterlude() {
        safeSetScreen(new HorizonInterludeScreen(false, this::startSpaceTouhou));
    }

    public void startSpaceTouhou() {
        safeSetScreen(new SpaceTouhouScreen(this));
    }

    public void showEpilogue() {
        safeSetScreen(new EpilogueScreen(false));
    }

    public void safeSetScreen(final Screen newScreen) {
        Screen oldScreen = this.getScreen();
        this.setScreen(newScreen);
        if (oldScreen != null) {
            oldScreen.dispose();
        }
    }
}
