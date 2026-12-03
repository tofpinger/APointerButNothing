package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Polygon;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;

public class DLTrigger {

    public enum Type {
        OBSTACLE,
        FINISH,
        DECORATION,
        CHANGE_LINE_COLOR,
        CHANGE_BACKGROUND_COLOR,
        CHANGE_ROAD_COLOR,
        CHANGE_AMBIENT_OVERLAY,

        START_PARTICLE,
        STOP_PARTICLE,
        START_ANIMATION,
        STOP_ANIMATION,
        START_JUMP,
        STOP_JUMP,
        START_OCEAN,
        STOP_OCEAN,
        START_FOG,
        STOP_FOG,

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
    public float causticsSize = 360f;
    public float causticsAlpha = 0.25f;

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
                }
                trig.triggered = true;
                break;

            case OBSTACLE:
                screen.state = DancingLineScreen.GameState.GAME_OVER;
                screen.speed = 0f;
                if (screen.bgm != null) screen.bgm.stop();
                screen.deathSound.play(1f, 1f, 0f);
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
                    screen.roadColor = trig.colorParam;
                }
                trig.triggered = true;
                break;

            case CHANGE_AMBIENT_OVERLAY:
                if (trig.colorParam != null) {
                    float transitionSpeed = trig.floatParam > 0 ? trig.floatParam : 1.2f;
                    screen.setTargetEnvironmentColor(trig.colorParam, transitionSpeed);
                }
                trig.triggered = true;
                break;

            case CHANGE_BACKGROUND_COLOR:
                if (trig.colorParam != null) {
                    screen.bgColor = trig.colorParam;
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

    public static void triggerWater(DancingLineScreen screen, float delaySeconds) {
        if (screen.isDrowning) return;
        startJump(screen);
        screen.isDrowning = true;
        screen.dieTimer = delaySeconds > 0 ? delaySeconds : 0.1f;

        DLSkin.onPivotEvent(screen);
    }

    public static void triggerSky(DancingLineScreen screen, float delaySeconds) {
        if (screen.isFalling) return;
        startJump(screen);
        screen.isFalling = true;
        screen.dieTimer = delaySeconds > 0 ? delaySeconds : 0.1f;

        DLSkin.onPivotEvent(screen);
    }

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

            screen.game.batch.setColor(Color.WHITE);
            screen.game.batch.draw(tex, trig.x, trig.y + bobY, originX, originY, trig.width, trig.height,
                1f, 1f, trig.rotation + swimWiggle, 0, 0, tex.getWidth(), tex.getHeight(),
                trig.flipX, trig.flipY);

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


                // 2. Nếu có bật isCaustics, phủ thêm lớp vân tụ quang hòa trộn Additive lên trên
                if (trig.isCaustics && screen.causticsAnimation != null) {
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
            } else { // polygon/triangle
                float[] verts = p.getTransformedVertices();
                if (verts.length == 6) {
                    screen.drawer.filledTriangle(verts[0], verts[1], verts[2], verts[3], verts[4], verts[5]);
                }
            }
        }
    }

    public static void drawTriggerShadow(DancingLineScreen screen, DLTrigger trig) {
        if (trig.texturePath != null) {
            Texture tex = screen.game.assets.get(trig.texturePath, Texture.class);
            float bobY = trig.hasRipples ? MathUtils.sin(screen.oceanStateTime * 2.5f + trig.ripplePhase) * 3f : 0f;
            float originX = trig.useCenterOrigin ? trig.width / 2f : 0f;
            float originY = trig.useCenterOrigin ? trig.height / 2f : 0f;

            screen.game.batch.setColor(0.04f, 0.12f, 0.16f, 0.28f);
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
            screen.drawer.setColor(SOLID_WATER_SHADOW);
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
                if (verts.length == 6) {
                    screen.drawer.filledTriangle(verts[0], verts[1], verts[2], verts[3], verts[4], verts[5]);
                }
                p.translate(-trig.shadowOffsetX, -trig.shadowOffsetY);
            }
        }
    }

    public static void updateMovingTriggers(DancingLineScreen screen, float delta) {
        for (int i = 0, n = screen.triggers.size; i < n; i++) {
            DLTrigger trig = screen.triggers.get(i);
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
}
