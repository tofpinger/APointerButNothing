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
        if (tiledHex == null || tiledHex.isEmpty()) {
            return new Color(Color.CLEAR);
        }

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
                    DLTrigger.Type type;
                    try {
                        type = DLTrigger.Type.valueOf(typeStr.toUpperCase());
                    } catch (IllegalArgumentException e) {
                        type = DLTrigger.Type.OBSTACLE; // Fallback nếu gán sai tên type
                    }

                    // color set
                    String texturePath = null;
                    boolean hasCustomColor = false;
                    Color displayColor = new Color(Color.CLEAR);
                    Color colorParam = null;
                    float floatParam = 0f;

                    // camera init
                    float targetCamZoom = 1.0f;
                    float camZoomSpeed = 2.0f;
                    float targetCamAngle = 0f;
                    float camRotateSpeed = 2.0f;
                    float startMusicTime = 0f;

                    // ripple init
                    boolean hasRipples = false;

                    // particle init
                    String particleName = "";

                    // shadow init
                    boolean castShadow = false;
                    float shadowOffsetX = 32f;
                    float shadowOffsetY = -40f;
                    boolean isWaterSurface = false;
                    boolean shadowUnderWater = false;

                    // fog init
                    float bottomAlpha = 0.50f;
                    float topAlpha = 0.92f;
                    float fogRadius = 240f;

                    // animation init
                    String animName = "";
                    // (move)
                    float moveSpeed = 0f;
                    float moveDistance = 0f;
                    boolean turnClockwise = true;

                    // caustics init
                    boolean isCaustics = false;
                    float causticsSize = 360f;
                    float causticsAlpha = 0.25f;

                    // scene transition init
                    Color startColor = null;
                    Color endColor = null;
                    float fadeInDuration = 0.6f;
                    float holdDuration = 0.15f;
                    float fadeOutDuration = 0.8f;

                    // change obj color init
                    String objName = obj.getString("name", "");
                    String targetName = "";

                    if (obj.has("properties")) {
                        for (JsonValue prop : obj.get("properties")) {
                            String propName = prop.getString("name", "");

                            if ("color".equals(propName)) {
                                displayColor = parseTiledColor(prop.getString("value"));
                                hasCustomColor = true;
                            } else if ("colorParam".equals(propName)) {
                                colorParam = parseTiledColor(prop.getString("value"));
                            } else if ("texture".equals(propName)) {
                                texturePath = prop.getString("value");
                            } else if ("floatParam".equals(propName) || "value".equals(propName) || "speed".equals(propName) || "zoom".equals(propName)) {
                                floatParam = prop.getFloat("value", 0f);
                            } else if ("targetCamZoom".equals(propName)) {
                                targetCamZoom = prop.getFloat("value", 1.0f);
                            } else if ("camZoomSpeed".equals(propName)) {
                                camZoomSpeed = prop.getFloat("value", 2.0f);
                            } else if ("targetCamAngle".equals(propName)) {
                                targetCamAngle = prop.getFloat("value", 0f);
                            } else if ("camRotateSpeed".equals(propName)) {
                                camRotateSpeed = prop.getFloat("value", 2.0f);
                            } else if ("startMusicTime".equals(propName)) {
                                startMusicTime = prop.getFloat("value", 0f);
                            } else if ("hasRipples".equals(propName)) {
                                hasRipples = prop.getBoolean("value", false);
                            } else if ("particle".equals(propName) || "particleName".equals(propName)) {
                                particleName = prop.getString("value", "");
                            } else if ("castShadow".equals(propName)) {
                                castShadow = prop.getBoolean("value", false);
                            } else if ("shadowOffsetX".equals(propName)) {
                                shadowOffsetX = prop.getFloat("value", 32f);
                            } else if ("shadowOffsetY".equals(propName)) {
                                shadowOffsetY = prop.getFloat("value", -40f);
                            } else if ("bottomAlpha".equals(propName)) {
                                bottomAlpha = prop.getFloat("value", 0.50f);
                            } else if ("topAlpha".equals(propName)) {
                                topAlpha = prop.getFloat("value", 0.92f);
                            } else if ("fogRadius".equals(propName)) {
                                fogRadius = prop.getFloat("value", 240f);
                            } else if ("moveSpeed".equals(propName)) {
                                moveSpeed = prop.getFloat("value", 0f);
                            } else if ("moveDistance".equals(propName)) {
                                moveDistance = prop.getFloat("value", 0f);
                            } else if ("turnClockwise".equals(propName)) {
                                turnClockwise = prop.getBoolean("value", true);
                            } else if ("anim".equals(propName) || "animName".equals(propName)) {
                                animName = prop.getString("value", "");
                            } else if ("isWaterSurface".equals(propName)) {
                                isWaterSurface = prop.getBoolean("value", false);
                            } else if ("shadowUnderWater".equals(propName)) {
                                shadowUnderWater = prop.getBoolean("value", false);
                            } else if ("isCaustics".equals(propName)) {
                                isCaustics = prop.getBoolean("value", false);
                            } else if ("causticsSize".equals(propName)) {
                                causticsSize = prop.getFloat("value", 360f);
                            } else if ("causticsAlpha".equals(propName)) {
                                causticsAlpha = prop.getFloat("value", 0.25f);
                            } else if ("fadeInDuration".equals(propName)) {
                                fadeInDuration = prop.getFloat("value", 0.6f);
                            } else if ("holdDuration".equals(propName)) {
                                holdDuration = prop.getFloat("value", 0.15f);
                            } else if ("fadeOutDuration".equals(propName)) {
                                fadeOutDuration = prop.getFloat("value", 0.8f);
                            } else if ("startColor".equals(propName)) {
                                startColor = parseTiledColor(prop.getString("value"));
                            } else if ("endColor".equals(propName)) {
                                endColor = parseTiledColor(prop.getString("value"));
                            } else if ("targetName".equals(propName)) {
                                targetName = prop.getString("value", "");
                            }
                        }
                    }

                    // if no colorParam, take displayColor as colorParam
                    if (colorParam == null && !displayColor.equals(Color.CLEAR)) {
                        colorParam = displayColor;
                    }

                    DLTrigger trig;

                    if (obj.has("gid") || texturePath != null) {   // tile object?
                        float width = obj.getFloat("width", 30f);
                        float height = obj.getFloat("height", 30f);
                        float rotation = obj.getFloat("rotation", 0f);

                        // parse gid to get flip
                        boolean flipX = false;
                        boolean flipY = false;
                        if (obj.has("gid")) {
                            long rawGid = obj.getLong("gid", 0L);
                            flipX = (rawGid & 0x80000000L) != 0;
                            flipY = (rawGid & 0x40000000L) != 0;
                        }

                        float xGame = objX;
                        float yGame = mapHeight - objY;

                        trig = new DLTrigger(type, texturePath, xGame, yGame, width, height, -rotation);
                        trig.flipX = flipX;
                        trig.flipY = flipY;

                        // if this trig has animation move
                        if (moveSpeed > 0f) {
                            trig.moveSpeed = moveSpeed;
                            trig.moveDistance = moveDistance;
                            trig.turnClockwise = turnClockwise;
                            trig.isAnimating = (animName == null || animName.isEmpty());

                            float rad = trig.rotation * MathUtils.degreesToRadians;
                            float cx = trig.x + (width / 2f) * MathUtils.cos(rad) - (height / 2f) * MathUtils.sin(rad);
                            float cy = trig.y + (width / 2f) * MathUtils.sin(rad) + (height / 2f) * MathUtils.cos(rad);

                            trig.x = cx - width / 2f;
                            trig.y = cy - height / 2f;
                            trig.startX = trig.x;
                            trig.startY = trig.y;
                            trig.useCenterOrigin = true;
                        }

                        if (type != DLTrigger.Type.DECORATION) {
                            float halfW = width / 2f;
                            float halfH = height / 2f;
                            float rotRad = MathUtils.degreesToRadians * (-rotation);

                            float centerX = xGame + halfW * MathUtils.cos(rotRad) - halfH * MathUtils.sin(rotRad);
                            float centerY = yGame + halfW * MathUtils.sin(rotRad) + halfH * MathUtils.cos(rotRad);

                            trig.bounds = DLTrigger.createBox(type, centerX, centerY, width, height, -rotation).bounds;
                        }

                        if (!hasCustomColor) {
                            displayColor = new Color(Color.WHITE);
                        }
                    }

                    else if (obj.has("polygon")) {// polygon?
                        JsonValue points = obj.get("polygon");
                        float[] verts = new float[2*points.size];

                        int idx = 0;
                        for (JsonValue pt : points) {
                            float px = objX + pt.getFloat("x");
                            float py = mapHeight - (objY + pt.getFloat("y"));
                            verts[idx++] = px;
                            verts[idx++] = py;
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

                    trig.displayColor = new Color(displayColor);
                    trig.colorParam = colorParam;
                    trig.floatParam = floatParam;

                    trig.targetCamZoom = targetCamZoom;
                    trig.camZoomSpeed = camZoomSpeed;
                    trig.targetCamAngle = targetCamAngle;
                    trig.camRotateSpeed = camRotateSpeed;
                    trig.startMusicTime = startMusicTime;

                    trig.hasRipples = hasRipples;

                    trig.particleName = particleName;

                    trig.castShadow = castShadow;
                    trig.shadowOffsetX = shadowOffsetX;
                    trig.shadowOffsetY = shadowOffsetY;
                    trig.isWaterSurface = isWaterSurface;
                    trig.shadowUnderWater = shadowUnderWater;

                    trig.bottomAlpha = bottomAlpha;
                    trig.topAlpha = topAlpha;
                    trig.fogRadius = fogRadius;
                    trig.animName = animName;

                    trig.isCaustics = isCaustics;
                    trig.causticsSize = causticsSize;
                    trig.causticsAlpha = causticsAlpha;

                    trig.startColor = startColor;
                    trig.endColor = endColor;
                    trig.fadeInDuration = fadeInDuration;
                    trig.holdDuration = holdDuration;
                    trig.fadeOutDuration = fadeOutDuration;

                    trig.name = objName;
                    trig.targetName = targetName;
                    if (trig.displayColor != null) {
                        trig.initialDisplayColor.set(trig.displayColor);
                    }

                    result.triggers.add(trig);
                }
            }
        }

        return result;
    }
}
