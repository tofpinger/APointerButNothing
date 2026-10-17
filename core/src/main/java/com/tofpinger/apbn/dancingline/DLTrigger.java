package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Polygon;

public class DLTrigger {

    public enum Type {
        OBSTACLE,
        FINISH,
        SPEED_UP,
        CAMERA_TILT,
        U_TURN
    }

    public Type type;
    public Polygon bounds;
    public Color displayColor = Color.CORAL;
    public float customValue;

    public float width = 0;
    public float height = 0;

    public DLTrigger(Type type, Polygon bounds) {
        this.type = type;
        this.bounds = bounds;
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
}
