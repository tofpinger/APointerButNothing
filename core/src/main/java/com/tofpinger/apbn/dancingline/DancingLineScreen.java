package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.assets.loaders.ParticleEffectLoader;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.ParticleEffect;
import com.badlogic.gdx.graphics.g2d.ParticleEffectPool;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.*;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.audio.GameAudio.Clip;
import com.tofpinger.apbn.audio.RhythmMusic;
import com.tofpinger.apbn.progress.Chapter;
import com.tofpinger.apbn.ui.GameMenu;
import com.tofpinger.apbn.ui.MenuView;
import com.tofpinger.apbn.ui.ControlHints;
import space.earlygrey.shapedrawer.ShapeDrawer;

import static com.tofpinger.apbn.dancingline.DLTrigger.startParticle;

public class DancingLineScreen extends ScreenAdapter {
    public final APointerButNothing game;

    // ShapeDrawer decl
    ShapeDrawer drawer;
    Texture whitePixelTexture;

    // Shadow frame buffer decl
    FrameBuffer shadowFbo;
    FrameBuffer shadowMaskFbo;
    final Matrix4 screenMatrix = new Matrix4();

    // Camera & Viewport decl
    OrthographicCamera camera;
    Viewport viewport;
    Stage stage;

    final Vector2 camTarget = new Vector2();
//    float camFollowSpeedX = 0.9f;
//    float camFollowSpeedY = 4.5f;
//    float camLookAheadY = 0f;           // px
    float camFollowSpeed = 2.2f;

    float currentCamZoom = 1.0f;
    float targetCamZoom = 1.0f;
    float camZoomSpeed = 2.0f;

    float currentCamAngle = 0f;     // if > 0 counterclockwise
    float targetCamAngle = 0f;
    float camRotateSpeed = 2.0f;

    // GameState decl
    public enum GameState {
        READY,
        PLAYING,
        VICTORY,
        GAME_OVER
    }
    GameState state = GameState.READY;
    private final GameMenu gameMenu;
    private float failureDelay;
    private final ControlHints controlsPanel;
    private float controlsFade = 1f;
    private static final float CONTROLS_FADE_DURATION = 0.7f;

    // Skin decl
    DLSkin.Type currentSkin = DLSkin.Type.POYNTING;
    final Array<DLSkin.PulseRing> pulseRings = new Array<>();
    Texture poyntingGlowTex;

    // Line decl
    Vector2 headPos = new Vector2();
//    private float lineWidth = 16f;
float lineWidth = 16f;
    float halfWidth;
    Color lineColor;
    float speed = 200f;
//    float speed = 100f;     // for quick test
    float angle = 45f;
    boolean turnLeft = true;
    boolean isPlaying = false;
    Array<Array<Vector2>> lineSegments = new Array<>();
    Array<Vector2> currentSegment;
    boolean isJumping = false;
    boolean isDrowning = false;
    boolean isFalling = false;
    float dieTimer = 0f;

    // Road decl
    Color roadColor = Color.WHITE;
    private float roadWidth = 45f;
    private float margin = 1.2f;

    // Background decl
    Color bgColor = Color.WHITE;

    // loadWaypoints decl
    private Array<Vector2> loadWaypoints;

    // Triggers decl
    Vector2 prevHeadPos = new Vector2();
    private Vector2 intersectPoint = new Vector2();
    Array<DLTrigger> triggers;
    boolean debugTriggers = false;

    // Finish point decl
    Vector2 finishPoint = new Vector2();

    // Ambient color overlay decl
    public static final Color DAY_COLOR = new Color(1f, 1f, 1f, 0f);
    public static final Color SUNSET_COLOR = new Color(0.95f, 0.45f, 0.2f, 0.35f);
    public static final Color NIGHT_COLOR = new Color(0.06f, 0.09f, 0.22f, 0.65f);
    public static final Color CYBER_COLOR = new Color(0.4f, 0.05f, 0.6f, 0.50f);

    final Color currentColor = new Color(DAY_COLOR);
    final Color targetColor = new Color(DAY_COLOR);
    float colorTransitionSpeed = 1.2f;

    // Ocean background decl
    Animation<TextureRegion> oceanAnimation;
    float oceanStateTime = 0f;
    private float oceanScale = 2.0f;
    boolean isOceanActive = false;

    // Caustics decl
    Animation<TextureRegion> causticsAnimation;
    boolean isCausticsActive = false;

    // Smooth bg & road color decl
    final Color targetBgColor = new Color(Color.WHITE);
    float bgColorSpeed = 1.5f;
    boolean isBgColorTransitioning = false;
    final Color targetRoadColor = new Color(Color.WHITE);
    float roadColorSpeed = 1.5f;

    // Scene transition curtain decl
    final Color transitionColor = new Color(1f, 1f, 1f, 0f);
    final Color transStartColor = new Color(Color.WHITE);
    final Color transEndColor = new Color(Color.WHITE);
    boolean isTransitioning = false;
    float transitionTimer = 0f;
    float transFadeIn = 0.6f;
    float transHold = 0.15f;
    float transFadeOut = 0.8f;

    // Entry & Exit white fog decl
    private float entryWhiteAlpha = 1.0f;   // Mở đầu: trắng đục 100%
    private float entryFadeSpeed = 0.8f;    // Tan hết sau ~1.25 giây
    private boolean entryFramePending;
    private float exitWhiteAlpha = 0.0f;    // Kết thúc: bắt đầu từ trong suốt

    // Particle effect decl
    final ObjectMap<String, DLParticle> particles;
    // (landing dust decl)
    Pool<DLParticle> landingDustPool;
    final Array<DLParticle> activeOneShotParticles = new Array<>();

    // Fog decl
    Texture fogRevealTex;
    float currentBottomFogAlpha = 0f;
    float targetBottomFogAlpha = 0f;
    float currentTopFogAlpha = 0f;
    float targetTopFogAlpha = 0f;
    float currentFogRadius = 240f;
    float targetFogRadius = 240f;
    float fogTransitionSpeed = 1.5f;

    // Bgm & death sfx decl
    Music bgm;
    private RhythmMusic rhythmMusic;
    private String musicPath = "audio/sunnyrain.wav";
    Sound deathSound;
    private String deathSoundPath = "audio/die_sound.wav";
    Sound waterSplashSound;
    private String waterSplashSoundPath = "audio/water_splash_sound.wav";
    Sound skyFallSound;
    private String skyFallSoundPath = "audio/sky_fall_sound.wav";

    // Recorder decl
    private boolean isRecorderOn = false;
    private DLLevelData recorderData;

    // Recorded loader decl
//    private DLLevelData loaderData;
    private final DLLevelLoader.LevelResult loaderData;

    // Debug rendered
    boolean debugRendered = false;

    // Debug with startPos
    private final boolean enableStartPos = false;
    private float startMusicTime = 0f;

    // Constructor
    public DancingLineScreen(final APointerButNothing game) {
        this.game = game;

        // Load data (loadWaypoints, triggers)
        if (isRecorderOn) {
            loaderData = null;
            this.loadWaypoints = new Array<>();
            this.triggers = new Array<>();

            Vector2 startPos = new Vector2(0f, 0f);
            this.loadWaypoints.add(startPos);
            this.headPos = new Vector2(startPos);
        } else {
            loaderData = DLLevelLoader.loadTiledJson("levels/sunnyrain_tiled.json");
            this.loadWaypoints = loaderData.waypoints;
            this.triggers = loaderData.triggers;

            if (loadWaypoints.size > 0) {
                headPos = new Vector2(loadWaypoints.first());
            }
        }

        // Load all external assets
        queueAssets();

        // ShapeDrawer init
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        whitePixelTexture = new Texture(pixmap);
        pixmap.dispose();
        TextureRegion whiteRegion = new TextureRegion(whitePixelTexture);
        drawer = new ShapeDrawer(game.batch, whiteRegion);

        // Shadow frame buffer init
        int bbW = Math.max(1, Gdx.graphics.getBackBufferWidth());
        int bbH = Math.max(1, Gdx.graphics.getBackBufferHeight());
        shadowFbo = new FrameBuffer(Pixmap.Format.RGBA8888, bbW, bbH, false);
        shadowMaskFbo = new FrameBuffer(Pixmap.Format.RGBA8888, bbW, bbH, false);

        // Load recorded level data (OLD)
//        if (!isRecorderOn) {
//            Json json = new Json();
//            loaderData = json.fromJson(DLLevelData.class, Gdx.files.internal("levels/level1.json"));
//        }

        // Camera & Viewport init
        camera = new OrthographicCamera();
        viewport = new FitViewport(APointerButNothing.V_WIDTH, APointerButNothing.V_HEIGHT, camera);
        stage = new Stage(new FitViewport(APointerButNothing.V_WIDTH, APointerButNothing.V_HEIGHT), game.batch);
        controlsPanel = new ControlHints(game.font, whitePixelTexture)
            .addHint("SPACE / UP / CLICK", "Bắt đầu")
            .addHint("TAB", "Đổi skin")
            .addHint("P", "Tạm dừng")
            .addHint("R", "Chơi lại");
        Table controlsAnchor = new Table();
        controlsAnchor.setFillParent(true);
        controlsAnchor.top().padTop(24f);
        controlsAnchor.add(controlsPanel);
        stage.addActor(controlsAnchor);

//        Gdx.app.log("DEBUG_LOAD", "===> Tổng số triggers nạp được: " + triggers.size);
//        for (int i = 0; i < triggers.size; i++) {
//            DLTrigger t = triggers.get(i);
//            Polygon p = t.bounds;
//            Gdx.app.log("DEBUG_LOAD", String.format(
//                "Trigger [%d] | Type: %s | Pos: (%.1f, %.1f) | Size: %.1fx%.1f | Rot: %.1f",
//                i, t.type, p.getX(), p.getY(), t.width, t.height, p.getRotation()
//            ));
//        }

        if (loadWaypoints.size > 0) {
            headPos = new Vector2(loadWaypoints.first());
        }

        if (enableStartPos && triggers != null) {
            for (DLTrigger trig : triggers) {
                if (trig.type == DLTrigger.Type.START_POS) {
                    if (trig.bounds != null) {     // if start pos is a rectangle
                        Rectangle rect = trig.bounds.getBoundingRectangle();
                        headPos.set(rect.x + rect.width / 2f, rect.y + rect.height / 2f);
                    } else {                    // if start pos is a point
                        headPos.set(trig.x, trig.y);
                    }

                    // line will take Rotation in Tiled
                    if (trig.rotation != 0f) {
                        angle = trig.rotation;
                    }

                    turnLeft = MathUtils.isEqual(angle % 360f, 45f, 1f);

                    if (trig.startMusicTime > 0f) {
                        startMusicTime = trig.startMusicTime;
                    }

                    trig.triggered = true;
                    break; // take only the first start pos found
                }
            }
        }

        currentSegment = new Array<>();
        currentSegment.add(new Vector2(headPos));
        lineSegments.add(currentSegment);

        // Line init
//        lineWidth = 5f;     // for quick test
        halfWidth = lineWidth/2f;
        lineColor = new Color(0/255f, 85/255f, 255/255f, 1f);

        // Road init
        roadColor = new Color(205/255f, 223/255f, 196/255f, 0f);

        // Background init
        bgColor = new Color(13/255f, 31/255f, 61/255f, 1f);
//        bgColor = new Color(163/255f, 30/255f, 135/255f, 1f);

        // Ambient overlay init
        DLTrigger.setEnvironmentColorInstant(this, NIGHT_COLOR);

        // Ocean animation init
        Array<TextureRegion> oceanFrames = new Array<>(21);
        for (int i = 1; i <= 21; i++) {
            String oceanFramePath = String.format("textures/dancingline/ocean/ocean%02d.png", i);
            Texture frameTex = game.assets.get(oceanFramePath, Texture.class);
            oceanFrames.add(new TextureRegion(frameTex));
        }
        oceanAnimation = new Animation<>(0.08f, oceanFrames, Animation.PlayMode.LOOP);

        // Caustics init
        Array<TextureRegion> caustFrames = new Array<>(16);
        for (int i = 1; i <= 16; i++) {
            String path = String.format("textures/dancingline/caustics/caust_%03d.png", i);
            Texture tex = game.assets.get(path, Texture.class);
            tex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
            tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            caustFrames.add(new TextureRegion(tex));
        }
        causticsAnimation = new Animation<>(0.07f, caustFrames, Animation.PlayMode.LOOP); // .07f s/frame = 14.3 fps

        // Particle effect init
        particles = new ObjectMap<>();
        // (landing dust init)
        final ParticleEffect dustTemplate = game.assets.get("particles/dancingline/landing_dust.p", ParticleEffect.class);
        landingDustPool = new Pool<DLParticle>(4, 32) {
            @Override
            protected DLParticle newObject() {
                return new DLParticle(dustTemplate);
            }
        };
        // (fireflies init)
        particles.put("fireflies", new DLParticle(game.assets.get("particles/dancingline/fireflies.p", ParticleEffect.class)));
        // (other particles init)
        if (triggers != null) {
            for (DLTrigger trig : triggers) {
                if (trig.type == DLTrigger.Type.START_PARTICLE && trig.particleName != null && !trig.particleName.isEmpty()) {
                    String name = trig.particleName;
                    if (!particles.containsKey(name)) {
                        ParticleEffect template = game.assets.get("particles/dancingline/" + name + ".p", ParticleEffect.class);
                        particles.put(name, new DLParticle(template));
                    }
                }
            }
        }

        // (start fireflies from first)
        startParticle(this, "fireflies");

        // Fog init
        fogRevealTex = DLFog.createFogRevealTexture(this, 512);

        // Skin init
        poyntingGlowTex = DLSkin.createGlowTexture(128);

        // Bgm & death sfx init
        bgm = game.assets.get(musicPath, Music.class);
        bgm.setLooping(false);
        bgm.setVolume(game.audio.volume(Clip.DANCING_LINE));
        rhythmMusic = new RhythmMusic(bgm, game.audio, game.settings, Clip.DANCING_LINE);
        deathSound = game.assets.get(deathSoundPath, Sound.class);
        waterSplashSound = game.assets.get(waterSplashSoundPath, Sound.class);
        skyFallSound = game.assets.get(skyFallSoundPath, Sound.class);

        // camera set
        camera.position.set(headPos.x, headPos.y, 0);
        camera.update();

        // Recorder init
        if (isRecorderOn) {
            recorderData = new DLLevelData();
            recorderData.waypoints.add(new Vector2(headPos));
        }

        // Listener: click
        stage.addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                if (button != Input.Buttons.LEFT) return false;
                handleAction();
                return true;
            }

            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.UP || keycode == Input.Keys.SPACE) {
                    handleAction();
                    return true;
                }

//                if (keycode == Input.Keys.NUM_1) {
//                    DLTrigger.setTargetEnvironmentColor(DancingLineScreen.this, DAY_COLOR, 1.0f);
//                    return true;
//                }
//                if (keycode == Input.Keys.NUM_2) {
//                    DLTrigger.setTargetEnvironmentColor(DancingLineScreen.this, SUNSET_COLOR, 1.0f);
//                    return true;
//                }
//                if (keycode == Input.Keys.NUM_3) {
//                    DLTrigger.setTargetEnvironmentColor(DancingLineScreen.this, NIGHT_COLOR, 1.0f);
//                    return true;
//                }

                if (keycode == Input.Keys.TAB) {
                    currentSkin = (currentSkin == DLSkin.Type.NORMAL) ? DLSkin.Type.POYNTING : DLSkin.Type.NORMAL;
                    pulseRings.clear();
                    return true;
                }

                return false;
            }
        });
        gameMenu = new GameMenu(game, Chapter.DANCING_LINE, this::restartLevel,
                () -> rhythmMusic.pause(), () -> rhythmMusic.resume());
    }

    @Override
    public void show() {
        entryWhiteAlpha = 1f;
        entryFramePending = true;
        gameMenu.attach(stage, null);
    }

    @Override
    public void render(float delta) {
        if (gameMenu.renderIfOpen(delta)) return;
        delta = gameMenu.gameplayDelta(delta);
        rhythmMusic.setLevel(1f - exitWhiteAlpha);
        if (state == GameState.PLAYING || state == GameState.VICTORY) rhythmMusic.update(delta);

        // Luôn vẽ một khung trắng trước; thời gian tải cảnh không được làm mất cả đoạn tan sương.
        if (entryFramePending) {
            entryFramePending = false;
        } else if (entryWhiteAlpha > 0f) {
            float fadeDelta = MathUtils.clamp(delta, 0f, 0.1f);
            entryWhiteAlpha = Math.max(0f, entryWhiteAlpha - entryFadeSpeed * fadeDelta);
        }

        DLTrigger.updateAmbientColor(this, delta);
        DLTrigger.updateSceneTransition(this, delta);

        DLFog.updateFog(this, delta);

        if (state == GameState.PLAYING) DLTrigger.updateMovingTriggers(this, delta);

        DLSkin.updateSkin(this, delta);

        oceanStateTime += delta;

        // headPos changes as trig angle changes
        if (state == GameState.PLAYING || state == GameState.VICTORY) {

            if (state == GameState.PLAYING) {
                prevHeadPos.set(headPos);
            }

            headPos.x += speed * MathUtils.cosDeg(angle) * delta;
            headPos.y += speed * MathUtils.sinDeg(angle) * delta;

            if (state == GameState.PLAYING) {
                if (isDrowning || isFalling) {
                    dieTimer -= delta;
                    if (dieTimer <= 0f) {
                        state = GameState.GAME_OVER;
                        speed = 0f;
                        if (bgm != null) bgm.stop();
                        if (isDrowning && waterSplashSound != null) waterSplashSound.play(game.audio.volume(Clip.WATER_SPLASH));
                        else if (isFalling && skyFallSound != null) skyFallSound.play(game.audio.volume(Clip.SKY_FALL));
                    }
                } else DLCollision.checkCollisions(this);
            }
            if (state == GameState.VICTORY) {
                float distAfterFinish = headPos.dst(finishPoint);
                exitWhiteAlpha = MathUtils.clamp((distAfterFinish - 400f) / 600f, 0f, 1f);
                if (distAfterFinish >= 1000f) speed = 0f;
                // Score?
            }
        }

        // Update camera
        DLCamera.updateCamera(this, delta);

        // Clear screen
        // Xóa cả viền ngoài bằng màu đen rồi vẽ nền trong khung 16:9.
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        // Sync camera matrix with ShapeRenderer
        viewport.apply(false);
        game.batch.setProjectionMatrix(camera.combined);

        // Update particle FIRST
        for (DLParticle p : particles.values()) {
            p.update(delta, camera.position.x, camera.position.y);
        }
        for (int idx = activeOneShotParticles.size - 1; idx >= 0; idx--) {
            DLParticle p = activeOneShotParticles.get(idx);
            p.update(delta, camera.position.x, camera.position.y);
            if (p.isFinished()) {
                landingDustPool.free(p);
                activeOneShotParticles.removeIndex(idx);
            }
        }

        // START DRAWING
        game.batch.begin();
        drawer.setColor(bgColor);
        float backgroundSize = (camera.viewportWidth + camera.viewportHeight) * camera.zoom;
        drawer.filledRectangle(camera.position.x - backgroundSize / 2f,
            camera.position.y - backgroundSize / 2f, backgroundSize, backgroundSize);

        // Draw ocean
        drawTiledOcean(delta);

        // Draw particle effect BELOW
        for (DLParticle p : particles.values()) {
            if (p.isBehind) p.draw(game.batch);
        }

        // Draw BOTTOM fog
        DLFog.drawBottomFog(this);

        // Draw road (path)
//        for (int i = 0; i < loadWaypoints.size - 1; ++i) {
//            Vector2 p1 = loadWaypoints.get(i);
//            Vector2 p2 = loadWaypoints.get(i + 1);
//            drawer.line(p1, p2, roadColor, roadWidth);
//        }
//        for (int i = 0; i < loadWaypoints.size; ++i) {
//            Vector2 p = loadWaypoints.get(i);
//            drawer.setColor(roadColor);
//            drawer.filledRectangle(p.x - roadWidth/2f, p.y - roadWidth/2f, roadWidth, roadWidth,
//                            45f * MathUtils.degreesToRadians);
//        }

        drawScenery();

        // Draw oneshot particles (landing dust) BELOW skin
        for (int idx = 0; idx < activeOneShotParticles.size; idx++) {
            activeOneShotParticles.get(idx).draw(game.batch);
        }

        // Draw skin
        DLSkin.draw(this);

        // Draw particle effects ABOVE (yes AFFECTED by ambient overlay)
        for (DLParticle p : particles.values()) {
            if (!p.isBehind) p.draw(game.batch);
        }

        // Draw TOP fog
        DLFog.drawTopRevealFog(this);

        // Draw ambient overlay
        DLTrigger.drawAmbientOverlay(this);

        // Draw scene transition
        DLTrigger.drawSceneTransition(this);

        // Draw entry/exit white fog
        float whiteFogAlpha = Math.max(entryWhiteAlpha, exitWhiteAlpha);
        if (whiteFogAlpha > 0f) {
            drawer.setColor(1f, 1f, 1f, whiteFogAlpha);
            float coverSize = (camera.viewportWidth + camera.viewportHeight) * camera.zoom * 2f;
            drawer.filledRectangle(
                camera.position.x - coverSize / 2f,
                camera.position.y - coverSize / 2f,
                coverSize,
                coverSize
            );
        }

        game.batch.end();

        // Draw other UI/Actor components
        if (state != GameState.READY) controlsFade = Math.max(0f, controlsFade - delta / CONTROLS_FADE_DURATION);
        controlsPanel.getColor().a = 0.82f * controlsFade;
        controlsPanel.setVisible(controlsFade > 0f && (state == GameState.READY || state == GameState.PLAYING));
        stage.getViewport().apply();
        stage.act(delta);
        stage.draw();

        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) && isRecorderOn) {
            saveLevelToJson();
        }

//        debugRendered = true;
        if (state == GameState.GAME_OVER) {
            failureDelay += delta;
            if (failureDelay >= 0.6f) gameMenu.requestFailure("");
        }
        gameMenu.afterRender();
        // Chờ line chạy hết đoạn thắng rồi mới bàn giao sang phần kế tiếp.
        if (state == GameState.VICTORY && headPos.dst(finishPoint) >= 1000f) {
            game.completeChapter(Chapter.DANCING_LINE);
        }
    }

    // Cùng một thứ tự vẽ nước/bóng cho gameplay và ký ức ở chương V.
    void drawScenery() {
        // Draw triggers
        int i = 0;
        while (i < triggers.size) {
            DLTrigger curr = triggers.get(i);

            // (underwater fish and turtle, and the water surface)
            if (curr.isWaterSurface || (curr.shadowUnderWater && curr.type != DLTrigger.Type.FINISH)) {
                int waterSurfaceIdx = -1;
                for (int k = i; k < triggers.size; k++) {
                    if (triggers.get(k).isWaterSurface) {
                        waterSurfaceIdx = k;
                        break;
                    }
                }

                if (waterSurfaceIdx != -1) {
                    int waterGroupEnd = waterSurfaceIdx + 1;
                    while (waterGroupEnd < triggers.size && !triggers.get(waterGroupEnd).isWaterSurface) {
                        waterGroupEnd++;
                    }

                    DLTrigger.drawWaterScenePass(this, i, waterSurfaceIdx, waterGroupEnd, 0.04f, 0.12f, 0.16f, 0.28f);
                    // skip to lily pads and frogs
                    i = waterSurfaceIdx + 1;
                    continue;
                }
            }

            // (terrestrial obj and frogs)
            if (curr.castShadow && !curr.shadowUnderWater && curr.type != DLTrigger.Type.FINISH) {
                int groupEnd = i;
                while (groupEnd < triggers.size) {
                    DLTrigger next = triggers.get(groupEnd);
                    boolean isDrawn = next.texturePath != null
                        || next.type == DLTrigger.Type.OBSTACLE
                        || next.type == DLTrigger.Type.DECORATION;
                    if (isDrawn && (!next.castShadow || next.shadowUnderWater || next.type == DLTrigger.Type.FINISH)) {
                        break;
                    }
                    groupEnd++;
                }

                DLTrigger.drawShadowMaskPass(this, i, groupEnd, 0.04f, 0.12f, 0.16f, 0.28f);
                for (int j = i; j < groupEnd; j++) {
                    DLTrigger.drawSingleTrigger(this, triggers.get(j));
                }

                i = groupEnd;
            } else {
                DLTrigger.drawSingleTrigger(this, curr);
                i++;
            }
        }

    }

    @Override
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        viewport.update(width, height, false);
        stage.getViewport().update(width, height, true);
        gameMenu.resize(width, height);
        if (shadowFbo != null) shadowFbo.dispose();
        if (shadowMaskFbo != null) shadowMaskFbo.dispose();
        shadowFbo = new FrameBuffer(Pixmap.Format.RGBA8888,
            Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight(), false);
        shadowMaskFbo = new FrameBuffer(Pixmap.Format.RGBA8888,
            Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight(), false);
    }

    @Override
    public void pause() {
        gameMenu.requestPause();
    }

    @Override
    public void hide() {
        gameMenu.hide();
        rhythmMusic.stop();
    }

    @Override
    public void dispose() {
        if (rhythmMusic != null) rhythmMusic.dispose();
        gameMenu.dispose();
        for (DLParticle p : particles.values()) {
            p.dispose();
        }
        activeOneShotParticles.clear();
        if (landingDustPool != null) {
            while (landingDustPool.getFree() > 0) {
                landingDustPool.obtain().dispose();
            }
            landingDustPool.clear();
        }

        if (fogRevealTex != null) fogRevealTex.dispose();

        if (whitePixelTexture != null) whitePixelTexture.dispose();

        if (poyntingGlowTex != null) poyntingGlowTex.dispose();

        if (shadowFbo != null) shadowFbo.dispose();
        if (shadowMaskFbo != null) shadowMaskFbo.dispose();

        stage.dispose();
    }

    /* ================== METHODS =========================== */

    public void queueAssets() {
        MenuView.queueAssets(game);
        // Load DancingLineScreen assets
        game.assets.load(musicPath, Music.class);
        game.assets.load(deathSoundPath, Sound.class);
        game.assets.load(waterSplashSoundPath, Sound.class);
        game.assets.load(skyFallSoundPath, Sound.class);

        // Load skin textures
        for (DLSkin.Type skinType : DLSkin.Type.values()) {
            if (skinType.hasCustomHead() && !game.assets.isLoaded(skinType.headTexturePath)) {
                game.assets.load(skinType.headTexturePath, Texture.class);
            }
        }

        // Load all textures
        if (triggers != null) {
            for (DLTrigger trig : triggers) {
                if (trig.texturePath != null && !game.assets.isLoaded(trig.texturePath)) {
                    game.assets.load(trig.texturePath, Texture.class);
                }
            }
        }

        // Load ocean
        for (int i = 1; i <= 21; i++) {
            String oceanFramePath = String.format("textures/dancingline/ocean/ocean%02d.png", i);
            game.assets.load(oceanFramePath, Texture.class);
        }

        // Load caustics
        for (int i = 1; i <= 16; i++) {
            String causticsFramePath = String.format("textures/dancingline/caustics/caust_%03d.png", i);
            game.assets.load(causticsFramePath, Texture.class);
        }

        // Load particle effects
        ParticleEffectLoader.ParticleEffectParameter param = new ParticleEffectLoader.ParticleEffectParameter();
        param.imagesDir = Gdx.files.internal("particles/dancingline/");

        game.assets.load("particles/dancingline/fireflies.p", ParticleEffect.class, param);

        if (triggers != null) {
            for (DLTrigger trig : triggers) {
                if (trig.type == DLTrigger.Type.START_PARTICLE && trig.particleName != null && !trig.particleName.isEmpty()) {
                    String path = "particles/dancingline/" + trig.particleName + ".p";
                    if (!game.assets.isLoaded(path)) {
                        game.assets.load(path, ParticleEffect.class, param);
                    }
                }
            }
        }

        // (landing dust load)
        game.assets.load("particles/dancingline/landing_dust.p", ParticleEffect.class, param);

        game.assets.finishLoading();
    }

    private void drawTiledOcean(float delta) {
        if (!isOceanActive || oceanAnimation == null) return;

        TextureRegion currentFrame = oceanAnimation.getKeyFrame(oceanStateTime, true);

        float tileW = currentFrame.getRegionWidth() * oceanScale;
        float tileH = currentFrame.getRegionHeight() * oceanScale;

        float driftX = (oceanStateTime * 25f) % tileW;
        float driftY = (oceanStateTime * 15f) % tileH;

        float viewW = camera.viewportWidth * camera.zoom;
        float viewH = camera.viewportHeight * camera.zoom;
        float camLeft = camera.position.x - viewW / 2f;
        float camBottom = camera.position.y - viewH / 2f;
        float camRight = camLeft + viewW;
        float camTop = camBottom + viewH;

        float startX = MathUtils.floor((camLeft + driftX) / tileW) * tileW - driftX;
        float startY = MathUtils.floor((camBottom + driftY) / tileH) * tileH - driftY;

        for (float x = startX; x < camRight + tileW; x += tileW) {
            for (float y = startY; y < camTop + tileH; y += tileH) {
                game.batch.draw(currentFrame, x, y, tileW, tileH);
            }
        }
    }

    public void spawnLandingDust(float x, float y) {
        if (landingDustPool == null) return;
        DLParticle dust = landingDustPool.obtain();
        dust.playAt(x, y);
        activeOneShotParticles.add(dust);
    }

    public void addWaypoint(Vector2 pos) {
        if (currentSegment != null && !isJumping && !isDrowning) {
            currentSegment.add(new Vector2(pos));
        }
    }

    public void handleAction() {
        // Change from Tap to start -> real play
        if (state == GameState.READY) {
            state = GameState.PLAYING;
            rhythmMusic.play(startMusicTime);
            return;
        }
        // VICTORY or GAMEOVER
        if (state != GameState.PLAYING || isJumping || isDrowning) return;

        // Add waypoint to Array
        addWaypoint(headPos);

        // Skin action changes according to skin
        DLSkin.onPivotEvent(this);

        // Add waypoint to Recorder
        if (isRecorderOn) recorderData.waypoints.add(new Vector2(headPos));

        // Turn left/right 90 deg
        angle += turnLeft ? 90f : -90f;
        turnLeft = !turnLeft;
    }

    public void saveLevelToJson() {
        recorderData.waypoints.add(new Vector2(headPos));

        Json json = new Json();
        json.setOutputType(JsonWriter.OutputType.json);
        String jsonText = json.prettyPrint(recorderData);

        FileHandle file = Gdx.files.local("levels/sunnyrain.json");
        file.writeString(jsonText, false); // false = override

        Gdx.app.log("RECORDER", "Recorder saved successfully " + recorderData.waypoints.size + " points to: " + file.file().getAbsolutePath());
    }

    private void restartLevel() {
        if (bgm != null) bgm.stop();

        DancingLineScreen next = new DancingLineScreen(game);
        game.safeSetScreen(next);
    }
}
