package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;

public class DLLevelData {
    public String musicPath;
    public float speed;
    public float roadWidth;
    public Array<Vector2> waypoints;

    public DLLevelData() {
        waypoints = new Array<>();
    }
}
