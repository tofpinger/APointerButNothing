package com.tofpinger.apbn.ending;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.audio.GameAudio.Clip;
import com.tofpinger.apbn.audio.MusicTrack;
import com.tofpinger.apbn.audio.SoundEffect;
import com.tofpinger.apbn.intro.AssetCatalog;
import com.tofpinger.apbn.intro.BloomLayout;
import com.tofpinger.apbn.intro.DialogueRenderer;
import com.tofpinger.apbn.intro.GameConfig;
import com.tofpinger.apbn.intro.FlowerPuzzle;
import com.tofpinger.apbn.intro.IntroVisuals;
import com.tofpinger.apbn.intro.LabBackdrop;
import com.tofpinger.apbn.intro.PoyntingCursor;
import com.tofpinger.apbn.progress.Chapter;
import com.tofpinger.apbn.ui.GameMenu;
import com.tofpinger.apbn.ui.GameFrame;
import com.tofpinger.apbn.ui.MenuView;

/** Chương V: khoảng trắng tưởng như vô hạn, lỗi ranh giới rồi thế giới tự khôi phục. */
public final class EpilogueScreen extends ScreenAdapter {
    public enum State { WHITE_VOID, BOUNDARY_ERROR, REWIND, RESTORING, RESTORED, FIRST_PETAL }

    private static final float OPENING_FADE_SECONDS = 5f;
    private static final float VOID_CURSOR_SCALE = 1.25f;
    private static final float MUSIC_FADE_SECONDS = 1.2f;
    private static final float REWIND_FADE_SECONDS = 0.6f;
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
    private static final float WARNING_FADE_SECONDS = 0.55f;
    private static final float WARNING_RECOVERY_SECONDS = 1.05f;
    private static final float REWIND_ENTRY_FADE_SECONDS = 0.65f;
    private static final float BOUNDARY_RECOVERY_END = BOUNDARY_SYSTEM_END + WARNING_RECOVERY_SECONDS;
    private static final float BOUNDARY_SECOND_END = 14f + WARNING_RECOVERY_SECONDS;
    private static final float BOUNDARY_ERROR_SECONDS = 19.9f + WARNING_RECOVERY_SECONDS;
    private static final float[] FREEZE_AT = {1.8f, 6.3f, 12.45f, 17.45f, 19.25f};
    private static final float FREEZE_SECONDS = 0.22f;
    private static final int TRAIL_LENGTH = 24;
    private static final float TRAIL_SAMPLE_SECONDS = 1f / 30f;
    private static final float RESTORING_SECONDS = 2.3f;
    private static final float RESTORED_SECONDS = 2.4f;
    private static final int FIRST_MOVING_PETAL = 11; // Layer_1_front, cánh ngoài phía trước.
    private static final float PETAL_TILT_START = 0.95f;
    private static final float PETAL_TILT_SECONDS = 2.3f;
    private static final float PETAL_TILT_DEGREES = -78f;
    private static final float PETAL_FADE_DELAY = 0.2f;
    private static final float PETAL_FADE_SECONDS = 0.65f;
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
    // Tất cả texture, sound và font thuộc catalog này; không dùng tài nguyên của IntroScreen đã dispose.
    private AssetCatalog assets;
    private MusicTrack endMusic, rewindSound, linkedTune;
    private SoundEffect petalSound;
    private boolean linkedTuneStarted;
    private boolean linkedTuneHandedOff;
    private DialogueRenderer dialogue;
    private EpilogueVisuals visuals;
    private EpilogueRewind rewind;
    private PoyntingCursor poynting;
    private LabBackdrop room;
    private IntroVisuals roomVisuals;
    private FlowerPuzzle bloom;
    private Sprite tiltingPetal;
    private Texture boundaryWarningTexture;
    private Texture restoredWarningTexture;
    private Texture whiteCoverPixel;
    private float boundaryX, boundaryY, boundaryTargetX, boundaryTargetY;
    private float lastMouseMoveTime = -100f;
    private float nextRollbackTime;
    private int trailHead;
    private float trailSampleTime;
    private float pointerSampleTime;
    private float voidTime;
    private float fontLineHeight;
    private BitmapFont endingTitleFont;
    private float petalPivotX, petalPivotY;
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
            endingTitleFont = game.assets.get(CreditsScreen.TITLE_FONT, BitmapFont.class);
            endMusic = new MusicTrack(game.audio, Clip.END, game.assets.get(Clip.END.path, Music.class));
            rewindSound = new MusicTrack(game.audio, Clip.REWIND, game.assets.get(Clip.REWIND.path, Music.class));
            linkedTune = new MusicTrack(game.audio, Clip.LINKED_TUNE,
                    game.assets.get(Clip.LINKED_TUNE.path, Music.class));
            petalSound = new SoundEffect(game.audio, Clip.PETAL, game.assets.get(Clip.PETAL.path, Sound.class));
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
        if (state == State.WHITE_VOID || state == State.BOUNDARY_ERROR) voidTime += dt;
        if (state == State.WHITE_VOID) poynting.placeAt(GameConfig.WORLD_WIDTH * 0.5f,
            GameConfig.WORLD_HEIGHT * 0.5f + MathUtils.sin(voidTime * 1.4f) * 8f);
        if (state == State.BOUNDARY_ERROR) updateBoundaryError(dt);
        if (state == State.RESTORING || state == State.RESTORED || state == State.FIRST_PETAL) {
            roomVisuals.update(dt);
            room.update(dt);
            bloom.update(dt);
        }
        if (state == State.FIRST_PETAL) updateFirstPetal();
        if (stateTime >= durationFor(state)) {
            advanceState();
        }
        updateAudio(dt);

        if (state == State.WHITE_VOID || state == State.BOUNDARY_ERROR) {
            Gdx.gl.glClearColor(0.90f, 0.91f, 0.93f, 1f);
        } else {
            // Keep any uncovered edges dark like the final room backdrop.
            float clear = state == State.FIRST_PETAL || state == State.RESTORED ? 0.015f : 1f;
            Gdx.gl.glClearColor(clear, clear, clear, 1f);
        }
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        if (state == State.WHITE_VOID) renderWhiteVoid();
        else if (state == State.BOUNDARY_ERROR) renderBoundaryError();
        else if (state == State.REWIND) {
            rewind.draw(batch, stateTime);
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
        if (petalSound != null) petalSound.stop();
    }

    @Override
    public void dispose() {
        if (disposed) return;
        hide();
        disposed = true;
        if (gameMenu != null) gameMenu.dispose();
        if (dialogue != null) dialogue.dispose();
        if (rewind != null) rewind.dispose();
        if (visuals != null) visuals.dispose();
        if (bloom != null) bloom.dispose();
        if (room != null) room.dispose();
        if (roomVisuals != null) roomVisuals.dispose();
        if (whiteCoverPixel != null) whiteCoverPixel.dispose();
        if (assets != null) assets.dispose();
    }

    public void queueAssets() {
        MenuView.queueAssets(game);
        MenuView.queueFont(game, CreditsScreen.TITLE_FONT, CreditsScreen.TITLE_FONT_SIZE, 0f);
        for (Clip clip : new Clip[]{Clip.END, Clip.REWIND, Clip.LINKED_TUNE}) {
            if (!game.assets.isLoaded(clip.path)) game.assets.load(clip.path, Music.class);
        }
        if (!game.assets.isLoaded(Clip.PETAL.path)) game.assets.load(Clip.PETAL.path, Sound.class);
        assets = new AssetCatalog(game.assets);
        assets.load();
        String[] textures = {
            "textures/story/interlude/sea_edge_recolored.png",
            "textures/story/interlude/sea_edge_crack_frames/frame_11.png",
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
            if (!linkedTuneStarted && stateTime >= PETAL_TILT_START) {
                linkedTuneStarted = true;
                petalSound.play();
                linkedTune.play(false, MUSIC_FADE_SECONDS);
            }
        }
        endMusic.update(delta);
        rewindSound.update(delta);
        linkedTune.update(delta);
        petalSound.update();
    }

    private void pauseAudio() {
        endMusic.pause();
        rewindSound.pause();
        linkedTune.pause();
        petalSound.pause();
    }

    private void resumeAudio() {
        endMusic.resume();
        rewindSound.resume();
        linkedTune.resume();
        petalSound.resume();
    }

    // Cùng bộ dựng phòng/hoa với Chương I để ánh sáng, bụi và glow luôn đồng bộ.
    private void prepareVisuals() {
        roomVisuals = new IntroVisuals();
        room = new LabBackdrop(assets, roomVisuals);
        bloom = new FlowerPuzzle(assets, poynting, roomVisuals);
        bloom.setPoyntingFrame(GameConfig.POYNTING_CLOSE_WIDTH, GameConfig.POYNTING_CLOSE_HEIGHT);
        tiltingPetal = new Sprite(assets.getPetalTexture(FIRST_MOVING_PETAL));
        resetTiltingPetal();
        createWhiteCoverPixel();
        visuals = new EpilogueVisuals(batch, whiteCoverPixel, assets.getTexture(GameConfig.POYNTING_CURSOR_IMAGE));
    }

    private void resetTiltingPetal() {
        BloomLayout.placePetal(tiltingPetal, FIRST_MOVING_PETAL,
            GameConfig.FLOWER_COMPOSITION_CENTER_X, GameConfig.FLOWER_COMPOSITION_CENTER_Y,
            GameConfig.OVERVIEW_FLOWER_SCALE, 0f, 0f, 0f);
        tiltingPetal.setScale(1f);
        tiltingPetal.setOrigin(tiltingPetal.getWidth() * 0.5f, tiltingPetal.getHeight() * 0.10f);
        tiltingPetal.setColor(Color.WHITE);
        petalPivotX = tiltingPetal.getX() + tiltingPetal.getOriginX();
        petalPivotY = tiltingPetal.getY() + tiltingPetal.getOriginY();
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

    private boolean updateBoundaryPointer(int screenX, int screenY) {
        if (state != State.BOUNDARY_ERROR || stateTime >= 16f) return false;
        viewport.unproject(mouseWorld.set(screenX, screenY, 0f));
        boundaryTargetX = MathUtils.clamp(mouseWorld.x, 40f, GameConfig.WORLD_WIDTH - 40f);
        boundaryTargetY = MathUtils.clamp(mouseWorld.y, 40f, GameConfig.WORLD_HEIGHT - 40f);
        lastMouseMoveTime = stateTime;
        return true;
    }

    // Ký ức cuối lóe trắng, rồi hiện nguyên căn phòng đã khôi phục; không ráp lại từng đồ vật.
    private void renderRestoring() {
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        room.drawRestored(batch, 1f);
        room.drawParticles(batch, 1f);
        drawClosedFlower();
        float white = 1f - smooth(MathUtils.clamp((stateTime - 0.10f) / 0.75f, 0f, 1f));
        if (white > 0f) {
            batch.setColor(1f, 1f, 1f, white);
            batch.draw(whiteCoverPixel, 0f, 0f, GameConfig.WORLD_WIDTH, GameConfig.WORLD_HEIGHT);
            batch.setColor(Color.WHITE);
        }
        batch.end();
    }

    private void drawClosedFlower() {
        roomVisuals.drawFlowerAura(batch, bloom);
        bloom.render(batch);
    }

    private void renderRestored() {
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        room.drawRestored(batch, 1f);
        room.drawParticles(batch, 1f);
        drawClosedFlower();
        batch.end();
        drawSystemNotice("SYSTEM RESTORED\nAll changes have been reverted.\nNo progress saved.");
    }

    private void renderRestoreMessage() {
        drawSystemNotice("RESTORING PREVIOUS STATE...");
    }

    private void drawSystemNotice(String message) {
        drawSystemNotice(message, 1f);
    }

    private void drawSystemNotice(String message, float opacity) {
        if (opacity <= 0f) return;
        textViewport.apply();
        batch.setProjectionMatrix(textViewport.getCamera().combined);
        batch.begin();
        boolean boundaryWarning = BOUNDARY_LINES[1].equals(message);
        Texture warningImage = boundaryWarning ? boundaryWarningTexture
                : message.startsWith("SYSTEM RESTORED") ? restoredWarningTexture : null;
        if (warningImage != null) {
            float width = textViewport.getWorldWidth();
            float height = textViewport.getWorldHeight();
            // Cảnh đầu tự điều khiển màu nền và đoạn hồi phục; cảnh đã khôi phục giữ lớp phủ riêng.
            if (!boundaryWarning) dialogue.drawText(batch, textViewport,
                    "epilogue.system-restored.warning", "", DialogueRenderer.ANCHOR_CENTER, Color.WHITE, false);
            float fit = Math.min(width * 0.8f / warningImage.getWidth(),
                    height * 0.88f / warningImage.getHeight()) * (boundaryWarning ? 0.70f : WARNING_IMAGE_SCALE);
            float imageWidth = warningImage.getWidth() * fit;
            float imageHeight = warningImage.getHeight() * fit;
            batch.setColor(1f, 1f, 1f, opacity);
            batch.draw(warningImage, (width - imageWidth) * 0.5f,
                    (height - imageHeight) * 0.5f, imageWidth, imageHeight);
            batch.setColor(Color.WHITE);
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
        float x = (width - wrapWidth) * 0.5f;
        float y = height * (1f - RESTORING_TOP_MARGIN_RATIO);
        textLayout.setText(font, message, SYSTEM_TEXT_SHADOW, wrapWidth, Align.center, true);
        font.draw(batch, textLayout, x + 2f, y - 2f);
        textLayout.setText(font, message, SYSTEM_TEXT_COLOR, wrapWidth, Align.center, true);
        font.draw(batch, textLayout, x, y);
        font.getData().setScale(oldX, oldY);
        Color.abgr8888ToColor(font.getColor(), oldColor);
        batch.end();
    }

    // Giữ gốc cánh làm trục: nghiêng ra ngoài nụ, dừng một nhịp rồi tan nhẹ tại chỗ.
    private void updateFirstPetal() {
        float elapsed = stateTime - PETAL_TILT_START;
        float progress = MathUtils.clamp(elapsed / PETAL_TILT_SECONDS, 0f, 1f);
        tiltingPetal.setPosition(petalPivotX - tiltingPetal.getOriginX(),
            petalPivotY - tiltingPetal.getOriginY());
        tiltingPetal.setRotation(PETAL_TILT_DEGREES * smooth(progress));
        float fade = MathUtils.clamp((elapsed - PETAL_TILT_SECONDS - PETAL_FADE_DELAY)
            / PETAL_FADE_SECONDS, 0f, 1f);
        tiltingPetal.setAlpha(1f - smooth(fade));
    }

    private void renderFirstPetal() {
        if (stateTime >= FIRST_PETAL_TITLE_START) {
            renderEndTitle();
            return;
        }
        boolean tilting = stateTime >= PETAL_TILT_START;
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        room.drawRestored(batch, 1f);
        room.drawParticles(batch, 1f);
        roomVisuals.drawFlowerAura(batch, bloom);
        bloom.render(batch, tilting ? FIRST_MOVING_PETAL : -1, tilting ? tiltingPetal : null);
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
        room.drawRestored(batch, 1f - fade);
        batch.end();

        textViewport.apply();
        batch.setProjectionMatrix(textViewport.getCamera().combined);
        batch.begin();
        // Cùng font và vị trí với phần mở credit, nên khi bàn giao tiêu đề vẫn đứng nguyên giữa.
        BitmapFont font = endingTitleFont;
        float oldX = font.getData().scaleX, oldY = font.getData().scaleY;
        float oldColor = font.getColor().toFloatBits();
        float width = textViewport.getWorldWidth(), height = textViewport.getWorldHeight();
        float wrapWidth = width * 0.9f;
        font.getData().setScale(width / APointerButNothing.V_WIDTH);
        font.setColor(1f, 1f, 1f, fade);
        textLayout.setText(font, END_TITLE, font.getColor(), wrapWidth, Align.center, true);
        font.draw(batch, textLayout, (width - wrapWidth) * 0.5f, (height + textLayout.height) * 0.5f);
        font.getData().setScale(oldX, oldY);
        Color.abgr8888ToColor(font.getColor(), oldColor);
        batch.end();
    }

    private void updateBoundaryError(float delta) {
        if (delta <= 0f) return;
        float dt = MathUtils.clamp(delta, 0f, 0.1f);
        pointerSampleTime += dt;
        boolean frozen = false;
        for (float start : FREEZE_AT) {
            if (stateTime >= start && stateTime < start + FREEZE_SECONDS) {
                frozen = true;
                break;
            }
        }
        float stutter = stateTime % 1.35f;
        frozen |= stutter >= 0.52f && stutter < 0.68f;
        float sampleSeconds = stateTime < BOUNDARY_FIRST_END ? 1f / 15f : 1f / 10f;
        if (!frozen && pointerSampleTime >= sampleSeconds) {
            float sampledDelta = Math.min(pointerSampleTime, 0.18f);
            pointerSampleTime = 0f;
            float targetX = boundaryTargetX, targetY = boundaryTargetY;
            float autoX = GameConfig.WORLD_WIDTH * 0.5f + MathUtils.sin(stateTime * 1.1f) * 140f;
            float autoY = GameConfig.WORLD_HEIGHT * 0.5f + MathUtils.sin(stateTime * 1.9f) * 24f;
            if (stateTime - lastMouseMoveTime > 1.2f) {
                targetX = autoX;
                targetY = autoY;
            }
            float rollback = smooth(MathUtils.clamp((stateTime - 8f) / 8f, 0f, 1f));
            float follow = 1f - (float)Math.exp(-10f * sampledDelta);
            boundaryX = MathUtils.lerp(boundaryX, MathUtils.lerp(targetX, autoX, rollback), follow);
            boundaryY = MathUtils.lerp(boundaryY, MathUtils.lerp(targetY, autoY, rollback), follow);
            if (stateTime >= nextRollbackTime) {
                boundaryX = trailX[(trailHead + TRAIL_LENGTH - 18) % TRAIL_LENGTH];
                boundaryY = trailY[(trailHead + TRAIL_LENGTH - 18) % TRAIL_LENGTH];
                nextRollbackTime = stateTime + 1.4f;
            }
            poynting.placeAt(boundaryX, boundaryY);
        }
        // Lịch sử vẫn lấy 30 mẫu/giây để lưu cả những khung con trỏ bị giữ lại.
        trailSampleTime += dt;
        while (trailSampleTime >= TRAIL_SAMPLE_SECONDS) {
            trailSampleTime -= TRAIL_SAMPLE_SECONDS;
            trailHead = (trailHead + 1) % TRAIL_LENGTH;
            trailX[trailHead] = boundaryX;
            trailY[trailHead] = boundaryY;
        }
    }

    /** Cảnh lỗi vẫn ở cùng khoảng trắng; bóng trễ nhẹ và một bản phân thân chỉ hiện theo từng cơn. */
    private void renderBoundaryError() {
        float warning = boundaryWarningStrength();
        float pulse = 0.5f + 0.5f * MathUtils.sin(stateTime * 23f);
        float shake = warning * (10f + pulse * 10f);
        OrthographicCamera camera = (OrthographicCamera)viewport.getCamera();
        camera.zoom = 1f - warning * 0.025f;
        camera.position.set(GameConfig.WORLD_WIDTH * 0.5f + MathUtils.sin(voidTime * 63f) * shake,
                GameConfig.WORLD_HEIGHT * 0.5f + MathUtils.sin(voidTime * 79f) * shake * 0.55f, 0f);
        camera.update();
        viewport.apply();
        batch.setProjectionMatrix(camera.combined);
        batch.setColor(Color.WHITE);
        batch.begin();
        float error = 0.16f + warning * 0.65f
            + smooth(MathUtils.clamp((stateTime - BOUNDARY_SECOND_END) / 4f, 0f, 1f)) * 0.20f;
        visuals.drawVoid(batch, voidTime, error, warning);
        for (int i = 3; i >= 1; i--) {
            int index = (trailHead - i * 3 + TRAIL_LENGTH) % TRAIL_LENGTH;
            visuals.drawTrail(batch, trailX[index], trailY[index], poynting.getWidth(), (4 - i) * 0.025f);
        }
        float splitPhase = stateTime % 1.4f;
        float split = smooth(MathUtils.clamp((splitPhase - 0.18f) / 0.10f, 0f, 1f))
            * (1f - smooth(MathUtils.clamp((splitPhase - 0.66f) / 0.22f, 0f, 1f)));
        drawBoundaryEcho(trailHead - 14, split * 0.30f);
        visuals.drawPoynting(batch, poynting, stateTime, error);
        batch.end();
        camera.zoom = 1f;
        camera.position.set(GameConfig.WORLD_WIDTH * 0.5f, GameConfig.WORLD_HEIGHT * 0.5f, 0f);
        camera.update();

        if (stateTime < BOUNDARY_FIRST_END) {
            drawDialogueText("epilogue.boundary.0", BOUNDARY_LINES[0]);
        } else if (stateTime < BOUNDARY_RECOVERY_END) {
            float opacity = stateTime < BOUNDARY_SYSTEM_END
                ? smooth(MathUtils.clamp((stateTime - BOUNDARY_FIRST_END) / 0.18f, 0f, 1f))
                : 1f - smooth(MathUtils.clamp((stateTime - BOUNDARY_SYSTEM_END) / WARNING_FADE_SECONDS, 0f, 1f));
            drawSystemNotice(BOUNDARY_LINES[1], opacity);
        } else if (stateTime < BOUNDARY_SECOND_END) {
            drawDialogueText("epilogue.boundary.2", BOUNDARY_LINES[2]);
        } else {
            drawDialogueText("epilogue.boundary.3", BOUNDARY_LINES[3]);
        }
        // Nối với khung trắng đầu của đoạn tua ngược, tránh cắt cảnh đột ngột.
        float exit = smooth(MathUtils.clamp((stateTime - (BOUNDARY_ERROR_SECONDS - REWIND_ENTRY_FADE_SECONDS))
            / REWIND_ENTRY_FADE_SECONDS, 0f, 1f));
        if (exit > 0f) {
            textViewport.apply();
            batch.setProjectionMatrix(textViewport.getCamera().combined);
            batch.begin();
            batch.setColor(1f, 1f, 1f, exit);
            batch.draw(whiteCoverPixel, 0f, 0f, GameConfig.WORLD_WIDTH, GameConfig.WORLD_HEIGHT);
            batch.setColor(Color.WHITE);
            batch.end();
        }
    }

    private float boundaryWarningStrength() {
        return stateTime < BOUNDARY_SYSTEM_END
            ? smooth(MathUtils.clamp((stateTime - BOUNDARY_FIRST_END) / 0.18f, 0f, 1f))
            : MathUtils.lerp(1f, 0.55f, smooth(MathUtils.clamp(
                (stateTime - BOUNDARY_SYSTEM_END) / WARNING_RECOVERY_SECONDS, 0f, 1f)));
    }

    private void drawBoundaryEcho(int historyIndex, float alpha) {
        int index = (historyIndex % TRAIL_LENGTH + TRAIL_LENGTH) % TRAIL_LENGTH;
        float dx = trailX[index] - boundaryX, dy = trailY[index] - boundaryY;
        if (dx * dx + dy * dy < 144f) return;
        visuals.drawEcho(batch, trailX[index], trailY[index], poynting.getWidth(), poynting.getHeight(), alpha);
    }

    private void renderWhiteVoid() {
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.setColor(Color.WHITE);
        batch.begin();
        visuals.drawVoid(batch, voidTime, 0f, 0f);
        visuals.drawPoynting(batch, poynting);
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
            } else if (stateTime < BOUNDARY_RECOVERY_END) {
                // Chờ bảng cảnh báo mờ hết; viền đỏ và nhiễu vẫn giữ khi nói tiếp.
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
                voidTime = 0f;
                poynting.setFrame(GameConfig.POYNTING_CLOSE_WIDTH * VOID_CURSOR_SCALE,
                        GameConfig.POYNTING_CLOSE_HEIGHT * VOID_CURSOR_SCALE);
                poynting.placeAt(GameConfig.WORLD_WIDTH * 0.5f, GameConfig.WORLD_HEIGHT * 0.5f);
                poynting.setVisible(true);
            } else if (next == State.BOUNDARY_ERROR) {
                poynting.setFrame(GameConfig.POYNTING_CLOSE_WIDTH * VOID_CURSOR_SCALE,
                        GameConfig.POYNTING_CLOSE_HEIGHT * VOID_CURSOR_SCALE);
                boundaryX = boundaryTargetX = GameConfig.WORLD_WIDTH * 0.5f;
                boundaryY = boundaryTargetY = GameConfig.WORLD_HEIGHT * 0.5f;
                for (int i = 0; i < TRAIL_LENGTH; i++) {
                    trailX[i] = boundaryX;
                    trailY[i] = boundaryY;
                }
                trailHead = 0;
                trailSampleTime = 0f;
                lastMouseMoveTime = -100f;
                nextRollbackTime = 1.4f;
                pointerSampleTime = 0f;
                poynting.placeAt(boundaryX, boundaryY);
                poynting.setVisible(true);
            } else if (next == State.RESTORING || next == State.RESTORED || next == State.FIRST_PETAL) {
                viewport.getCamera().position.set(GameConfig.WORLD_WIDTH * 0.5f,
                        GameConfig.WORLD_HEIGHT * 0.5f, 0f);
                viewport.getCamera().update();
                resetTiltingPetal();
                poynting.setFrame(GameConfig.POYNTING_CLOSE_WIDTH, GameConfig.POYNTING_CLOSE_HEIGHT);
                poynting.setVisible(false);
            } else {
                poynting.setVisible(false);
            }
        }
    }

}
