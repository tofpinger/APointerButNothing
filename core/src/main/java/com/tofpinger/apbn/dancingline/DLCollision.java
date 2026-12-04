package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Polygon;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;

public class DLCollision {
    public static void checkCollisions(DancingLineScreen screen) {
        for (DLTrigger trig : screen.triggers) {
            if (trig.bounds == null || trig.type == DLTrigger.Type.DECORATION || trig.type == DLTrigger.Type.START_POS) {
                continue;
            }

            Polygon poly = trig.bounds; // ???
            // AABB
            Rectangle collideZone = new Rectangle(
                Math.min(screen.prevHeadPos.x, screen.headPos.x) - 10, Math.min(screen.prevHeadPos.y, screen.headPos.y) - 10,
                Math.abs(screen.headPos.x - screen.prevHeadPos.x) + 20, Math.abs(screen.headPos.y - screen.prevHeadPos.y) + 20);
            if (!poly.getBoundingRectangle().overlaps(collideZone)) {
                continue; // khong o gan thi ko can ktra
            }

            boolean isHit = Intersector.intersectSegmentPolygon(screen.prevHeadPos, screen.headPos, poly);
            if (!isHit && poly.contains(screen.headPos)) {
                isHit = true;
            }
            if (isHit) {
                if (trig.type == DLTrigger.Type.OBSTACLE) {
                    Vector2 hitPoint = getIntersectionPoint(screen.prevHeadPos, screen.headPos, poly);
                    if (hitPoint != null) {
                        screen.headPos.set(hitPoint);
                    }
                    DLTrigger.handleTrigCollide(screen, trig);
                    break; // stop the loop cuz died
                }
                else {
                    DLTrigger.handleTrigCollide(screen, trig);
                }
            }
        }
    }

    private static Vector2 getIntersectionPoint(Vector2 p1, Vector2 p2, Polygon poly) {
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
}
