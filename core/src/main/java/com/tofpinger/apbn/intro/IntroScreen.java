package com.tofpinger.apbn.intro;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.progress.Chapter;
import com.tofpinger.apbn.ui.GameMenu;
import com.tofpinger.apbn.ui.GameFrame;
import com.tofpinger.apbn.ui.MenuView;

/** Cảnh I: phòng tối, cứu cánh hoa và thoát qua cửa sổ.
 * Cập nhật flow/camera/tương tác trước khi vẽ; chuyển chương sau khung hình trắng cuối.
 * AssetManager và SpriteBatch dùng chung, các bộ điều khiển và font được giải phóng khi rời cảnh. */
public class IntroScreen extends ScreenAdapter {

    public static final float FLOWER_ZOOM_FACTOR = GameConfig.FLOWER_CLOSEUP_CAMERA_ZOOM;
    public static final float ZOOM_IN_SECONDS = GameConfig.FLOWER_CLOSEUP_DURATION_SECONDS;
    public static final float ZOOM_OUT_SECONDS = GameConfig.ROOM_RETURN_DURATION_SECONDS;
    public static final float MAX_FRAME_SECONDS = 0.1f;
    private static final float POYNTING_REVEAL_GLOW_ALPHA = 0.8f;
    private static final float ACCESS_DENIED_SHAKE_AMPLITUDE_X = 6f;
    private static final float ACCESS_DENIED_SHAKE_AMPLITUDE_Y = 4f;
    private static final float ACCESS_DENIED_SHAKE_FADE_SECONDS = 0.5f;
    private static final String ACCESS_DENIED_IMAGE = "textures/story/warning/warning1.png";
    private static final String INTRO_MUSIC_AUDIO = "audio/story/intro.ogg";
    /** Sương phủ trắng trong WindowEscapePuzzle trước khi bàn giao sang màn chơi. */
    public static final float END_HOLD_SECONDS = 0f;

    public final APointerButNothing game;
    private final FitViewport viewport;
    private final OrthographicCamera camera;
    private AssetCatalog assets;
    private GameMenu gameMenu;
    private SpriteBatch batch;
    private AudioController audio;
    private Music introMusic;
    private GameFlowController flow;
    private LabScene lab;
    private PoyntingCursor poynting;
    private FlowerPuzzle flower;
    private InteractionController interaction;
    private EscapeSequence escape;
    private WindowEscapePuzzle windowPuzzle;
    private DialogueRenderer dialogue;

    private float zoomProgress;
    private float endTime;
    private boolean started;
    private boolean transitioned;
    private boolean disposed;

    public IntroScreen(APointerButNothing game) {
        if (game == null) {
            throw new IllegalArgumentException("IntroScreen: game không được null.");
        }
        this.game = game;
        this.viewport = new FitViewport(GameConfig.WORLD_WIDTH, GameConfig.WORLD_HEIGHT);
        this.camera = (OrthographicCamera) viewport.getCamera();
        try {
            batch = game.batch;
            queueAssets();
            Texture accessDeniedImage = game.assets.get(ACCESS_DENIED_IMAGE, Texture.class);
            accessDeniedImage.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            dialogue = new DialogueRenderer(assets, accessDeniedImage);
            audio = new AudioController(assets);
            FileHandle musicFile = Gdx.files.internal(INTRO_MUSIC_AUDIO);
            if (musicFile.exists()) {
                introMusic = Gdx.audio.newMusic(musicFile);
                introMusic.setLooping(true);
                introMusic.setVolume(0.4f);
            }
            gameMenu = new GameMenu(game, Chapter.ROOM, () -> game.openChapter(Chapter.ROOM),
                    audio::pause, audio::resume);
            flow = new GameFlowController();
            poynting = new PoyntingCursor(assets);
            lab = new LabScene(assets, dialogue, audio, flow);
            flower = new FlowerPuzzle(assets, poynting);
            flower.setPoyntingFrame(GameConfig.POYNTING_CLOSE_WIDTH,
                    GameConfig.POYNTING_CLOSE_HEIGHT);
            interaction = new InteractionController(flow, flower, dialogue);
            escape = new EscapeSequence(flow, flower, poynting, interaction, dialogue);
            windowPuzzle = new WindowEscapePuzzle(flow, poynting, interaction, assets, audio, dialogue);
        } catch (RuntimeException e) {
            dispose();
            String message = buildLoadErrorMessage(e);
            Gdx.app.error("IntroScreen", message, e);
            throw new GdxRuntimeException(message, e);
        }
    }

    // Vòng đời Screen, menu tạm dừng và tài nguyên của cảnh.
    @Override
    public void show() {
        if (started || disposed) {
            return;
        }
        started = true;
        gameMenu.attach(new InputAdapter(), introMusic);
        if (introMusic != null) introMusic.play();
        lab.start(); // bật tiếng quạt và bắt đầu toàn cảnh phòng
    }

    @Override
    public void render(float delta) {
        if (disposed || transitioned) {
            return;
        }
        if (gameMenu.renderIfOpen(delta)) return;
        float dt = gameMenu.gameplayDelta(Math.min(delta, MAX_FRAME_SECONDS));
        dialogue.update(dt);
        if (dt > 0f) update(dt);
        draw();
        gameMenu.afterRender();
        if (dt > 0f && flow.getState() == GameFlowController.State.END) {
            endTime += dt;
            if (endTime >= END_HOLD_SECONDS) {
                transitioned = true; // chỉ chuyển một lần
                game.completeChapter(Chapter.ROOM);
            }
        }
    }

    @Override
    public void resize(int width, int height) {
        // Cửa sổ bị thu nhỏ trên desktop (LWJGL3) có width/height = 0: bỏ qua, chờ kích thước hợp lệ.
        if (width <= 0 || height <= 0) {
            return;
        }
        viewport.update(width, height, false);
        gameMenu.resize(width, height);
    }

    @Override
    public void pause() {
        gameMenu.requestPause();
    }

    @Override
    public void hide() {
        if (gameMenu != null) gameMenu.hide();
        if (audio != null) audio.stopAll();
    }

    @Override
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        if (gameMenu != null) gameMenu.dispose();
        if (introMusic != null) {
            introMusic.dispose();
            introMusic = null;
        }
        if (audio != null) {
            audio.dispose();
            audio = null;
        }
        if (lab != null) {
            lab.dispose();
            lab = null;
        }
        if (windowPuzzle != null) {
            windowPuzzle.dispose();
            windowPuzzle = null;
        }
        if (flower != null) {
            flower.dispose();
            flower = null;
        }
        if (dialogue != null) {
            dialogue.dispose();
            dialogue = null;
        }
        if (assets != null) { // cuối cùng: các lớp trên dùng texture/sound của nó
            assets.dispose();
            assets = null;
        }
    }

    public void queueAssets() {
        MenuView.queueAssets(game);
        if (!game.assets.isLoaded(ACCESS_DENIED_IMAGE)) {
            game.assets.load(ACCESS_DENIED_IMAGE, Texture.class);
        }
        assets = new AssetCatalog(game.assets);
        assets.load();
    }

    // ------------------------------------------------------------------ cập nhật

    private void update(float delta) {
        // Chỉ chuyển một câu đang hiện ở đầu khung hình; giữ chuột không chuyển liên tiếp.
        boolean dialogueClickConsumed = delta > 0f && GameFrame.contains(Gdx.input.getX(), Gdx.input.getY())
                && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)
                && (lab.advanceNarration() || interaction.advanceDialogue()
                || escape.advanceDialogue() || windowPuzzle.advanceDialogue());
        audio.update(delta);
        flow.update(delta);
        updateCamera(delta);

        lab.update(delta);
        interaction.update(delta, viewport, lab.isNarrationFinished(), dialogueClickConsumed);
        flower.update(delta);
        escape.update(delta, dialogueClickConsumed);
        poynting.update(delta);

        if (escape.isWindowChallengeReady()) {
            escape.startWindowChallenge();
        }
        windowPuzzle.update(delta, dialogueClickConsumed);
        lab.setWindowDamageStage(windowPuzzle.getHitCount());
    }

    private void updateCamera(float delta) {
        switch (flow.getState()) {
            case FLOWER_CLOSEUP:
                zoomProgress = Math.min(1f, zoomProgress + delta / ZOOM_IN_SECONDS);
                if (zoomProgress >= 1f) {
                    flow.transitionTo(GameFlowController.State.PETAL_RESCUE);
                }
                break;
            case SEARCH:
            case PETAL_RESCUE:
            case POYNTING_REVEAL:
            case SWAP_DENIED:
                zoomProgress = 1f;
                break;
            case ROOM_RETURN:
                zoomProgress = Math.max(0f, zoomProgress - delta / ZOOM_OUT_SECONDS);
                if (zoomProgress <= 0f) {
                    flow.transitionTo(GameFlowController.State.WINDOW_INTRO);
                }
                break;
            case WINDOW_INTRO:
                zoomProgress = 0f;
                break;
            case WINDOW_LIFT:
            case WINDOW_THROW:
            case WINDOW_BROKEN:
            case END:
                // WINDOW_ESCAPE luôn dùng toàn cảnh phòng; trạng thái kết thúc cũng giữ cùng camera.
                zoomProgress = 0f;
                break;
            default:
                zoomProgress = 0f;
                break;
        }

        float eased = zoomProgress * zoomProgress * (3f - 2f * zoomProgress);
        poynting.setFrame(
                MathUtils.lerp(GameConfig.POYNTING_WIDE_WIDTH, GameConfig.POYNTING_CLOSE_WIDTH, eased),
                MathUtils.lerp(GameConfig.POYNTING_WIDE_HEIGHT, GameConfig.POYNTING_CLOSE_HEIGHT, eased));
        lab.setCloseupFocus(eased, flower.getFocusX(), flower.getFocusY(), flower.getZoom());
        // Hoa giữ nguyên transform trong phòng; chỉ camera nội suy khi vào/ra cảnh cận.
        float zoom = MathUtils.lerp(1f, FLOWER_ZOOM_FACTOR, eased);
        float targetX = flower.getCompositionCenterX();
        float targetY = flower.getCompositionCenterY() + GameConfig.FLOWER_CLOSEUP_FOCUS_OFFSET_Y;

        camera.zoom = zoom;
        float cameraX = MathUtils.lerp(GameConfig.WORLD_WIDTH * 0.5f, targetX, eased);
        float cameraY = MathUtils.lerp(GameConfig.WORLD_HEIGHT * 0.5f, targetY, eased);
        if (flow.isState(GameFlowController.State.SWAP_DENIED)
                && escape.getStep() == EscapeSequence.Step.ACCESS_DENIED) {
            float elapsed = flow.getStateTime();
            float fadeStart = EscapeSequence.ACCESS_DENIED_SECONDS - ACCESS_DENIED_SHAKE_FADE_SECONDS;
            float fadeProgress = MathUtils.clamp(
                    (elapsed - fadeStart) / ACCESS_DENIED_SHAKE_FADE_SECONDS, 0f, 1f);
            float fade = 1f - fadeProgress * fadeProgress * (3f - 2f * fadeProgress);
            cameraX += MathUtils.sin(elapsed * 53f) * ACCESS_DENIED_SHAKE_AMPLITUDE_X * fade;
            cameraY += MathUtils.sin(elapsed * 71f + 1f) * ACCESS_DENIED_SHAKE_AMPLITUDE_Y * fade;
        }
        camera.position.set(cameraX, cameraY, 0f);
        camera.update();
    }

    // ------------------------------------------------------------------ vẽ

    private void draw() {
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f); // màn hình đen mở đầu: màu nền canvas duy nhất
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();

        // ảnh: nền toàn cảnh (gồm trạng thái kính), hoa, nhân vật, lớp phủ
        lab.renderBackground(batch, viewport);
        batch.end();
        lab.renderRoomParticles(viewport);

        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        flower.render(batch);
        if (flower.isFinished()) {
            poynting.render(batch, flower.getRevealLightStrength() * POYNTING_REVEAL_GLOW_ALPHA);
        }

        // chữ trắng, vẽ sau
        lab.renderNarration(batch, viewport);
        interaction.render(batch, viewport);
        escape.render(batch, viewport);
        windowPuzzle.renderOverlay(batch, viewport);

        batch.end();
    }

    private static String buildLoadErrorMessage(RuntimeException e) {
        StringBuilder sb = new StringBuilder();
        sb.append("Không thể khởi động phần mở đầu: nạp asset thất bại.\n");
        sb.append(e.getMessage() == null ? e.getClass().getName() : e.getMessage()).append('\n');
        sb.append("Asset được tìm theo đường dẫn internal của libGDX (thư mục assets của project).");
        if (Gdx.app.getType() == Application.ApplicationType.Desktop) {
            sb.append("\nThư mục làm việc hiện tại: ").append(System.getProperty("user.dir"));
        }
        return sb.toString();
    }
}
