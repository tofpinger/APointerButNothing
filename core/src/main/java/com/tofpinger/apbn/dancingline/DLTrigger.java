package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Polygon;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.tofpinger.apbn.audio.GameAudio.Clip;

public class DLTrigger {

    public enum Type {
        OBSTACLE,
        FINISH,
        DECORATION,
        CHANGE_LINE_COLOR,
        CHANGE_BACKGROUND_COLOR,
        CHANGE_ROAD_COLOR,
        CHANGE_OBJECT_COLOR,
        CHANGE_AMBIENT_OVERLAY,

        START_PARTICLE,
        STOP_PARTICLE,
        START_ANIMATION,
        STOP_ANIMATION,
        START_JUMP,
        STOP_JUMP,
        START_OCEAN,
        STOP_OCEAN,
        START_CAUSTICS,
        STOP_CAUSTICS,
        START_FOG,
        STOP_FOG,
        SCENE_TRANSITION,

        CHANGE_SPEED,

        CAMERA_ZOOM,
        CAMERA_ROTATE,

        START_POS,
        WATER,
        SKY,
        U_TURN
    }

    public Type type;
    public Polygon bounds;
    public Color displayColor = Color.CORAL;

    public Color colorParam;
    public float floatParam;
    public boolean triggered = false;

    public String texturePath;
    public float x, y;
    public float width = 0;
    public float height = 0;
    public float rotation;
    public boolean flipX = false;
    public boolean flipY = false;

    public boolean hasRipples = false;
    public float ripplePhase = com.badlogic.gdx.math.MathUtils.random(0f, 10f);

    public String particleName = "";

    // For camera trig
    public float targetCamZoom = 1.0f;
    public float camZoomSpeed = 2.0f;
    public float targetCamAngle = 0f;
    public float camRotateSpeed = 2.0f;

    // For start pos
    public float startMusicTime = 0f;

    // For shadow
    public boolean castShadow = false;
    public float shadowOffsetX = 32f;
    public float shadowOffsetY = -40f;
    public boolean isWaterSurface = false;
    public boolean shadowUnderWater = false;

    // For fog
    public float bottomAlpha = 0.50f;
    public float topAlpha = 0.92f;
    public float fogRadius = 240f;

    // For animation
    public String animName = "";
    public boolean isAnimating = false;
    public float startRotation;
    // (move)
    public float moveSpeed = 0f;
    public float moveDistance = 0f;
    public float startX, startY;
    public float targetRotation;
    public boolean isTurning = false;
    public boolean turnClockwise = true; // true: turn right, false: turn left
    public boolean useCenterOrigin = false;

    // For caustics
    public boolean isCaustics = false;
    public float causticsSize = 550f;
    public float causticsAlpha = 0.19f;

    // For scene transition
    public Color startColor = null;
    public Color endColor = null;
    public float fadeInDuration = 0.6f;
    public float holdDuration = 0.15f;
    public float fadeOutDuration = 0.8f;

    // For change obj color
    public String name = "";
    public String targetName = "";
    public final Color initialDisplayColor = new Color(Color.WHITE);
    public final Color targetDisplayColor = new Color(Color.WHITE);
    public float colorChangeSpeed = 0f;
    public boolean isColorChanging = false;

    public static final Color SOLID_WATER_SHADOW = Color.valueOf("5CA979");

    public DLTrigger(Type type, Polygon bounds) {
        this.type = type;
        this.bounds = bounds;
    }

    public DLTrigger(Type type, String texturePath, float x, float y, float width, float height, float rotation) {
        this.type = type;
        this.texturePath = texturePath;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.rotation = rotation;
    }

    // quick box collision generator
    public static DLTrigger createBox(Type type, float x, float y, float width, float height, float deg) {
        float[] vertices = new float[]{0, 0, width, 0, width, height, 0, height};
        Polygon poly = new Polygon(vertices);

        poly.setPosition(x - width/2f, y - height/2f);
        poly.setOrigin(width/2f, height/2f);
        poly.setRotation(deg);

        DLTrigger trig = new DLTrigger(type, poly);
        trig.width = width;
        trig.height = height;
        return trig;
    }

    // === METHODS ===

    // MASTER handle trigger collisions
    public static void handleTrigCollide(DancingLineScreen screen, DLTrigger trig) {
        if (trig.triggered && trig.type != Type.OBSTACLE && trig.type != Type.FINISH) {
            return;
        }

        switch(trig.type) {
            case FINISH:
                if (screen.state != DancingLineScreen.GameState.VICTORY) {
                    screen.state = DancingLineScreen.GameState.VICTORY;
                    screen.finishPoint = new Vector2(screen.headPos);
                    screen.addWaypoint(new Vector2(screen.headPos));
                    screen.angle = 90f;
                    DLSkin.onPivotEvent(screen);
                }
                trig.triggered = true;
                break;

            case OBSTACLE:
                screen.state = DancingLineScreen.GameState.GAME_OVER;
                screen.speed = 0f;
                if (screen.bgm != null) screen.bgm.stop();
                screen.deathSound.play(screen.game.audio.volume(Clip.DEATH), 1f, 0f);
                // ???
                trig.triggered = true;
                break;

            case CHANGE_LINE_COLOR:
                if (trig.colorParam != null) {
                    screen.lineColor = trig.colorParam;
                }
                trig.triggered = true;
                break;

            case CHANGE_ROAD_COLOR:
                if (trig.colorParam != null) {
                    if (trig.floatParam > 0f) {
                        setTargetRoadColor(screen, trig.colorParam, trig.floatParam);
                    } else {
                        setRoadColorInstant(screen, trig.colorParam);
                    }
                }
                trig.triggered = true;
                break;

            case CHANGE_OBJECT_COLOR:
                if (trig.colorParam != null && trig.targetName != null && !trig.targetName.isEmpty()) {
                    for (int idx = 0; idx < screen.triggers.size; idx++) {
                        DLTrigger target = screen.triggers.get(idx);
                        if (trig.targetName.equals(target.name)) {
                            if (trig.floatParam > 0f) {
                                target.targetDisplayColor.set(trig.colorParam);
                                target.colorChangeSpeed = trig.floatParam;
                                target.isColorChanging = true;
                            } else {
                                target.displayColor.set(trig.colorParam);
                                target.isColorChanging = false;
                            }
                        }
                    }
                }
                trig.triggered = true;
                break;

            case CHANGE_AMBIENT_OVERLAY:
                if (trig.colorParam != null) {
                    float transitionSpeed = trig.floatParam > 0 ? trig.floatParam : 1.2f;
                    setTargetEnvironmentColor(screen, trig.colorParam, transitionSpeed);
                }
                trig.triggered = true;
                break;

            case CHANGE_BACKGROUND_COLOR:
                if (trig.colorParam != null) {
                    if (trig.floatParam > 0f) {
                        setTargetBgColor(screen, trig.colorParam, trig.floatParam);
                    } else {
                        setBgColorInstant(screen, trig.colorParam);
                    }
                }
                trig.triggered = true;
                break;

            case CHANGE_SPEED:
                if (trig.floatParam > 0) {
                    screen.speed = trig.floatParam;
                }
                trig.triggered = true;
                break;

            case CAMERA_ZOOM:
                if (!trig.triggered) {
                    trig.triggered = true;
                    screen.targetCamZoom = trig.targetCamZoom;
                    screen.camZoomSpeed = trig.camZoomSpeed;
                }
                break;

            case CAMERA_ROTATE:
                if (!trig.triggered) {
                    trig.triggered = true;
                    screen.targetCamAngle = trig.targetCamAngle;
                    screen.camRotateSpeed = trig.camRotateSpeed;
                }
                break;

            case START_PARTICLE:
                DLTrigger.startParticle(screen, trig.particleName);
                trig.triggered = true;
                break;

            case STOP_PARTICLE:
                DLTrigger.stopParticle(screen, trig.particleName);
                trig.triggered = true;
                break;

            case START_ANIMATION:
                DLTrigger.startAnimation(screen, trig.animName);
                trig.triggered = true;
                break;

            case STOP_ANIMATION:
                DLTrigger.stopAnimation(screen, trig.animName);
                trig.triggered = true;
                break;

            case START_JUMP:
                DLTrigger.startJump(screen);
                trig.triggered = true;
                break;

            case STOP_JUMP:
                DLTrigger.stopJump(screen);
                trig.triggered = true;
                break;

            case START_OCEAN:
                screen.isOceanActive = true;
                trig.triggered = true;
                break;

            case STOP_OCEAN:
                screen.isOceanActive = false;
                trig.triggered = true;
                break;

            case START_CAUSTICS:
                screen.isCausticsActive = true;
                trig.triggered = true;
                break;

            case STOP_CAUSTICS:
                screen.isCausticsActive = false;
                trig.triggered = true;
                break;

            case START_FOG: {
                float speed = trig.floatParam > 0 ? trig.floatParam : 1.5f;
                DLFog.setFog(screen, trig.bottomAlpha, trig.topAlpha, trig.fogRadius, speed);
                trig.triggered = true;
                break;
            }
            case STOP_FOG: {
                float speed = trig.floatParam > 0 ? trig.floatParam : 1.2f;
                DLFog.setFog(screen, 0f, 0f, 900f, speed);
                trig.triggered = true;
                break;
            }

            case SCENE_TRANSITION:
                Color startCol = (trig.startColor != null) ? trig.startColor : screen.bgColor;
                Color endCol = (trig.endColor != null) ? trig.endColor : startCol;
                startSceneTransition(screen, startCol, endCol, trig.fadeInDuration, trig.holdDuration, trig.fadeOutDuration);
                trig.triggered = true;
                break;

            case WATER:
                DLTrigger.triggerWater(screen, trig.floatParam);
                trig.triggered = true;
                break;

            case SKY:
                DLTrigger.triggerSky(screen, trig.floatParam);
                trig.triggered = true;
                break;

            case U_TURN:
                screen.angle += 180f;
                screen.addWaypoint(new Vector2(screen.headPos));
                trig.triggered = true;
                DLSkin.onPivotEvent(screen);
                break;

            default:
                break;
        }
    }

    // vice MASTER draw trigger
    public static void drawSingleTrigger(DancingLineScreen screen, DLTrigger trig) {
        if (trig.type == DLTrigger.Type.FINISH) {
            return;
        }

        if (trig.texturePath != null) { // tile obj
            Texture tex = screen.game.assets.get(trig.texturePath, Texture.class);
            float bobY = trig.hasRipples ? MathUtils.sin(screen.oceanStateTime * 2.5f + trig.ripplePhase) * 4.5f : 0f;
            float originX = trig.useCenterOrigin ? trig.width / 2f : 0f;
            float originY = trig.useCenterOrigin ? trig.height / 2f : 0f;

            boolean isSwimmingUnderwater = trig.moveSpeed > 0f && !trig.hasRipples;
            float swimWiggle = (isSwimmingUnderwater && trig.isAnimating)
                ? MathUtils.sin(screen.oceanStateTime * 4f + trig.ripplePhase) * 1.5f
                : 0f;

            if (trig.displayColor != null && trig.displayColor.a <= 0.005f) return; // Trong suốt hoàn toàn thì bỏ qua vẽ luôn

            screen.game.batch.setColor(trig.displayColor != null ? trig.displayColor : Color.WHITE);
            screen.game.batch.draw(tex, trig.x, trig.y + bobY, originX, originY, trig.width, trig.height,
                1f, 1f, trig.rotation + swimWiggle, 0, 0, tex.getWidth(), tex.getHeight(),
                trig.flipX, trig.flipY);
            screen.game.batch.setColor(Color.WHITE);

        } else if (trig.bounds != null) { // any polygons
            if (trig.type != DLTrigger.Type.OBSTACLE && trig.type != DLTrigger.Type.DECORATION && !screen.debugTriggers) {
                return;
            }

            screen.drawer.setColor(trig.displayColor != null ? trig.displayColor : Color.CLEAR_WHITE);
            Polygon p = trig.bounds;

            if (trig.width > 0 && trig.height > 0) { // box
                // 1. Vẽ màu nền đáy biển bình thường bằng ShapeDrawer
                screen.drawer.setColor(trig.displayColor);
                screen.drawer.filledRectangle(p.getX(), p.getY(),
                    trig.width, trig.height,
                    p.getRotation() * MathUtils.degreesToRadians);


                // if isCaustics = true draw additive caustics
                if (screen.isCausticsActive && trig.isCaustics && screen.causticsAnimation != null) {
                    TextureRegion currentFrame = screen.causticsAnimation.getKeyFrame(screen.oceanStateTime, true);
                    Texture caustTex = currentFrame.getTexture();

                    int srcW = Math.max(1, Math.round((trig.width / trig.causticsSize) * caustTex.getWidth()));
                    int srcH = Math.max(1, Math.round((trig.height / trig.causticsSize) * caustTex.getHeight()));

                    screen.game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
                    screen.game.batch.setColor(0.65f, 0.90f, 1f, trig.causticsAlpha);

                    screen.game.batch.draw(
                        caustTex,
                        trig.bounds.getX(), trig.bounds.getY(),
                        trig.width / 2f, trig.height / 2f,
                        trig.width, trig.height,
                        1f, 1f,
                        trig.bounds.getRotation(),
                        0, 0, srcW, srcH,
                        false, false
                    );

                    screen.game.batch.setColor(Color.WHITE);
                    screen.game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
                }
            } else { // polygon (3 or more)
                float[] verts = p.getTransformedVertices();
                if (verts.length >= 6) {
                    screen.drawer.filledPolygon(verts);
                }
            }
        }
    }

    // (shadow old)
//    public static void drawTriggerShadow(DancingLineScreen screen, DLTrigger trig) {
//        if (trig.texturePath != null) {
//            Texture tex = screen.game.assets.get(trig.texturePath, Texture.class);
//            float bobY = trig.hasRipples ? MathUtils.sin(screen.oceanStateTime * 2.5f + trig.ripplePhase) * 3f : 0f;
//            float originX = trig.useCenterOrigin ? trig.width / 2f : 0f;
//            float originY = trig.useCenterOrigin ? trig.height / 2f : 0f;
//
//            float alphaScale = (trig.displayColor != null) ? trig.displayColor.a : 1f;
//            if (alphaScale <= 0.005f) return;
//
//            screen.game.batch.setColor(0.04f, 0.12f, 0.16f, 0.28f * alphaScale);
//            screen.game.batch.draw(
//                tex,
//                trig.x + trig.shadowOffsetX, trig.y + trig.shadowOffsetY + bobY,
//                originX, originY,
//                trig.width, trig.height,
//                1f, 1f,
//                trig.rotation,
//                0, 0, tex.getWidth(), tex.getHeight(),
//                trig.flipX, trig.flipY
//            );
//            screen.game.batch.setColor(Color.WHITE);
//        } else if (trig.bounds != null) {
//            if (trig.type != Type.OBSTACLE && trig.type != Type.DECORATION && !screen.debugTriggers) {
//                return;
//            }
//            screen.drawer.setColor(SOLID_WATER_SHADOW);
//            Polygon p = trig.bounds;
//            if (trig.width > 0 && trig.height > 0) {
//                screen.drawer.filledRectangle(
//                    p.getX() + trig.shadowOffsetX, p.getY() + trig.shadowOffsetY,
//                    trig.width, trig.height,
//                    p.getRotation() * MathUtils.degreesToRadians
//                );
//            } else {
//                p.translate(trig.shadowOffsetX, trig.shadowOffsetY);
//                float[] verts = p.getTransformedVertices();
//                if (verts.length >= 6) {
//                    screen.drawer.filledPolygon(verts);
//                }
//                p.translate(-trig.shadowOffsetX, -trig.shadowOffsetY);
//            }
//        }
//    }

    // (shadow with FBO)
    // draw shadow FBO with mask (default white)
    public static void drawTriggerShadow(DancingLineScreen screen, DLTrigger trig,
                                         float r, float g, float b, float alpha) {
        float alphaScale = (trig.displayColor != null && !trig.displayColor.equals(Color.CLEAR))
            ? trig.displayColor.a
            : 1f;
        if (alphaScale <= 0.005f) return;

        if (trig.texturePath != null) {
            Texture tex = screen.game.assets.get(trig.texturePath, Texture.class);
            float bobY = trig.hasRipples ? MathUtils.sin(screen.oceanStateTime * 2.5f + trig.ripplePhase) * 3f : 0f;
            float originX = trig.useCenterOrigin ? trig.width / 2f : 0f;
            float originY = trig.useCenterOrigin ? trig.height / 2f : 0f;

            screen.game.batch.setColor(r, g, b, alpha * alphaScale);
            screen.game.batch.draw(
                tex,
                trig.x + trig.shadowOffsetX, trig.y + trig.shadowOffsetY + bobY,
                originX, originY,
                trig.width, trig.height,
                1f, 1f,
                trig.rotation,
                0, 0, tex.getWidth(), tex.getHeight(),
                trig.flipX, trig.flipY
            );
            screen.game.batch.setColor(Color.WHITE);
        } else if (trig.bounds != null) {
            if (trig.type != Type.OBSTACLE && trig.type != Type.DECORATION && !screen.debugTriggers) {
                return;
            }
            screen.drawer.setColor(r, g, b, alpha * alphaScale);
            Polygon p = trig.bounds;
            if (trig.width > 0 && trig.height > 0) {
                screen.drawer.filledRectangle(
                    p.getX() + trig.shadowOffsetX, p.getY() + trig.shadowOffsetY,
                    trig.width, trig.height,
                    p.getRotation() * MathUtils.degreesToRadians
                );
            } else {
                p.translate(trig.shadowOffsetX, trig.shadowOffsetY);
                float[] verts = p.getTransformedVertices();
                if (verts.length >= 6) {
                    screen.drawer.filledPolygon(verts);
                }
                p.translate(-trig.shadowOffsetX, -trig.shadowOffsetY);
            }
        }
    }

    // for terrestrial obj
    public static void drawShadowMaskPass(DancingLineScreen screen, int startIdx, int endIdx,
                                          float r, float g, float b, float alpha) {
        boolean hasAnyShadow = false;
        for (int j = startIdx; j < endIdx; j++) {
            DLTrigger t = screen.triggers.get(j);
            if (t.castShadow && !t.shadowUnderWater && t.type != Type.FINISH) {
                hasAnyShadow = true;
                break;
            }
        }
        if (!hasAnyShadow) return;

        screen.game.batch.flush();
        screen.shadowMaskFbo.begin();
        Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        screen.viewport.apply();

        // Khóa kênh Alpha theo công thức hợp nhất (Union) để không bao giờ bị thủng lỗ
        screen.game.batch.setBlendFunctionSeparate(
            GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA,
            GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA
        );
        for (int j = startIdx; j < endIdx; j++) {
            DLTrigger t = screen.triggers.get(j);
            if (t.castShadow && !t.shadowUnderWater && t.type != Type.FINISH) {
                drawTriggerShadow(screen, t, 1f, 1f, 1f, 1f);
            }
        }
        screen.game.batch.flush();
        screen.game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        screen.shadowMaskFbo.end();

        blitFbo(screen, screen.shadowMaskFbo, r, g, b, alpha, false);
    }

    // for part 4 (water scene)
    public static void drawWaterScenePass(DancingLineScreen screen, int underWaterStart, int waterSurfaceIdx,
                                          int waterGroupEnd, float r, float g, float b, float alpha) {
        // PASS 1: all bottom shadow (fish, turtles, lily pads) merges to 1 shadowMaskFbo
        boolean hasBottomShadow = false;
        for (int j = underWaterStart; j < waterGroupEnd; j++) {
            DLTrigger t = screen.triggers.get(j);
            if (t.castShadow && t.shadowUnderWater && t.type != Type.FINISH) {
                hasBottomShadow = true;
                break;
            }
        }
        if (hasBottomShadow) {
            screen.game.batch.flush();
            screen.shadowMaskFbo.begin();
            Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
            screen.viewport.apply();

            screen.game.batch.setBlendFunctionSeparate(
                GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA,
                GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA
            );
            for (int j = underWaterStart; j < waterGroupEnd; j++) {
                DLTrigger t = screen.triggers.get(j);
                if (t.castShadow && t.shadowUnderWater && t.type != Type.FINISH) {
                    drawTriggerShadow(screen, t, 1f, 1f, 1f, 1f);
                }
            }
            screen.game.batch.flush();
            screen.game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            screen.shadowMaskFbo.end();

            blitFbo(screen, screen.shadowMaskFbo, r, g, b, alpha, false);
        }

        // PASS 2: draw fish/lily pads to shadowFbo -> lily pad shadows to shadowMaskFbo -> project to fish/turtle bodies
        if (underWaterStart < waterSurfaceIdx) {
            // merge shadows of floating obj (lily pads, bridge?) to 1 mask
            boolean hasSurfaceShadow = false;
            for (int j = waterSurfaceIdx + 1; j < waterGroupEnd; j++) {
                DLTrigger t = screen.triggers.get(j);
                if (t.castShadow && t.shadowUnderWater && t.type != Type.FINISH) {
                    hasSurfaceShadow = true;
                    break;
                }
            }
            if (hasSurfaceShadow) {
                screen.game.batch.flush();
                screen.shadowMaskFbo.begin();
                Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
                Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
                screen.viewport.apply();

                screen.game.batch.setBlendFunctionSeparate(
                    GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA,
                    GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA
                );
                for (int j = waterSurfaceIdx + 1; j < waterGroupEnd; j++) {
                    DLTrigger t = screen.triggers.get(j);
                    if (t.castShadow && t.shadowUnderWater && t.type != Type.FINISH) {
                        drawTriggerShadow(screen, t, 1f, 1f, 1f, 1f);
                    }
                }
                screen.game.batch.flush();
                screen.shadowMaskFbo.end();
            }

            // underwater obj to shadowFbo (premultiplied alpha)
            screen.game.batch.flush();
            screen.shadowFbo.begin();
            Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
            screen.viewport.apply();

            screen.game.batch.setBlendFunctionSeparate(
                GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA,
                GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA
            );
            for (int j = underWaterStart; j < waterSurfaceIdx; j++) {
                drawSingleTrigger(screen, screen.triggers.get(j));
            }
            screen.game.batch.flush();

            // project to correct regions having fish/turtle bodies
            if (hasSurfaceShadow) {
                screen.game.batch.setBlendFunctionSeparate(
                    GL20.GL_DST_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA,
                    GL20.GL_ZERO, GL20.GL_ONE
                );
                int maskW = screen.shadowMaskFbo.getWidth();
                int maskH = screen.shadowMaskFbo.getHeight();
                Gdx.gl.glViewport(0, 0, maskW, maskH);
                screen.screenMatrix.setToOrtho2D(0, 0, maskW, maskH);
                screen.game.batch.setProjectionMatrix(screen.screenMatrix);

                screen.game.batch.setColor(r * alpha, g * alpha, b * alpha, alpha);
                screen.game.batch.draw(screen.shadowMaskFbo.getColorBufferTexture(), 0, 0, maskW, maskH, 0f, 0f, 1f, 1f);
                screen.game.batch.flush();

                screen.viewport.apply();
                screen.game.batch.setProjectionMatrix(screen.camera.combined);
            }

            screen.game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            screen.shadowFbo.end();

            // blit fish/turtle layer (premultiplied) to screen
            blitFbo(screen, screen.shadowFbo, 1f, 1f, 1f, 1f, true);
        }

        // PASS 3: draw above water surface
        drawSingleTrigger(screen, screen.triggers.get(waterSurfaceIdx));
    }

    private static void blitFbo(DancingLineScreen screen, com.badlogic.gdx.graphics.glutils.FrameBuffer fbo,
                                float r, float g, float b, float alpha, boolean isPremultiplied) {
        int fboW = fbo.getWidth();
        int fboH = fbo.getHeight();
        Gdx.gl.glViewport(0, 0, fboW, fboH);
        screen.screenMatrix.setToOrtho2D(0, 0, fboW, fboH);
        screen.game.batch.setProjectionMatrix(screen.screenMatrix);

        if (isPremultiplied) {
            screen.game.batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        } else {
            screen.game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }

        screen.game.batch.setColor(r, g, b, alpha);
        screen.game.batch.draw(fbo.getColorBufferTexture(), 0, 0, fboW, fboH, 0f, 0f, 1f, 1f);
        screen.game.batch.flush();

        screen.game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        screen.game.batch.setColor(Color.WHITE);
        screen.viewport.apply();
        screen.game.batch.setProjectionMatrix(screen.camera.combined);
    }

    // particle methods
    public static void startParticle(DancingLineScreen screen, String particleName) {
        String key = (particleName == null || particleName.isEmpty()) ? "fireflies" : particleName;
        DLParticle p = screen.particles.get(key);
        if (p != null) p.start();
    }

    public static void stopParticle(DancingLineScreen screen, String particleName) {
        String key = (particleName == null || particleName.isEmpty()) ? "fireflies" : particleName;
        DLParticle p = screen.particles.get(key);
        if (p != null) p.stop();
    }

    // animation methods
    public static void startAnimation(DancingLineScreen screen, String animName) {
        if (animName == null || animName.isEmpty()) return;

        for (int i = 0, n = screen.triggers.size; i < n; i++) {
            DLTrigger trig = screen.triggers.get(i);
            if (trig.moveSpeed > 0f && animName.equals(trig.animName)) {
                trig.isAnimating = true;
            }
        }
    }

    public static void stopAnimation(DancingLineScreen screen, String animName) {
        if (animName == null || animName.isEmpty()) return;

        for (int i = 0, n = screen.triggers.size; i < n; i++) {
            DLTrigger trig = screen.triggers.get(i);
            if (trig.moveSpeed > 0f && animName.equals(trig.animName)) {
                trig.isAnimating = false;
            }
        }
    }

    public static void updateMovingTriggers(DancingLineScreen screen, float delta) {
        for (int i = 0, n = screen.triggers.size; i < n; i++) {
            DLTrigger trig = screen.triggers.get(i);

            // change obj color?
            if (trig.isColorChanging) {
                trig.displayColor.lerp(trig.targetDisplayColor, Math.min(1f, delta * trig.colorChangeSpeed));
                if (Math.abs(trig.displayColor.r - trig.targetDisplayColor.r) < 0.002f
                    && Math.abs(trig.displayColor.g - trig.targetDisplayColor.g) < 0.002f
                    && Math.abs(trig.displayColor.b - trig.targetDisplayColor.b) < 0.002f
                    && Math.abs(trig.displayColor.a - trig.targetDisplayColor.a) < 0.002f) {
                    trig.displayColor.set(trig.targetDisplayColor);
                    trig.isColorChanging = false;
                }
            }

            if (trig.moveSpeed <= 0f || !trig.isAnimating) continue;

            float currentSpeed = trig.isTurning ? 0.65f*trig.moveSpeed : trig.moveSpeed;

            float moveRad = (trig.rotation + 90f) * MathUtils.degreesToRadians;
            trig.x += MathUtils.cos(moveRad) * currentSpeed * delta;
            trig.y += MathUtils.sin(moveRad) * currentSpeed * delta;

            if (trig.isTurning) {
                float turnStep = 120f * delta;
                if (trig.turnClockwise) {
                    trig.rotation -= turnStep;
                    if (trig.rotation <= trig.targetRotation) finishTurn(trig);
                } else {
                    trig.rotation += turnStep;
                    if (trig.rotation <= trig.targetRotation) finishTurn(trig);
                }
            } else if (trig.moveDistance > 0f) {
                if (Vector2.dst(trig.startX, trig.startY, trig.x, trig.y) >= trig.moveDistance) {
                    trig.isTurning = true;
                    trig.targetRotation = trig.turnClockwise ? (trig.rotation-180f) : (trig.rotation+180f);
                }
            }

            // updateSkin hitbox pos with obj
            if (trig.bounds != null) {
                trig.bounds.setPosition(trig.x, trig.y);
                trig.bounds.setRotation(trig.rotation);
            }
        }
    }

    private static void finishTurn(DLTrigger trig) {
        trig.rotation = (trig.targetRotation % 360f + 360f) % 360f; // normalize rotation to [0, 360)
        trig.isTurning = false;
        trig.startX = trig.x;
        trig.startY = trig.y;
    }

    // jump (fall) method
    public static void startJump(DancingLineScreen screen) {
        if (screen.isJumping) return;

        if (screen.currentSegment != null) {
            screen.currentSegment.add(new Vector2(screen.headPos));
        }
        screen.isJumping = true;

        DLSkin.onPivotEvent(screen);
    }

    public static void stopJump(DancingLineScreen screen) {
        if (!screen.isJumping) return;
        screen.isJumping = false;

        screen.currentSegment = new Array<>();
        screen.currentSegment.add(new Vector2(screen.headPos));
        screen.lineSegments.add(screen.currentSegment);

        screen.spawnLandingDust(screen.headPos.x, screen.headPos.y);
        DLSkin.onPivotEvent(screen);
    }

    // (water)
    public static void triggerWater(DancingLineScreen screen, float delaySeconds) {
        if (screen.isDrowning) return;
        startJump(screen);
        screen.isDrowning = true;
        screen.dieTimer = delaySeconds > 0 ? delaySeconds : 0.1f;

        DLSkin.onPivotEvent(screen);
    }

    // (sky)
    public static void triggerSky(DancingLineScreen screen, float delaySeconds) {
        if (screen.isFalling) return;
        startJump(screen);
        screen.isFalling = true;
        screen.dieTimer = delaySeconds > 0 ? delaySeconds : 0.1f;

        DLSkin.onPivotEvent(screen);
    }

    // ambient/environment
    public static void updateAmbientColor(DancingLineScreen screen, float delta) {
        if (!screen.currentColor.equals(screen.targetColor)) {
            screen.currentColor.lerp(screen.targetColor, delta * screen.colorTransitionSpeed);
        }
    }

    public static void drawAmbientOverlay(DancingLineScreen screen) {
        if (screen.currentColor.a <= 0.01f) return;

        float cos = Math.abs(MathUtils.cosDeg(screen.currentCamAngle));
        float sin = Math.abs(MathUtils.sinDeg(screen.currentCamAngle));
        float viewW = screen.camera.viewportWidth * screen.camera.zoom;
        float viewH = screen.camera.viewportHeight * screen.camera.zoom;

        float width = viewW * cos + viewH * sin;
        float height = viewW * sin + viewH * cos;
        float x = screen.camera.position.x - width / 2f;
        float y = screen.camera.position.y - height / 2f;

        screen.drawer.setColor(screen.currentColor);
        screen.drawer.filledRectangle(x, y, width, height);
    }

    public static void setEnvironmentColorInstant(DancingLineScreen screen, Color newColor) {
        screen.currentColor.set(newColor);
        screen.targetColor.set(newColor);
    }
    public static void setTargetEnvironmentColor(DancingLineScreen screen, Color newColor) {
        screen.targetColor.set(newColor);
    }
    public static void setTargetEnvironmentColor(DancingLineScreen screen, Color newColor, float speed) {
        screen.targetColor.set(newColor);
        screen.colorTransitionSpeed = speed;
    }

    // background
    public static void setBgColorInstant(DancingLineScreen screen, Color c) {
        screen.bgColor.set(c);
        screen.targetBgColor.set(c);
        screen.isBgColorTransitioning = false;
    }

    public static void setTargetBgColor(DancingLineScreen screen, Color c, float speed) {
        screen.targetBgColor.set(c);
        screen.bgColorSpeed = speed;
        screen.isBgColorTransitioning = true;
    }

    public static void setRoadColorInstant(DancingLineScreen screen, Color c) {
        screen.roadColor.set(c);
        screen.targetRoadColor.set(c);
    }

    public static void setTargetRoadColor(DancingLineScreen screen, Color c, float speed) {
        screen.targetRoadColor.set(c);
        screen.roadColorSpeed = speed;
    }

    public static void startSceneTransition(DancingLineScreen screen, Color startColor, Color endColor,
                                            float fadeIn, float hold, float fadeOut) {
        screen.transStartColor.set(startColor.r, startColor.g, startColor.b, 1f);
        screen.transEndColor.set(endColor.r, endColor.g, endColor.b, 1f);
        screen.transitionColor.set(startColor.r, startColor.g, startColor.b, 0f);

        screen.transFadeIn = Math.max(0.01f, fadeIn);
        screen.transHold = Math.max(0f, hold);
        screen.transFadeOut = Math.max(0.01f, fadeOut);
        screen.transitionTimer = 0f;
        screen.isTransitioning = true;
    }

    public static void updateSceneTransition(DancingLineScreen screen, float delta) {
        if (screen.isBgColorTransitioning) {
            screen.bgColor.lerp(screen.targetBgColor, Math.min(1f, delta * screen.bgColorSpeed));
            if (Math.abs(screen.bgColor.r - screen.targetBgColor.r) < 0.002f
                && Math.abs(screen.bgColor.g - screen.targetBgColor.g) < 0.002f
                && Math.abs(screen.bgColor.b - screen.targetBgColor.b) < 0.002f) {
                screen.bgColor.set(screen.targetBgColor);
                screen.isBgColorTransitioning = false;
            }
        }

        if (!screen.isTransitioning) return;

        screen.transitionTimer += delta;
        float total = screen.transFadeIn + screen.transHold + screen.transFadeOut;

        if (screen.transitionTimer <= screen.transFadeIn) {
            // phase 1: fog w/ old bg color
            float t = screen.transitionTimer / screen.transFadeIn;
            screen.transitionColor.set(
                screen.transStartColor.r,
                screen.transStartColor.g,
                screen.transStartColor.b,
                Interpolation.sineIn.apply(t)
            );
        } else if (screen.transitionTimer <= screen.transFadeIn + screen.transHold) {
            // phase 2: fog holds and transition to new bg color
            float t = (screen.transHold > 0f) ? (screen.transitionTimer - screen.transFadeIn) / screen.transHold : 1f;
            float smoothT = Interpolation.sine.apply(MathUtils.clamp(t, 0f, 1f));
            screen.transitionColor.r = MathUtils.lerp(screen.transStartColor.r, screen.transEndColor.r, smoothT);
            screen.transitionColor.g = MathUtils.lerp(screen.transStartColor.g, screen.transEndColor.g, smoothT);
            screen.transitionColor.b = MathUtils.lerp(screen.transStartColor.b, screen.transEndColor.b, smoothT);
            screen.transitionColor.a = 1f;
        } else if (screen.transitionTimer <= total) {
            // phase 3: fog slowly disappears
            float t = (screen.transitionTimer - screen.transFadeIn - screen.transHold) / screen.transFadeOut;
            screen.transitionColor.set(
                screen.transEndColor.r,
                screen.transEndColor.g,
                screen.transEndColor.b,
                1f - Interpolation.sineOut.apply(t)
            );
        } else {
            screen.transitionColor.a = 0f;
            screen.isTransitioning = false;
        }
    }

    public static void drawSceneTransition(DancingLineScreen screen) {
        if (!screen.isTransitioning || screen.transitionColor.a <= 0.005f) return;

        float cos = Math.abs(MathUtils.cosDeg(screen.currentCamAngle));
        float sin = Math.abs(MathUtils.sinDeg(screen.currentCamAngle));
        float viewW = screen.camera.viewportWidth * screen.camera.zoom;
        float viewH = screen.camera.viewportHeight * screen.camera.zoom;

        float width = viewW * cos + viewH * sin;
        float height = viewW * sin + viewH * cos;
        float x = screen.camera.position.x - width / 2f;
        float y = screen.camera.position.y - height / 2f;

        screen.drawer.setColor(screen.transitionColor);
        screen.drawer.filledRectangle(x, y, width, height);
    }
}
