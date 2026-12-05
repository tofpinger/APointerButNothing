package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.RandomXS128;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.tofpinger.apbn.APointerButNothing;

import java.util.Arrays;
import java.util.Random;

/** Epilogue adapter: read the real map and reuse its renderers, without running a game screen.
 * Captured geometry is played backwards; input, game progression and music are never started. */
public final class DLRewindSource implements Disposable {
    private static final float STEP = 1f / 120f;
    private final APointerButNothing context = new APointerButNothing();
    private DancingLineScreen scene;
    private final Array<Vector2> route;
    private final float[] distances;
    private final float length;
    private final Array<Frame>[] cuts;
    private final Array<DLTrigger> moving = new Array<>();
    private final Color ambient = new Color(DancingLineScreen.NIGHT_COLOR);
    private final Color targetAmbient = new Color(ambient);
    private float ambientSpeed = 1.2f;

    private static final class ParticleImage {
        Texture texture;
        float[] vertices;
        int src, dst;
        void draw(SpriteBatch batch) {
            batch.setBlendFunction(src, dst);
            batch.draw(texture, vertices, 0, vertices.length);
        }
    }

    /** Captures the actual particle sprites, including their blend mode; no GPU readback. */
    private static final class ParticleRecorder extends SpriteBatch implements AutoCloseable {
        Array<ParticleImage> images;
        int src = GL20.GL_SRC_ALPHA, dst = GL20.GL_ONE_MINUS_SRC_ALPHA;
        @Override public void setBlendFunction(int src, int dst) { this.src = src; this.dst = dst; }
        @Override public void close() { dispose(); }
        @Override public void draw(Texture texture, float[] vertices, int offset, int count) {
            ParticleImage image = new ParticleImage();
            image.texture = texture;
            image.vertices = Arrays.copyOfRange(vertices, offset, offset + count);
            image.src = src;
            image.dst = dst;
            images.add(image);
        }
    }

    private static final class Frame {
        float time, distance, x, y, angle, cameraX, cameraY, cameraAngle, zoom;
        float bottomFog, topFog, fogRadius;
        Color background, road, ambient;
        boolean ocean, jumping;
        float[] moving;
        Array<Array<Vector2>> segments = new Array<>();
        Array<DLSkin.PulseRing> rings = new Array<>();
        Array<ParticleImage> behind = new Array<>(), above = new Array<>(), dust = new Array<>();
    }

    @SuppressWarnings("unchecked")
    public DLRewindSource(SpriteBatch batch, float[][] windows) {
        cuts = new Array[windows.length];
        for (int i = 0; i < cuts.length; i++) cuts[i] = new Array<>();
        context.batch = batch;
        context.assets = new AssetManager();
        // The map's ripples and particle emitters use MathUtils.random; leave the game's RNG alone.
        Random previousRandom = MathUtils.random;
        MathUtils.random = new RandomXS128(2026);
        try {
            scene = new DancingLineScreen(context);
            route = DLLevelLoader.loadTiledJson("levels/sunnyrain_tiled.json").waypoints;
            distances = new float[route.size];
            for (int i = 1; i < route.size; i++) distances[i] = distances[i - 1] + route.get(i).dst(route.get(i - 1));
            length = distances[distances.length - 1];
            for (DLTrigger trigger : scene.triggers) if (trigger.moveSpeed > 0) moving.add(trigger);
            capture(windows);
            resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        } catch (RuntimeException failure) {
            dispose();
            throw failure;
        } finally {
            MathUtils.random = previousRandom;
        }
    }

    private void capture(float[][] windows) {
        Vector2 previous = new Vector2(scene.headPos);
        float distance = 0f;
        int segment = 1;
        try (ParticleRecorder recorder = new ParticleRecorder()) {
            for (int tick = 0; distance <= length && tick < 120 * 240; tick++) {
                float time = tick * STEP;
                ambient.lerp(targetAmbient, STEP * ambientSpeed);
                DLFog.updateFog(scene, STEP);
                DLTrigger.updateMovingTriggers(scene, STEP);
                for (int i = scene.pulseRings.size - 1; i >= 0; i--) {
                    DLSkin.PulseRing ring = scene.pulseRings.get(i);
                    ring.update(STEP);
                    if (ring.isFinished()) scene.pulseRings.removeIndex(i);
                }
                if (tick > 0) distance = Math.min(length + 0.01f, distance + scene.speed * STEP);
                while (segment < route.size - 1 && distance > distances[segment]) {
                    scene.addWaypoint(route.get(segment));
                    scene.headPos.set(route.get(segment));
                    DLSkin.onPivotEvent(scene);
                    segment++;
                }
                Vector2 a = route.get(segment - 1), b = route.get(segment);
                float span = distances[segment] - distances[segment - 1];
                scene.headPos.set(a).lerp(b, span == 0 ? 1 : MathUtils.clamp((distance - distances[segment - 1]) / span, 0, 1));
                scene.angle = MathUtils.atan2(b.y - a.y, b.x - a.x) * MathUtils.radiansToDegrees;
                for (DLTrigger trigger : scene.triggers) {
                    if (trigger.triggered || trigger.bounds == null || !isPresentationCue(trigger)) continue;
                    if (!trigger.bounds.contains(scene.headPos)
                            && !Intersector.intersectSegmentPolygon(previous, scene.headPos, trigger.bounds)) continue;
                    if (trigger.type == DLTrigger.Type.CHANGE_AMBIENT_OVERLAY && trigger.colorParam != null) {
                        targetAmbient.set(trigger.colorParam);
                        ambientSpeed = trigger.floatParam > 0 ? trigger.floatParam : 1.2f;
                    }
                    DLTrigger.handleTrigCollide(scene, trigger);
                }
                previous.set(scene.headPos);
                float follow = 1f - (float)Math.exp(-scene.camFollowSpeed * STEP);
                scene.camera.position.x = MathUtils.lerp(scene.camera.position.x, scene.headPos.x, follow);
                scene.camera.position.y = MathUtils.lerp(scene.camera.position.y, scene.headPos.y, follow);
                scene.currentCamZoom = MathUtils.lerp(scene.currentCamZoom, scene.targetCamZoom,
                        1f - (float)Math.exp(-scene.camZoomSpeed * STEP));
                scene.currentCamAngle = MathUtils.lerp(scene.currentCamAngle, scene.targetCamAngle,
                        1f - (float)Math.exp(-scene.camRotateSpeed * STEP));
                for (DLParticle particle : scene.particles.values()) {
                    particle.update(STEP, scene.camera.position.x, scene.camera.position.y);
                }
                for (int i = scene.activeOneShotParticles.size - 1; i >= 0; i--) {
                    DLParticle dust = scene.activeOneShotParticles.get(i);
                    dust.update(STEP, scene.camera.position.x, scene.camera.position.y);
                    if (dust.isFinished()) {
                        scene.landingDustPool.free(dust);
                        scene.activeOneShotParticles.removeIndex(i);
                    }
                }
                for (int cut = 0; cut < windows.length; cut++) {
                    if (distance < windows[cut][1] * length - scene.speed * STEP
                            || distance > windows[cut][0] * length + scene.speed * STEP) continue;
                    cuts[cut].add(snapshot(time, distance, recorder));
                }
            }
        }
        for (Array<Frame> cut : cuts) {
            if (cut.isEmpty()) throw new IllegalStateException("Missing Dancing Line rewind frames");
        }
    }

    private static boolean isPresentationCue(DLTrigger trigger) {
        switch (trigger.type) {
            case OBSTACLE: case DECORATION: case WATER: case SKY: case FINISH: case START_POS: case U_TURN:
                return false;
            default: return true;
        }
    }

    private Frame snapshot(float time, float distance, ParticleRecorder recorder) {
        Frame frame = new Frame();
        frame.time = time;
        frame.distance = distance;
        frame.x = scene.headPos.x;
        frame.y = scene.headPos.y;
        frame.angle = scene.angle;
        frame.cameraX = scene.camera.position.x;
        frame.cameraY = scene.camera.position.y;
        frame.cameraAngle = scene.currentCamAngle;
        frame.zoom = scene.currentCamZoom;
        frame.background = new Color(scene.bgColor);
        frame.road = new Color(scene.roadColor);
        frame.ambient = new Color(ambient);
        frame.bottomFog = scene.currentBottomFogAlpha;
        frame.topFog = scene.currentTopFogAlpha;
        frame.fogRadius = scene.currentFogRadius;
        frame.ocean = scene.isOceanActive;
        frame.jumping = scene.isJumping;
        frame.moving = new float[moving.size * 4];
        for (int i = 0; i < moving.size; i++) {
            DLTrigger prop = moving.get(i);
            frame.moving[i * 4] = prop.x;
            frame.moving[i * 4 + 1] = prop.y;
            frame.moving[i * 4 + 2] = prop.rotation;
            frame.moving[i * 4 + 3] = prop.isAnimating ? 1 : 0;
        }
        for (Array<Vector2> segment : scene.lineSegments) {
            Array<Vector2> copy = new Array<>();
            for (Vector2 point : segment) copy.add(new Vector2(point));
            frame.segments.add(copy);
        }
        for (DLSkin.PulseRing ring : scene.pulseRings) {
            DLSkin.PulseRing copy = new DLSkin.PulseRing(ring.pos.x, ring.pos.y, ring.maxRadius, ring.duration);
            copy.elapsed = ring.elapsed;
            frame.rings.add(copy);
        }
        for (DLParticle particle : scene.particles.values()) {
            recorder.images = particle.isBehind ? frame.behind : frame.above;
            particle.draw(recorder);
        }
        recorder.images = frame.dust;
        for (DLParticle dust : scene.activeOneShotParticles) dust.draw(recorder);
        return frame;
    }

    public void resize(int width, int height) {
        if (scene != null && width > 0 && height > 0) scene.resize(width, height);
    }

    public void draw(SpriteBatch batch, int cut, float fraction) {
        float distance = fraction * length;
        Array<Frame> frames = cuts[cut];
        int low = 0, high = frames.size - 1;
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (frames.get(middle).distance < distance) low = middle + 1;
            else high = middle;
        }
        Frame frame = frames.get(low);
        scene.headPos.set(frame.x, frame.y);
        scene.angle = frame.angle;
        scene.isJumping = frame.jumping;
        scene.lineSegments = frame.segments;
        scene.currentSegment = frame.segments.peek();
        scene.pulseRings.clear();
        scene.pulseRings.addAll(frame.rings);
        scene.currentBottomFogAlpha = frame.bottomFog;
        scene.currentTopFogAlpha = frame.topFog;
        scene.currentFogRadius = frame.fogRadius;
        scene.oceanStateTime = frame.time;
        scene.camera.position.set(frame.cameraX, frame.cameraY, 0);
        scene.currentCamAngle = frame.cameraAngle;
        scene.currentCamZoom = frame.zoom;
        scene.camera.zoom = frame.zoom;
        scene.camera.up.set(0, 1, 0);
        scene.camera.rotate(frame.cameraAngle);
        scene.camera.update();
        scene.viewport.apply();
        batch.setProjectionMatrix(scene.camera.combined);
        Gdx.gl.glClearColor(frame.background.r, frame.background.g, frame.background.b, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        batch.setColor(Color.WHITE);
        batch.begin();
        scene.drawer.update();
        if (frame.ocean) drawOcean(batch, frame.time);
        drawParticles(batch, frame.behind);
        DLFog.drawBottomFog(scene);
        for (int i = 1; i < route.size; i++) scene.drawer.line(route.get(i - 1), route.get(i), frame.road, 45f);
        scene.drawer.setColor(frame.road);
        for (Vector2 point : route) scene.drawer.filledRectangle(point.x - 22.5f, point.y - 22.5f,
                45, 45, 45 * MathUtils.degreesToRadians);
        for (int i = 0; i < moving.size; i++) {
            DLTrigger prop = moving.get(i);
            prop.x = frame.moving[i * 4];
            prop.y = frame.moving[i * 4 + 1];
            prop.rotation = frame.moving[i * 4 + 2];
            prop.isAnimating = frame.moving[i * 4 + 3] == 1;
        }
        drawScenery();
        drawParticles(batch, frame.dust);
        DLSkin.draw(scene);
        drawParticles(batch, frame.above);
        DLFog.drawTopRevealFog(scene);
        float cosine = Math.abs(MathUtils.cosDeg(frame.cameraAngle));
        float sine = Math.abs(MathUtils.sinDeg(frame.cameraAngle));
        float width = scene.camera.viewportWidth * frame.zoom;
        float height = scene.camera.viewportHeight * frame.zoom;
        float coveredWidth = width * cosine + height * sine, coveredHeight = width * sine + height * cosine;
        scene.drawer.setColor(frame.ambient);
        scene.drawer.filledRectangle(frame.cameraX - coveredWidth / 2, frame.cameraY - coveredHeight / 2,
                coveredWidth, coveredHeight);
        batch.end();
        batch.setColor(Color.WHITE);
    }

    private static void drawParticles(SpriteBatch batch, Array<ParticleImage> images) {
        for (ParticleImage image : images) image.draw(batch);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    private void drawOcean(SpriteBatch batch, float time) {
        TextureRegion texture = scene.oceanAnimation.getKeyFrame(time, true);
        float width = texture.getRegionWidth() * 2f, height = texture.getRegionHeight() * 2f;
        float driftX = time * 25f % width, driftY = time * 15f % height;
        float viewW = scene.camera.viewportWidth * scene.camera.zoom;
        float viewH = scene.camera.viewportHeight * scene.camera.zoom;
        float left = scene.camera.position.x - viewW / 2, bottom = scene.camera.position.y - viewH / 2;
        float startX = MathUtils.floor((left + driftX) / width) * width - driftX;
        float startY = MathUtils.floor((bottom + driftY) / height) * height - driftY;
        for (float x = startX; x < left + viewW + width; x += width) {
            for (float y = startY; y < bottom + viewH + height; y += height) batch.draw(texture, x, y, width, height);
        }
    }

    private void drawScenery() {
        // Preserve the game's shadow/water ordering, including untextured geometry and caustics.
        int i = 0;
        while (i < scene.triggers.size) {
            DLTrigger current = scene.triggers.get(i);
            if (current.isWaterSurface) {
                for (int k = i + 1; k < scene.triggers.size; k++) {
                    DLTrigger prop = scene.triggers.get(k);
                    if (prop.castShadow && prop.shadowUnderWater && prop.type != DLTrigger.Type.FINISH)
                        DLTrigger.drawTriggerShadow(scene, prop);
                }
                DLTrigger.drawSingleTrigger(scene, current);
                i++;
            } else if (current.castShadow && !current.shadowUnderWater && current.type != DLTrigger.Type.FINISH) {
                int end = i;
                while (end < scene.triggers.size) {
                    DLTrigger next = scene.triggers.get(end);
                    boolean drawn = next.texturePath != null || next.type == DLTrigger.Type.OBSTACLE
                            || next.type == DLTrigger.Type.DECORATION;
                    if (drawn && (!next.castShadow || next.shadowUnderWater || next.type == DLTrigger.Type.FINISH)) break;
                    end++;
                }
                for (int k = i; k < end; k++) DLTrigger.drawTriggerShadow(scene, scene.triggers.get(k));
                for (int k = i; k < end; k++) DLTrigger.drawSingleTrigger(scene, scene.triggers.get(k));
                i = end;
            } else {
                DLTrigger.drawSingleTrigger(scene, current);
                i++;
            }
        }
    }

    public void dispose() {
        if (scene != null) scene.dispose();
        scene = null;
        context.assets.dispose();
        for (Array<Frame> cut : cuts) cut.clear();
    }
}
