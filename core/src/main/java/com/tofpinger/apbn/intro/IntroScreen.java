package com.tofpinger.apbn.intro;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.dancingline.DancingLineScreen;

/**
 * Màn hình mở đầu tương tác của "A Pointer But Nothing". Chạy toàn bộ flow
 * ROOM_OVERVIEW -> ... -> END bằng các lớp trong package intro; khi flow đạt END thì chuyển đúng một lần
 * sang DancingLineScreen bằng game.safeSetScreen(...).
 *
 * IntroScreen sở hữu và dispose: AssetCatalog của intro (AssetManager riêng cho ảnh/âm thanh/font của
 * phần mở đầu), SpriteBatch, AudioController, LabScene và FlowerPuzzle. Không đụng tới tài
 * nguyên của APointerButNothing hay DancingLineScreen. dispose() idempotent nên an toàn dù
 * safeSetScreen có hay không gọi dispose() màn hình cũ.
 *
 * Thứ tự cập nhật: audio, flow, camera, lab, interaction, flower, escape, poynting, window.
 * Thứ tự vẽ: ảnh (nền toàn cảnh gồm kính, hoa, Poynting) trước, chữ trắng sau.
 */
public class IntroScreen extends ScreenAdapter {

    public static final float FLOWER_ZOOM_FACTOR = GameConfig.FLOWER_CLOSEUP_CAMERA_ZOOM;
    public static final float ZOOM_IN_SECONDS = GameConfig.FLOWER_CLOSEUP_DURATION_SECONDS;
    public static final float ZOOM_OUT_SECONDS = GameConfig.ROOM_RETURN_DURATION_SECONDS;
    public static final float MAX_FRAME_SECONDS = 0.1f;
    private static final float POYNTING_REVEAL_GLOW_ALPHA = 0.8f;
    private static final float ACCESS_DENIED_SHAKE_AMPLITUDE_X = 6f;
    private static final float ACCESS_DENIED_SHAKE_AMPLITUDE_Y = 4f;
    private static final float ACCESS_DENIED_SHAKE_FADE_SECONDS = 0.5f;
    /** Giữ màn trắng cuối cảnh trước khi sang màn chơi (0 = chuyển ngay khung hình END đầu tiên). */
    public static final float END_HOLD_SECONDS = 0.5f;

    public final APointerButNothing game;
    private final FitViewport viewport;
    private final OrthographicCamera camera;
    private AssetCatalog assets;
    private SpriteBatch batch;
    private AudioController audio;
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
            assets = new AssetCatalog();
            assets.load(); // thiếu asset: ném IllegalStateException liệt kê từng đường dẫn
            batch = new SpriteBatch();
            dialogue = new DialogueRenderer(assets);
            audio = new AudioController(assets);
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

    @Override
    public void show() {
        if (started || disposed) {
            return;
        }
        started = true;
        lab.start(); // bật tiếng quạt và bắt đầu toàn cảnh phòng
    }

    @Override
    public void resize(int width, int height) {
        // Cửa sổ bị thu nhỏ trên desktop (LWJGL3) có width/height = 0: bỏ qua, chờ kích thước hợp lệ.
        if (width <= 0 || height <= 0) {
            return;
        }
        viewport.update(width, height, false);
    }

    @Override
    public void render(float delta) {
        if (disposed || transitioned) {
            return;
        }
        float dt = Math.min(delta, MAX_FRAME_SECONDS);
        update(dt);
        draw();
        if (flow.getState() == GameFlowController.State.END) {
            endTime += dt;
            if (endTime >= END_HOLD_SECONDS) {
                transitioned = true; // chỉ chuyển một lần
                game.startDancingLine();
            }
        }
    }

    @Override
    public void hide() {
        if (disposed) {
            return;
        }
        audio.stopAll();
        if (transitioned) {
            dispose(); // đã rời intro: giải phóng tài nguyên của intro
        }
    }

    @Override
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        if (audio != null) {
            audio.dispose();
            audio = null;
        }
        if (lab != null) {
            lab.dispose();
            lab = null;
        }
        if (flower != null) {
            flower.dispose();
            flower = null;
        }
        if (dialogue != null) {
            dialogue.dispose();
            dialogue = null;
        }
        if (batch != null) {
            batch.dispose();
            batch = null;
        }
        if (assets != null) { // cuối cùng: các lớp trên dùng texture/sound của nó
            assets.dispose();
            assets = null;
        }
    }

    // ------------------------------------------------------------------ cập nhật

    private void update(float delta) {
        // Chỉ chuyển một câu đang hiện ở đầu khung hình; giữ chuột không chuyển liên tiếp.
        boolean dialogueClickConsumed = delta > 0f && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)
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
