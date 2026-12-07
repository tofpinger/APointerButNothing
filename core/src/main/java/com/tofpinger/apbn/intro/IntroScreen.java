package com.tofpinger.apbn.intro;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.audio.GameAudio.Clip;
import com.tofpinger.apbn.audio.MusicTrack;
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
    private static final float ENTRY_FADE_SECONDS = 1.5f;
    private static final float POYNTING_REVEAL_GLOW_ALPHA = 0.8f;
    private static final float POYNTING_IDLE_GLOW_ALPHA = 0.38f;
    private static final float ACCESS_DENIED_SHAKE_AMPLITUDE_X = 38f;
    private static final float ACCESS_DENIED_SHAKE_AMPLITUDE_Y = 23f;
    private static final float WARNING_STUTTER_SECONDS = 0.12f;
    private static final float WARNING_NOISE_GAIN = 1.5f;
    private static final String ACCESS_DENIED_IMAGE = "textures/story/warning/warning1.png";
    /** Ánh sáng phủ trắng trong WindowEscapePuzzle trước khi bàn giao sang màn chơi. */
    public static final float END_HOLD_SECONDS = 0f;

    public final APointerButNothing game;
    private final FitViewport viewport;
    private final OrthographicCamera camera;
    private AssetCatalog assets;
    private GameMenu gameMenu;
    private SpriteBatch batch;
    private AudioController audio;
    private MusicTrack introMusic;
    private MusicTrack warningNoise;
    private boolean warningAudioActive;
    private GameFlowController flow;
    private LabScene lab;
    private PoyntingCursor poynting;
    private FlowerPuzzle flower;
    private InteractionController interaction;
    private EscapeSequence escape;
    private WindowEscapePuzzle windowPuzzle;
    private DialogueRenderer dialogue;
    private IntroVisuals visuals;

    private float zoomProgress;
    private float endTime;
    private float entryFadeTime;
    private boolean entryFramePending;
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
            audio = new AudioController(assets, game.audio, game.assets.get(Clip.PETAL.path, Sound.class));
            introMusic = new MusicTrack(game.audio, Clip.ROOM, game.assets.get(Clip.ROOM.path, Music.class));
            warningNoise = new MusicTrack(game.audio, Clip.REWIND, game.assets.get(Clip.REWIND.path, Music.class));
            gameMenu = new GameMenu(game, Chapter.ROOM, () -> game.openChapter(Chapter.ROOM),
                    this::pauseAudio, this::resumeAudio);
            flow = new GameFlowController();
            visuals = new IntroVisuals();
            poynting = new PoyntingCursor(assets);
            lab = new LabScene(assets, dialogue, audio, flow, visuals);
            flower = new FlowerPuzzle(assets, poynting, visuals);
            flower.setPoyntingFrame(GameConfig.POYNTING_CLOSE_WIDTH,
                    GameConfig.POYNTING_CLOSE_HEIGHT);
            interaction = new InteractionController(flow, flower, dialogue);
            escape = new EscapeSequence(flow, flower, poynting, interaction, dialogue);
            windowPuzzle = new WindowEscapePuzzle(flow, poynting, interaction, audio, dialogue, visuals);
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
        entryFadeTime = 0f;
        entryFramePending = true;
        updateCamera(0f);
        gameMenu.attach(new InputAdapter(), null);
        introMusic.play(true, 1.2f);
        lab.start(); // bật tiếng quạt và bắt đầu toàn cảnh phòng
    }

    @Override
    public void render(float delta) {
        if (disposed || transitioned) {
            return;
        }
        if (gameMenu.renderIfOpen(delta)) return;
        float dt = gameMenu.gameplayDelta(Math.min(delta, MAX_FRAME_SECONDS));
        boolean entering = entryFadeTime < ENTRY_FADE_SECONDS;
        if (entryFramePending) {
            entryFramePending = false; // Khung đầu luôn đen, kể cả khi nạp asset làm delta tăng lớn.
        } else if (entering) {
            entryFadeTime = Math.min(ENTRY_FADE_SECONDS, entryFadeTime + dt);
        }
        visuals.update(dt);
        // Chờ nhìn rõ căn phòng rồi mới chạy lời dẫn và nhận thao tác mở đầu.
        dialogue.update(entering ? 0f : dt);
        if (dt > 0f) {
            if (entering) audio.update(dt);
            else update(dt);
        }
        updateWarningAudio(dt);
        introMusic.update(dt);
        warningNoise.update(dt);
        if (flow.isState(GameFlowController.State.WINDOW_BROKEN)
                && flow.getStateTime() >= WindowEscapePuzzle.LIGHT_FILL_SECONDS - 1.5f) {
            introMusic.fadeOut(Math.max(0f, WindowEscapePuzzle.LIGHT_FILL_SECONDS - flow.getStateTime()));
        }
        draw();
        drawEntryFade();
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
        if (introMusic != null) introMusic.stop();
        if (warningNoise != null) warningNoise.stop();
        warningAudioActive = false;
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
        if (warningNoise != null) {
            warningNoise.dispose();
            warningNoise = null;
        }
        if (audio != null) {
            audio.dispose();
            audio = null;
        }
        if (lab != null) {
            lab.dispose();
            lab = null;
        }
        windowPuzzle = null;
        if (flower != null) {
            flower.dispose();
            flower = null;
        }
        if (dialogue != null) {
            dialogue.dispose();
            dialogue = null;
        }
        if (visuals != null) {
            visuals.dispose();
            visuals = null;
        }
        if (assets != null) { // cuối cùng: các lớp trên dùng texture/sound của nó
            assets.dispose();
            assets = null;
        }
    }

    public void queueAssets() {
        MenuView.queueAssets(game);
        if (!game.assets.isLoaded(Clip.ROOM.path)) game.assets.load(Clip.ROOM.path, Music.class);
        if (!game.assets.isLoaded(Clip.REWIND.path)) game.assets.load(Clip.REWIND.path, Music.class);
        if (!game.assets.isLoaded(Clip.PETAL.path)) game.assets.load(Clip.PETAL.path, Sound.class);
        if (!game.assets.isLoaded(ACCESS_DENIED_IMAGE)) {
            game.assets.load(ACCESS_DENIED_IMAGE, Texture.class);
        }
        assets = new AssetCatalog(game.assets);
        assets.load();
    }

    private void pauseAudio() {
        introMusic.pause();
        warningNoise.pause();
        audio.pause();
    }

    private void resumeAudio() {
        introMusic.resume();
        warningNoise.resume();
        audio.resume();
    }

    // ------------------------------------------------------------------ cập nhật

    private boolean isWarningActive() {
        return flow.isState(GameFlowController.State.SWAP_DENIED)
            && escape.getStep() == EscapeSequence.Step.ACCESS_DENIED;
    }

    /** Nhịp ngắt 120 ms theo từng cơn lỗi, giữ nguyên buffer nhạc để không khựng khi tua OGG. */
    private void updateWarningAudio(float delta) {
        if (delta <= 0f) return;
        boolean warning = isWarningActive();
        if (warning && !warningAudioActive) {
            warningAudioActive = true;
            warningNoise.play(true, 0.08f);
        } else if (!warning && warningAudioActive) {
            warningAudioActive = false;
            introMusic.setInterrupted(false);
            warningNoise.fadeOut(0.24f);
            introMusic.fadeToLevel(1f, EscapeSequence.RECOVERY_SECONDS);
        }
        if (warning) {
            float elapsed = escape.getStepTime();
            float strength = IntroVisuals.warningStrength(elapsed);
            float burst = IntroVisuals.warningBurst(elapsed);
            float phase = elapsed % WARNING_STUTTER_SECONDS;
            float gate = MathUtils.clamp(phase / 0.012f, 0f, 1f)
                * MathUtils.clamp((0.075f - phase) / 0.018f, 0f, 1f);
            float level = MathUtils.lerp(0.8f, 0.8f * gate, burst);
            introMusic.setInterrupted(burst > 0.5f && phase >= 0.075f);
            introMusic.setLevel(MathUtils.lerp(1f, level, strength));
            // Nhiễu bật rõ trong các khoảng nhạc bị ngắt, vẫn đi qua gain SFX chung.
            warningNoise.setLevel((0.12f + 0.43f * burst + 0.14f * burst * (1f - gate))
                * strength * WARNING_NOISE_GAIN);
        }
    }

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
        if (flower.consumePetalDetached()) audio.onPetalDetached();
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
        if (isWarningActive()) {
            float elapsed = escape.getStepTime();
            float strength = IntroVisuals.warningStrength(elapsed) * IntroVisuals.warningBurst(elapsed);
            float tick = (float)Math.floor(elapsed * 26f);
            camera.zoom *= 1f - 0.06f * strength;
            cameraX += (MathUtils.sin(elapsed * 53f) + 0.6f * MathUtils.sin(tick * 12.7f))
                * ACCESS_DENIED_SHAKE_AMPLITUDE_X * strength;
            cameraY += (MathUtils.sin(elapsed * 71f + 1f) + 0.4f * MathUtils.sin(tick * 8.1f))
                * ACCESS_DENIED_SHAKE_AMPLITUDE_Y * strength;
        }
        camera.position.set(cameraX, cameraY, 0f);
        camera.update();
    }

    // ------------------------------------------------------------------ vẽ

    private void draw() {
        if (Gdx.graphics.getBackBufferWidth() <= 0 || Gdx.graphics.getBackBufferHeight() <= 0) return;
        boolean warning = isWarningActive();
        boolean recovering = escape.getStep() == EscapeSequence.Step.RECOVERY;
        if (warning || recovering) visuals.beginWarningFrame();
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f); // màn hình đen mở đầu: màu nền canvas duy nhất
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();

        // ảnh: nền toàn cảnh (gồm trạng thái kính), hoa, nhân vật, lớp phủ
        lab.renderBackground(batch, viewport);
        lab.renderRoomParticles(batch);
        visuals.drawFlowerAura(batch, flower);
        flower.render(batch);
        if (flower.isFinished()) {
            visuals.drawPoyntingAura(batch, poynting);
            poynting.render(batch, POYNTING_IDLE_GLOW_ALPHA
                + flower.getRevealLightStrength() * POYNTING_REVEAL_GLOW_ALPHA);
        }

        // chữ trắng, vẽ sau
        if (entryFadeTime >= ENTRY_FADE_SECONDS) lab.renderNarration(batch, viewport);
        interaction.render(batch, viewport);
        // Khi hồi phục, ẩn hẳn khung cảnh báo và chờ lớp đỏ tan hết mới hiện thoại tiếp.
        if (!warning && !recovering) escape.render(batch, viewport);
        visuals.drawLightFlood(batch, viewport, poynting.getX(), poynting.getY(),
            flower.getRevealSpread(), flower.getRevealLightStrength());
        windowPuzzle.renderOverlay(batch, viewport);

        batch.end();
        if (warning || recovering) {
            float elapsed = escape.getStepTime();
            float recovery = MathUtils.clamp(elapsed / EscapeSequence.RECOVERY_SECONDS, 0f, 1f);
            float strength = warning ? IntroVisuals.warningStrength(elapsed) : 1f - recovery;
            visuals.endWarningFrame(batch, elapsed, strength, warning ? IntroVisuals.warningBurst(elapsed) : 0f);
            if (warning) {
                viewport.apply();
                batch.begin();
                escape.render(batch, viewport);
                batch.end();
            }
        }
    }

    /** Fade phủ toàn cảnh, dùng cùng đồng hồ gameplay nên tạm dừng cũng giữ nguyên độ sáng. */
    private void drawEntryFade() {
        if (entryFadeTime >= ENTRY_FADE_SECONDS) return;
        float progress = MathUtils.clamp(entryFadeTime / ENTRY_FADE_SECONDS, 0f, 1f);
        float alpha = 1f - progress * progress * (3f - 2f * progress);
        viewport.apply();
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        visuals.drawBlackCover(batch, viewport, alpha);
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
