package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.MathUtils;

public class DLFog {
    public static Texture createFogRevealTexture(DancingLineScreen screen, int size) {
        Pixmap pixmap = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pixmap.setBlending(Pixmap.Blending.None);

        float center = size / 2f;
        float maxRadius = center - 4f; // Chừa viền 4px alpha = 1 tuyệt đối
        float innerRatio = 0.42f;      // Bán kính vùng lõi trong suốt hoàn toàn

        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = x - center;
                float dy = y - center;
                float distRatio = (float) Math.sqrt(dx * dx + dy * dy) / maxRadius;

                float alpha;
                if (distRatio <= innerRatio) {
                    alpha = 0f;
                } else if (distRatio >= 1f) {
                    alpha = 1f;
                } else {
                    float t = (distRatio - innerRatio) / (1f - innerRatio);
                    alpha = t * t * (3f - 2f * t); // Smoothstep để viền sương tan tự nhiên
                }

                pixmap.setColor(1f, 1f, 1f, alpha);
                pixmap.drawPixel(x, y);
            }
        }

        Texture tex = new Texture(pixmap);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        tex.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
        pixmap.dispose();
        return tex;
    }

    public static void updateFog(DancingLineScreen screen, float delta) {
        screen.currentBottomFogAlpha = MathUtils.lerp(screen.currentBottomFogAlpha, screen.targetBottomFogAlpha, delta * screen.fogTransitionSpeed);
        screen.currentTopFogAlpha = MathUtils.lerp(screen.currentTopFogAlpha, screen.targetTopFogAlpha, delta * screen.fogTransitionSpeed);
        screen.currentFogRadius = MathUtils.lerp(screen.currentFogRadius, screen.targetFogRadius, delta * screen.fogTransitionSpeed);

        if (Math.abs(screen.currentBottomFogAlpha - screen.targetBottomFogAlpha) < 0.003f) screen.currentBottomFogAlpha = screen.targetBottomFogAlpha;
        if (Math.abs(screen.currentTopFogAlpha - screen.targetTopFogAlpha) < 0.003f) screen.currentTopFogAlpha = screen.targetTopFogAlpha;
    }

    public static void drawBottomFog(DancingLineScreen screen) {
        if (screen.currentBottomFogAlpha <= 0.005f) return;

        float w = screen.camera.viewportWidth * screen.camera.zoom;
        float h = screen.camera.viewportHeight * screen.camera.zoom;
        screen.game.batch.setColor(1f, 1f, 1f, screen.currentBottomFogAlpha);
        screen.game.batch.draw(screen.whitePixelTexture, screen.camera.position.x - w / 2f, screen.camera.position.y - h / 2f, w, h);
        screen.game.batch.setColor(Color.WHITE);
    }

    public static void drawTopRevealFog(DancingLineScreen screen) {
        if (screen.currentTopFogAlpha <= 0.005f) return;

        float halfSize = screen.currentFogRadius / 0.42f;
        float quadSize = halfSize * 2f;

        // Tâm vùng quang sương bám theo đầu Line (nhích lên 60px để kịp nhìn trước khúc cua)
        float cx = screen.headPos.x;
        float cy = screen.headPos.y + 60f;

        float camLeft = screen.camera.position.x - (screen.camera.viewportWidth * screen.camera.zoom) / 2f;
        float camRight = screen.camera.position.x + (screen.camera.viewportWidth * screen.camera.zoom) / 2f;
        float camBottom = screen.camera.position.y - (screen.camera.viewportHeight * screen.camera.zoom) / 2f;
        float camTop = screen.camera.position.y + (screen.camera.viewportHeight * screen.camera.zoom) / 2f;

        float fogLeft = cx - halfSize;
        float fogRight = cx + halfSize;
        float fogBottom = cy - halfSize;
        float fogTop = cy + halfSize;

        screen.game.batch.setColor(1f, 1f, 1f, screen.currentTopFogAlpha);
        screen.game.batch.draw(screen.fogRevealTex, fogLeft, fogBottom, quadSize, quadSize);

        // Lấp kín 4 dải bao quanh khung texture (không chồng lấn để giữ nguyên độ mờ đồng nhất)
        if (fogTop < camTop) {
            screen.game.batch.draw(screen.whitePixelTexture, camLeft, fogTop, camRight - camLeft, camTop - fogTop);
        }
        if (fogBottom > camBottom) {
            screen.game.batch.draw(screen.whitePixelTexture, camLeft, camBottom, camRight - camLeft, fogBottom - camBottom);
        }
        if (fogLeft > camLeft) {
            float y0 = Math.max(camBottom, fogBottom);
            float y1 = Math.min(camTop, fogTop);
            if (y1 > y0) screen.game.batch.draw(screen.whitePixelTexture, camLeft, y0, fogLeft - camLeft, y1 - y0);
        }
        if (fogRight < camRight) {
            float y0 = Math.max(camBottom, fogBottom);
            float y1 = Math.min(camTop, fogTop);
            if (y1 > y0) screen.game.batch.draw(screen.whitePixelTexture, fogRight, y0, camRight - fogRight, y1 - y0);
        }

        screen.game.batch.setColor(Color.WHITE);
    }

    public static void setFog(DancingLineScreen screen, float bottomAlpha, float topAlpha, float clearRadius, float speed) {
        screen.targetBottomFogAlpha = bottomAlpha;
        screen.targetTopFogAlpha = topAlpha;
        screen.targetFogRadius = clearRadius;
        screen.fogTransitionSpeed = speed;
    }
}
