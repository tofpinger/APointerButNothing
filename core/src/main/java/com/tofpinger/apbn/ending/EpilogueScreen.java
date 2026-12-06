package com.tofpinger.apbn.ending;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.audio.GameAudio.Clip;
import com.tofpinger.apbn.audio.MusicTrack;
import com.tofpinger.apbn.intro.AssetCatalog;
import com.tofpinger.apbn.intro.BloomLayout;
import com.tofpinger.apbn.intro.DialogueRenderer;
import com.tofpinger.apbn.intro.GameConfig;
import com.tofpinger.apbn.intro.PoyntingCursor;
import com.tofpinger.apbn.progress.Chapter;
import com.tofpinger.apbn.ui.GameMenu;
import com.tofpinger.apbn.ui.GameFrame;
import com.tofpinger.apbn.ui.MenuView;

import java.util.Random;

/** Màn kết độc lập, mở đầu trên nền đen với các chữ số nhị phân rồi chuyển sang cảnh thế giới tự khôi phục. */
public final class EpilogueScreen extends ScreenAdapter {
    public enum State { WHITE_VOID, BOUNDARY_ERROR, REWIND, RESTORING, RESTORED, FIRST_PETAL }

    private static final float OPENING_FADE_SECONDS = 5f;
    private static final float MUSIC_FADE_SECONDS = 1.2f;
    private static final float REWIND_FADE_SECONDS = 0.6f;
    private static final int BINARY_COLUMN_COUNT = 58;
    private static final float BINARY_COLUMN_MARGIN = 80f;

    private static final class BinaryColumn {
        float x, y, speed, size, opacity;
        int length, fadedLength;
        String fadedDigits, brightDigits, lastDigit;
    }

    private static final String[] WHITE_VOID_LINES = {
            "Mình... làm được rồi?",
            "Hình như... không còn ranh giới nào nữa?",
            "Không có tường.\nKhông có cửa sổ.\nKhông còn gì giữ mình lại nữa!",
            "Mình... tự do rồi!"
    };
    private static final float[] WHITE_VOID_LINE_SECONDS = {4f, 4.5f, 7f, 4f};
    private static final float WHITE_VOID_FINAL_PAUSE_SECONDS = 1.5f;
    private static final float WHITE_VOID_SECONDS = whiteVoidDuration();
    private static final Color SYSTEM_TEXT_COLOR = new Color(1f, 51f / 255f, 51f / 255f, 1f);
    private static final Color SYSTEM_TEXT_SHADOW = new Color(0f, 0f, 0f, 0.85f);
    private static final float RESTORING_NOTICE_SIZE = 51f;
    private static final float RESTORING_TOP_MARGIN_RATIO = 0.08f;
    private static final float WARNING_IMAGE_SCALE = 0.5f;
    private static final String BOUNDARY_WARNING_IMAGE = "textures/story/warning/warning3.png";
    private static final String RESTORED_WARNING_IMAGE = "textures/story/warning/warning5.png";
    private static final String[] BOUNDARY_LINES = {
            "Poynting: Ơ...? Sao mình không đi tiếp được?",
            "SYSTEM:\nSYSTEM EXCEPTION\nPointer position: INVALID\nWorld boundary: EXCEEDED\nAttempting recovery...",
            "Poynting: Khoan đã! Không... Đừng đưa mình quay về!",
            "Khi đi xa hơn nơi thế giới được phép tồn tại, chính thế giới bắt đầu tự sửa lại mình."
    };
    private static final float BOUNDARY_FIRST_END = 5f;
    private static final float BOUNDARY_SYSTEM_END = 8.5f;
    private static final float BOUNDARY_SECOND_END = 14f;
    private static final float BOUNDARY_ERROR_SECONDS = 19.9f;
    private static final float[] FREEZE_AT = {1.8f, 6.3f, 11.4f, 16.4f, 18.2f};
    private static final float FREEZE_SECONDS = 0.13f;
    private static final int TRAIL_LENGTH = 24;
    private static final float RESTORING_SECONDS = 2.3f;
    private static final float RESTORED_SECONDS = 2.4f;
    private static final int FIRST_FALLING_PETAL = 11; // Layer_1_front, cánh ngoài phía trước.
    private static final float PETAL_SHAKE_START = 0.15f;
    private static final float PETAL_SHAKE_SECONDS = 0.8f;
    private static final float PETAL_FALL_SECONDS = 2f;
    private static final float FIRST_PETAL_DIALOGUE_START = 4.2f;
    private static final float FIRST_PETAL_TITLE_START = 10.2f;
    private static final float END_SECONDS = FIRST_PETAL_TITLE_START + 2f;
    private static final String FIRST_PETAL_LINE = "... Cậu thấy không...? Lần này, mình... làm được rồi.";
    private static final String END_TITLE = "A POINTER BUT NOTHING";
    private static final float DIALOGUE_TEXT_SCALE = DialogueRenderer.DEFAULT_TEXT_SCALE;

    private final APointerButNothing game;
    private GameMenu gameMenu;
    private boolean completed;
    private final FitViewport viewport = new FitViewport(GameConfig.WORLD_WIDTH, GameConfig.WORLD_HEIGHT);
    private final FitViewport textViewport = new FitViewport(GameConfig.WORLD_WIDTH, GameConfig.WORLD_HEIGHT);
    private final SpriteBatch batch;
    private final GlyphLayout textLayout = new GlyphLayout();
    private final Vector3 mouseWorld = new Vector3();
    private final float[] trailX = new float[TRAIL_LENGTH];
    private final float[] trailY = new float[TRAIL_LENGTH];
    private final BinaryColumn[] binaryColumns = new BinaryColumn[BINARY_COLUMN_COUNT];
    // Tất cả texture, sound và font thuộc catalog này; không dùng tài nguyên của IntroScreen đã dispose.
    private AssetCatalog assets;
    private MusicTrack endMusic, rewindSound, linkedTune;
    private boolean linkedTuneStarted;
    private boolean linkedTuneHandedOff;
    private DialogueRenderer dialogue;
    private EpilogueRewind rewind;
    private PoyntingCursor poynting;
    private Sprite[] roomStages;
    private Sprite[] bloomPetals;
    private Sprite bloomBaseBack;
    private Sprite bloomBaseFront;
    private Sprite bloomCore;
    private Sprite whiteFlash;
    private Sprite boundaryGhost;
    private Texture boundaryWarningTexture;
    private Texture restoredWarningTexture;
    private Texture whiteCoverPixel;
    private BitmapFont binaryFont;
    private float boundaryX, boundaryY, boundaryTargetX, boundaryTargetY;
    private float lastMouseMoveTime = -100f;
    private float nextRollbackTime;
    private int trailHead;
    private float fontLineHeight;
    private float firstPetalX, firstPetalY;
    private float openingFadeTime;
    private final InputAdapter input = new InputAdapter() {
        @Override
        public boolean touchDown(int screenX, int screenY, int pointer, int button) {
            return pointer == 0 && GameFrame.contains(screenX, screenY) && handleDialogueClick();
        }

        @Override
        public boolean mouseMoved(int screenX, int screenY) {
            return updateBoundaryPointer(screenX, screenY);
        }

        @Override
        public boolean touchDragged(int screenX, int screenY, int pointer) {
            return updateBoundaryPointer(screenX, screenY);
        }
    };

    private State state = State.WHITE_VOID;
    private float stateTime;
    private boolean disposed;

    public EpilogueScreen(APointerButNothing game) {
        this.game = game;
        batch = game.batch;
        try {
            queueAssets();
            boundaryWarningTexture = game.assets.get(BOUNDARY_WARNING_IMAGE, Texture.class);
            restoredWarningTexture = game.assets.get(RESTORED_WARNING_IMAGE, Texture.class);
            boundaryWarningTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            restoredWarningTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            fontLineHeight = assets.getFont().getLineHeight();
            endMusic = new MusicTrack(game.audio, Clip.END, game.assets.get(Clip.END.path, Music.class));
            rewindSound = new MusicTrack(game.audio, Clip.REWIND, game.assets.get(Clip.REWIND.path, Music.class));
            linkedTune = new MusicTrack(game.audio, Clip.LINKED_TUNE,
                    game.assets.get(Clip.LINKED_TUNE.path, Music.class));
            gameMenu = new GameMenu(game, Chapter.EPILOGUE, () -> game.openChapter(Chapter.EPILOGUE),
                    this::pauseAudio, this::resumeAudio);
            dialogue = new DialogueRenderer(assets);
            poynting = new PoyntingCursor(assets);
            poynting.setVisible(false);
            prepareVisuals();
            // Prepare memory snapshots before the first frame, not during the visible rewind.
            rewind = new EpilogueRewind(game);
            enterState(State.WHITE_VOID);
        } catch (RuntimeException e) {
            dispose();
            throw e;
        }
    }

    // Vòng đời Screen, menu tạm dừng và tài nguyên của cảnh.
    @Override
    public void show() {
        gameMenu.attach(input, null);
        endMusic.play(true, MUSIC_FADE_SECONDS);
    }

    @Override
    public void render(float delta) {
        if (disposed || gameMenu.renderIfOpen(delta)) return;
        float dt = gameMenu.gameplayDelta(MathUtils.clamp(delta, 0f, 0.1f));
        dialogue.update(dt);
        if (state == State.WHITE_VOID && openingFadeTime < OPENING_FADE_SECONDS) {
            openingFadeTime = Math.min(OPENING_FADE_SECONDS, openingFadeTime + dt);
        } else {
            stateTime += dt;
        }
        if (state == State.WHITE_VOID || state == State.BOUNDARY_ERROR) updateBinaryColumns(dt);
        if (state == State.BOUNDARY_ERROR) updateBoundaryError(dt);
        if (state == State.FIRST_PETAL) updateFirstPetal();
        if (stateTime >= durationFor(state)) {
            advanceState();
        }
        updateAudio(dt);

        if (state == State.WHITE_VOID || state == State.BOUNDARY_ERROR) {
            Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        } else {
            // Keep any uncovered edges dark like the final room backdrop.
            float clear = state == State.FIRST_PETAL || state == State.RESTORED ? 0.015f : 1f;
            Gdx.gl.glClearColor(clear, clear, clear, 1f);
        }
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        if (state == State.WHITE_VOID) renderWhiteVoid();
        else if (state == State.BOUNDARY_ERROR) renderBoundaryError();
        else if (state == State.REWIND) {
            rewind.draw(batch, assets.getFont(), stateTime);
            renderRestoreMessage();
        }
        else if (state == State.RESTORING) {
            renderRestoring();
            renderRestoreMessage();
        } else if (state == State.RESTORED) renderRestored();
        else if (state == State.FIRST_PETAL) renderFirstPetal();
        gameMenu.afterRender();
        if (!completed && dt > 0f && state == State.FIRST_PETAL && stateTime >= END_SECONDS) {
            completed = true;
            linkedTuneHandedOff = true;
            game.completeChapter(Chapter.EPILOGUE, linkedTune);
        }
    }

    @Override
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        viewport.update(width, height, true);
        textViewport.update(width, height, true);
        gameMenu.resize(width, height);
        if (rewind != null) rewind.resize(width, height);
    }

    @Override
    public void pause() {
        gameMenu.requestPause();
    }

    @Override
    public void hide() {
        if (gameMenu != null) gameMenu.hide();
        if (endMusic != null) endMusic.stop();
        if (rewindSound != null) rewindSound.stop();
        if (linkedTune != null && !linkedTuneHandedOff) linkedTune.stop();
    }

    @Override
    public void dispose() {
        if (disposed) return;
        hide();
        disposed = true;
        if (gameMenu != null) gameMenu.dispose();
        if (dialogue != null) dialogue.dispose();
        if (rewind != null) rewind.dispose();
        if (binaryFont != null) binaryFont.dispose();
        if (whiteCoverPixel != null) whiteCoverPixel.dispose();
        if (assets != null) assets.dispose();
    }

    public void queueAssets() {
        MenuView.queueAssets(game);
        for (Clip clip : new Clip[]{Clip.END, Clip.REWIND, Clip.LINKED_TUNE}) {
            if (!game.assets.isLoaded(clip.path)) game.assets.load(clip.path, Music.class);
        }
        assets = new AssetCatalog(game.assets);
        assets.load();
        String[] textures = {
            "textures/story/interlude/sea_edge_recolored.png",
            BOUNDARY_WARNING_IMAGE,
            RESTORED_WARNING_IMAGE,
            "textures/ships/Gradient-Space-Cursor-Ship.png",
            "textures/ships/enemies/enemyBlue2.png",
            "textures/ships/enemies/enemyBlack1.png",
            "textures/ships/enemies/enemyBlack2.png"
        };
        for (String path : textures) {
            if (!game.assets.isLoaded(path)) game.assets.load(path, com.badlogic.gdx.graphics.Texture.class);
        }
        for (int i = 0; i < 12; i++) {
            String path = "textures/story/interlude/sea_edge_crack_frames/frame_"
                    + (i < 10 ? "0" : "") + i + ".png";
            if (!game.assets.isLoaded(path)) game.assets.load(path, com.badlogic.gdx.graphics.Texture.class);
        }
        game.assets.finishLoading();
    }

    // Âm thanh chương V: nhạc mở đầu → glitch tua ngược → im lặng → cánh hoa/tiêu đề cuối.
    // Fade cuối mỗi đoạn dùng đồng hồ cảnh, nên tạm dừng không làm lệch mốc âm thanh.
    private void updateAudio(float delta) {
        if (state == State.BOUNDARY_ERROR && stateTime >= BOUNDARY_ERROR_SECONDS - MUSIC_FADE_SECONDS) {
            endMusic.fadeOut(Math.max(0f, BOUNDARY_ERROR_SECONDS - stateTime));
        }
        if (state == State.REWIND && stateTime >= EpilogueRewind.DURATION - REWIND_FADE_SECONDS) {
            rewindSound.fadeOut(Math.max(0f, EpilogueRewind.DURATION - stateTime));
        }
        if (state == State.FIRST_PETAL) {
            if (!linkedTuneStarted && stateTime >= PETAL_SHAKE_START + PETAL_SHAKE_SECONDS) {
                linkedTuneStarted = true;
                linkedTune.play(false, MUSIC_FADE_SECONDS);
            }
        }
        endMusic.update(delta);
        rewindSound.update(delta);
        linkedTune.update(delta);
    }

    private void pauseAudio() {
        endMusic.pause();
        rewindSound.pause();
        linkedTune.pause();
    }

    private void resumeAudio() {
        endMusic.resume();
        rewindSound.resume();
        linkedTune.resume();
    }

    private void prepareVisuals() {
        roomStages = new Sprite[GameConfig.ROOM_OVERVIEW_DAMAGE_IMAGES.size() + 1];
        roomStages[0] = roomSprite(GameConfig.ROOM_OVERVIEW_IMAGE);
        for (int i = 0; i < GameConfig.ROOM_OVERVIEW_DAMAGE_IMAGES.size(); i++) {
            roomStages[i + 1] = roomSprite(GameConfig.ROOM_OVERVIEW_DAMAGE_IMAGES.get(i));
        }
        bloomBaseBack = new Sprite(assets.getBloomBaseBackTexture());
        bloomBaseFront = new Sprite(assets.getBloomBaseFrontTexture());
        bloomCore = new Sprite(assets.getBloomCoreTexture());
        float x = GameConfig.FLOWER_COMPOSITION_CENTER_X;
        float y = GameConfig.FLOWER_COMPOSITION_CENTER_Y;
        float scale = GameConfig.OVERVIEW_FLOWER_SCALE;
        BloomLayout.placeBaseBack(bloomBaseBack, x, y, scale);
        BloomLayout.placeBaseFront(bloomBaseFront, x, y, scale);
        BloomLayout.placeCore(bloomCore, x, y, scale);
        bloomPetals = new Sprite[GameConfig.PETAL_COUNT];
        for (int i = 0; i < bloomPetals.length; i++) {
            bloomPetals[i] = new Sprite(assets.getPetalTexture(i));
            BloomLayout.placePetal(bloomPetals[i], i, x, y, scale, 0f, 0f, 0f);
        }
        whiteFlash = new Sprite(assets.getTexture(GameConfig.WHITE_FLASH_IMAGE));
        boundaryGhost = new Sprite(assets.getTexture(GameConfig.POYNTING_CURSOR_IMAGE));
        createWhiteCoverPixel();
        createBinaryFont();
        createBinaryColumns();
    }

    private void createBinaryFont() {
        com.badlogic.gdx.files.FileHandle fontFile = Gdx.files.internal("fonts/Consolas Regular.ttf");
        if (!fontFile.exists()) {
            String windowsDirectory = System.getenv("WINDIR");
            if (windowsDirectory == null) return;
            fontFile = Gdx.files.absolute(windowsDirectory + "/Fonts/consola.ttf");
        }
        if (!fontFile.exists()) return;
        FreeTypeFontGenerator generator = new FreeTypeFontGenerator(fontFile);
        try {
            FreeTypeFontGenerator.FreeTypeFontParameter parameter =
                    new FreeTypeFontGenerator.FreeTypeFontParameter();
            parameter.size = 24;
            parameter.characters = "01";
            parameter.color = Color.WHITE;
            binaryFont = generator.generateFont(parameter);
        } finally {
            generator.dispose();
        }
    }

    private void createWhiteCoverPixel() {
        Pixmap pixel = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        try {
            pixel.setColor(Color.WHITE);
            pixel.fill();
            whiteCoverPixel = new Texture(pixel);
        } finally {
            pixel.dispose();
        }
    }

    private void createBinaryColumns() {
        Random random = new Random(2026);
        float spacing = GameConfig.WORLD_WIDTH / binaryColumns.length;
        for (int i = 0; i < binaryColumns.length; i++) {
            BinaryColumn column = new BinaryColumn();
            column.x = (i + 0.5f) * spacing + (random.nextFloat() - 0.5f) * spacing * 0.5f;
            column.y = GameConfig.WORLD_HEIGHT * (0.58f + random.nextFloat() * 0.52f);
            column.speed = 5f + random.nextFloat() * 9f;
            column.size = (36f + random.nextFloat() * 28f) / 3f;
            column.opacity = 0.55f + random.nextFloat() * 0.35f;
            column.length = 8 + random.nextInt(20);
            column.fadedLength = column.length / 2;
            StringBuilder faded = new StringBuilder();
            StringBuilder bright = new StringBuilder();
            for (int digitIndex = 0; digitIndex < column.length; digitIndex++) {
                StringBuilder segment = digitIndex < column.fadedLength ? faded : bright;
                if (segment.length() > 0) segment.append('\n');
                char digit = random.nextBoolean() ? '0' : '1';
                segment.append(digit);
                if (digitIndex == column.length - 1) column.lastDigit = String.valueOf(digit);
            }
            column.fadedDigits = faded.toString();
            column.brightDigits = bright.toString();
            binaryColumns[i] = column;
        }
    }

    private void updateBinaryColumns(float delta) {
        if (delta <= 0f) return;
        for (BinaryColumn column : binaryColumns) {
            column.y -= column.speed * delta;
            if (column.y < -BINARY_COLUMN_MARGIN) {
                column.y = GameConfig.WORLD_HEIGHT + BINARY_COLUMN_MARGIN
                        + column.length * column.size;
            }
        }
    }

    private void drawBinaryColumns() {
        BitmapFont font = binaryFont != null ? binaryFont : assets.getFont();
        float lineHeight = font.getLineHeight();
        float oldScaleX = font.getData().scaleX;
        float oldScaleY = font.getData().scaleY;
        float oldColor = font.getColor().toFloatBits();
        try {
            for (BinaryColumn column : binaryColumns) {
                font.getData().setScale(column.size / lineHeight);
                font.setColor(0.28f, 0.58f, 1f, column.opacity * 0.35f);
                font.draw(batch, column.fadedDigits, column.x, column.y);
                font.setColor(0.38f, 0.76f, 1f, column.opacity);
                font.draw(batch, column.brightDigits, column.x,
                        column.y - column.fadedLength * column.size);
                font.setColor(0.55f, 0.9f, 1f, Math.min(1f, column.opacity + 0.1f));
                font.draw(batch, column.lastDigit, column.x,
                        column.y - (column.length - 1) * column.size);
            }
        } finally {
            font.getData().setScale(oldScaleX, oldScaleY);
            Color.abgr8888ToColor(font.getColor(), oldColor);
            batch.setColor(Color.WHITE);
        }
    }

    private boolean updateBoundaryPointer(int screenX, int screenY) {
        if (state != State.BOUNDARY_ERROR || stateTime >= 16f) return false;
        viewport.unproject(mouseWorld.set(screenX, screenY, 0f));
        boundaryTargetX = MathUtils.clamp(mouseWorld.x, 40f, GameConfig.WORLD_WIDTH - 40f);
        boundaryTargetY = MathUtils.clamp(mouseWorld.y, 40f, GameConfig.WORLD_HEIGHT - 40f);
        lastMouseMoveTime = stateTime;
        return true;
    }

    private Sprite roomSprite(String path) {
        Sprite sprite = new Sprite(assets.getTexture(path));
        float width = GameConfig.fitWidth(sprite.getTexture().getWidth(), sprite.getTexture().getHeight(),
                GameConfig.ROOM_WIDTH, GameConfig.ROOM_HEIGHT);
        float height = GameConfig.fitHeight(sprite.getTexture().getWidth(), sprite.getTexture().getHeight(),
                GameConfig.ROOM_WIDTH, GameConfig.ROOM_HEIGHT);
        sprite.setBounds(GameConfig.ROOM_X + (GameConfig.ROOM_WIDTH - width) * 0.5f,
                GameConfig.ROOM_Y + (GameConfig.ROOM_HEIGHT - height) * 0.5f, width, height);
        return sprite;
    }

    private void renderRestoring() {
        // Repeat a few visual frames while the room rebuilds; the render loop keeps running.
        float held = stateTime > 1.12f && stateTime < 1.25f ? 1.12f : stateTime;
        float sampled = (float) Math.floor(held * 40f) / 40f;
        float progress = MathUtils.clamp(sampled / RESTORING_SECONDS, 0f, 1f);
        float reveal = MathUtils.clamp(progress / 0.12f, 0f, 1f);
        float repair = MathUtils.clamp((progress - 0.08f) / 0.92f, 0f, 1f)
                * (roomStages.length - 1);
        int step = Math.min((int) repair, roomStages.length - 2);
        float blend = repair >= roomStages.length - 1 ? 1f : repair - step;
        int damagedIndex = roomStages.length - 1 - step;
        int restoredIndex = Math.max(0, damagedIndex - 1);

        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        drawRestoringStage(roomStages[damagedIndex], reveal);
        if (blend > 0f) drawRestoringStage(roomStages[restoredIndex], reveal * blend);
        if (progress > 0.23f) {
            float closure = MathUtils.clamp((progress - 0.23f) / 0.77f, 0f, 1f);
            closure = closure * closure * (3f - 2f * closure);
            drawClosedFlower(closure, true);
        }
        float warning = ((int) (stateTime * 23f) % 19 < 2) ? 0.12f : 0.055f;
        whiteFlash.setBounds(0f, 0f, GameConfig.WORLD_WIDTH, GameConfig.WORLD_HEIGHT);
        whiteFlash.setColor(0.95f, 0.06f, 0.10f, warning);
        whiteFlash.draw(batch);
        whiteFlash.setColor(Color.WHITE);
        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void drawClosedFlower(float closure, boolean returning) {
        // Keep the same front/back petal order as the opening flower, so Poynting
        // finishes inside the bud instead of being painted over its closed petals.
        for (int i = 0; i < bloomPetals.length; i++) {
            Sprite petal = bloomPetals[i];
            BloomLayout.placePetal(petal, i, GameConfig.FLOWER_COMPOSITION_CENTER_X,
                    GameConfig.FLOWER_COMPOSITION_CENTER_Y, GameConfig.OVERVIEW_FLOWER_SCALE, 0f, 0f, 0f);
            if (returning) {
                float angle = MathUtils.PI2 * i / bloomPetals.length;
                petal.translate(MathUtils.cos(angle) * (1f - closure) * 220f,
                        MathUtils.sin(angle) * (1f - closure) * 170f);
            }
        }
        bloomBaseBack.draw(batch);
        for (int first = bloomPetals.length - BloomLayout.PETALS_PER_LAYER;
             first >= 0; first -= BloomLayout.PETALS_PER_LAYER) {
            bloomPetals[first].draw(batch);
        }
        bloomCore.draw(batch);
        if (returning) {
            float fromX = GameConfig.WINDOW_CENTER_X;
            float fromY = GameConfig.WINDOW_CENTER_Y;
            float toX = bloomCore.getX() + bloomCore.getWidth() * 0.5f;
            float toY = bloomCore.getY() + bloomCore.getHeight() * 0.5f;
            poynting.placeAt(MathUtils.lerp(fromX, toX, closure), MathUtils.lerp(fromY, toY, closure));
        }
        poynting.render(batch);
        for (int first = 0; first < bloomPetals.length; first += BloomLayout.PETALS_PER_LAYER) {
            for (int i = first + 1; i < first + BloomLayout.PETALS_PER_LAYER; i++) {
                bloomPetals[i].draw(batch);
            }
        }
        bloomBaseFront.draw(batch);
    }

    private void renderRestored() {
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        roomStages[0].draw(batch);
        drawClosedFlower(1f, false);
        batch.end();
        drawSystemNotice("SYSTEM RESTORED\nAll changes have been reverted.\nNo progress saved.");
    }

    private void renderRestoreMessage() {
        drawSystemNotice("RESTORING PREVIOUS STATE...");
    }

    private void drawSystemNotice(String message) {
        drawSystemNotice(message, 0f, 0f);
    }

    private void drawSystemNotice(String message, float offsetX, float offsetY) {
        textViewport.apply();
        batch.setProjectionMatrix(textViewport.getCamera().combined);
        batch.begin();
        boolean boundaryWarning = BOUNDARY_LINES[1].equals(message);
        Texture warningImage = boundaryWarning ? boundaryWarningTexture
                : message.startsWith("SYSTEM RESTORED") ? restoredWarningTexture : null;
        if (warningImage != null) {
            float width = textViewport.getWorldWidth();
            float height = textViewport.getWorldHeight();
            // Giữ lớp phủ đỏ của cảnh báo nhưng không vẽ chữ cũ chồng lên ảnh.
            dialogue.drawText(batch, textViewport,
                    boundaryWarning ? "epilogue.boundary.1" : "epilogue.system-restored.warning",
                    "", DialogueRenderer.ANCHOR_CENTER, Color.WHITE, false);
            float fit = Math.min(width * 0.8f / warningImage.getWidth(),
                    height * 0.88f / warningImage.getHeight()) * WARNING_IMAGE_SCALE;
            float imageWidth = warningImage.getWidth() * fit;
            float imageHeight = warningImage.getHeight() * fit;
            batch.setColor(Color.WHITE);
            batch.draw(warningImage, (width - imageWidth) * 0.5f,
                    (height - imageHeight) * 0.5f, imageWidth, imageHeight);
            batch.end();
            return;
        }
        BitmapFont font = assets.getFont();
        float oldX = font.getData().scaleX, oldY = font.getData().scaleY;
        float oldColor = font.getColor().toFloatBits();
        float width = textViewport.getWorldWidth();
        float height = textViewport.getWorldHeight();
        float wrapWidth = width * 0.88f;
        float scale = RESTORING_NOTICE_SIZE / fontLineHeight;
        do {
            font.getData().setScale(scale);
            textLayout.setText(font, message, SYSTEM_TEXT_COLOR, wrapWidth, Align.center, true);
            if (textLayout.height <= height * 0.78f || scale <= 0.2f) break;
            scale *= 0.9f;
        } while (true);
        float x = (width - wrapWidth) * 0.5f + offsetX;
        float y = height * (1f - RESTORING_TOP_MARGIN_RATIO) + offsetY;
        textLayout.setText(font, message, SYSTEM_TEXT_SHADOW, wrapWidth, Align.center, true);
        font.draw(batch, textLayout, x + 2f, y - 2f);
        textLayout.setText(font, message, SYSTEM_TEXT_COLOR, wrapWidth, Align.center, true);
        font.draw(batch, textLayout, x, y);
        font.getData().setScale(oldX, oldY);
        Color.abgr8888ToColor(font.getColor(), oldColor);
        batch.end();
    }

    private void drawRestoringStage(Sprite stage, float alpha) {
        stage.setAlpha(alpha);
        stage.draw(batch);
        stage.setColor(Color.WHITE);
    }

    private void updateFirstPetal() {
        Sprite petal = bloomPetals[FIRST_FALLING_PETAL];
        petal.setPosition(firstPetalX, firstPetalY);
        petal.setRotation(0f);
        float elapsed = stateTime - PETAL_SHAKE_START;
        if (elapsed > 0f && elapsed < PETAL_SHAKE_SECONDS) {
            float strength = elapsed / PETAL_SHAKE_SECONDS;
            petal.setPosition(firstPetalX + MathUtils.sin(elapsed * 38f) * 7f * strength, firstPetalY);
            petal.setRotation(MathUtils.sin(elapsed * 32f) * 5f * strength);
        } else if (elapsed >= PETAL_SHAKE_SECONDS) {
            float fallTime = elapsed - PETAL_SHAKE_SECONDS;
            float progress = Math.min(1f, fallTime / PETAL_FALL_SECONDS);
            float drift = progress * progress * (3f - 2f * progress);
            float floorY = bloomBaseFront.getY() - 90f;
            float y = MathUtils.lerp(firstPetalY, floorY, progress * progress);
            float x = firstPetalX - 180f * drift + MathUtils.sin(fallTime * 11f) * 7f * (1f - progress);
            petal.setPosition(x, y);
            petal.setRotation(-75f * drift);
        }

    }

    private void renderFirstPetal() {
        if (stateTime >= FIRST_PETAL_TITLE_START) {
            renderEndTitle();
            return;
        }
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        roomStages[0].draw(batch);
        bloomBaseBack.draw(batch);
        for (int first = bloomPetals.length - BloomLayout.PETALS_PER_LAYER;
             first >= 0; first -= BloomLayout.PETALS_PER_LAYER) {
            bloomPetals[first].draw(batch);
        }
        bloomCore.draw(batch);
        poynting.render(batch); // Ở trong nụ, bị các cánh phía trước che.
        for (int first = 0; first < bloomPetals.length; first += BloomLayout.PETALS_PER_LAYER) {
            for (int i = first + 1; i < first + BloomLayout.PETALS_PER_LAYER; i++) {
                if (i != FIRST_FALLING_PETAL || stateTime < PETAL_SHAKE_START + PETAL_SHAKE_SECONDS) {
                    bloomPetals[i].draw(batch);
                }
            }
        }
        bloomBaseFront.draw(batch);
        if (stateTime >= PETAL_SHAKE_START + PETAL_SHAKE_SECONDS) {
            bloomPetals[FIRST_FALLING_PETAL].draw(batch);
        }
        batch.end();
        if (stateTime >= FIRST_PETAL_DIALOGUE_START) {
            drawDialogueText("epilogue.first-petal", FIRST_PETAL_LINE);
        }
    }

    private void renderEndTitle() {
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        float fade = MathUtils.clamp((stateTime - FIRST_PETAL_TITLE_START) / 1.1f, 0f, 1f);
        roomStages[0].setColor(0.58f, 0.61f, 0.74f, 1f - fade);
        roomStages[0].draw(batch);
        roomStages[0].setColor(Color.WHITE);
        batch.end();

        textViewport.apply();
        batch.setProjectionMatrix(textViewport.getCamera().combined);
        batch.begin();
        BitmapFont font = assets.getFont();
        float width = textViewport.getWorldWidth();
        float height = textViewport.getWorldHeight();
        float wrapWidth = width * 0.9f;
        float scale = MathUtils.clamp(Math.min(width * 0.065f, height * 0.11f), 22f, 72f)
                / fontLineHeight;
        do {
            font.getData().setScale(scale);
            textLayout.setText(font, END_TITLE, Color.WHITE, wrapWidth, Align.center, true);
            if (textLayout.height <= height * 0.7f || scale <= 0.15f) break;
            scale *= 0.9f;
        } while (true);
        font.setColor(1f, 1f, 1f, fade);
        font.draw(batch, textLayout, (width - wrapWidth) * 0.5f, (height + textLayout.height) * 0.5f);
        font.setColor(Color.WHITE);
        font.getData().setScale(1f);
        batch.end();
    }

    private void updateBoundaryError(float delta) {
        float dt = MathUtils.clamp(delta, 0f, 0.1f);
        boolean frozen = false;
        for (float start : FREEZE_AT) {
            if (stateTime >= start && stateTime < start + FREEZE_SECONDS) {
                frozen = true;
                break;
            }
        }
        if (!frozen) {
            float targetX = boundaryTargetX;
            float targetY = boundaryTargetY;
            if (stateTime - lastMouseMoveTime > 1.2f) {
                targetX = GameConfig.WORLD_WIDTH * 0.5f + MathUtils.sin(stateTime * 1.3f) * 125f;
                targetY = GameConfig.WORLD_HEIGHT * 0.5f + MathUtils.cos(stateTime * 0.9f) * 65f;
            }
            // Pointer input fades out before the forced rollback fully takes over.
            float rollback = MathUtils.clamp((stateTime - 8f) / 8f, 0f, 1f);
            rollback = rollback * rollback * (3f - 2f * rollback);
            targetX = MathUtils.lerp(targetX,
                    GameConfig.WORLD_WIDTH * 0.5f + MathUtils.sin(stateTime * 1.3f) * 125f, rollback);
            targetY = MathUtils.lerp(targetY,
                    GameConfig.WORLD_HEIGHT * 0.5f + MathUtils.cos(stateTime * 0.9f) * 65f, rollback);
            float follow = 1f - (float) Math.exp(-5f * dt);
            boundaryX = MathUtils.lerp(boundaryX, targetX, follow);
            boundaryY = MathUtils.lerp(boundaryY, targetY, follow);
            if (stateTime >= nextRollbackTime) {
                boundaryX = trailX[(trailHead + TRAIL_LENGTH - 14) % TRAIL_LENGTH];
                boundaryY = trailY[(trailHead + TRAIL_LENGTH - 14) % TRAIL_LENGTH];
                nextRollbackTime += 2.7f;
            }
            trailHead = (trailHead + 1) % TRAIL_LENGTH;
            trailX[trailHead] = boundaryX;
            trailY[trailHead] = boundaryY;
            poynting.placeAt(boundaryX, boundaryY);
        }
    }

    private void renderBoundaryError() {
        boolean systemWarning = stateTime >= BOUNDARY_FIRST_END && stateTime < BOUNDARY_SYSTEM_END;
        float shakeX = 0f, shakeY = 0f;
        if (systemWarning) {
            float elapsed = stateTime - BOUNDARY_FIRST_END;
            // The whole warning scene keeps shaking, with a stronger jolt on entry.
            float impact = 1f - smooth(MathUtils.clamp(elapsed / 0.28f, 0f, 1f));
            float strength = 5f + 7f * impact;
            shakeX = MathUtils.sin(stateTime * 73f) * strength;
            shakeY = MathUtils.cos(stateTime * 61f) * strength * 0.65f;
        }
        float cameraX = viewport.getCamera().position.x;
        float cameraY = viewport.getCamera().position.y;
        viewport.getCamera().position.add(-shakeX * viewport.getWorldWidth() / viewport.getScreenWidth(),
                -shakeY * viewport.getWorldHeight() / viewport.getScreenHeight(), 0f);
        viewport.getCamera().update();
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        drawBinaryColumns();
        for (int i = 4; i >= 1; i--) {
            drawBoundaryGhost(trailHead - i * 3, 0f, 0f, 0.05f + (5 - i) * 0.035f, Color.CYAN);
        }
        drawBoundaryGhost(trailHead - 8, -70f, 25f, 0.33f, Color.CYAN);
        drawBoundaryGhost(trailHead - 16, 80f, -35f, 0.26f, SYSTEM_TEXT_COLOR);
        poynting.render(batch);
        batch.end();
        viewport.getCamera().position.set(cameraX, cameraY, 0f);
        viewport.getCamera().update();
        if (systemWarning) {
            viewport.apply();
            batch.setProjectionMatrix(viewport.getCamera().combined);
            batch.begin();
            float warning = 0.10f + 0.04f * (0.5f + 0.5f * MathUtils.sin(stateTime * 12f));
            whiteFlash.setBounds(0f, 0f, GameConfig.WORLD_WIDTH, GameConfig.WORLD_HEIGHT);
            whiteFlash.setColor(0.95f, 0.06f, 0.10f, warning);
            whiteFlash.draw(batch);
            whiteFlash.setColor(Color.WHITE);
            batch.end();
        }

        if (stateTime < BOUNDARY_FIRST_END) {
            drawDialogueText("epilogue.boundary.0", BOUNDARY_LINES[0]);
        } else if (stateTime < BOUNDARY_SYSTEM_END) {
            drawSystemNotice(BOUNDARY_LINES[1], shakeX, shakeY);
        } else if (stateTime < BOUNDARY_SECOND_END) {
            drawDialogueText("epilogue.boundary.2", BOUNDARY_LINES[2]);
        } else {
            drawDialogueText("epilogue.boundary.3", BOUNDARY_LINES[3]);
        }
    }

    private void drawBoundaryGhost(int historyIndex, float offsetX, float offsetY, float alpha, Color color) {
        int index = (historyIndex % TRAIL_LENGTH + TRAIL_LENGTH) % TRAIL_LENGTH;
        float width = poynting.getWidth();
        float height = poynting.getHeight();
        boundaryGhost.setBounds(trailX[index] + offsetX - width * 0.5f,
                trailY[index] + offsetY - height * 0.5f, width, height);
        boundaryGhost.setColor(color.r, color.g, color.b, alpha);
        boundaryGhost.draw(batch);
    }

    private void renderWhiteVoid() {
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.setColor(Color.WHITE);
        batch.begin();
        drawBinaryColumns();
        poynting.render(batch);
        if (openingFadeTime < OPENING_FADE_SECONDS) {
            float progress = MathUtils.clamp(openingFadeTime / OPENING_FADE_SECONDS, 0f, 1f);
            batch.setColor(1f, 1f, 1f, 1f - smooth(progress));
            batch.draw(whiteCoverPixel, 0f, 0f, GameConfig.WORLD_WIDTH, GameConfig.WORLD_HEIGHT);
            batch.setColor(Color.WHITE);
        }
        batch.end();
        if (openingFadeTime < OPENING_FADE_SECONDS) return;
        int lineIndex = whiteVoidLineAt(stateTime);
        drawDialogueText("epilogue.white-void." + lineIndex,
                WHITE_VOID_LINES[lineIndex]);
    }

    private void drawDialogueText(String key, String text) {
        textViewport.apply();
        batch.setProjectionMatrix(textViewport.getCamera().combined);
        batch.begin();
        dialogue.drawText(batch, textViewport, key, text,
                DialogueRenderer.ANCHOR_BOTTOM, Color.WHITE, DIALOGUE_TEXT_SCALE, true);
        batch.end();
    }

    private boolean handleDialogueClick() {
        if (state == State.WHITE_VOID) {
            if (openingFadeTime < OPENING_FADE_SECONDS) return true;
            int lineIndex = whiteVoidLineAt(stateTime);
            String key = "epilogue.white-void." + lineIndex;
            if (dialogue.revealAll(key)) return true;
            stateTime = lineIndex == WHITE_VOID_LINES.length - 1
                    ? WHITE_VOID_SECONDS : whiteVoidLineEnd(lineIndex);
            return true;
        }
        if (state == State.BOUNDARY_ERROR) {
            String key;
            float nextTime;
            if (stateTime < BOUNDARY_FIRST_END) {
                key = "epilogue.boundary.0";
                nextTime = BOUNDARY_FIRST_END;
            } else if (stateTime < BOUNDARY_SYSTEM_END) {
                // The system warning must finish on its own, even if the player clicks.
                return true;
            } else if (stateTime < BOUNDARY_SECOND_END) {
                key = "epilogue.boundary.2";
                nextTime = BOUNDARY_SECOND_END;
            } else if (stateTime < BOUNDARY_ERROR_SECONDS) {
                key = "epilogue.boundary.3";
                nextTime = BOUNDARY_ERROR_SECONDS;
            } else {
                return false;
            }
            if (dialogue.revealAll(key)) return true;
            stateTime = nextTime;
            return true;
        }
        if (state == State.FIRST_PETAL && stateTime >= FIRST_PETAL_DIALOGUE_START
                && stateTime < FIRST_PETAL_TITLE_START) {
            if (dialogue.revealAll("epilogue.first-petal")) return true;
            stateTime = FIRST_PETAL_TITLE_START;
            return true;
        }
        return false;
    }

    private static float whiteVoidLineEnd(int lineIndex) {
        float end = 0f;
        for (int i = 0; i <= lineIndex; i++) end += WHITE_VOID_LINE_SECONDS[i];
        return end;
    }

    private static int whiteVoidLineAt(float time) {
        float elapsed = 0f;
        for (int i = 0; i < WHITE_VOID_LINE_SECONDS.length - 1; i++) {
            elapsed += WHITE_VOID_LINE_SECONDS[i];
            if (time < elapsed) return i;
        }
        return WHITE_VOID_LINES.length - 1;
    }

    private static float whiteVoidDuration() {
        float duration = WHITE_VOID_FINAL_PAUSE_SECONDS;
        for (float lineSeconds : WHITE_VOID_LINE_SECONDS) duration += lineSeconds;
        return duration;
    }

    private static float smooth(float value) {
        return value * value * (3f - 2f * value);
    }

    private static float durationFor(State current) {
        switch (current) {
            case WHITE_VOID: return WHITE_VOID_SECONDS;
            case BOUNDARY_ERROR: return BOUNDARY_ERROR_SECONDS;
            case REWIND: return EpilogueRewind.DURATION;
            case RESTORING: return RESTORING_SECONDS;
            case RESTORED: return RESTORED_SECONDS;
            default: return Float.POSITIVE_INFINITY;
        }
    }

    private void advanceState() {
        switch (state) {
            case WHITE_VOID: enterState(State.BOUNDARY_ERROR); break;
            case BOUNDARY_ERROR: enterState(State.REWIND); break;
            case REWIND: enterState(State.RESTORING); break;
            case RESTORING: enterState(State.RESTORED); break;
            case RESTORED: enterState(State.FIRST_PETAL); break;
            default: break;
        }
    }

    private void enterState(State next) {
        if (next == State.REWIND) {
            if (rewind == null) rewind = new EpilogueRewind(game);
            endMusic.fadeOut(MUSIC_FADE_SECONDS); // Cả trường hợp người chơi bấm bỏ qua thoại.
            rewindSound.play(true, 0.25f);
        } else if (next == State.RESTORING) {
            rewindSound.stop(); // Từ sau tua ngược đến khi cánh hoa tách ra: hoàn toàn im lặng.
        }
        state = next;
        stateTime = 0f;
        if (dialogue != null) dialogue.resetReveal();
        if (poynting != null) {
            if (next == State.WHITE_VOID) {
                openingFadeTime = 0f;
                poynting.setFrame(GameConfig.POYNTING_CLOSE_WIDTH, GameConfig.POYNTING_CLOSE_HEIGHT);
                poynting.placeAt(GameConfig.WORLD_WIDTH * 0.5f, GameConfig.WORLD_HEIGHT * 0.5f);
                poynting.setVisible(true);
            } else if (next == State.BOUNDARY_ERROR) {
                poynting.setFrame(GameConfig.POYNTING_CLOSE_WIDTH, GameConfig.POYNTING_CLOSE_HEIGHT);
                boundaryX = boundaryTargetX = GameConfig.WORLD_WIDTH * 0.5f;
                boundaryY = boundaryTargetY = GameConfig.WORLD_HEIGHT * 0.5f;
                for (int i = 0; i < TRAIL_LENGTH; i++) {
                    trailX[i] = boundaryX;
                    trailY[i] = boundaryY;
                }
                trailHead = 0;
                lastMouseMoveTime = -100f;
                nextRollbackTime = 2.7f;
                poynting.placeAt(boundaryX, boundaryY);
                poynting.setVisible(true);
            } else if (next == State.RESTORING || next == State.RESTORED || next == State.FIRST_PETAL) {
                viewport.getCamera().position.set(GameConfig.WORLD_WIDTH * 0.5f,
                        GameConfig.WORLD_HEIGHT * 0.5f, 0f);
                viewport.getCamera().update();
                for (int i = 0; i < bloomPetals.length; i++) {
                    BloomLayout.placePetal(bloomPetals[i], i,
                            GameConfig.FLOWER_COMPOSITION_CENTER_X, GameConfig.FLOWER_COMPOSITION_CENTER_Y,
                            GameConfig.OVERVIEW_FLOWER_SCALE, 0f, 0f, 0f);
                }
                BloomLayout.placePetal(bloomPetals[FIRST_FALLING_PETAL], FIRST_FALLING_PETAL,
                        GameConfig.FLOWER_COMPOSITION_CENTER_X, GameConfig.FLOWER_COMPOSITION_CENTER_Y,
                        GameConfig.OVERVIEW_FLOWER_SCALE, 0f, 0f, 0f);
                firstPetalX = bloomPetals[FIRST_FALLING_PETAL].getX();
                firstPetalY = bloomPetals[FIRST_FALLING_PETAL].getY();
                poynting.setFrame(GameConfig.POYNTING_WIDE_WIDTH, GameConfig.POYNTING_WIDE_HEIGHT);
                poynting.placeAt(bloomCore.getX() + bloomCore.getWidth() * 0.5f,
                        bloomCore.getY() + bloomCore.getHeight() * 0.5f);
                poynting.setVisible(true);
            } else {
                poynting.setVisible(false);
            }
        }
    }

}
