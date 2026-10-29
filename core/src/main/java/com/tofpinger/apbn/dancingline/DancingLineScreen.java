package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.*;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonWriter;
import com.badlogic.gdx.utils.viewport.*;
import com.tofpinger.apbn.APointerButNothing;

public class DancingLineScreen extends ScreenAdapter {
    public final APointerButNothing game;

    // Camera & Viewport decl
    private OrthographicCamera camera;
    private Viewport viewport;
    private ShapeRenderer shapeRenderer;
    private Stage stage;

    // GameState decl
    public enum GameState {
        READY,
        PLAYING,
        VICTORY,
        GAME_OVER
    }
    private GameState state = GameState.READY;

    // Line decl
    private Vector2 headPos = new Vector2();
    private float lineWidth = 16f;
    private float halfWidth;
    private Vector3 lineColor;
    private float speed = 250f;
//    private float speed = 500f;     // for quick test
    private float angle = 45f;
    private boolean turnLeft = true;
    private boolean isPlaying = false;
    private Array<Vector2> runtimeWaypoints = new Array<>();

    // Road decl
    private float roadWidth = 30f;
    private float margin = 1.2f;

    // loadWaypoints decl
    private Array<Vector2> loadWaypoints;

    // Triggers decl
    private Vector2 prevHeadPos = new Vector2();
    private Vector2 intersectPoint = new Vector2();
    private Array<DLTrigger> triggers;

    // Obstacles decl
    private Array<DLTrigger> walls;

    // Finish point decl
    private Vector2 finishPoint = new Vector2();

    // Bgm & death sfx decl
    private Music bgm;
    private String musicPath = "audio/intro.ogg";
    private Sound deathSound;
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

        // Load all assets
        queueAssets();

        // Load recorded level data (OLD)
//        if (!isRecorderOn) {
//            Json json = new Json();
//            loaderData = json.fromJson(DLLevelData.class, Gdx.files.internal("levels/level1.json"));
//        }

        // Camera & Viewport init
        camera = new OrthographicCamera();
        viewport = new FitViewport(APointerButNothing.V_WIDTH, APointerButNothing.V_HEIGHT, camera);
        stage = new Stage(viewport, game.batch);
        shapeRenderer = new ShapeRenderer();

        // Load data (loadWaypoints, triggers)
//        walls = genAutoWallsTrig(loaderData.waypoints, roadWidth, margin);
        loaderData = DLLevelLoader.loadTiledJson("levels/level1_tiled.json");
        this.loadWaypoints = loaderData.waypoints;
        this.triggers = loaderData.triggers;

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

//        for (DLTrigger wall : walls) {
//            triggers.add(wall);
//        }

        // Finish point init
//        finishPoint = loaderData.waypoints.peek();
//        float finishWidth = lineWidth * 100f, finishHeight = lineWidth;
//        DLTrigger finishTrig = DLTrigger.createBox(DLTrigger.Type.FINISH,
//            finishPoint.x, finishPoint.y,
//            finishWidth, finishHeight, 0f);
//        triggers.add(finishTrig);

        // Line init
//        lineWidth = 5f;     // for quick test
        halfWidth = lineWidth/2f;
        lineColor = new Vector3(255/255f, 210/255f, 145/255f);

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
            recorderData.musicPath = this.musicPath;
            recorderData.speed = this.speed;
            recorderData.roadWidth = 30f;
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
        Gdx.gl.glClearColor(221/255f, 238/255f, 209/255f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        // Sync camera matrix with ShapeRenderer
        shapeRenderer.setProjectionMatrix(camera.combined);

        // START DRAWING
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);

        // Draw path
        shapeRenderer.setColor(205/255f, 223/255f, 196/255f, 1f);
        for (int i = 0; i < loadWaypoints.size - 1; ++i) {
            Vector2 p1 = loadWaypoints.get(i);
            Vector2 p2 = loadWaypoints.get(i + 1);
            shapeRenderer.rectLine(p1.x, p1.y, p2.x, p2.y, roadWidth);
        }
        for (int i = 0; i < loadWaypoints.size; ++i) {
            Vector2 p = loadWaypoints.get(i);
            shapeRenderer.rect(p.x - roadWidth/2f, p.y - roadWidth/2f,
                                roadWidth/2f, roadWidth/2f,
                                roadWidth, roadWidth,
                                1f, 1f, 45f);
        }

        // Draw triggers (obstacles and finish)
        for (DLTrigger trig : triggers) {
            if (trig.type == DLTrigger.Type.FINISH) {
//                shapeRenderer.setColor(Color.GOLD);
                continue;
            } else {
                shapeRenderer.setColor(trig.displayColor != null ? trig.displayColor : Color.CORAL);
            }

            Polygon p = trig.bounds;

            if (trig.width > 0 && trig.height > 0) { // box
                shapeRenderer.rect(p.getX(), p.getY(), p.getOriginX(), p.getOriginY(),
                    trig.width, trig.height, 1f, 1f, p.getRotation());
            } else { // polygon/triangle
                float[] verts = p.getVertices();
                if (verts.length == 6) {
                    shapeRenderer.triangle(verts[0], verts[1], verts[2], verts[3], verts[4], verts[5]);
                }
            }

//            if (!debugRendered) {
//                Gdx.app.log("DEBUG_RENDER", "Đang vẽ Trigger tại: X=" + trig.bounds.getX() + ", Y=" + trig.bounds.getY());
//            }
        }

        // Draw line trace through waypoints
        shapeRenderer.setColor(lineColor.x, lineColor.y, lineColor.z, 1f);
        for (int i = 0; i < runtimeWaypoints.size - 1; ++i) {
            Vector2 p1 = runtimeWaypoints.get(i);
            Vector2 p2 = runtimeWaypoints.get(i + 1);
            shapeRenderer.rectLine(p1.x, p1.y, p2.x, p2.y, lineWidth);
        }
        // Connect from the last waypoint to the curr headPos
        Vector2 lastPoint = runtimeWaypoints.peek();
        shapeRenderer.rectLine(lastPoint.x, lastPoint.y, headPos.x, headPos.y, lineWidth);

        // Draw small squares at waypoints
        for (int i = 0; i < runtimeWaypoints.size; i++) {
            Vector2 p = runtimeWaypoints.get(i);

            shapeRenderer.rect(p.x - halfWidth, p.y - halfWidth, halfWidth, halfWidth, lineWidth, lineWidth, 1f, 1f, 45f);
//            shapeRenderer.circle(p.x, p.y, halfWidth);
        }

        // Draw line head (small circle)

        Vector3 lineHeadColor = lineColor;
//        shapeRenderer.setColor(lineHeadColor.x, lineHeadColor.y, lineHeadColor.z, 1f);
        shapeRenderer.setColor(Color.CORAL);
//        shapeRenderer.circle(headPos.x, headPos.y, 10f);
        shapeRenderer.rect(headPos.x - halfWidth, headPos.y - halfWidth, halfWidth, halfWidth, lineWidth, lineWidth, 1f, 1f, angle);


        shapeRenderer.end();

        // BitmapFont fools
        game.batch.begin();
        game.font.setColor(Color.BLACK);
        game.font.draw(game.batch, "DANCING LINE", loaderData.waypoints.peek().x - 50, loaderData.waypoints.peek().y + 250, 100, Align.center, true);
        game.batch.end();

        // Draw other UI/Actor components
        stage.act(delta);
        stage.draw();

        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) && isRecorderOn) {
            saveLevelToJson();
        }

        if (state == GameState.VICTORY) {
            // Khóa chặt Camera tại điểm cán đích finishPoint
            camera.position.set(finishPoint.x, finishPoint.y, 0);
        } else {
            // Trạng thái PLAYING bình thường: Camera bám theo đầu line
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
        shapeRenderer.dispose();
        stage.dispose();
    }

    /* ================== METHODS =========================== */

    public void queueAssets() {
        // Load DancingLineScreen assets
        game.assets.load("audio/intro.ogg", Music.class);
        game.assets.load("audio/die_sound.wav", Sound.class);

        game.assets.finishLoading();
    }

    public void checkCollisions() {
        for (DLTrigger trig : triggers) {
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
                Vector2 hitPoint = getIntersectionPoint(prevHeadPos, headPos, poly);
                if (hitPoint != null) {
                    headPos.set(hitPoint);
                }
                handleTrigCollide(trig);
                break;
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

    public void handleTrigCollide(DLTrigger trig) {
        switch(trig.type) {
            case FINISH:
                if (state != GameState.VICTORY) {
                    state = GameState.VICTORY;
                    finishPoint = new Vector2(headPos);
                    runtimeWaypoints.add(new Vector2(headPos));
                    angle = 90f;
                }
                break;

            case OBSTACLE:
                state = GameState.GAME_OVER;
                speed = 0f;
                if (bgm != null) bgm.stop();
                deathSound.play(1f, 1f, 0f);
                // ???
                break;

        }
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

//    private void triggerVictory() {
//        state = GameState.VICTORY;
//
//        waypoints.add(new Vector2(headPos));
//        angle = 90f;
//    }

    public Array<DLTrigger> genAutoWallsTrig(Array<Vector2> waypoints, float roadWidth, float margin) {
        Array<DLTrigger> autoWalls = new Array<>();

        for (int i = 0; i < waypoints.size - 2; ++i) {
            Vector2 a = waypoints.get(i);
            Vector2 b = waypoints.get(i+1);

            Vector2 u = new Vector2(b).sub(a).nor(); // vtcp
            Vector2 wallPos = new Vector2(b).mulAdd(u, roadWidth/2 + margin);

            DLTrigger wall = DLTrigger.createBox(DLTrigger.Type.OBSTACLE,
                wallPos.x, wallPos.y, roadWidth * margin, 15f, u.angleDeg() + 90f);

            autoWalls.add(wall);
        }

        return autoWalls;
    }

    public void drawAutoWalls(Array<DLTrigger> walls, float roadWidth, float margin) {
        shapeRenderer.setColor(Color.BROWN);

        for (DLTrigger wall : walls) {
            Polygon p = wall.bounds;
            shapeRenderer.rect(p.getX(), p.getY(), p.getOriginX(), p.getOriginY(),
                roadWidth * margin, 15f, 1f, 1f, p.getRotation());
        }
    }

    public void saveLevelToJson() {
        recorderData.waypoints.add(new Vector2(headPos));

        Json json = new Json();
        json.setOutputType(JsonWriter.OutputType.json);
        String jsonText = json.prettyPrint(recorderData);

        FileHandle file = Gdx.files.local("levels/level1.json");
        file.writeString(jsonText, false); // false = override

        Gdx.app.log("RECORDER", "Recorder saved successfully " + recorderData.waypoints.size + " points to: " + file.file().getAbsolutePath());
    }

    private void restartLevel() {
        if (bgm != null) bgm.stop();

        game.safeSetScreen(new DancingLineScreen(game));
    }
}
