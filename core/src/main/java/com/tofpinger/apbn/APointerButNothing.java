package com.tofpinger.apbn;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.FileHandleResolver;
import com.badlogic.gdx.assets.loaders.resolvers.InternalFileHandleResolver;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGeneratorLoader;
import com.badlogic.gdx.graphics.g2d.freetype.FreetypeFontLoader;
import com.tofpinger.apbn.dancingline.DancingLineScreen;
import com.tofpinger.apbn.audio.GameAudio;
import com.tofpinger.apbn.audio.MusicTrack;
import com.tofpinger.apbn.settings.GameSettings;
import com.tofpinger.apbn.ending.CreditsScreen;
import com.tofpinger.apbn.intro.IntroScreen;
import com.tofpinger.apbn.interlude.HorizonInterludeScreen;
import com.tofpinger.apbn.ending.EpilogueScreen;
import com.tofpinger.apbn.progress.Chapter;
import com.tofpinger.apbn.progress.GameProgress;
import com.tofpinger.apbn.spacetouhou.SpaceTouhouScreen;
import com.tofpinger.apbn.ui.MainMenuScreen;
import com.tofpinger.apbn.ui.GameFrame;

public class APointerButNothing extends Game {
    public static final int V_WIDTH = 1280;
    public static final int V_HEIGHT = 720;

    public SpriteBatch batch;
    public AssetManager assets;
    public BitmapFont font;
    public GameProgress progress;
    public GameAudio audio;
    public GameSettings settings;
    private Chapter activeChapter;
    private boolean chapterCompleted;

    @Override
    public void create() {
        batch = new SpriteBatch();
        assets = new AssetManager();
        audio = new GameAudio(Gdx.app.getPreferences("apbn-audio"));
        settings = new GameSettings(Gdx.app.getPreferences("apbn-settings"));
        settings.applyStartupDisplay();

        queueAssets();
        font = assets.get("caviar_24.ttf", BitmapFont.class);
        progress = new GameProgress(settings);

//        DLLevelConverter.convertOldLevelToTiled("levels/sunnyrain.json", "levels/sunnyrain_tiled.json");

        openMainMenu();
    }

    @Override
    public void render() {
        super.render();
        GameFrame.clearBars();
    }

    @Override
    public void dispose() {
        super.dispose();

        if (this.getScreen() != null) {
            this.getScreen().dispose();
        }
        assets.dispose();
        batch.dispose();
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

    public void safeSetScreen(final Screen newScreen) {
        Screen oldScreen = this.getScreen();
        if (oldScreen != null) {
            // Dừng/giải phóng cảnh cũ trước show(): hai cảnh có thể dùng cùng Music từ AssetManager.
            // Nếu dispose sau show(), chơi lại cùng chương sẽ dừng luôn nhạc vừa bắt đầu.
            this.setScreen(null);
            oldScreen.dispose();
        }
        this.setScreen(newScreen);
    }

    // Điều hướng tập trung: menu chỉ chọn phần, asset gameplay vẫn do từng Screen nạp.
    public void openMainMenu() {
        activeChapter = null;
        chapterCompleted = false;
        safeSetScreen(new MainMenuScreen(this));
    }

    public void openChapter(Chapter chapter) {
        if (!progress.isUnlocked(chapter)) return;
        Screen next = switch (chapter) {
            case DANCING_LINE -> new DancingLineScreen(this);
            case SPACE_TOUHOU -> new SpaceTouhouScreen(this);
            case ROOM -> new IntroScreen(this);
            case HORIZON -> new HorizonInterludeScreen(this);
            case EPILOGUE -> new EpilogueScreen(this);
        };
        safeSetScreen(next);
        progress.start(chapter);
        activeChapter = chapter;
        chapterCompleted = false;
    }

    public void openCredits(MusicTrack music) {
        activeChapter = null;
        chapterCompleted = false;
        safeSetScreen(new CreditsScreen(this, music));
    }

    // Screen gọi cuối render, sau hoạt cảnh thắng, để không dispose tài nguyên giữa lúc đang vẽ.
    public void completeChapter(Chapter chapter) {
        completeChapter(chapter, null);
    }

    public void completeChapter(Chapter chapter, MusicTrack endingMusic) {
        if (chapter != activeChapter || chapterCompleted) return;
        chapterCompleted = true;
        Chapter next = progress.complete(chapter);
        if (next != null) openChapter(next);
        else openCredits(endingMusic);
    }
}
