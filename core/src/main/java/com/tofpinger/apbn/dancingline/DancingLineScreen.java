package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.assets.loaders.ParticleEffectLoader;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.ParticleEffect;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g3d.particles.ParticleChannels;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonWriter;
import com.badlogic.gdx.utils.viewport.FillViewport;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.StretchViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.tofpinger.apbn.APointerButNothing;
import space.earlygrey.shapedrawer.ShapeDrawer;

public class DancingLineScreen extends ScreenAdapter {
    public final APointerButNothing game;

    // ShapeDrawer decl
    private ShapeDrawer drawer;
    private Texture whitePixelTexture;

    // Camera & Viewport decl
    private OrthographicCamera camera;
    private Viewport viewport;
    private Stage stage;

    // GameState decl
    public enum GameState {
        READY,
        PLAYING,
        VICTORY,
        GAME_OVER
    }
    GameState state = GameState.READY;

    // Line decl
    Vector2 headPos = new Vector2();
    private float lineWidth = 16f;
    private float halfWidth;
    Color lineColor;
    float speed = 200f;
//    private float speed = 500f;     // for quick test
    float angle = 45f;
    private boolean turnLeft = true;
    private boolean isPlaying = false;
    boolean isJumping = false;
    Array<Vector2> runtimeWaypoints = new Array<>();

    // Road decl
    Color roadColor = Color.WHITE;
    private float roadWidth = 30f;
    private float margin = 1.2f;

    // Background decl
    Color bgColor = Color.WHITE;

    // loadWaypoints decl
    private Array<Vector2> loadWaypoints;

    // Triggers decl
    private Vector2 prevHeadPos = new Vector2();
    private Vector2 intersectPoint = new Vector2();
    private Array<DLTrigger> triggers;

    // Finish point decl
    Vector2 finishPoint = new Vector2();

    // Ambient color overlay decl
    public static final Color DAY_COLOR = new Color(1f, 1f, 1f, 0f);
    public static final Color SUNSET_COLOR = new Color(0.95f, 0.45f, 0.2f, 0.35f);
    public static final Color NIGHT_COLOR = new Color(0.06f, 0.09f, 0.22f, 0.70f);
    public static final Color CYBER_COLOR = new Color(0.4f, 0.05f, 0.6f, 0.50f);

    private final Color currentColor = new Color(DAY_COLOR);
    private final Color targetColor = new Color(DAY_COLOR);
    private float colorTransitionSpeed = 1.2f;

    // Particle effect decl
    ParticleEffect firefliesEffect;
    boolean isParticleActive = false;

    // Bgm & death sfx decl
    Music bgm;
    private String musicPath = "audio/sunnyrain.wav";
    Sound deathSound;
    private String deathSoundPath = "audio/die_sound.wav";

    // Recorder decl
    private boolean isRecorderOn = false;
    private DLLevelData recorderData;

    // Recorded loader decl
//    private DLLevelData loaderData;
    private final DLLevelLoader.LevelResult loaderData;

    // Debug rendered
    boolean debugRendered = false;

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

        // Load recorded level data (OLD)
//        if (!isRecorderOn) {
//            Json json = new Json();
//            loaderData = json.fromJson(DLLevelData.class, Gdx.files.internal("levels/level1.json"));
//        }

        // Camera & Viewport init
        camera = new OrthographicCamera();
        viewport = new FillViewport(APointerButNothing.V_WIDTH, APointerButNothing.V_HEIGHT, camera);
        stage = new Stage(viewport, game.batch);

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
        prevHeadPos = new Vector2(headPos);
        runtimeWaypoints.add(new Vector2(headPos));

        // Line init
//        lineWidth = 5f;     // for quick test
        halfWidth = lineWidth/2f;
        lineColor = new Color(21/255f, 55/255f, 255/255f, 1f);

        // Ambient overlay init
        setEnvironmentColorInstant(NIGHT_COLOR);

        // Particle effect init
        ParticleEffect template = game.assets.get("particles/fireflies.p", ParticleEffect.class);
        firefliesEffect = new ParticleEffect(template);
        firefliesEffect.start();

        // Bgm & death sfx init
        bgm = game.assets.get(musicPath, Music.class);
        bgm.setLooping(false);
        bgm.setVolume(1.0f);
        deathSound = game.assets.get(deathSoundPath, Sound.class);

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
                handleAction();
                return true;
            }

            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.R || keycode == Input.Keys.ESCAPE) {
                    restartLevel();
                    return true;
                }
                if (keycode == Input.Keys.UP || keycode == Input.Keys.SPACE) {
                    handleAction();
                    return true;
                }

                if (keycode == Input.Keys.NUM_1) {
                    setTargetEnvironmentColor(DAY_COLOR, 1.0f);
                    return true;
                }
                if (keycode == Input.Keys.NUM_2) {
                    setTargetEnvironmentColor(SUNSET_COLOR, 1.0f);
                    return true;
                }
                if (keycode == Input.Keys.NUM_3) {
                    setTargetEnvironmentColor(NIGHT_COLOR, 1.0f);
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(stage);
    }

    @Override
    public void render(float delta) {
        updateAmbientColor(delta);

        firefliesEffect.setPosition(camera.position.x, camera.position.y);
        firefliesEffect.update(delta);

        // headPos changes as trig angle changes
        if (state == GameState.PLAYING || state == GameState.VICTORY) {

            if (state == GameState.PLAYING) {
//                if (headPos.dst(finishPoint) <= speed * 1.5f * delta) triggerVictory();
                prevHeadPos.set(headPos);
            }

            headPos.x += speed * MathUtils.cosDeg(angle) * delta;
            headPos.y += speed * MathUtils.sinDeg(angle) * delta;

            camera.update();

            if (state == GameState.PLAYING) {
                camera.position.set(headPos.x, headPos.y, 0); // stick camera to headPos
                checkCollisions();
            }
            if (state == GameState.VICTORY) {
                camera.position.set(finishPoint, 0);
                if (headPos.dst(finishPoint) >= 300f) speed = 0f;
                // Score?
            }
        }

        camera.update();

        // Clear screen
        bgColor = new Color(13/255f, 31/255f, 61/255f, 1f);
        Gdx.gl.glClearColor(bgColor.r, bgColor.g, bgColor.b, bgColor.a);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        // Sync camera matrix with ShapeRenderer
        game.batch.setProjectionMatrix(camera.combined);

        // START DRAWING
        game.batch.begin();

        // Draw road (path)
        roadColor = new Color(205/255f, 223/255f, 196/255f, 0f);
        for (int i = 0; i < loadWaypoints.size - 1; ++i) {
            Vector2 p1 = loadWaypoints.get(i);
            Vector2 p2 = loadWaypoints.get(i + 1);
            drawer.line(p1, p2, roadColor, roadWidth);
        }
        for (int i = 0; i < loadWaypoints.size; ++i) {
            Vector2 p = loadWaypoints.get(i);
            drawer.setColor(roadColor);
            drawer.filledRectangle(p.x - roadWidth/2f, p.y - roadWidth/2f, roadWidth, roadWidth,
                            45f * MathUtils.degreesToRadians);
        }

        // Draw triggers (obstacles and finish)
        for (DLTrigger trig : triggers) {
            if (trig.type == DLTrigger.Type.FINISH) {
//                drawer.setColor(Color.GOLD);
                continue;
            }

            if (trig.texturePath != null) {
                Texture tex = game.assets.get(trig.texturePath, Texture.class);
                game.batch.draw(tex, trig.x, trig.y, 0f, 0f, trig.width, trig.height,
                        1f, 1f, trig.rotation, 0, 0, tex.getWidth(), tex.getHeight(),
                        false, false);
            }

            else if (trig.bounds != null) {
                drawer.setColor(trig.displayColor != null ? trig.displayColor : Color.CORAL);
                Polygon p = trig.bounds;

                if (trig.width > 0 && trig.height > 0) { // box
                    drawer.filledRectangle(p.getX(), p.getY(),
                        trig.width, trig.height,
                        p.getRotation() * MathUtils.degreesToRadians);
                } else { // polygon/triangle
                    float[] verts = p.getTransformedVertices();
                    if (verts.length == 6) {
                        drawer.filledTriangle(verts[0], verts[1], verts[2], verts[3], verts[4], verts[5]);
                    }
                }
            }

//            if (!debugRendered) {
//                Gdx.app.log("DEBUG_RENDER", "Đang vẽ Trigger tại: X=" + trig.bounds.getX() + ", Y=" + trig.bounds.getY());
//            }
        }

        // Draw line trace through waypoints
        drawer.setColor(lineColor);
        for (int i = 0; i < runtimeWaypoints.size - 1; ++i) {
            Vector2 p1 = runtimeWaypoints.get(i);
            Vector2 p2 = runtimeWaypoints.get(i + 1);
            drawer.line(p1, p2, lineWidth);
        }
        // Connect from the last waypoint to the curr headPos
        Vector2 lastPoint = runtimeWaypoints.peek();
        drawer.line(lastPoint, headPos, lineWidth);

        // Draw small squares at waypoints
        for (int i = 0; i < runtimeWaypoints.size; i++) {
            Vector2 p = runtimeWaypoints.get(i);

            drawer.filledRectangle(p.x - halfWidth, p.y - halfWidth, lineWidth, lineWidth, 45f * MathUtils.degreesToRadians);
//            drawer.circle(p.x, p.y, halfWidth);
        }

        // Draw line head (small circle)

        Color lineHeadColor = lineColor;
//        shapeRenderer.setColor(lineHeadColor.x, lineHeadColor.y, lineHeadColor.z, 1f);
        drawer.setColor(lineHeadColor);
//        shapeRenderer.circle(headPos.x, headPos.y, 10f);
        drawer.filledRectangle(headPos.x - halfWidth, headPos.y - halfWidth, lineWidth, lineWidth, angle * MathUtils.degreesToRadians);

        // Draw ambient overlay
        drawAmbientOverlay();

        // Draw particle effect fireflies (not affected by ambient overlay)
        firefliesEffect.draw(game.batch);

        game.batch.end();

        // Draw other UI/Actor components
        stage.act(delta);
        stage.draw();

        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) && isRecorderOn) {
            saveLevelToJson();
        }

        if (state == GameState.VICTORY) {
            camera.position.set(finishPoint.x, finishPoint.y, 0);
        } else {
            camera.position.set(headPos.x, headPos.y, 0);
        }

        camera.update();

//        debugRendered = true;
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, false);
    }

    @Override
    public void dispose() {
        if (firefliesEffect != null) firefliesEffect.dispose();
        if (whitePixelTexture != null) whitePixelTexture.dispose();
        stage.dispose();
    }

    /* ================== METHODS =========================== */

    public void queueAssets() {
        // Load OldDancingLineScreen assets
        game.assets.load("audio/sunnyrain.wav", Music.class);
        game.assets.load("audio/die_sound.wav", Sound.class);

        // Load all textures
        if (triggers != null) {
            for (DLTrigger trig : triggers) {
                if (trig.texturePath != null && !game.assets.isLoaded(trig.texturePath)) {
                    game.assets.load(trig.texturePath, Texture.class);
                }
            }
        }

        // Load particle effect fireflies
        ParticleEffectLoader.ParticleEffectParameter param = new ParticleEffectLoader.ParticleEffectParameter();
        param.imagesDir = Gdx.files.internal("particles/");
        game.assets.load("particles/fireflies.p", ParticleEffect.class, param);

        game.assets.finishLoading();
    }

    private void updateAmbientColor(float delta) {
        if (!currentColor.equals(targetColor)) {
            currentColor.lerp(targetColor, delta * colorTransitionSpeed);
        }
    }

    private void drawAmbientOverlay() {
        if (currentColor.a <= 0.01f) return;

        float width = camera.viewportWidth * camera.zoom;
        float height = camera.viewportHeight * camera.zoom;
        float x = camera.position.x - width / 2f;
        float y = camera.position.y - height / 2f;

        drawer.setColor(currentColor);
        drawer.filledRectangle(x, y, width, height);
    }

    public void setEnvironmentColorInstant(Color newColor) {
        this.currentColor.set(newColor);
        this.targetColor.set(newColor);
    }
    public void setTargetEnvironmentColor(Color newColor) {
        this.targetColor.set(newColor);
    }
    public void setTargetEnvironmentColor(Color newColor, float speed) {
        this.targetColor.set(newColor);
        this.colorTransitionSpeed = speed;
    }

    public void checkCollisions() {
        for (DLTrigger trig : triggers) {
            if (trig.bounds == null || trig.type == DLTrigger.Type.DECORATION) {
                continue;
            }

            Polygon poly = trig.bounds; // ???
            // AABB
            Rectangle collideZone = new Rectangle(
                Math.min(prevHeadPos.x, headPos.x) - 10, Math.min(prevHeadPos.y, headPos.y) - 10,
                Math.abs(headPos.x - prevHeadPos.x) + 20, Math.abs(headPos.y - prevHeadPos.y) + 20);
            if (!poly.getBoundingRectangle().overlaps(collideZone)) {
                continue; // khong o gan thi ko can ktra
            }

            boolean isHit = Intersector.intersectSegmentPolygon(prevHeadPos, headPos, poly);
            if (!isHit && poly.contains(headPos)) {
                isHit = true;
            }
            if (isHit) {
                if (trig.type == DLTrigger.Type.OBSTACLE) {
                    Vector2 hitPoint = getIntersectionPoint(prevHeadPos, headPos, poly);
                    if (hitPoint != null) {
                        headPos.set(hitPoint);
                    }
                    DLTrigger.handleTrigCollide(this, trig);
                    break; // stop the loop cuz died
                }
                else {
                    DLTrigger.handleTrigCollide(this, trig);
                }
            }
        }
    }

    private Vector2 getIntersectionPoint(Vector2 p1, Vector2 p2, Polygon poly) {
        float[] verts = poly.getTransformedVertices();
        Vector2 closestHit = null;
        float minDst2 = Float.MAX_VALUE;

        Vector2 tempHit = new Vector2();
        Vector2 v1 = new Vector2();
        Vector2 v2 = new Vector2();

        // Xử lý bẫy 1: Nếu p1 (prevHeadPos) đã bị lọt vào trong poly,
        // ta giả lập một điểm startPoint lùi về phía sau theo hướng di chuyển để tìm lại mặt trước
        Vector2 startPoint = p1;
        if (poly.contains(p1.x, p1.y)) {
            Vector2 backDir = new Vector2(p1).sub(p2).nor(); // Vector hướng lùi
            startPoint = new Vector2(p1).mulAdd(backDir, 100f); // Lùi lại 100px
        }

        // Duyệt qua tất cả các cạnh để tìm điểm giao cắt GẦN startPoint NHẤT
        for (int i = 0; i < verts.length; i += 2) {
            v1.set(verts[i], verts[i + 1]);
            v2.set(verts[(i + 2) % verts.length], verts[(i + 3) % verts.length]);

            if (Intersector.intersectSegments(startPoint, p2, v1, v2, tempHit)) {
                float dst2 = startPoint.dst2(tempHit);
                // Chỉ giữ lại điểm cắt ở gần startPoint nhất (Mặt trước tường)
                if (dst2 < minDst2) {
                    minDst2 = dst2;
                    if (closestHit == null) closestHit = new Vector2();
                    closestHit.set(tempHit);
                }
            }
        }

        return closestHit;
    }

    public void handleAction() {
        // Change from Tap to start -> real play
        if (state == GameState.READY) {
            state = GameState.PLAYING;
            bgm.play();
            return;
        }
        // VICTORY or GAMEOVER
        if (state != GameState.PLAYING) return;

        // Add waypoint to Array
        runtimeWaypoints.add(new Vector2(headPos));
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

        game.safeSetScreen(new DancingLineScreen(game));
    }
}
