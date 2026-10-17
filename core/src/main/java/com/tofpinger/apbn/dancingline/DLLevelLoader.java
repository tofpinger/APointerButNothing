package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Polygon;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

public class DLLevelLoader {
    public static class LevelResult {
        public Array<Vector2> waypoints = new Array<>();
        public Array<DLTrigger> triggers = new Array<>();
    }

    public static Color parseTiledColor(String tiledHex) {
        if (tiledHex.startsWith("#")) {
            tiledHex = tiledHex.substring(1);
        }

        if (tiledHex.length() == 6) {           // RRGGBB?
            return Color.valueOf(tiledHex);
        }

        String alpha = tiledHex.substring(0,2); // AARRGGBB?
        String rgb = tiledHex.substring(2,8);
        tiledHex = rgb + alpha;
        return Color.valueOf(tiledHex);
    }

    public static LevelResult loadTiledJson(String internalPath) {
        LevelResult result = new LevelResult();
        FileHandle file = Gdx.files.internal(internalPath);
        JsonReader reader = new JsonReader();
        JsonValue root = reader.parse(file);

        float layerOffsetX = 0f;
        float layerOffsetY = 0f;

        // calculate mapHeight
        float mapHeight = root.getFloat("height", 100) * root.getFloat("tileheight", 32);
        if (root.has("properties")) {
            for (JsonValue prop : root.get("properties")) {
                if ("mapHeight".equals(prop.getString("name"))) {
                    mapHeight = prop.getFloat("value");
                }
            }
        }

        for (JsonValue layer : root.get("layers")) {
            String layerName = layer.getString("name", "");

            layerOffsetX = layer.getFloat("offsetx", 0f);
            layerOffsetY = layer.getFloat("offsety", 0f);

            // PathLayer
            if ("PathLayer".equals(layerName) && layer.has("objects")) {
                for (JsonValue obj : layer.get("objects")) {
                    if (obj.has("polyline")) {
                        float objX = obj.getFloat("x") + layerOffsetX;
                        float objY = obj.getFloat("y") + layerOffsetY;

                        for (JsonValue point : obj.get("polyline")) {
                            float px = objX + point.getFloat("x");
                            float py = objY + point.getFloat("y");

                            float xGame = px;
                            float yGame = mapHeight - py;
                            result.waypoints.add(new Vector2(xGame, yGame));
                        }
                    }
                }
            }

            // ObstacleLayer
            if ("ObstacleLayer".equals(layerName) && layer.has("objects")) {
                for (JsonValue obj : layer.get("objects")) {
                    float objX = obj.getFloat("x") + layerOffsetX;
                    float objY = obj.getFloat("y") + layerOffsetY;

                    // trigger type
                    String typeStr = obj.getString("class", obj.getString("type", "OBSTACLE"));
                    DLTrigger.Type type = "FINISH".equalsIgnoreCase(typeStr) ? DLTrigger.Type.FINISH : DLTrigger.Type.OBSTACLE;

                    // color set
                    Color color = Color.WHITE;

                    if (obj.has("properties")) {
                        for (JsonValue prop : obj.get("properties")) {
                            if ("color".equals(prop.getString("name"))) {
                                color = parseTiledColor(prop.getString("value"));
                            }
                        }
                    }

                    DLTrigger trig;

                    if (obj.has("polygon")) {// polygon?
                        JsonValue points = obj.get("polygon");
                        float[] verts = new float[2*points.size];

                        int idx = 0;
                        for (JsonValue pt : points) {
                            float px = objX + pt.getFloat("x");
                            float py = mapHeight - (objY + pt.getFloat("y"));
                            verts[idx] = px; ++idx;
                            verts[idx] = py; ++idx;
                        }

                        Polygon poly = new Polygon(verts);
                        trig = new DLTrigger(type, poly);
                        trig.width = 0; trig.height = 0;
                    } else {       // box?
                        float width = obj.getFloat("width", 30f);
                        float height = obj.getFloat("height", 30f);
                        float rotation = obj.getFloat("rotation", 0f);

                        // center obj conversion
                        float rotRad = MathUtils.degreesToRadians * (-rotation); // do he toa do trong Tiled la clockwise

                        float halfW = width / 2f;
                        float halfH = height / 2f;

                        float centerX = objX + halfW*MathUtils.cos(rotRad) + halfH*MathUtils.sin(rotRad);
                        float centerY = (mapHeight-objY) + halfW*MathUtils.sin(rotRad) - halfH*MathUtils.cos(rotRad);

                        trig = DLTrigger.createBox(type, centerX, centerY, width, height, -rotation);
                    }

                    trig.displayColor = color;
                    result.triggers.add(trig);
                }
            }
        }

        return result;
    }
}
