package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Polygon;
import com.badlogic.gdx.math.Vector2;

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
        START_JUMP,
        STOP_JUMP,
        CHANGE_SPEED,
        CAMERA_ZOOM,
        CAMERA_TILT,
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
                    screen.runtimeWaypoints.add(new Vector2(screen.headPos));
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

//            case CAMERA_ZOOM:
//                if (trig.floatParam > 0) {
//                    screen.targetCameraZoom = trig.floatParam;
//                }
//                trig.triggered = true;
//                break;

            case START_PARTICLE:
                screen.isParticleActive = true;
                if (screen.firefliesEffect != null) screen.firefliesEffect.start();
                trig.triggered = true;
                break;

            case STOP_PARTICLE:
                screen.isParticleActive = false;
                if (screen.firefliesEffect != null) screen.firefliesEffect.allowCompletion();
                trig.triggered = true;
                break;

            case START_JUMP:
                screen.isJumping = true;
                trig.triggered = true;
                break;

            case STOP_JUMP:
                screen.isJumping = false;
                trig.triggered = true;
                break;

            case U_TURN:
                screen.angle += 180f;
                screen.runtimeWaypoints.add(new Vector2(screen.headPos));
                trig.triggered = true;
                break;

            default:
                break;
        }
    }
}
