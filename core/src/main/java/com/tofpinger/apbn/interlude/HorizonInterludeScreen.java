package com.tofpinger.apbn.interlude;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.viewport.FillViewport;
import com.tofpinger.apbn.intro.DialogueRenderer;

import java.util.Arrays;

/** Khung Game 1.5 độc lập với tài nguyên và luồng chuyển màn của các game khác. */
public final class HorizonInterludeScreen extends ScreenAdapter {
    public enum State { SEA_EDGE, HORIZON_CRACK, PEEL_SKY }
    private enum CrackPhase {
        WAITING, SYSTEM, FOREST_AND_SEA, FOREST_QUESTION, NEVER_ESCAPED,
        SILENCE, TURN, STILL_GOING, STILL_WENT, STILL_CONTINUE, REVEAL_EDGE
    }
    private enum PeelPhase { DOUBT, DOUBT_RETURN, TREMBLE, CRACK_GROW, SUCTION, FLASH }

    private static final float WORLD_WIDTH = 1920f;
    private static final float WORLD_HEIGHT = 1080f;
    private static final float POYNTING_FRAME_WIDTH = 72f;
    private static final float POYNTING_FRAME_HEIGHT = 96f;
    private static final String POYNTING_IMAGE = "images/poynting_cursor.png";
    private static final String SEA_IMAGE = "images/interlude/sea_edge_recolored.png";
    private static final String CRACK_FRAME_DIRECTORY = "images/interlude/sea_edge_crack_frames/frame_";
    private static final int CRACK_FRAME_COUNT = 12;
    private static final String WATER_GLIMMER_IMAGE = "images/interlude/water_glimmer.png";
    private static final String SEA_WAVES_AUDIO = "audio/interlude/sea_waves.wav";
    private static final String FONT_FILE = "fonts/caviar_dreams_vi.ttf";
    private static final float SEA_HORIZON_Y = 460f;
    private static final float SEA_BOUNDARY_Y = 530f;
    private static final float POYNTING_HOME_X = WORLD_WIDTH * 0.5f;
    private static final float POYNTING_HOME_Y = 405f;
    private static final float BOUNCE_SECONDS = 0.8f;
    private static final float BOUNDARY_REVEAL_SECONDS = 0.9f;
    private static final int CRACK_ATTEMPTS_REQUIRED = 3;
    private static final int SEA_INTERACTION_LINE_INDEX = 5;
    private static final float CRACK_GAP_PER_ATTEMPT = 12f;
    private static final float CRACK_RESTORE_SPEED = 2.2f;
    private static final float PREVIEW_IDLE_BEFORE_DRAG = 2.8f;
    private static final float PREVIEW_BOUNDARY_DRAG_SECONDS = 1.4f;
    private static final float TREMBLE_SECONDS = 3f;
    private static final float CRACK_GROW_SECONDS = 2f;
    private static final float SUCTION_SECONDS = 1.1f;
    private static final float FLASH_SECONDS = 0.7f;
    private static final int FLASH_TEXTURE_SIZE = 128;
    private static final float FLASH_MAX_RADIUS = 1900f;
    private static final float SHAKE_MAX = 34f;
    private static final float SHAKE_OVERSCAN = 44f;
    private static final float RIFT_X_RATIO = 0.5f;
    private static final float RIFT_Y_RATIO = 0.72f;
    private static final float CLOUD_DRIFT_MARGIN = 64f;
    private static final float CLOUD_DRIFT_DISTANCE = 52f;
    private static final int FOG_TEXTURE_WIDTH = 512;
    private static final int FOG_TEXTURE_HEIGHT = 256;
    private static final float FOG_FADE_SECONDS = 12f;
    private static final int WATER_WAVE_COLUMNS = 24;
    private static final int WATER_WAVE_ROWS = 16;
    private static final String CRACK_SYSTEM_LINE =
            "SYSTEM: RENDER BOUNDARY REACHED\n"
                    + "Object: Pointer     Position: Out of Bounds     Access denied.";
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
    private static final Color SYSTEM_COLOR = new Color(1f, 0.2f, 0.2f, 1f);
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

    private final FillViewport viewport = new FillViewport(WORLD_WIDTH, WORLD_HEIGHT);
    private final Matrix4 overlayProjection = new Matrix4();
    private final Vector3 pointerWorld = new Vector3();
    private final float[] stateSeconds = new float[State.values().length];
    private final float[] hoverX = new float[HOVER_EFFECT_COUNT];
    private final float[] hoverY = new float[HOVER_EFFECT_COUNT];
    private final float[] hoverAge = new float[HOVER_EFFECT_COUNT];
    private final byte[] hoverKind = new byte[HOVER_EFFECT_COUNT];
    private final float[] waterQuadVertices = new float[20];
    private final boolean previewMode;
    private final Runnable onFinished;
    private final InputAdapter input = new InputAdapter() {
        @Override
        public boolean touchDown(int screenX, int screenY, int pointer, int button) {
            if (pointer != 0) return false;
            viewport.unproject(pointerWorld.set(screenX, screenY, 0f));
            if (state == State.PEEL_SKY) {
                return handleDialogueClick();
            }
            if (state == State.SEA_EDGE) {
                addHoverEffect(pointerWorld.x, pointerWorld.y);
                if (seaLineIndex == SEA_INTERACTION_LINE_INDEX && !seaBouncing && seaBoundaryAttempts < 2
                        && beginPoyntingDrag(pointerWorld.x, pointerWorld.y)) {
                    previewBoundaryDragging = false;
                    previewIdleSeconds = 0f;
                    return true;
                }
            } else if (state == State.HORIZON_CRACK) {
                if (crackPhase == CrackPhase.WAITING && !crackBouncing
                        && crackAttempts < CRACK_ATTEMPTS_REQUIRED
                        && beginPoyntingDrag(pointerWorld.x, pointerWorld.y)) {
                    previewBoundaryDragging = false;
                    previewIdleSeconds = 0f;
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
            previewIdleSeconds = 0f;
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
            previewIdleSeconds = 0f;
            return true;
        }
    };

    private SpriteBatch batch;
    private Texture poyntingTexture;
    private Texture seaTexture;
    private Texture[] crackFrames;
    private Texture glimmerTexture;
    private Texture fogTexture;
    private Texture crackFillTexture;
    private Texture flashTexture;
    private TextureRegion skyRegion;
    private TextureRegion cloudRegion;
    private TextureRegion lightRegion;
    private TextureRegion waterRegion;
    private float waterRegionHeight;
    private float lightRegionHeight;
    private float cloudRegionHeight;
    private float environmentTime;
    private Sprite poynting;
    private Sprite seaBackground;
    private BitmapFont font;
    private DialogueRenderer dialogue;
    private Music seaWaves;
    private InputProcessor previousInput;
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
    private float turnAngle;
    private PeelPhase peelPhase = PeelPhase.DOUBT;
    private float peelPhaseTime;
    private float waveIntensity = 1f;
    private float suctionStartX;
    private float suctionStartY;
    private float previewIdleSeconds;
    private boolean previewBoundaryDragging;
    private float previewBoundaryTime;
    private float previewBoundaryStartX;
    private float previewBoundaryStartY;
    private boolean sceneFinished;
    private boolean dialogueClickReady;

    public HorizonInterludeScreen() {
        this(Boolean.getBoolean("apbn.previewInterlude"), null);
    }

    /** Để màn điều phối sau này nối tiếp Game 1.5 mà không gắn nó với game khác. */
    public HorizonInterludeScreen(boolean previewMode, Runnable onFinished) {
        this.previewMode = previewMode;
        this.onFinished = onFinished;
        try {
            batch = new SpriteBatch();
            poyntingTexture = new Texture(Gdx.files.internal(POYNTING_IMAGE));
            poyntingTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            poynting = new Sprite(poyntingTexture);
            float scale = Math.min(POYNTING_FRAME_WIDTH / poyntingTexture.getWidth(),
                    POYNTING_FRAME_HEIGHT / poyntingTexture.getHeight());
            poynting.setSize(poyntingTexture.getWidth() * scale, poyntingTexture.getHeight() * scale);
            poynting.setOriginCenter();
            seaTexture = new Texture(Gdx.files.internal(SEA_IMAGE));
            seaTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            seaBackground = new Sprite(seaTexture);
            float seaScale = Math.max(WORLD_WIDTH / seaTexture.getWidth(),
                    WORLD_HEIGHT / seaTexture.getHeight());
            float seaWidth = seaTexture.getWidth() * seaScale;
            float seaHeight = seaTexture.getHeight() * seaScale;
            seaBackground.setBounds((WORLD_WIDTH - seaWidth) * 0.5f,
                    (WORLD_HEIGHT - seaHeight) * 0.5f, seaWidth, seaHeight);
            crackFrames = new Texture[CRACK_FRAME_COUNT];
            for (int i = 0; i < crackFrames.length; i++) {
                String path = CRACK_FRAME_DIRECTORY + (i < 10 ? "0" : "") + i + ".png";
                crackFrames[i] = new Texture(Gdx.files.internal(path));
                if (crackFrames[i].getWidth() != seaTexture.getWidth()
                        || crackFrames[i].getHeight() != seaTexture.getHeight()) {
                    throw new IllegalStateException("Crack frame does not match sea background: " + path);
                }
                crackFrames[i].setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            }
            int horizonPixel = Math.round(seaTexture.getHeight() * (1f - SEA_HORIZON_Y / WORLD_HEIGHT));
            skyRegion = new TextureRegion(seaTexture, 0, 0, seaTexture.getWidth(), horizonPixel);
            int cloudPixel = Math.round(seaTexture.getHeight() * (1f - 730f / WORLD_HEIGHT));
            cloudRegion = new TextureRegion(seaTexture, 0, 0, seaTexture.getWidth(), cloudPixel);
            lightRegion = new TextureRegion(seaTexture, 0, cloudPixel, seaTexture.getWidth(),
                    horizonPixel - cloudPixel);
            waterRegion = new TextureRegion(seaTexture, 0, horizonPixel, seaTexture.getWidth(),
                    seaTexture.getHeight() - horizonPixel);
            waterRegionHeight = waterRegion.getRegionHeight() * seaScale;
            lightRegionHeight = lightRegion.getRegionHeight() * seaScale;
            cloudRegionHeight = cloudRegion.getRegionHeight() * seaScale;
            glimmerTexture = new Texture(Gdx.files.internal(WATER_GLIMMER_IMAGE));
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
            Pixmap flashPixmap = new Pixmap(FLASH_TEXTURE_SIZE, FLASH_TEXTURE_SIZE,
                    Pixmap.Format.RGBA8888);
            try {
                flashPixmap.setBlending(Pixmap.Blending.None);
                float half = FLASH_TEXTURE_SIZE * 0.5f;
                for (int y = 0; y < FLASH_TEXTURE_SIZE; y++) {
                    for (int x = 0; x < FLASH_TEXTURE_SIZE; x++) {
                        float dx = (x + 0.5f - half) / half;
                        float dy = (y + 0.5f - half) / half;
                        float distance = (float) Math.sqrt(dx * dx + dy * dy);
                        float alpha = MathUtils.clamp((1f - distance) / 0.25f, 0f, 1f);
                        flashPixmap.drawPixel(x, y, 0xFFFFFF00 | Math.round(alpha * 255f));
                    }
                }
                flashTexture = new Texture(flashPixmap);
                flashTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            } finally {
                flashPixmap.dispose();
            }
            seaWaves = Gdx.audio.newMusic(Gdx.files.internal(SEA_WAVES_AUDIO));
            seaWaves.setLooping(true);
            seaWaves.setVolume(0.22f);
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
            dialogue = new DialogueRenderer(font);
            for (int i = 0; i < hoverAge.length; i++) hoverAge[i] = 10f;
            resetCycle();
        } catch (RuntimeException e) {
            dispose();
            throw e;
        }
    }

    private void enterState(State next) {
        if (state == State.SEA_EDGE && next != State.SEA_EDGE && seaWaves != null) seaWaves.stop();
        state = next;
        stateSeconds[next.ordinal()] = 0f;
        draggingPoynting = false;
        previewBoundaryDragging = false;
        dialogueClickReady = false;
        previewIdleSeconds = 0f;
        if (next == State.SEA_EDGE) {
            waveIntensity = 1f;
            poynting.setScale(1f);
            poynting.setRotation(0f);
            if (seaWaves != null) seaWaves.setVolume(0.22f);
            seaLineIndex = 0;
            seaLineTime = 0f;
            seaBoundaryAttempts = 0;
            seaBouncing = false;
            boundaryRevealRemaining = 0f;
            placePoynting(POYNTING_HOME_X, POYNTING_HOME_Y);
            if (Gdx.input.getInputProcessor() == input && seaWaves != null) seaWaves.play();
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
                seaWaves.setVolume(0.22f);
                seaWaves.play();
            }
        }
        if (previewMode) Gdx.app.log("Interlude preview", "Entered " + next);
    }

    private void resetCycle() {
        if (seaWaves != null) {
            seaWaves.stop();
            seaWaves.setPosition(0f);
            seaWaves.setVolume(0.22f);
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
        turnAngle = 0f;
        peelPhase = PeelPhase.DOUBT;
        peelPhaseTime = 0f;
        waveIntensity = 1f;
        suctionStartX = 0f;
        suctionStartY = 0f;
        draggingPoynting = false;
        previewIdleSeconds = 0f;
        previewBoundaryDragging = false;
        previewBoundaryTime = 0f;
        previewBoundaryStartX = 0f;
        previewBoundaryStartY = 0f;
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
                previewIdleSeconds = 0f;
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
        previewIdleSeconds = 0f;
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
        if (crackAttempts == CRACK_ATTEMPTS_REQUIRED) {
            crackSeparation = CRACK_ATTEMPTS_REQUIRED;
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

    @Override
    public void show() {
        if (Gdx.input.getInputProcessor() != input) {
            previousInput = Gdx.input.getInputProcessor();
            Gdx.input.setInputProcessor(input);
        }
        if ((state == State.SEA_EDGE || state == State.PEEL_SKY) && seaWaves != null) seaWaves.play();
    }

    @Override
    public void render(float delta) {
        update(MathUtils.clamp(delta, 0f, 0.1f));
        if (!disposed && !(sceneFinished && !previewMode && onFinished != null)) draw();
    }

    private void update(float delta) {
        stateSeconds[state.ordinal()] += delta;
        environmentTime += delta;
        previewIdleSeconds += delta;
        if (state == State.SEA_EDGE) updateSeaEdge(delta);
        else if (state == State.HORIZON_CRACK) updateHorizonCrack(delta);
        else if (state == State.PEEL_SKY) updatePeelSky(delta);
    }

    private void updateSeaEdge(float delta) {
        for (int i = 0; i < hoverAge.length; i++) hoverAge[i] += delta;
        updatePreviewBoundaryDrag(delta);
        if (seaBouncing) {
            seaBounceTime += delta;
            float progress = Math.min(1f, seaBounceTime / BOUNCE_SECONDS);
            float eased = progress * progress * (3f - 2f * progress);
            placePoynting(MathUtils.lerp(seaBounceX, POYNTING_HOME_X, eased),
                    MathUtils.lerp(seaBounceY, POYNTING_HOME_Y, eased));
            if (progress >= 1f) seaBouncing = false;
        }
        boundaryRevealRemaining = Math.max(0f, boundaryRevealRemaining - delta);
        if (previewMode && seaLineIndex == SEA_INTERACTION_LINE_INDEX && !draggingPoynting && !seaBouncing
                && seaBoundaryAttempts < 2 && previewIdleSeconds >= PREVIEW_IDLE_BEFORE_DRAG) {
            simulateBoundaryDrag();
        }
        if (seaLineIndex == SEA_INTERACTION_LINE_INDEX && (seaBoundaryAttempts < 2 || seaBouncing
                || boundaryRevealRemaining > 0f)) return;
        if (seaLineIndex >= SEA_LINES.length) return;
        seaLineTime += delta;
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
        updatePreviewBoundaryDrag(delta);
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
            if (previewMode && !draggingPoynting && !crackBouncing
                    && crackAttempts < CRACK_ATTEMPTS_REQUIRED
                    && previewIdleSeconds >= PREVIEW_IDLE_BEFORE_DRAG) {
                simulateBoundaryDrag();
            }
            return;
        }
        crackPhaseTime += delta;
        if (crackPhase == CrackPhase.TURN) {
            float progress = Math.min(1f, crackPhaseTime / 1.5f);
            float eased = progress * progress * (3f - 2f * progress);
            poynting.setRotation(MathUtils.lerpAngleDeg(0f, turnAngle, eased));
        }
        if (crackPhaseTime < crackPhaseDuration(crackPhase)) return;
        String dialogueKey = currentCrackDialogueKey();
        if (dialogueKey != null && !dialogue.canAutoAdvance(dialogueKey)) return;
        advanceCrackPhase();
    }

    private void advanceCrackPhase() {
        switch (crackPhase) {
            case SYSTEM: enterCrackPhase(CrackPhase.FOREST_AND_SEA); break;
            case FOREST_AND_SEA: enterCrackPhase(CrackPhase.FOREST_QUESTION); break;
            case FOREST_QUESTION: enterCrackPhase(CrackPhase.NEVER_ESCAPED); break;
            case NEVER_ESCAPED: enterCrackPhase(CrackPhase.SILENCE); break;
            case SILENCE: enterCrackPhase(CrackPhase.TURN); break;
            case TURN: enterCrackPhase(CrackPhase.STILL_GOING); break;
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
            waveIntensity = MathUtils.lerp(1f, 2.7f, progress);
            if (seaWaves != null) seaWaves.setVolume(MathUtils.lerp(0.22f, 0.58f, progress));
        } else if (peelPhase == PeelPhase.CRACK_GROW || peelPhase == PeelPhase.SUCTION) {
            float suctionTime = peelPhase == PeelPhase.CRACK_GROW
                    ? peelPhaseTime : CRACK_GROW_SECONDS + peelPhaseTime;
            float progress = Math.min(1f, suctionTime / (CRACK_GROW_SECONDS + SUCTION_SECONDS));
            float targetX = seaBackground.getX() + seaBackground.getWidth() * RIFT_X_RATIO;
            float targetY = seaBackground.getY() + seaBackground.getHeight() * RIFT_Y_RATIO;
            placePoynting(MathUtils.lerp(suctionStartX, targetX, progress),
                    MathUtils.lerp(suctionStartY, targetY, progress));
            poynting.setScale(MathUtils.lerp(1f, 0.08f, progress));
            poynting.setRotation(360f * progress);
            waveIntensity = 2.7f;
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
        previewIdleSeconds = 0f;
        if (next == PeelPhase.CRACK_GROW) {
            suctionStartX = poynting.getX() + poynting.getWidth() * 0.5f;
            suctionStartY = poynting.getY() + poynting.getHeight() * 0.5f;
        } else if (next == PeelPhase.FLASH) {
            poynting.setScale(0f);
        }
        if (previewMode) Gdx.app.log("Interlude preview", "Peel " + next);
    }

    private void advancePeelPhase() {
        switch (peelPhase) {
            case DOUBT: enterPeelPhase(PeelPhase.DOUBT_RETURN); break;
            case DOUBT_RETURN: enterPeelPhase(PeelPhase.TREMBLE); break;
            case TREMBLE: enterPeelPhase(PeelPhase.CRACK_GROW); break;
            case CRACK_GROW: enterPeelPhase(PeelPhase.SUCTION); break;
            case SUCTION: enterPeelPhase(PeelPhase.FLASH); break;
            case FLASH: finishScene(); break;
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
            case FLASH: return FLASH_SECONDS;
            default: return Float.POSITIVE_INFINITY;
        }
    }

    private void simulateBoundaryDrag() {
        float centerX = poynting.getX() + poynting.getWidth() * 0.5f;
        float centerY = poynting.getY() + poynting.getHeight() * 0.5f;
        if (!beginPoyntingDrag(centerX, centerY)) return;
        previewBoundaryStartX = centerX;
        previewBoundaryStartY = centerY;
        previewBoundaryTime = 0f;
        previewBoundaryDragging = true;
        previewIdleSeconds = 0f;
    }

    private void updatePreviewBoundaryDrag(float delta) {
        if (!previewBoundaryDragging) return;
        if (!draggingPoynting) {
            previewBoundaryDragging = false;
            return;
        }
        previewBoundaryTime += delta;
        float progress = Math.min(1f, previewBoundaryTime / PREVIEW_BOUNDARY_DRAG_SECONDS);
        float eased = progress * progress * (3f - 2f * progress);
        movePoyntingDrag(previewBoundaryStartX,
                MathUtils.lerp(previewBoundaryStartY, SEA_BOUNDARY_Y + 18f, eased));
        if (!draggingPoynting) previewBoundaryDragging = false;
    }

    /** Chuyển tới màn tiếp theo khi có callback; bản xem trước độc lập vẫn có thể lặp. */
    private void finishScene() {
        if (sceneFinished) return;
        sceneFinished = true;
        if (onFinished != null) {
            onFinished.run();
        } else if (previewMode) {
            resetCycle();
        }
    }

    private void enterCrackPhase(CrackPhase next) {
        crackPhase = next;
        crackPhaseTime = 0f;
        dialogueClickReady = next == CrackPhase.SYSTEM;
        if (next != CrackPhase.TURN) return;
        float turnStartX = poynting.getX() + poynting.getWidth() * 0.5f;
        float turnStartY = poynting.getY() + poynting.getHeight() * 0.5f;
        viewport.unproject(pointerWorld.set(Gdx.input.getX(), Gdx.input.getY(), 0f));
        float dx = pointerWorld.x - turnStartX;
        float dy = pointerWorld.y - turnStartY;
        if (dx * dx + dy * dy < 1f) dx = 120f;
        turnAngle = MathUtils.atan2(dy, dx) * MathUtils.radiansToDegrees;
    }

    private static float crackPhaseDuration(CrackPhase phase) {
        switch (phase) {
            case SYSTEM: return 5.5f;
            case FOREST_AND_SEA: return 3f;
            case FOREST_QUESTION: return 3f;
            case NEVER_ESCAPED: return 4.5f;
            case SILENCE: return 1.25f;
            case TURN: return 1.5f;
            case STILL_GOING: return 2.5f;
            case STILL_WENT: return 2.5f;
            case STILL_CONTINUE: return 2f;
            case REVEAL_EDGE: return 1.4f;
            default: return Float.POSITIVE_INFINITY;
        }
    }

    private void draw() {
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
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        viewport.apply();
        float shake = 0f;
        if (peelPhase == PeelPhase.TREMBLE) {
            shake = MathUtils.lerp(6f, SHAKE_MAX,
                    Math.min(1f, peelPhaseTime / TREMBLE_SECONDS));
        } else if (peelPhase == PeelPhase.CRACK_GROW || peelPhase == PeelPhase.SUCTION) {
            shake = SHAKE_MAX;
        }
        viewport.getCamera().position.set(
                WORLD_WIDTH * 0.5f + shake * (0.72f * MathUtils.sin(environmentTime * 29f)
                        + 0.28f * MathUtils.sin(environmentTime * 53f)),
                WORLD_HEIGHT * 0.5f + shake * (0.52f * MathUtils.sin(environmentTime * 37f)
                        + 0.2f * MathUtils.sin(environmentTime * 61f)), 0f);
        viewport.getCamera().update();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();

        float imageX = seaBackground.getX();
        float imageY = seaBackground.getY();
        float imageWidth = seaBackground.getWidth();
        float seamY = imageY + waterRegionHeight;
        batch.setColor(Color.WHITE);
        if (shake > 0f) {
            batch.draw(seaTexture, imageX - SHAKE_OVERSCAN, imageY - SHAKE_OVERSCAN,
                    imageWidth + SHAKE_OVERSCAN * 2f,
                    seaBackground.getHeight() + SHAKE_OVERSCAN * 2f);
        }
        drawMovingWater(imageX, imageY, imageWidth, waterRegionHeight);
        float movingSkyX = imageX - CLOUD_DRIFT_MARGIN + cloudDrift();
        float movingSkyWidth = imageWidth + CLOUD_DRIFT_MARGIN * 2f;
        batch.draw(lightRegion, movingSkyX, seamY, movingSkyWidth, lightRegionHeight);
        batch.draw(cloudRegion, movingSkyX,
                seamY + lightRegionHeight, movingSkyWidth, cloudRegionHeight);
        drawCrackFrames();
        batch.setColor(Color.WHITE);
        poynting.draw(batch);
        drawPeelDialogue();
        if (peelPhase == PeelPhase.FLASH) {
            float progress = Math.min(1f, peelPhaseTime / FLASH_SECONDS);
            float eased = progress * progress * (3f - 2f * progress);
            float radius = MathUtils.lerp(12f, FLASH_MAX_RADIUS, eased);
            float centerX = seaBackground.getX() + seaBackground.getWidth() * RIFT_X_RATIO;
            float centerY = seaBackground.getY() + seaBackground.getHeight() * RIFT_Y_RATIO;
            batch.draw(flashTexture, centerX - radius, centerY - radius,
                    radius * 2f, radius * 2f);
        }
        batch.end();
        viewport.getCamera().position.set(WORLD_WIDTH * 0.5f, WORLD_HEIGHT * 0.5f, 0f);
        viewport.getCamera().update();
    }

    private void drawCrackFrames() {
        if (peelPhase != PeelPhase.CRACK_GROW && peelPhase != PeelPhase.SUCTION
                && peelPhase != PeelPhase.FLASH) return;
        float framePosition = peelPhase != PeelPhase.CRACK_GROW ? CRACK_FRAME_COUNT - 1f
                : Math.min(1f, peelPhaseTime / CRACK_GROW_SECONDS) * (CRACK_FRAME_COUNT - 1f);
        int frame = Math.min(CRACK_FRAME_COUNT - 1, (int) framePosition);
        float x = seaBackground.getX();
        float y = seaBackground.getY();
        float width = seaBackground.getWidth();
        float height = seaBackground.getHeight();
        batch.setColor(Color.WHITE);
        batch.draw(crackFrames[frame], x, y, width, height);
        if (frame + 1 < CRACK_FRAME_COUNT) {
            float blend = framePosition - frame;
            batch.setColor(1f, 1f, 1f, blend);
            batch.draw(crackFrames[frame + 1], x, y, width, height);
        }
        batch.setColor(Color.WHITE);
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
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        float split = crackSeparation;
        float gap = split * CRACK_GAP_PER_ATTEMPT;
        float imageX = seaBackground.getX();
        float imageY = seaBackground.getY();
        float imageWidth = seaBackground.getWidth();
        float skyHeight = seaBackground.getHeight() - waterRegionHeight;
        drawMovingWater(imageX - split * 5f, imageY, imageWidth, waterRegionHeight);
        batch.draw(skyRegion, imageX - CLOUD_DRIFT_MARGIN + split * 8f + cloudDrift(),
                imageY + waterRegionHeight + gap,
                imageWidth + CLOUD_DRIFT_MARGIN * 2f, skyHeight);
        float seamY = imageY + waterRegionHeight;
        if (gap > 0f) {
            batch.setColor(0.03f, 0.20f, 0.26f, 1f);
            batch.draw(crackFillTexture, 0f, seamY, WORLD_WIDTH, gap);
        }
        for (int i = 0; i < crackAttempts; i++) {
            float strength = MathUtils.clamp(split - i, 0f, 1f);
            float offset = i == 0 ? 0f : i == 1 ? 15f : -12f;
            batch.setColor(0.8f, 0.95f, 1f, 0.42f * strength);
            batch.draw(glimmerTexture, 40f, seamY + offset - 4f, WORLD_WIDTH - 80f, 8f);
        }
        if (split > 0f) {
            // Ảnh gợn sáng phủ cả chiều rộng và toàn bộ khe nứt đang mở.
            batch.setColor(0.75f, 1f, 1f, MathUtils.clamp(split * 0.45f, 0f, 1f));
            batch.draw(glimmerTexture, -WORLD_WIDTH * 0.3f,
                    seamY - 38f, WORLD_WIDTH * 1.6f, gap + 76f);
        }
        batch.setColor(Color.WHITE);
        poynting.draw(batch);
        drawCrackDialogue();
        batch.end();
    }

    private void drawCrackDialogue() {
        String key;
        String line;
        Color color = Color.WHITE;
        switch (crackPhase) {
            case SYSTEM:
                key = "interlude.crack.system";
                line = CRACK_SYSTEM_LINE;
                color = SYSTEM_COLOR;
                break;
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
                color, crackPhase != CrackPhase.SYSTEM);
    }

    private void drawSeaEdge() {
        Gdx.gl.glClearColor(0.025f, 0.08f, 0.16f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        float imageX = seaBackground.getX();
        float imageY = seaBackground.getY();
        float imageWidth = seaBackground.getWidth();
        drawMovingWater(imageX, imageY, imageWidth, waterRegionHeight);
        batch.setColor(Color.WHITE);
        batch.draw(skyRegion, imageX - CLOUD_DRIFT_MARGIN + cloudDrift(),
                imageY + waterRegionHeight,
                imageWidth + CLOUD_DRIFT_MARGIN * 2f,
                seaBackground.getHeight() - waterRegionHeight);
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
        poynting.draw(batch);
        if (seaLineIndex < SEA_LINES.length
                && (seaLineIndex < SEA_INTERACTION_LINE_INDEX || seaBoundaryAttempts >= 2 && !seaBouncing
                && boundaryRevealRemaining <= 0f)) {
            dialogue.drawText(batch, viewport, SEA_LINE_KEYS[seaLineIndex],
                    SEA_LINES[seaLineIndex], DialogueRenderer.ANCHOR_BOTTOM, Color.WHITE, true);
        }
        batch.end();
        drawOpeningFog();
    }

    private float cloudDrift() {
        return CLOUD_DRIFT_DISTANCE * MathUtils.sin(environmentTime * 0.14f)
                + 6f * MathUtils.sin(environmentTime * 0.37f);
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
        int screenWidth = Gdx.graphics.getWidth();
        int screenHeight = Gdx.graphics.getHeight();
        HdpiUtils.glViewport(0, 0, screenWidth, screenHeight);
        overlayProjection.setToOrtho2D(0f, 0f, screenWidth, screenHeight);
        batch.setProjectionMatrix(overlayProjection);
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
        waterQuadVertices[index] = x + localX + strength * 18f * waveIntensity
                * MathUtils.sin(localY * 0.055f + environmentTime * 1.2f + localX * 0.007f);
        waterQuadVertices[index + 1] = y + localY + strength * waveIntensity
                * (14f * MathUtils.sin(localX * 0.012f - environmentTime * 1.8f
                + localY * 0.04f) + 4f * MathUtils.sin(localX * 0.03f + environmentTime * 1.1f));
        waterQuadVertices[index + 2] = Color.WHITE.toFloatBits();
        waterQuadVertices[index + 3] = u;
        waterQuadVertices[index + 4] = v;
    }

    @Override
    public void resize(int width, int height) {
        if (width > 0 && height > 0) viewport.update(width, height, true);
    }

    @Override
    public void hide() {
        if (seaWaves != null && seaWaves.isPlaying()) seaWaves.pause();
        if (Gdx.input.getInputProcessor() == input) Gdx.input.setInputProcessor(previousInput);
        previousInput = null;
        draggingPoynting = false;
    }

    @Override
    public void dispose() {
        if (disposed) return;
        hide();
        disposed = true;
        if (seaWaves != null) seaWaves.dispose();
        if (dialogue != null) dialogue.dispose();
        if (font != null) font.dispose();
        if (glimmerTexture != null) glimmerTexture.dispose();
        if (fogTexture != null) fogTexture.dispose();
        if (crackFillTexture != null) crackFillTexture.dispose();
        if (flashTexture != null) flashTexture.dispose();
        if (crackFrames != null) {
            for (Texture frame : crackFrames) if (frame != null) frame.dispose();
        }
        if (seaTexture != null) seaTexture.dispose();
        if (poyntingTexture != null) poyntingTexture.dispose();
        if (batch != null) batch.dispose();
    }
}
