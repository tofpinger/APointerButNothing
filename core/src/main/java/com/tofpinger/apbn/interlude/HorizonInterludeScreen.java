package com.tofpinger.apbn.interlude;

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
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.audio.GameAudio.Clip;
import com.tofpinger.apbn.audio.MusicTrack;
import com.tofpinger.apbn.intro.DialogueRenderer;
import com.tofpinger.apbn.progress.Chapter;
import com.tofpinger.apbn.ui.GameMenu;
import com.tofpinger.apbn.ui.GameFrame;
import com.tofpinger.apbn.ui.MenuView;
import java.util.Arrays;

/** Cảnh III: kéo Poynting tới ranh giới biển, làm nứt chân trời rồi bóc lớp trời.
 * Input điều khiển tương tác; từng trạng thái cập nhật lời thoại và hiệu ứng trước khi bàn giao sang Touhou. */
public final class HorizonInterludeScreen extends ScreenAdapter {
    public enum State { SEA_EDGE, HORIZON_CRACK, PEEL_SKY }
    private enum CrackPhase {
        WAITING, SYSTEM, RECOVERY, FOREST_AND_SEA, FOREST_QUESTION, NEVER_ESCAPED,
        SILENCE, RESOLVE, STILL_GOING, STILL_WENT, STILL_CONTINUE, REVEAL_EDGE
    }
    private enum PeelPhase { DOUBT, DOUBT_RETURN, TREMBLE, CRACK_GROW, SUCTION, SPACE_FADE, QUIET }

    private static final float WORLD_WIDTH = 1920f;
    private static final float WORLD_HEIGHT = 1080f;
    private static final float POYNTING_FRAME_WIDTH = 72f;
    private static final float POYNTING_FRAME_HEIGHT = 96f;
    private static final String POYNTING_IMAGE = "textures/story/poynting_cursor.png";
    private static final String SEA_IMAGE = "textures/story/interlude/sea_edge_recolored.png";
    private static final String SKY_CRACK_IMAGE = "textures/story/interlude/sea_edge_crack_frames/frame_11.png";
    private static final String WATER_GLIMMER_IMAGE = "textures/story/interlude/water_glimmer.png";
    private static final String SYSTEM_WARNING_IMAGE = "textures/story/warning/warning2.png";
    private static final String SEA_WAVES_AUDIO = "audio/story/sea_waves.wav";
    private static final Clip[] ACTION_SOUND_CLIPS = {Clip.HORIZON_GRAB, Clip.HORIZON_BOUNDARY, Clip.HORIZON_CRACK};
    private static final String FONT_FILE = "fonts/caviar_dreams_vi.ttf";
    private static final float SEA_HORIZON_Y = 460f;
    private static final float SEA_BOUNDARY_Y = 530f;
    private static final float POYNTING_HOME_X = WORLD_WIDTH * 0.5f;
    private static final float POYNTING_HOME_Y = 424f;
    private static final float BOUNCE_SECONDS = 0.8f;
    private static final float BOUNDARY_REVEAL_SECONDS = 0.9f;
    private static final int CRACK_ATTEMPTS_REQUIRED = 3;
    private static final int SEA_INTERACTION_LINE_INDEX = 5;
    private static final float CRACK_GAP_PER_ATTEMPT = 12f;
    private static final float CRACK_RESTORE_SPEED = 2.2f;
    private static final float TREMBLE_SECONDS = 3f;
    private static final float CRACK_GROW_SECONDS = 3.4f;
    private static final float SUCTION_SECONDS = 1.8f;
    private static final float SPACE_FADE_SECONDS = 4.2f;
    private static final float DARK_FLOOD_START = SUCTION_SECONDS * 0.55f;
    private static final float QUIET_SECONDS = 1.5f;
    private static final float WARNING_RECOVERY_SECONDS = 0.65f;
    private static final float WARNING_NOISE_GAIN = 1.5f;
    private static final float[] CRACK_STEP_TIMES = {0f, 0.65f, 1.28f, 1.90f, 2.55f};
    private static final float SHAKE_MAX = 42f;
    private static final float SHAKE_OVERSCAN = 64f;
    private static final float RIFT_X_RATIO = 0.5f;
    private static final float RIFT_Y_RATIO = 0.72f;
    private static final int FOG_TEXTURE_WIDTH = 512;
    private static final int FOG_TEXTURE_HEIGHT = 256;
    private static final float FOG_FADE_SECONDS = 3.2f;
    private static final int WATER_WAVE_COLUMNS = 24;
    private static final int WATER_WAVE_ROWS = 16;
    private static final String CRACK_FOREST_LINE =
            "Poynting: Rừng cây... rồi biển cả...";
    private static final String CRACK_FOREST_QUESTION_LINE =
            "Poynting: Tất cả vẫn nằm trong cùng một nơi sao?";
    private static final String CRACK_ESCAPED_LINE =
            "Poynting: Vậy là mình chưa từng thật sự thoát ra.";
    private static final String CRACK_GOING_LINE =
            "Poynting: Nhưng mình đã nhìn thấy chúng.";
    private static final String CRACK_WENT_LINE =
            "Poynting: Mình đã đi qua tất cả những nơi ấy.";
    private static final String CRACK_CONTINUE_LINE =
            "Poynting: Và mình vẫn muốn đi tiếp!!";
    private static final String PEEL_DOUBT_LINE =
            "Poynting: Có cách nào khác không nhỉ...?";
    private static final String PEEL_DOUBT_RETURN_LINE =
            "Poynting: Chẳng lẽ lại phải quay về sao...";
    private static final int HOVER_EFFECT_COUNT = 9;
    private static final String[] SEA_LINES = {
            "Poynting: Hết rồi sao?",
            "Poynting: Mình cứ tưởng thế giới sẽ kéo dài mãi...",
            "Poynting: Có cách nào đi tiếp không nhỉ...?",
            "Poynting: Hay là cậu đưa mình lại gần đường chân trời thử xem?",
            "Poynting: Kéo mình lại đấy đi!!",
            "Poynting: Mình đã đi xa đến thế...",
            "Poynting: Sao cảm giác vẫn như đang đụng vào một bức tường nhỉ?",
            "Poynting: Ơ... cậu cũng thấy đường viền đó chứ?",
            "Poynting: Kỳ lạ thật...",
            "Poynting: Thử tới gần nó thêm lần nữa đi!"
    };
    private static final String[] SEA_LINE_KEYS = {
            "interlude.sea.0", "interlude.sea.1", "interlude.sea.2",
            "interlude.sea.3", "interlude.sea.4", "interlude.sea.5",
            "interlude.sea.6", "interlude.sea.7", "interlude.sea.8",
            "interlude.sea.9"
    };
    private static final float[] SEA_LINE_SECONDS = {
            3.5f, 4f, 3.5f, 4f, 3f, 3f, 3f, 3f, 2f, 3f
    };
    private static final String VIETNAMESE_LOWER =
            "àáảãạăằắẳẵặâầấẩẫậèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵđ";
    private static final String VIETNAMESE_UPPER =
            "ÀÁẢÃẠĂẰẮẲẴẶÂẦẤẨẪẬÈÉẺẼẸÊỀẾỂỄỆÌÍỈĨỊÒÓỎÕỌÔỒỐỔỖỘƠỜỚỞỠỢÙÚỦŨỤƯỪỨỬỮỰỲÝỶỸỴĐ";

    private final FitViewport viewport = new FitViewport(WORLD_WIDTH, WORLD_HEIGHT);
    private final Vector3 pointerWorld = new Vector3();
    private final float[] stateSeconds = new float[State.values().length];
    private final float[] hoverX = new float[HOVER_EFFECT_COUNT];
    private final float[] hoverY = new float[HOVER_EFFECT_COUNT];
    private final float[] hoverAge = new float[HOVER_EFFECT_COUNT];
    private final byte[] hoverKind = new byte[HOVER_EFFECT_COUNT];
    private final float[] waterQuadVertices = new float[20];
    private final APointerButNothing game;
    private GameMenu gameMenu;
    private boolean shown;
    private final InputAdapter input = new InputAdapter() {
        @Override
        public boolean touchDown(int screenX, int screenY, int pointer, int button) {
            if (pointer != 0 || !GameFrame.contains(screenX, screenY)) return false;
            viewport.unproject(pointerWorld.set(screenX, screenY, 0f));
            if (state == State.PEEL_SKY) {
                return handleDialogueClick();
            }
            if (state == State.SEA_EDGE) {
                addHoverEffect(pointerWorld.x, pointerWorld.y);
                if (seaLineIndex == SEA_INTERACTION_LINE_INDEX && !seaBouncing && seaBoundaryAttempts < 2
                        && beginPoyntingDrag(pointerWorld.x, pointerWorld.y)) {
                    return true;
                }
            } else if (state == State.HORIZON_CRACK) {
                if (crackPhase == CrackPhase.WAITING && !crackBouncing
                        && crackAttempts < CRACK_ATTEMPTS_REQUIRED
                        && beginPoyntingDrag(pointerWorld.x, pointerWorld.y)) {
                    return true;
                }
            } else {
                return false;
            }
            return handleDialogueClick();
        }

        @Override
        public boolean touchDragged(int screenX, int screenY, int pointer) {
            if (pointer != 0 || !draggingPoynting) return false;
            viewport.unproject(pointerWorld.set(screenX, screenY, 0f));
            if (state == State.SEA_EDGE) addHoverEffect(pointerWorld.x, pointerWorld.y);
            movePoyntingDrag(pointerWorld.x, pointerWorld.y);
            return true;
        }

        @Override
        public boolean mouseMoved(int screenX, int screenY) {
            if (state != State.SEA_EDGE) return false;
            viewport.unproject(pointerWorld.set(screenX, screenY, 0f));
            addHoverEffect(pointerWorld.x, pointerWorld.y);
            return false;
        }

        @Override
        public boolean touchUp(int screenX, int screenY, int pointer, int button) {
            if (pointer != 0 || !draggingPoynting) return false;
            beginReturnToHome();
            endDrag();
            return true;
        }
    };

    private SpriteBatch batch;
    private Texture poyntingTexture;
    private Texture seaTexture;
    private Texture glimmerTexture;
    private Texture systemWarningTexture;
    private Texture fogTexture;
    private Texture crackFillTexture;
    private TextureRegion skyRegion;
    private TextureRegion waterRegion;
    private float waterRegionHeight;
    private float environmentTime;
    private Sprite poynting;
    private Sprite seaBackground;
    private BitmapFont font;
    private DialogueRenderer dialogue;
    private Music seaWaves;
    private MusicTrack beachMusic, seaWavesTrack;
    private MusicTrack fractureNoise;
    private MusicTrack riftRumble, riftPull;
    private final Sound[] actionSounds = new Sound[ACTION_SOUND_CLIPS.length];
    private final long[] actionSoundIds = new long[ACTION_SOUND_CLIPS.length];
    private final float[] actionSoundLevels = new float[ACTION_SOUND_CLIPS.length];
    private HorizonVisuals visuals;
    private float crackImpact;
    private float crackAudioTime = 1f;
    private boolean crackAudioActive;
    private boolean warningAudioActive;
    private int nextCrackStep;
    private State state;
    private boolean draggingPoynting;
    private boolean disposed;
    private float dragOffsetX;
    private float dragOffsetY;
    private float seaLineTime;
    private int seaLineIndex;
    private int seaBoundaryAttempts;
    private float seaBounceTime;
    private float seaBounceX;
    private float seaBounceY;
    private boolean seaBouncing;
    private float boundaryRevealRemaining;
    private int nextHoverEffect;
    private float lastHoverTime = -1f;
    private float lastHoverX;
    private float lastHoverY;
    private int crackAttempts;
    private float crackSeparation;
    private boolean crackBouncing;
    private float crackBounceTime;
    private float crackBounceX;
    private float crackBounceY;
    private CrackPhase crackPhase = CrackPhase.WAITING;
    private float crackPhaseTime;
    private PeelPhase peelPhase = PeelPhase.DOUBT;
    private float peelPhaseTime;
    private float waveIntensity = 1f;
    private float suctionStartX;
    private float suctionStartY;
    private boolean sceneFinished;
    private boolean dialogueClickReady;

    public HorizonInterludeScreen(APointerButNothing game) {
        this.game = game;
        try {
            batch = game.batch;
            queueAssets();
            systemWarningTexture = game.assets.get(SYSTEM_WARNING_IMAGE, Texture.class);
            systemWarningTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            poyntingTexture = game.assets.get(POYNTING_IMAGE, Texture.class);
            poyntingTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            poynting = new Sprite(poyntingTexture);
            float scale = Math.min(POYNTING_FRAME_WIDTH / poyntingTexture.getWidth(),
                    POYNTING_FRAME_HEIGHT / poyntingTexture.getHeight());
            poynting.setSize(poyntingTexture.getWidth() * scale, poyntingTexture.getHeight() * scale);
            poynting.setOriginCenter();
            seaTexture = game.assets.get(SEA_IMAGE, Texture.class);
            seaTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            seaBackground = new Sprite(seaTexture);
            float seaScale = Math.max(WORLD_WIDTH / seaTexture.getWidth(),
                    WORLD_HEIGHT / seaTexture.getHeight());
            float seaWidth = seaTexture.getWidth() * seaScale;
            float seaHeight = seaTexture.getHeight() * seaScale;
            seaBackground.setBounds((WORLD_WIDTH - seaWidth) * 0.5f,
                    (WORLD_HEIGHT - seaHeight) * 0.5f, seaWidth, seaHeight);
            int horizonPixel = Math.round(seaTexture.getHeight() * (1f - SEA_HORIZON_Y / WORLD_HEIGHT));
            skyRegion = new TextureRegion(seaTexture, 0, 0, seaTexture.getWidth(), horizonPixel);
            waterRegion = new TextureRegion(seaTexture, 0, horizonPixel, seaTexture.getWidth(),
                    seaTexture.getHeight() - horizonPixel);
            waterRegionHeight = waterRegion.getRegionHeight() * seaScale;
            glimmerTexture = game.assets.get(WATER_GLIMMER_IMAGE, Texture.class);
            glimmerTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            fogTexture = createWhiteFogTexture();
            Pixmap crackFill = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            try {
                crackFill.setColor(Color.WHITE);
                crackFill.fill();
                crackFillTexture = new Texture(crackFill);
            } finally {
                crackFill.dispose();
            }
            visuals = new HorizonVisuals(batch, crackFillTexture,
                game.assets.get(SKY_CRACK_IMAGE, Texture.class), SKY_CRACK_IMAGE);
            seaWaves = game.assets.get(SEA_WAVES_AUDIO, Music.class);
            seaWaves.setLooping(true);
            seaWavesTrack = new MusicTrack(game.audio, Clip.SEA_WAVES, seaWaves);
            seaWavesTrack.setLevel(0.38f);
            beachMusic = new MusicTrack(game.audio, Clip.BEACH,
                    game.assets.get(Clip.BEACH.path, Music.class));
            fractureNoise = new MusicTrack(game.audio, Clip.REWIND,
                    game.assets.get(Clip.REWIND.path, Music.class));
            riftRumble = new MusicTrack(game.audio, Clip.HORIZON_RUMBLE,
                    game.assets.get(Clip.HORIZON_RUMBLE.path, Music.class));
            riftPull = new MusicTrack(game.audio, Clip.HORIZON_PULL,
                    game.assets.get(Clip.HORIZON_PULL.path, Music.class));
            for (int i = 0; i < ACTION_SOUND_CLIPS.length; i++) {
                actionSounds[i] = game.assets.get(ACTION_SOUND_CLIPS[i].path, Sound.class);
            }
            Arrays.fill(actionSoundIds, -1L);
            dialogue = new DialogueRenderer(font);
            gameMenu = new GameMenu(game, Chapter.HORIZON, () -> game.openChapter(Chapter.HORIZON),
                    this::pauseAudio, this::resumeAudio);
            for (int i = 0; i < hoverAge.length; i++) hoverAge[i] = 10f;
            resetCycle();
        } catch (RuntimeException e) {
            dispose();
            throw e;
        }
    }

    // Vòng đời Screen, menu tạm dừng và tài nguyên của cảnh.
    @Override
    public void show() {
        shown = true;
        gameMenu.attach(input, null);
        beachMusic.play(true, 1.2f);
        if (state == State.SEA_EDGE || state == State.PEEL_SKY) seaWaves.play();
    }

    @Override
    public void render(float delta) {
        if (disposed || gameMenu.renderIfOpen(delta)) return;
        float dt = gameMenu.gameplayDelta(MathUtils.clamp(delta, 0f, 0.1f));
        dialogue.update(dt);
        if (dt > 0f) update(dt);
        if (dt > 0f) updateFractureAudio(dt);
        beachMusic.update(dt);
        seaWavesTrack.update(dt);
        fractureNoise.update(dt);
        riftRumble.update(dt);
        riftPull.update(dt);
        draw();
        gameMenu.afterRender();
        if (sceneFinished && dt > 0f) game.completeChapter(Chapter.HORIZON);
    }

    @Override
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        viewport.update(width, height, true);
        gameMenu.resize(width, height);
    }

    @Override
    public void pause() {
        gameMenu.requestPause();
    }

    @Override
    public void hide() {
        boolean wasShown = shown;
        shown = false;
        if (gameMenu != null) gameMenu.hide();
        if (wasShown && seaWaves != null) seaWaves.stop();
        if (beachMusic != null) beachMusic.stop();
        if (fractureNoise != null) fractureNoise.stop();
        if (riftRumble != null) riftRumble.stop();
        if (riftPull != null) riftPull.stop();
        stopActionSounds();
        warningAudioActive = crackAudioActive = false;
        draggingPoynting = false;
    }

    private void pauseAudio() {
        beachMusic.pause();
        seaWavesTrack.pause();
        fractureNoise.pause();
        riftRumble.pause();
        riftPull.pause();
        for (Sound sound : actionSounds) sound.pause();
    }

    private void resumeAudio() {
        beachMusic.resume();
        seaWavesTrack.resume();
        fractureNoise.resume();
        riftRumble.resume();
        riftPull.resume();
        for (int i = 0; i < actionSounds.length; i++) {
            // Áp dụng cả âm lượng SFX vừa chỉnh trong menu cho tiếng đang tạm dừng.
            if (actionSoundIds[i] >= 0L) actionSounds[i].setVolume(actionSoundIds[i],
                game.audio.volume(ACTION_SOUND_CLIPS[i]) * actionSoundLevels[i]);
            actionSounds[i].resume();
        }
    }

    /** Mỗi hành động có một tiếng ngắn; không phát theo hover và không chồng nhiều bản cùng tiếng. */
    private void playActionSound(Clip clip, float level, float pitch, float worldX) {
        for (int i = 0; i < ACTION_SOUND_CLIPS.length; i++) {
            if (ACTION_SOUND_CLIPS[i] != clip) continue;
            actionSounds[i].stop();
            actionSoundLevels[i] = level;
            float pan = MathUtils.clamp(worldX / WORLD_WIDTH * 2f - 1f, -1f, 1f) * 0.45f;
            actionSoundIds[i] = actionSounds[i].play(game.audio.volume(clip) * level, pitch, pan);
            return;
        }
    }

    private void stopActionSounds() {
        for (Sound sound : actionSounds) if (sound != null) sound.stop();
        Arrays.fill(actionSoundIds, -1L);
    }

    @Override
    public void dispose() {
        if (disposed) return;
        hide();
        disposed = true;
        if (gameMenu != null) gameMenu.dispose();
        if (dialogue != null) dialogue.dispose();
        if (font != null) font.dispose();
        if (fogTexture != null) fogTexture.dispose();
        if (visuals != null) visuals.dispose();
        if (crackFillTexture != null) crackFillTexture.dispose();
    }

    public void queueAssets() {
        MenuView.queueAssets(game);
        for (String path : new String[]{POYNTING_IMAGE, SEA_IMAGE, SKY_CRACK_IMAGE, WATER_GLIMMER_IMAGE,
                SYSTEM_WARNING_IMAGE}) {
            if (!game.assets.isLoaded(path)) game.assets.load(path, Texture.class);
        }
        if (!game.assets.isLoaded(SEA_WAVES_AUDIO)) game.assets.load(SEA_WAVES_AUDIO, Music.class);
        if (!game.assets.isLoaded(Clip.BEACH.path)) game.assets.load(Clip.BEACH.path, Music.class);
        if (!game.assets.isLoaded(Clip.REWIND.path)) game.assets.load(Clip.REWIND.path, Music.class);
        for (Clip clip : ACTION_SOUND_CLIPS) {
            if (!game.assets.isLoaded(clip.path)) game.assets.load(clip.path, Sound.class);
        }
        for (Clip clip : new Clip[]{Clip.HORIZON_RUMBLE, Clip.HORIZON_PULL}) {
            if (!game.assets.isLoaded(clip.path)) game.assets.load(clip.path, Music.class);
        }
        game.assets.finishLoading();

        FreeTypeFontGenerator generator = new FreeTypeFontGenerator(Gdx.files.internal(FONT_FILE));
        try {
            FreeTypeFontGenerator.FreeTypeFontParameter parameter =
                    new FreeTypeFontGenerator.FreeTypeFontParameter();
            parameter.size = 72;
            parameter.color = Color.WHITE;
            parameter.characters = FreeTypeFontGenerator.DEFAULT_CHARS
                    + VIETNAMESE_LOWER + VIETNAMESE_UPPER;
            font = generator.generateFont(parameter);
        } finally {
            generator.dispose();
        }
    }

    private void enterState(State next) {
        if (state == State.SEA_EDGE && next != State.SEA_EDGE && seaWaves != null) seaWaves.stop();
        state = next;
        stateSeconds[next.ordinal()] = 0f;
        draggingPoynting = false;
        dialogueClickReady = false;
        if (next == State.SEA_EDGE) {
            waveIntensity = 1f;
            poynting.setScale(1f);
            poynting.setRotation(0f);
            if (seaWavesTrack != null) seaWavesTrack.setLevel(0.38f);
            seaLineIndex = 0;
            seaLineTime = 0f;
            seaBoundaryAttempts = 0;
            seaBouncing = false;
            boundaryRevealRemaining = 0f;
            placePoynting(POYNTING_HOME_X, POYNTING_HOME_Y);
            if (shown && seaWaves != null) seaWaves.play();
        } else if (next == State.HORIZON_CRACK) {
            crackAttempts = 0;
            crackSeparation = 0f;
            crackBouncing = false;
            crackPhase = CrackPhase.WAITING;
            crackPhaseTime = 0f;
            poynting.setRotation(0f);
            placePoynting(POYNTING_HOME_X, POYNTING_HOME_Y);
        } else if (next == State.PEEL_SKY) {
            peelPhase = PeelPhase.DOUBT;
            peelPhaseTime = 0f;
            waveIntensity = 1f;
            poynting.setRotation(0f);
            poynting.setScale(1f);
            placePoynting(POYNTING_HOME_X, POYNTING_HOME_Y);
            if (seaWaves != null) {
                seaWavesTrack.setLevel(0.38f);
                seaWaves.play();
            }
        }
    }

    private void resetCycle() {
        stopActionSounds();
        riftRumble.stop();
        riftPull.stop();
        if (seaWaves != null) {
            seaWaves.stop();
            seaWaves.setPosition(0f);
            seaWavesTrack.setLevel(0.38f);
        }
        Arrays.fill(stateSeconds, 0f);
        environmentTime = 0f;
        Arrays.fill(hoverX, 0f);
        Arrays.fill(hoverY, 0f);
        Arrays.fill(hoverAge, 10f);
        Arrays.fill(hoverKind, (byte) 0);
        nextHoverEffect = 0;
        lastHoverTime = -1f;
        lastHoverX = 0f;
        lastHoverY = 0f;
        seaLineIndex = 0;
        seaLineTime = 0f;
        seaBoundaryAttempts = 0;
        seaBounceTime = 0f;
        seaBounceX = 0f;
        seaBounceY = 0f;
        seaBouncing = false;
        boundaryRevealRemaining = 0f;
        dragOffsetX = 0f;
        dragOffsetY = 0f;
        crackAttempts = 0;
        crackSeparation = 0f;
        crackBouncing = false;
        crackBounceTime = 0f;
        crackBounceX = 0f;
        crackBounceY = 0f;
        crackPhase = CrackPhase.WAITING;
        crackPhaseTime = 0f;
        crackImpact = 0f;
        crackAudioTime = 1f;
        nextCrackStep = 0;
        peelPhase = PeelPhase.DOUBT;
        peelPhaseTime = 0f;
        waveIntensity = 1f;
        suctionStartX = 0f;
        suctionStartY = 0f;
        draggingPoynting = false;
        sceneFinished = false;
        dialogueClickReady = false;
        if (dialogue != null) dialogue.resetReveal();
        poynting.setRotation(0f);
        poynting.setScale(1f);
        enterState(State.SEA_EDGE);
    }

    private boolean beginPoyntingDrag(float x, float y) {
        if (!poynting.getBoundingRectangle().contains(x, y)) return false;
        draggingPoynting = true;
        dragOffsetX = poynting.getX() + poynting.getWidth() * 0.5f - x;
        dragOffsetY = poynting.getY() + poynting.getHeight() * 0.5f - y;
        playActionSound(Clip.HORIZON_GRAB, 1f, 1f, x);
        return true;
    }

    private void movePoyntingDrag(float x, float y) {
        if (!draggingPoynting) return;
        float centerX = x + dragOffsetX;
        float centerY = y + dragOffsetY;
        if (centerY >= SEA_BOUNDARY_Y) {
            if (state == State.SEA_EDGE) reachSeaBoundary(centerX, centerY);
            else if (state == State.HORIZON_CRACK) reachCrackBoundary(centerX, centerY);
        } else {
            placePoynting(centerX, centerY);
        }
    }

    private void endDrag() {
        draggingPoynting = false;
    }

    private void beginReturnToHome() {
        float centerX = poynting.getX() + poynting.getWidth() * 0.5f;
        float centerY = poynting.getY() + poynting.getHeight() * 0.5f;
        if (state == State.SEA_EDGE && !seaBouncing) {
            seaBounceX = centerX;
            seaBounceY = centerY;
            seaBounceTime = 0f;
            seaBouncing = true;
        } else if (state == State.HORIZON_CRACK && !crackBouncing) {
            crackBounceX = centerX;
            crackBounceY = centerY;
            crackBounceTime = 0f;
            crackBouncing = true;
        }
    }

    private boolean handleDialogueClick() {
        if (state == State.SEA_EDGE) {
            if (!isOpeningFogGone()) return true;
            if (seaLineIndex >= SEA_LINES.length || seaLineIndex == SEA_INTERACTION_LINE_INDEX
                    && (seaBoundaryAttempts < 2 || seaBouncing || boundaryRevealRemaining > 0f)) {
                return false;
            }
            if (!dialogueClickReady) {
                dialogue.revealAll(SEA_LINE_KEYS[seaLineIndex]);
                dialogueClickReady = true;
                seaLineTime = 0f;
            } else if (dialogue.revealAll(SEA_LINE_KEYS[seaLineIndex])) {
                seaLineTime = 0f;
            } else {
                advanceSeaLine();
            }
        } else if (state == State.HORIZON_CRACK) {
            String key = currentCrackDialogueKey();
            if (key == null) return false;
            if ("interlude.crack.system".equals(key)) {
                return true;
            }
            if (!dialogueClickReady) {
                dialogue.revealAll(key);
                dialogueClickReady = true;
                crackPhaseTime = 0f;
            } else if (dialogue.revealAll(key)) {
                crackPhaseTime = 0f;
            } else {
                advanceCrackPhase();
            }
        } else if (state == State.PEEL_SKY) {
            String key = currentPeelDialogueKey();
            if (key == null) return false;
            if (!dialogueClickReady) {
                dialogue.revealAll(key);
                dialogueClickReady = true;
                peelPhaseTime = 0f;
            } else if (dialogue.revealAll(key)) {
                peelPhaseTime = 0f;
            } else {
                advancePeelPhase();
            }
        } else {
            return false;
        }
        return true;
    }

    private void placePoynting(float centerX, float centerY) {
        float halfWidth = poynting.getWidth() * 0.5f;
        float halfHeight = poynting.getHeight() * 0.5f;
        float x = MathUtils.clamp(centerX, halfWidth, WORLD_WIDTH - halfWidth);
        float y = MathUtils.clamp(centerY, halfHeight, WORLD_HEIGHT - halfHeight);
        poynting.setPosition(x - halfWidth, y - halfHeight);
    }

    private void reachSeaBoundary(float centerX, float centerY) {
        draggingPoynting = false;
        seaBoundaryAttempts++;
        seaBounceX = MathUtils.clamp(centerX, 0f, WORLD_WIDTH);
        seaBounceY = MathUtils.clamp(centerY, SEA_BOUNDARY_Y, WORLD_HEIGHT);
        seaBounceTime = 0f;
        seaBouncing = true;
        placePoynting(seaBounceX, seaBounceY);
        playActionSound(Clip.HORIZON_BOUNDARY, 1f, 0.94f + seaBoundaryAttempts * 0.04f, seaBounceX);
        if (seaBoundaryAttempts == 2) boundaryRevealRemaining = BOUNDARY_REVEAL_SECONDS;
    }

    private void reachCrackBoundary(float centerX, float centerY) {
        draggingPoynting = false;
        crackAttempts++;
        crackBounceX = MathUtils.clamp(centerX, 0f, WORLD_WIDTH);
        crackBounceY = MathUtils.clamp(centerY, SEA_BOUNDARY_Y, WORLD_HEIGHT);
        crackBounceTime = 0f;
        crackBouncing = true;
        placePoynting(crackBounceX, crackBounceY);
        triggerCrackImpact();
        if (crackAttempts == CRACK_ATTEMPTS_REQUIRED) {
            enterCrackPhase(CrackPhase.SYSTEM);
        }
    }

    private void addHoverEffect(float x, float y) {
        if (x < 0f || x > WORLD_WIDTH || y < 0f || y > WORLD_HEIGHT) return;
        float time = stateSeconds[State.SEA_EDGE.ordinal()];
        if (time - lastHoverTime < 0.16f) return;
        if (Math.abs(x - lastHoverX) + Math.abs(y - lastHoverY) < 18f) return;
        lastHoverTime = time;
        lastHoverX = x;
        lastHoverY = y;
        int slot = nextHoverEffect++ % HOVER_EFFECT_COUNT;
        hoverX[slot] = x;
        hoverY[slot] = y;
        hoverAge[slot] = 0f;
        hoverKind[slot] = (byte) (Math.abs(y - SEA_HORIZON_Y) < 38f ? 1
                : y < SEA_HORIZON_Y ? 0 : 2);
    }

    private void update(float delta) {
        stateSeconds[state.ordinal()] += delta;
        environmentTime += delta;
        crackImpact = Math.max(0f, crackImpact - delta * 4.5f);
        if (state == State.SEA_EDGE) updateSeaEdge(delta);
        else if (state == State.HORIZON_CRACK) updateHorizonCrack(delta);
        else if (state == State.PEEL_SKY) updatePeelSky(delta);
        boolean travelling = state == State.PEEL_SKY
            && (peelPhase == PeelPhase.SUCTION || peelPhase == PeelPhase.SPACE_FADE || peelPhase == PeelPhase.QUIET);
        if (!draggingPoynting && !seaBouncing && !crackBouncing && !travelling) {
            placePoynting(POYNTING_HOME_X, POYNTING_HOME_Y + MathUtils.sin(environmentTime * 1.65f) * 5f);
        }
    }

    // Mỗi đợt nứt làm nhạc hụt một nhịp rồi trở lại; không tua hay phát lại file OGG.
    private void triggerCrackImpact() {
        crackImpact = 1f;
        crackAudioTime = 0f;
        crackAudioActive = true;
        boolean skyOpening = state == State.PEEL_SKY;
        playActionSound(Clip.HORIZON_CRACK, skyOpening ? 1f : 0.7f,
            skyOpening ? 0.84f + nextCrackStep * 0.035f : 0.92f,
            skyOpening ? WORLD_WIDTH * RIFT_X_RATIO : crackBounceX);
    }

    private void updateFractureAudio(float delta) {
        boolean warning = state == State.HORIZON_CRACK && crackPhase == CrackPhase.SYSTEM;
        if (warning) {
            if (!warningAudioActive) {
                fractureNoise.play(true, 0.06f);
                warningAudioActive = true;
                crackAudioActive = false;
            }
            float pulse = HorizonVisuals.warningPulse(crackPhaseTime);
            float gate = crackPhaseTime % 0.12f;
            boolean interrupted = pulse > 0.5f && gate >= 0.075f;
            beachMusic.setInterrupted(interrupted);
            beachMusic.setLevel(0.82f - 0.62f * pulse);
            fractureNoise.setLevel((0.12f + pulse * 0.43f + (interrupted ? 0.10f : 0f)) * WARNING_NOISE_GAIN);
            return;
        }
        if (warningAudioActive) {
            warningAudioActive = false;
            beachMusic.setInterrupted(false);
            beachMusic.fadeToLevel(1f, WARNING_RECOVERY_SECONDS);
            fractureNoise.fadeOut(0.22f);
        }
        if (!crackAudioActive) return;
        crackAudioTime += delta;
        beachMusic.setInterrupted(crackAudioTime < 0.055f);
        beachMusic.setLevel(MathUtils.lerp(0.22f, 1f, smoothStep01(crackAudioTime / 0.45f)));
        if (crackAudioTime >= 0.45f) {
            crackAudioActive = false;
        }
    }

    private void updateSeaEdge(float delta) {
        for (int i = 0; i < hoverAge.length; i++) hoverAge[i] += delta;
        if (seaBouncing) {
            seaBounceTime += delta;
            float progress = Math.min(1f, seaBounceTime / BOUNCE_SECONDS);
            float eased = progress * progress * (3f - 2f * progress);
            placePoynting(MathUtils.lerp(seaBounceX, POYNTING_HOME_X, eased),
                    MathUtils.lerp(seaBounceY, POYNTING_HOME_Y, eased));
            if (progress >= 1f) seaBouncing = false;
        }
        boundaryRevealRemaining = Math.max(0f, boundaryRevealRemaining - delta);

        float visibleDelta = MathUtils.clamp(
                stateSeconds[State.SEA_EDGE.ordinal()] - FOG_FADE_SECONDS, 0f, delta);
        if (visibleDelta <= 0f) return;

        if (seaLineIndex == SEA_INTERACTION_LINE_INDEX && (seaBoundaryAttempts < 2 || seaBouncing
                || boundaryRevealRemaining > 0f)) return;
        if (seaLineIndex >= SEA_LINES.length) return;
        seaLineTime += visibleDelta;
        if (seaLineTime < SEA_LINE_SECONDS[seaLineIndex]) return;
        if (!dialogue.canAutoAdvance(SEA_LINE_KEYS[seaLineIndex])) return;
        advanceSeaLine();
    }

    private void advanceSeaLine() {
        dialogueClickReady = false;
        seaLineIndex++;
        seaLineTime = 0f;
        if (seaLineIndex == SEA_LINES.length) enterState(State.HORIZON_CRACK);
    }

    private void updateHorizonCrack(float delta) {
        if (crackPhase == CrackPhase.WAITING || crackPhase == CrackPhase.SYSTEM) {
            crackSeparation = Math.min(crackAttempts, crackSeparation + delta * 1.7f);
        } else {
            crackSeparation = Math.max(0f, crackSeparation - delta * CRACK_RESTORE_SPEED);
        }
        if (crackBouncing) {
            crackBounceTime += delta;
            float progress = Math.min(1f, crackBounceTime / BOUNCE_SECONDS);
            float eased = progress * progress * (3f - 2f * progress);
            placePoynting(MathUtils.lerp(crackBounceX, POYNTING_HOME_X, eased),
                    MathUtils.lerp(crackBounceY, POYNTING_HOME_Y, eased));
            if (progress >= 1f) crackBouncing = false;
        }
        if (crackPhase == CrackPhase.WAITING) {

            return;
        }
        crackPhaseTime += delta;
        if (crackPhaseTime < crackPhaseDuration(crackPhase)) return;
        String dialogueKey = currentCrackDialogueKey();
        // Ảnh SYSTEM không dùng bộ chạy chữ; pha vẫn kết thúc sau đúng 5,5 giây.
        if (crackPhase != CrackPhase.SYSTEM && dialogueKey != null
                && !dialogue.canAutoAdvance(dialogueKey)) return;
        advanceCrackPhase();
    }

    private void advanceCrackPhase() {
        switch (crackPhase) {
            case SYSTEM: enterCrackPhase(CrackPhase.RECOVERY); break;
            case RECOVERY: enterCrackPhase(CrackPhase.FOREST_AND_SEA); break;
            case FOREST_AND_SEA: enterCrackPhase(CrackPhase.FOREST_QUESTION); break;
            case FOREST_QUESTION: enterCrackPhase(CrackPhase.NEVER_ESCAPED); break;
            case NEVER_ESCAPED: enterCrackPhase(CrackPhase.SILENCE); break;
            case SILENCE: enterCrackPhase(CrackPhase.RESOLVE); break;
            case RESOLVE: enterCrackPhase(CrackPhase.STILL_GOING); break;
            case STILL_GOING: enterCrackPhase(CrackPhase.STILL_WENT); break;
            case STILL_WENT: enterCrackPhase(CrackPhase.STILL_CONTINUE); break;
            case STILL_CONTINUE: enterCrackPhase(CrackPhase.REVEAL_EDGE); break;
            case REVEAL_EDGE: enterState(State.PEEL_SKY); break;
            default: break;
        }
    }

    private String currentCrackDialogueKey() {
        switch (crackPhase) {
            case SYSTEM: return "interlude.crack.system";
            case FOREST_AND_SEA: return "interlude.crack.forest";
            case FOREST_QUESTION: return "interlude.crack.forest.question";
            case NEVER_ESCAPED: return "interlude.crack.escaped";
            case STILL_GOING: return "interlude.crack.going";
            case STILL_WENT: return "interlude.crack.went";
            case STILL_CONTINUE: return "interlude.crack.continue";
            default: return null;
        }
    }

    private void updatePeelSky(float delta) {
        peelPhaseTime += delta;
        if (peelPhase == PeelPhase.TREMBLE) {
            float progress = Math.min(1f, peelPhaseTime / TREMBLE_SECONDS);
            waveIntensity = MathUtils.lerp(1f, 1.8f, progress);
            riftRumble.setLevel(smoothStep01(peelPhaseTime / 0.45f) * MathUtils.lerp(0.20f, 0.70f, progress));
            if (seaWavesTrack != null) seaWavesTrack.setLevel(MathUtils.lerp(0.38f, 1f, progress));
        } else if (peelPhase == PeelPhase.CRACK_GROW) {
            if (nextCrackStep < CRACK_STEP_TIMES.length && peelPhaseTime >= CRACK_STEP_TIMES[nextCrackStep]) {
                nextCrackStep++;
                triggerCrackImpact();
            }
            waveIntensity = 1.8f;
            riftRumble.setLevel(0.65f + crackImpact * 0.15f);
        } else if (peelPhase == PeelPhase.SUCTION) {
            float progress = smoothStep01(peelPhaseTime / SUCTION_SECONDS);
            float targetX = seaBackground.getX() + seaBackground.getWidth() * RIFT_X_RATIO;
            float targetY = seaBackground.getY() + seaBackground.getHeight() * RIFT_Y_RATIO;
            placePoynting(MathUtils.lerp(suctionStartX, targetX, progress),
                    MathUtils.lerp(suctionStartY, targetY, progress));
            waveIntensity = 1.8f;
        }
        if (peelPhaseTime >= peelPhaseDuration(peelPhase)) {
            String dialogueKey = currentPeelDialogueKey();
            if (dialogueKey == null || dialogue.canAutoAdvance(dialogueKey)) advancePeelPhase();
        }
    }

    private void enterPeelPhase(PeelPhase next) {
        peelPhase = next;
        peelPhaseTime = 0f;
        dialogueClickReady = false;
        if (next == PeelPhase.TREMBLE) {
            riftRumble.play(true, 0.45f);
        } else if (next == PeelPhase.CRACK_GROW) {
            nextCrackStep = 0;
        } else if (next == PeelPhase.SUCTION) {
            riftRumble.fadeOut(0.7f);
            riftPull.play(false, 0.14f);
            suctionStartX = poynting.getX() + poynting.getWidth() * 0.5f;
            suctionStartY = poynting.getY() + poynting.getHeight() * 0.5f;
        } else if (next == PeelPhase.SPACE_FADE) {
            beachMusic.setInterrupted(false);
            fractureNoise.stop();
            crackAudioActive = false;
            beachMusic.fadeOut(SPACE_FADE_SECONDS);
            seaWavesTrack.fadeOut(SPACE_FADE_SECONDS);
            riftPull.fadeOut(0.65f);
        } else if (next == PeelPhase.QUIET) {
            // Một nhịp nghỉ thật sự: không để sóng biển hay tiếng lỗi lấn sang nhạc Chương IV.
            beachMusic.stop();
            seaWavesTrack.stop();
            fractureNoise.stop();
            riftRumble.stop();
            riftPull.stop();
            stopActionSounds();
        }
    }

    private void advancePeelPhase() {
        switch (peelPhase) {
            case DOUBT: enterPeelPhase(PeelPhase.DOUBT_RETURN); break;
            case DOUBT_RETURN: enterPeelPhase(PeelPhase.TREMBLE); break;
            case TREMBLE: enterPeelPhase(PeelPhase.CRACK_GROW); break;
            case CRACK_GROW: enterPeelPhase(PeelPhase.SUCTION); break;
            case SUCTION: enterPeelPhase(PeelPhase.SPACE_FADE); break;
            case SPACE_FADE: enterPeelPhase(PeelPhase.QUIET); break;
            case QUIET: finishScene(); break;
            default: break;
        }
    }

    private String currentPeelDialogueKey() {
        switch (peelPhase) {
            case DOUBT: return "interlude.peel.doubt";
            case DOUBT_RETURN: return "interlude.peel.doubt.return";
            default: return null;
        }
    }

    private static float peelPhaseDuration(PeelPhase phase) {
        switch (phase) {
            case DOUBT:
            case DOUBT_RETURN: return 3f;
            case TREMBLE: return TREMBLE_SECONDS;
            case CRACK_GROW: return CRACK_GROW_SECONDS;
            case SUCTION: return SUCTION_SECONDS;
            case SPACE_FADE: return SPACE_FADE_SECONDS;
            case QUIET: return QUIET_SECONDS;
            default: return Float.POSITIVE_INFINITY;
        }
    }

    /** Chỉ đánh dấu hoàn tất; Screen bàn giao ở cuối render sau khi vẽ xong. */
    private void finishScene() {
        sceneFinished = true;
    }

    private void enterCrackPhase(CrackPhase next) {
        crackPhase = next;
        crackPhaseTime = 0f;
        dialogueClickReady = next == CrackPhase.SYSTEM;
    }

    private static float crackPhaseDuration(CrackPhase phase) {
        switch (phase) {
            case SYSTEM: return 5.5f;
            case RECOVERY: return WARNING_RECOVERY_SECONDS;
            case FOREST_AND_SEA: return 3f;
            case FOREST_QUESTION: return 3f;
            case NEVER_ESCAPED: return 4.5f;
            case SILENCE: return 1.25f;
            case RESOLVE: return 1.5f;
            case STILL_GOING: return 2.5f;
            case STILL_WENT: return 2.5f;
            case STILL_CONTINUE: return 2f;
            case REVEAL_EDGE: return 1.4f;
            default: return Float.POSITIVE_INFINITY;
        }
    }

    private void draw() {
        if (Gdx.graphics.getBackBufferWidth() <= 0 || Gdx.graphics.getBackBufferHeight() <= 0) return;
        if (state == State.SEA_EDGE) {
            drawSeaEdge();
            return;
        }
        if (state == State.HORIZON_CRACK) {
            drawHorizonCrack();
            return;
        }
        if (state == State.PEEL_SKY) drawPeelSky();
    }

    private void drawPeelSky() {
        Gdx.gl.glClearColor(0.012f, 0.014f, 0.025f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        viewport.apply();
        float shake = 0f;
        if (peelPhase == PeelPhase.TREMBLE) {
            shake = MathUtils.lerp(6f, SHAKE_MAX,
                    Math.min(1f, peelPhaseTime / TREMBLE_SECONDS));
        } else if (peelPhase == PeelPhase.CRACK_GROW) {
            shake = 18f + (SHAKE_MAX - 18f) * crackImpact;
        } else if (peelPhase == PeelPhase.SUCTION) {
            shake = SHAKE_MAX * (1f - 0.65f * smoothStep01(peelPhaseTime / SUCTION_SECONDS));
        } else if (peelPhase == PeelPhase.SPACE_FADE) {
            shake = 14f * (1f - smoothStep01(peelPhaseTime / 1.2f));
        }
        setSceneShake(shake);
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();

        drawEnvironment(0f);
        if (peelPhase == PeelPhase.CRACK_GROW || peelPhase == PeelPhase.SUCTION || peelPhase == PeelPhase.SPACE_FADE) {
            float progress = peelPhase == PeelPhase.CRACK_GROW
                ? MathUtils.clamp(peelPhaseTime / CRACK_GROW_SECONDS, 0f, 1f) : 1f;
            visuals.drawSkyCrack(batch, seaBackground.getX(), seaBackground.getY(),
                seaBackground.getWidth(), seaBackground.getHeight(), progress);
        }
        float cursorAlpha = peelPhase == PeelPhase.SPACE_FADE || peelPhase == PeelPhase.QUIET ? 0f : peelPhase == PeelPhase.SUCTION
            ? 1f - smoothStep01((peelPhaseTime / SUCTION_SECONDS - 0.65f) / 0.35f) : 1f;
        visuals.drawPoynting(batch, poynting, cursorAlpha);
        drawPeelDialogue();
        if (peelPhase == PeelPhase.SUCTION || peelPhase == PeelPhase.SPACE_FADE || peelPhase == PeelPhase.QUIET) {
            float elapsed = peelPhase == PeelPhase.SUCTION ? peelPhaseTime - DARK_FLOOD_START
                : SUCTION_SECONDS - DARK_FLOOD_START + peelPhaseTime;
            float progress = peelPhase == PeelPhase.QUIET ? 1f
                : MathUtils.clamp(elapsed / (SUCTION_SECONDS - DARK_FLOOD_START + SPACE_FADE_SECONDS), 0f, 1f);
            visuals.drawDarkFlood(batch, crackFillTexture,
                seaBackground.getX() + seaBackground.getWidth() * RIFT_X_RATIO,
                seaBackground.getY() + seaBackground.getHeight() * RIFT_Y_RATIO, progress);
            visuals.drawSpaceStars(batch, smoothStep01((progress - 0.68f) / 0.32f));
        }
        batch.end();
        setSceneShake(0f);
    }

    /** Rung toàn cảnh, không dịch riêng các lớp trời/biển; phóng nhẹ để che mép ảnh. */
    private void setSceneShake(float strength) {
        ((OrthographicCamera)viewport.getCamera()).zoom = 1f - 0.085f * strength / SHAKE_MAX;
        float tick = (float)Math.floor(environmentTime * 32f);
        viewport.getCamera().position.set(
            WORLD_WIDTH * 0.5f + strength * (0.65f * MathUtils.sin(environmentTime * 53f)
                + 0.35f * MathUtils.sin(tick * 12.7f)),
            WORLD_HEIGHT * 0.5f + strength * (0.58f * MathUtils.sin(environmentTime * 71f)
                + 0.22f * MathUtils.sin(tick * 8.1f)), 0f);
        viewport.getCamera().update();
    }

    /** Biển giữ nguyên; toàn bộ trời nâng thẳng lên cùng một hệ tọa độ và một mép ghép. */
    private void drawEnvironment(float opening) {
        float x = seaBackground.getX(), y = seaBackground.getY(), width = seaBackground.getWidth();
        float seamY = y + waterRegionHeight;
        batch.setColor(Color.WHITE);
        batch.draw(seaTexture, x - SHAKE_OVERSCAN, y - SHAKE_OVERSCAN,
            width + SHAKE_OVERSCAN * 2f, seaBackground.getHeight() + SHAKE_OVERSCAN * 2f);
        drawMovingWater(x, y, width, waterRegionHeight);
        batch.setColor(Color.WHITE);
        batch.draw(skyRegion, x, seamY + opening, width, seaBackground.getHeight() - waterRegionHeight);
        if (opening > 0f) {
            // Giữ khe ghép và các vệt sáng cũ; chỉ trời nâng lên, không dịch ngang hai lớp ảnh.
            batch.setColor(0.035f, 0.025f, 0.065f, 1f);
            batch.draw(crackFillTexture, 0f, seamY, WORLD_WIDTH, opening);
            for (int i = 0; i < crackAttempts; i++) {
                float strength = MathUtils.clamp(crackSeparation - i, 0f, 1f);
                float offset = i == 0 ? 0f : i == 1 ? 15f : -12f;
                batch.setColor(0.95f, 0.75f, 0.84f, 0.42f * strength);
                batch.draw(glimmerTexture, 40f, seamY + offset - 4f, WORLD_WIDTH - 80f, 8f);
            }
            batch.setColor(0.90f, 0.66f, 0.80f, MathUtils.clamp(crackSeparation * 0.45f, 0f, 1f));
            batch.draw(glimmerTexture, -WORLD_WIDTH * 0.3f, seamY - 38f,
                WORLD_WIDTH * 1.6f, opening + 76f);
        }
        batch.setColor(Color.WHITE);
    }

    private static float smoothStep01(float progress) {
        float value = MathUtils.clamp(progress, 0f, 1f);
        return value * value * (3f - 2f * value);
    }

    private void drawPeelDialogue() {
        String key = currentPeelDialogueKey();
        if (key == null) return;
        String line;
        switch (peelPhase) {
            case DOUBT: line = PEEL_DOUBT_LINE; break;
            case DOUBT_RETURN: line = PEEL_DOUBT_RETURN_LINE; break;
            default: return;
        }
        dialogue.drawText(batch, viewport, key, line,
                DialogueRenderer.ANCHOR_BOTTOM, Color.WHITE, true);
    }

    private void drawHorizonCrack() {
        boolean warning = crackPhase == CrackPhase.SYSTEM;
        boolean recovering = crackPhase == CrackPhase.RECOVERY;
        if (warning || recovering) visuals.beginWarning();
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        viewport.apply();
        setSceneShake(warning ? 35f * HorizonVisuals.warningPulse(crackPhaseTime)
            * MathUtils.clamp(crackPhaseTime / 0.10f, 0f, 1f) : 0f);
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        drawEnvironment(crackSeparation * CRACK_GAP_PER_ATTEMPT);
        visuals.drawPoynting(batch, poynting, 1f);
        if (!warning && !recovering) drawCrackDialogue();
        batch.end();
        setSceneShake(0f);
        batch.setProjectionMatrix(viewport.getCamera().combined);
        if (warning || recovering) {
            float strength = warning ? MathUtils.clamp(crackPhaseTime / 0.10f, 0f, 1f)
                : 1f - MathUtils.clamp(crackPhaseTime / WARNING_RECOVERY_SECONDS, 0f, 1f);
            visuals.endWarning(batch, crackPhaseTime, strength, warning ? HorizonVisuals.warningPulse(crackPhaseTime) : 0f);
            if (warning) {
                viewport.apply();
                batch.begin();
                drawSystemWarningImage();
                batch.end();
            }
        }
    }

    private void drawCrackDialogue() {
        if (crackPhase == CrackPhase.SYSTEM) {
            drawSystemWarningImage();
            return;
        }
        String key;
        String line;
        switch (crackPhase) {
            case FOREST_AND_SEA:
                key = "interlude.crack.forest";
                line = CRACK_FOREST_LINE;
                break;
            case FOREST_QUESTION:
                key = "interlude.crack.forest.question";
                line = CRACK_FOREST_QUESTION_LINE;
                break;
            case NEVER_ESCAPED:
                key = "interlude.crack.escaped";
                line = CRACK_ESCAPED_LINE;
                break;
            case STILL_GOING:
                key = "interlude.crack.going";
                line = CRACK_GOING_LINE;
                break;
            case STILL_WENT:
                key = "interlude.crack.went";
                line = CRACK_WENT_LINE;
                break;
            case STILL_CONTINUE:
                key = "interlude.crack.continue";
                line = CRACK_CONTINUE_LINE;
                break;
            default: return;
        }
        dialogue.drawText(batch, viewport, key, line, DialogueRenderer.ANCHOR_BOTTOM,
                Color.WHITE, true);
    }

    private void drawSystemWarningImage() {
        float fit = Math.min(WORLD_WIDTH * 0.8f / systemWarningTexture.getWidth(),
                WORLD_HEIGHT * 0.88f / systemWarningTexture.getHeight()) * 0.72f;
        float width = systemWarningTexture.getWidth() * fit;
        float height = systemWarningTexture.getHeight() * fit;
        float centerX = viewport.getCamera().position.x;
        float centerY = viewport.getCamera().position.y;
        float previousColor = batch.getPackedColor();
        boolean previousBlending = batch.isBlendingEnabled();
        try {
            batch.enableBlending();
            batch.setColor(Color.WHITE);
            batch.draw(systemWarningTexture, centerX - width * 0.5f,
                    centerY - height * 0.5f, width, height);
        } finally {
            batch.setPackedColor(previousColor);
            if (!previousBlending) batch.disableBlending();
        }
    }

    private void drawSeaEdge() {
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        drawEnvironment(0f);
        for (int i = 0; i < HOVER_EFFECT_COUNT; i++) {
            float progress = hoverAge[i] / 0.65f;
            if (progress >= 1f) continue;
            float width = hoverKind[i] == 1 ? 170f : hoverKind[i] == 2 ? 75f : 105f;
            float height = hoverKind[i] == 2 ? 38f : 22f;
            width *= 0.65f + progress * 0.7f;
            float alpha = (1f - progress) * (hoverKind[i] == 2 ? 0.18f : 0.30f);
            batch.setColor(1f, 1f, 1f, alpha);
            batch.draw(glimmerTexture, hoverX[i] - width * 0.5f,
                    hoverY[i] - height * 0.5f, width, height);
        }
        if (boundaryRevealRemaining > 0f) {
            batch.setColor(1f, 1f, 1f, 0.75f * boundaryRevealRemaining / BOUNDARY_REVEAL_SECONDS);
            batch.draw(glimmerTexture, 0f, SEA_HORIZON_Y - 7f, WORLD_WIDTH, 14f);
        }
        batch.setColor(Color.WHITE);
        visuals.drawPoynting(batch, poynting, 1f);
        if (isOpeningFogGone() && seaLineIndex < SEA_LINES.length
                && (seaLineIndex < SEA_INTERACTION_LINE_INDEX || seaBoundaryAttempts >= 2 && !seaBouncing
                && boundaryRevealRemaining <= 0f)) {
            dialogue.drawText(batch, viewport, SEA_LINE_KEYS[seaLineIndex],
                    SEA_LINES[seaLineIndex], DialogueRenderer.ANCHOR_BOTTOM, Color.WHITE, true);
        }
        batch.end();
        drawOpeningFog();
    }

    private boolean isOpeningFogGone() {
        return stateSeconds[State.SEA_EDGE.ordinal()] >= FOG_FADE_SECONDS;
    }

    private Texture createWhiteFogTexture() {
        Pixmap fogPixmap = new Pixmap(FOG_TEXTURE_WIDTH, FOG_TEXTURE_HEIGHT, Pixmap.Format.RGBA8888);
        try {
            fogPixmap.setBlending(Pixmap.Blending.None);
            for (int y = 0; y < FOG_TEXTURE_HEIGHT; y++) {
                float vertical = (y + 0.5f) / FOG_TEXTURE_HEIGHT;
                for (int x = 0; x < FOG_TEXTURE_WIDTH; x++) {
                    float horizontal = (x + 0.5f) / FOG_TEXTURE_WIDTH;
                    float broadCloud = MathUtils.sin(horizontal * 7.3f
                            + MathUtils.sin(vertical * 4.1f) * 1.4f);
                    float softCloud = MathUtils.cos(horizontal * 16f - vertical * 8f);
                    float alpha = MathUtils.clamp(0.82f + broadCloud * 0.11f
                            + softCloud * 0.05f, 0.58f, 0.98f);
                    fogPixmap.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, alpha));
                }
            }
            Texture texture = new Texture(fogPixmap);
            texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            return texture;
        } finally {
            fogPixmap.dispose();
        }
    }

    private void drawOpeningFog() {
        float progress = MathUtils.clamp(
                stateSeconds[State.SEA_EDGE.ordinal()] / FOG_FADE_SECONDS, 0f, 1f);
        float eased = progress * progress * (3f - 2f * progress);
        float fogAlpha = 1f - eased;
        if (fogAlpha <= 0f) return;
        float screenWidth = WORLD_WIDTH, screenHeight = WORLD_HEIGHT;
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        batch.setColor(1f, 1f, 1f, fogAlpha);
        batch.draw(crackFillTexture, 0f, 0f, screenWidth, screenHeight);
        float drift = 10f * MathUtils.sin(environmentTime * 0.08f);
        batch.setColor(1f, 1f, 1f, 0.32f * fogAlpha);
        batch.draw(fogTexture, -20f + drift, -20f,
                screenWidth + 40f, screenHeight + 40f);
        batch.setColor(Color.WHITE);
        batch.end();
        viewport.apply();
    }

    private void drawMovingWater(float x, float y, float width, float height) {
        batch.setColor(Color.WHITE);
        batch.draw(waterRegion, x, y - SHAKE_OVERSCAN * 2f, width,
                height + SHAKE_OVERSCAN * 2f);
        for (int row = 0; row < WATER_WAVE_ROWS; row++) {
            float bottom = row / (float) WATER_WAVE_ROWS;
            float top = (row + 1f) / WATER_WAVE_ROWS;
            float vBottom = MathUtils.lerp(waterRegion.getV2(), waterRegion.getV(), bottom);
            float vTop = MathUtils.lerp(waterRegion.getV2(), waterRegion.getV(), top);
            for (int column = 0; column < WATER_WAVE_COLUMNS; column++) {
                float left = column / (float) WATER_WAVE_COLUMNS;
                float right = (column + 1f) / WATER_WAVE_COLUMNS;
                float uLeft = MathUtils.lerp(waterRegion.getU(), waterRegion.getU2(), left);
                float uRight = MathUtils.lerp(waterRegion.getU(), waterRegion.getU2(), right);
                setWaterVertex(0, x, y, width, height, left, bottom, uLeft, vBottom);
                setWaterVertex(5, x, y, width, height, left, top, uLeft, vTop);
                setWaterVertex(10, x, y, width, height, right, top, uRight, vTop);
                setWaterVertex(15, x, y, width, height, right, bottom, uRight, vBottom);
                batch.draw(waterRegion.getTexture(), waterQuadVertices, 0, waterQuadVertices.length);
            }
        }
        for (int i = 0; i < 5; i++) {
            float waveY = i < 3 ? (0.10f + i * 0.15f) : (0.87f + (i - 3) * 0.07f);
            float glintX = x + width * (0.17f + i * 0.16f)
                    + MathUtils.sin(environmentTime * 0.9f + i * 1.9f) * 80f;
            float glintWidth = (165f + 45f * (i % 2)) * (1f + (waveIntensity - 1f) * 0.2f);
            float alpha = (0.18f + 0.06f * (1f + MathUtils.sin(environmentTime * 1.6f + i)))
                    * (1f + (waveIntensity - 1f) * 0.45f);
            batch.setColor(0.40f, 0.78f, 1f, alpha);
            batch.draw(glimmerTexture, glintX - glintWidth * 0.5f,
                    y + waveY * height - 6f, glintWidth, 12f * waveIntensity);
        }
        batch.setColor(Color.WHITE);
    }

    private void setWaterVertex(int index, float x, float y, float width, float height,
                                float horizontal, float vertical, float u, float v) {
        float localX = horizontal * width;
        float localY = vertical * height;
        float edgeFade = MathUtils.clamp(Math.min(horizontal, 1f - horizontal) * 20f, 0f, 1f)
                * MathUtils.clamp(Math.min(vertical * 7f, (1f - vertical) * 9f), 0f, 1f);
        float rockX = MathUtils.clamp((Math.abs(horizontal - 0.5f) - 0.09f) / 0.07f, 0f, 1f);
        float rockY = MathUtils.clamp((Math.abs(vertical - 0.68f) - 0.16f) / 0.12f, 0f, 1f);
        float waterOnly = Math.max(rockX, rockY);
        float strength = edgeFade * waterOnly;
        // Gợn nhỏ trên ảnh biển sẵn có, tránh biến các ô lưới thành những mảng sóng gãy.
        waterQuadVertices[index] = x + localX + strength * 6f * waveIntensity
                * MathUtils.sin(localY * 0.055f + environmentTime * 1.2f + localX * 0.007f);
        waterQuadVertices[index + 1] = y + localY + strength * waveIntensity
                * (5f * MathUtils.sin(localX * 0.012f - environmentTime * 1.8f
                + localY * 0.04f) + 1.5f * MathUtils.sin(localX * 0.03f + environmentTime * 1.1f));
        waterQuadVertices[index + 2] = Color.WHITE.toFloatBits();
        waterQuadVertices[index + 3] = u;
        waterQuadVertices[index + 4] = v;
    }

}
