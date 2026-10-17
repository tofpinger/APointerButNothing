package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;

public class DLLevelConverter {
    public static void exportToTiledJson(Array<Vector2> waypoints, FileHandle file) {
        Json json = new Json();

        // root
        JsonValue root = new JsonValue(JsonValue.ValueType.object);
        root.addChild("width", new JsonValue(100));
        root.addChild("height", new JsonValue(100));
        root.addChild("tilewidth", new JsonValue(32));
        root.addChild("tileheight", new JsonValue(32));
        root.addChild("orientation", new JsonValue("orthogonal"));

        // layers
        JsonValue layers = new JsonValue(JsonValue.ValueType.array);

        // Layer 1: waypoints
        JsonValue pathLayer = new JsonValue(JsonValue.ValueType.object);
        pathLayer.addChild("name", new JsonValue("PathLayer"));
        pathLayer.addChild("type", new JsonValue("objectgroup"));
        pathLayer.addChild("color", new JsonValue("#ff0000"));

        JsonValue pathObjects = new JsonValue(JsonValue.ValueType.array);
        JsonValue polylineObj = new JsonValue(JsonValue.ValueType.object);
        polylineObj.addChild("id", new JsonValue(1));
        polylineObj.addChild("name", new JsonValue("RecordedPath"));
        polylineObj.addChild("x", new JsonValue(0));
        polylineObj.addChild("y", new JsonValue(0));

        JsonValue polylinePoints = new JsonValue(JsonValue.ValueType.array);
        for (Vector2 pt : waypoints) {
            JsonValue point = new JsonValue(JsonValue.ValueType.object);
            point.addChild("x", new JsonValue(pt.x));
            point.addChild("y", new JsonValue(-pt.y)); // Tiled used downwards y coordinate
            polylinePoints.addChild(point);
        }

        polylineObj.addChild("polyline", polylinePoints);
        pathObjects.addChild(polylineObj);

        pathLayer.addChild("objects", pathObjects);

        // Layer 2: obstacles (empty)
        JsonValue obstacleLayer = new JsonValue(JsonValue.ValueType.object);
        obstacleLayer.addChild("name", new JsonValue("ObstacleLayer"));
        obstacleLayer.addChild("type", new JsonValue("objectgroup"));
        obstacleLayer.addChild("objects", new JsonValue(JsonValue.ValueType.array));

        // Combine 2 layers
        layers.addChild(pathLayer);
        layers.addChild(obstacleLayer);
        root.addChild("layers", layers);

        file.writeString(root.toJson(JsonWriter.OutputType.json), false);
    }

    public static void convertOldLevelToTiled(String oldJsonPath, String newTileJsonPath) {
        Json json = new Json();

        FileHandle oldFile = Gdx.files.internal(oldJsonPath);
        DLLevelData oldData = json.fromJson(DLLevelData.class, oldFile);

        FileHandle newFile = Gdx.files.local(newTileJsonPath);
        DLLevelConverter.exportToTiledJson(oldData.waypoints, newFile);

        Gdx.app.log("CONVERTER", "Converted successfully.");
    }
}
