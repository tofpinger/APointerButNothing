package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;

public class DLSkin {
    public enum Type {
        NORMAL(null, 16f, null, null),
        POYNTING(
            "textures/dancingline/skins/poynting_head.png",
            24f,
            new Color(0.70f, 0.96f, 1.0f, 1f), // Màu cố định của dot trail & pulse ring
            Color.valueOf("29B6F6")  // Màu hào quang glow ở đầu mũi tên
        );

        public final String headTexturePath;
        public final float headSize;
        public final Color fixedTrailColor;
        public final Color glowColor;

        Type(String headTexturePath, float headSize, Color fixedTrailColor, Color glowColor) {
            this.headTexturePath = headTexturePath;
            this.headSize = headSize;
            this.fixedTrailColor = fixedTrailColor;
            this.glowColor = glowColor;
        }

        public boolean hasCustomHead() {
            return headTexturePath != null;
        }
    }

    public static class PulseRing {
        public final Vector2 pos = new Vector2();
        public float elapsed = 0f;
        public final float maxRadius;
        public final float duration;

        public PulseRing(float x, float y, float maxRadius, float duration) {
            this.pos.set(x, y);
            this.maxRadius = maxRadius;
            this.duration = duration;
        }

        public void update(float delta) {
            elapsed += delta;
        }

        public boolean isFinished() {
            return elapsed >= duration;
        }

        public float getCurrentRadius() {
            float progress = MathUtils.clamp(elapsed / duration, 0f, 1f);
            return maxRadius * MathUtils.sin(MathUtils.PI * progress);
        }
    }

    private static final float MAX_TRAIL_LENGTH = 1400f;
    private static final float FADE_ZONE = 220f;
    private static final float DOT_SPACING = 28f;
    private static final float SMALL_DOT_RADIUS = 5f;
    private static final float BIG_DOT_RADIUS = 7.5f;
    private static final float RING_MAX_RADIUS = 15f;
    private static final float RING_DURATION = 0.75f;
    private static final float RING_THICKNESS = 5f;
    private static final float HEAD_HALO_SCALE = 2.0f;
    private static final float HEAD_OUTLINE_SCALE = 1.24f;
    private static final float TRAIL_GLOW_SCALE = 2.9f;

    private static float skinAnimTime = 0f;

    /** Tạo texture quầng sáng tròn chuyển sắc mượt để vẽ glow */
    public static Texture createGlowTexture(int size) {
        Pixmap pixmap = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float center = size / 2f;

        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = (x + 0.5f - center) / center;
                float dy = (y + 0.5f - center) / center;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);

                float alpha = 0f;
                if (dist < 1f) {
                    float falloff = 1f - dist;
                    alpha = falloff * falloff; // Suy giảm bậc hai cho quầng sáng êm, không lộ viền đĩa
                }
                pixmap.setColor(1f, 1f, 1f, alpha);
                pixmap.drawPixel(x, y);
            }
        }

        Texture tex = new Texture(pixmap);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pixmap.dispose();
        return tex;
    }

    private static Color getActiveColor(DancingLineScreen screen) {
        return (screen.currentSkin.fixedTrailColor != null)
            ? screen.currentSkin.fixedTrailColor
            : screen.lineColor;
    }

    public static void updateSkin(DancingLineScreen screen, float delta) {
        skinAnimTime += delta;

        for (int i = screen.pulseRings.size - 1; i >= 0; i--) {
            PulseRing ring = screen.pulseRings.get(i);
            ring.update(delta);
            if (ring.isFinished()) {
                screen.pulseRings.removeIndex(i);
            }
        }
    }

    public static void onPivotEvent(DancingLineScreen screen) {
        if (screen.currentSkin == Type.POYNTING) {
            screen.pulseRings.add(new PulseRing(screen.headPos.x, screen.headPos.y, RING_MAX_RADIUS, RING_DURATION));
        }
    }

    public static void draw(DancingLineScreen screen) {
        if (screen.currentSkin == Type.POYNTING) {
            drawPoynting(screen);
        } else {
            drawNormal(screen);
        }
    }

    public static void drawNormal(DancingLineScreen screen) {
        Color activeColor = getActiveColor(screen);
        screen.drawer.setColor(activeColor);

        for (Array<Vector2> segment : screen.lineSegments) {
            for (int i = 0; i < segment.size - 1; ++i) {
                screen.drawer.line(segment.get(i), segment.get(i + 1), screen.lineWidth);
            }
            for (int i = 0; i < segment.size; i++) {
                Vector2 p = segment.get(i);
                screen.drawer.filledRectangle(
                    p.x - screen.halfWidth, p.y - screen.halfWidth,
                    screen.lineWidth, screen.lineWidth,
                    45f * MathUtils.degreesToRadians
                );
            }
        }

        if (!screen.isJumping && !screen.isDrowning && screen.currentSegment != null && screen.currentSegment.size > 0) {
            screen.drawer.line(screen.currentSegment.peek(), screen.headPos, screen.lineWidth);
        }

        if (!((screen.isDrowning || screen.isFalling) && screen.state == DancingLineScreen.GameState.GAME_OVER)) {
            screen.drawer.setColor(activeColor);
            screen.drawer.filledRectangle(
                screen.headPos.x - screen.halfWidth, screen.headPos.y - screen.halfWidth,
                screen.lineWidth, screen.lineWidth,
                screen.angle * MathUtils.degreesToRadians
            );
        }
    }

    private static void drawPoynting(DancingLineScreen screen) {
        Color activeColor = getActiveColor(screen);

        // 1a. Pass 1: Vẽ lớp glow mềm dưới chân dot trail (1 lần bật Additive cho toàn bộ trail)
        if (screen.poyntingGlowTex != null) {
            Color glow = (screen.currentSkin.glowColor != null) ? screen.currentSkin.glowColor : activeColor;
            screen.game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            drawPoyntingTrail(screen, glow, true);
            screen.game.batch.setColor(Color.WHITE);
            screen.game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }

        // 1b. Pass 2: Vẽ các chấm tròn sắc nét đè lên tâm glow
        drawPoyntingTrail(screen, activeColor, false);

        // 2. Vẽ các vòng xung nhịp khi tap
        screen.drawer.setColor(activeColor);
        for (PulseRing ring : screen.pulseRings) {
            float radius = ring.getCurrentRadius();
            if (radius > 0.5f) {
                screen.drawer.circle(ring.pos.x, ring.pos.y, radius, RING_THICKNESS);
            }
        }

        // 3. Vẽ hào quang + đầu mũi tên Poynting (giữ nguyên như cũ)
        if (!((screen.isDrowning || screen.isFalling) && screen.state == DancingLineScreen.GameState.GAME_OVER)) {
            Texture headTex = screen.game.assets.get(screen.currentSkin.headTexturePath, Texture.class);
            float size = screen.currentSkin.headSize;
            float halfSize = size / 2f;

            Color glow = screen.currentSkin.glowColor;
            if (glow != null && screen.poyntingGlowTex != null) {
                float pulse = 0.5f + 0.5f * MathUtils.sin(skinAnimTime * 5.0f);
                float haloSize = size * (HEAD_HALO_SCALE + 0.25f * pulse);
                float halfHalo = haloSize / 2f;

                screen.game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);

                screen.game.batch.setColor(glow.r, glow.g, glow.b, 0.42f + 0.12f * pulse);
                screen.game.batch.draw(
                    screen.poyntingGlowTex,
                    screen.headPos.x - halfHalo,
                    screen.headPos.y - halfHalo,
                    haloSize,
                    haloSize
                );

                screen.game.batch.setColor(glow.r, glow.g, glow.b, 0.35f);
                screen.game.batch.draw(
                    headTex,
                    screen.headPos.x - halfSize, screen.headPos.y - halfSize,
                    halfSize, halfSize,
                    size, size,
                    HEAD_OUTLINE_SCALE, HEAD_OUTLINE_SCALE,
                    screen.angle - 90f,
                    0, 0, headTex.getWidth(), headTex.getHeight(),
                    false, false
                );

                screen.game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            }

            screen.game.batch.setColor(Color.WHITE);
            screen.game.batch.draw(
                headTex,
                screen.headPos.x - halfSize, screen.headPos.y - halfSize,
                halfSize, halfSize,
                size, size,
                1f, 1f,
                screen.angle - 90f,
                0, 0, headTex.getWidth(), headTex.getHeight(),
                false, false
            );
        }
    }

    private static void drawPoyntingTrail(DancingLineScreen screen, Color color, boolean isGlowPass) {
        float accumulatedDist = 0f;
        if (!isGlowPass) {
            screen.drawer.setColor(color);
        }

        if (!screen.isJumping && !screen.isDrowning && !screen.isFalling && screen.currentSegment != null && screen.currentSegment.size > 0) {
            accumulatedDist = drawPoyntingEdgeReverse(screen, color, screen.currentSegment.peek(), screen.headPos, accumulatedDist, isGlowPass);
            if (accumulatedDist >= MAX_TRAIL_LENGTH) return;
        } else if ((screen.isJumping || screen.isDrowning || screen.isFalling) && screen.currentSegment != null && screen.currentSegment.size > 0) {
            accumulatedDist += screen.headPos.dst(screen.currentSegment.peek());
            if (accumulatedDist >= MAX_TRAIL_LENGTH) return;
        }

        for (int s = screen.lineSegments.size - 1; s >= 0; --s) {
            Array<Vector2> segment = screen.lineSegments.get(s);
            if (segment.size == 0) continue;

            if (s < screen.lineSegments.size - 1) {
                Array<Vector2> nextSeg = screen.lineSegments.get(s + 1);
                if (nextSeg.size > 0) {
                    accumulatedDist += segment.peek().dst(nextSeg.first());
                    if (accumulatedDist >= MAX_TRAIL_LENGTH) break;
                }
            }

            boolean isCompletedSegment = (s < screen.lineSegments.size - 1) || screen.isJumping || screen.isDrowning || screen.isFalling;
            if (isCompletedSegment) {
                float tipScale = getTrailScale(accumulatedDist);
                if (tipScale > 0f) {
                    Vector2 tip = segment.peek();
                    drawTrailDot(screen, color, tip.x, tip.y, BIG_DOT_RADIUS, tipScale, isGlowPass);
                }
            }

            for (int i = segment.size - 1; i > 0; --i) {
                Vector2 pStart = segment.get(i - 1);
                Vector2 pEnd = segment.get(i);
                accumulatedDist = drawPoyntingEdgeReverse(screen, color, pStart, pEnd, accumulatedDist, isGlowPass);
                if (accumulatedDist >= MAX_TRAIL_LENGTH) return;
            }
        }
    }

    private static float drawPoyntingEdgeReverse(DancingLineScreen screen, Color color, Vector2 pStart, Vector2 pEnd, float startDistFromHead, boolean isGlowPass) {
        float edgeLen = pStart.dst(pEnd);
        if (edgeLen <= 0.001f) return startDistFromHead;

        for (float d = DOT_SPACING; d <= edgeLen - DOT_SPACING * 0.5f; d += DOT_SPACING) {
            float distFromHead = startDistFromHead + (edgeLen - d);
            if (distFromHead > MAX_TRAIL_LENGTH) continue;

            float scale = getTrailScale(distFromHead);
            if (scale > 0f) {
                float t = d / edgeLen;
                float x = MathUtils.lerp(pStart.x, pEnd.x, t);
                float y = MathUtils.lerp(pStart.y, pEnd.y, t);
                drawTrailDot(screen, color, x, y, SMALL_DOT_RADIUS, scale, isGlowPass);
            }
        }

        float endDistFromHead = startDistFromHead + edgeLen;
        if (endDistFromHead <= MAX_TRAIL_LENGTH) {
            float scale = getTrailScale(endDistFromHead);
            if (scale > 0f) {
                drawTrailDot(screen, color, pStart.x, pStart.y, BIG_DOT_RADIUS, scale, isGlowPass);
            }
        }

        return endDistFromHead;
    }

    private static void drawTrailDot(DancingLineScreen screen, Color color, float x, float y, float baseRadius, float scale, boolean isGlowPass) {
        if (isGlowPass) {
            float glowRadius = baseRadius * TRAIL_GLOW_SCALE * scale;
            float diameter = glowRadius * 2f;
            screen.game.batch.setColor(color.r, color.g, color.b, 0.28f * scale);
            screen.game.batch.draw(
                screen.poyntingGlowTex,
                x - glowRadius,
                y - glowRadius,
                diameter,
                diameter
            );
        } else {
            screen.drawer.filledCircle(x, y, baseRadius * scale);
        }
    }

    private static float getTrailScale(float distFromHead) {
        if (distFromHead >= MAX_TRAIL_LENGTH) return 0f;

        float fadeStart = MAX_TRAIL_LENGTH - FADE_ZONE;
        if (distFromHead <= fadeStart) return 1f;
        return (MAX_TRAIL_LENGTH - distFromHead) / FADE_ZONE;
    }
}
