package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;

public class DLSkin {
    public enum Type {
        NORMAL(null, 16f),
        POYNTING("textures/dancingline/skins/poynting_head.png", 24f);

        public final String headTexturePath;
        public final float headSize;

        Type(String headTexturePath, float headSize) {
            this.headTexturePath = headTexturePath;
            this.headSize = headSize;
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

        // currRadius = 0 if t=0 or t=1, maxRadius if t=0.5 (half sine)
        public float getCurrentRadius() {
            float progress = MathUtils.clamp(elapsed/duration, 0f, 1f);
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

    public static void updateSkin(DancingLineScreen screen, float delta) {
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
        screen.drawer.setColor(screen.lineColor);

        // Draw line trace through all segments
        for (Array<Vector2> segment : screen.lineSegments) {
            for (int i = 0; i < segment.size - 1; ++i) {
                screen.drawer.line(segment.get(i), segment.get(i+1), screen.lineWidth);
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

        // Connect from the last segment to the curr headPos
        if (!screen.isJumping && !screen.isDrowning && screen.currentSegment != null && screen.currentSegment.size > 0) {
            screen.drawer.line(screen.currentSegment.peek(), screen.headPos, screen.lineWidth);
        }

        // Draw small squares at waypoints (do not draw if drowned)
        if (!((screen.isDrowning || screen.isFalling) && screen.state == DancingLineScreen.GameState.GAME_OVER)) {
            screen.drawer.setColor(screen.lineColor);
            screen.drawer.filledRectangle(
                screen.headPos.x - screen.halfWidth, screen.headPos.y - screen.halfWidth,
                screen.lineWidth, screen.lineWidth,
                screen.angle * MathUtils.degreesToRadians
            );
        }


    }

    private static void drawPoynting(DancingLineScreen screen) {
        drawPoyntingTrail(screen);

        // Draw ring
        screen.drawer.setColor(screen.lineColor);
        for (PulseRing ring : screen.pulseRings) {
            float radius = ring.getCurrentRadius();
            if (radius > 0.5f) {
                screen.drawer.circle(ring.pos.x, ring.pos.y, radius, RING_THICKNESS);
            }
        }

        // Draw Poynting (arrow head)
        if (!((screen.isDrowning || screen.isFalling) && screen.state == DancingLineScreen.GameState.GAME_OVER)) {
            Texture headTex = screen.game.assets.get(screen.currentSkin.headTexturePath, Texture.class);
            float size = screen.currentSkin.headSize;
            float halfSize = size/2f;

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

    private static void drawPoyntingTrail(DancingLineScreen screen) {
        float accumulatedDist = 0f;
        screen.drawer.setColor(screen.lineColor);

        if (!screen.isJumping && !screen.isDrowning && !screen.isFalling && screen.currentSegment != null && screen.currentSegment.size > 0) {
            accumulatedDist = drawPoyntingEdgeReverse(screen, screen.currentSegment.peek(), screen.headPos, accumulatedDist);
            if (accumulatedDist >= MAX_TRAIL_LENGTH) return;
        } else if ((screen.isJumping || screen.isDrowning || screen.isFalling) && screen.currentSegment != null && screen.currentSegment.size > 0) {
            accumulatedDist += screen.headPos.dst(screen.currentSegment.peek());
            if (accumulatedDist >= MAX_TRAIL_LENGTH) return;
        }

        for (int s = screen.lineSegments.size - 1; s >= 0; --s) {
            Array<Vector2> segment = screen.lineSegments.get(s);
            if (segment.size == 0) continue;

            if (s < screen.lineSegments.size - 1) {
                Array<Vector2> nextSeg = screen.lineSegments.get(s+1);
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
                    screen.drawer.filledCircle(tip.x, tip.y, BIG_DOT_RADIUS*tipScale);
                }
            }

            for (int i = segment.size - 1; i > 0; --i) {
                Vector2 pStart = segment.get(i-1);
                Vector2 pEnd = segment.get(i);
                accumulatedDist = drawPoyntingEdgeReverse(screen, pStart, pEnd, accumulatedDist);
                if (accumulatedDist >= MAX_TRAIL_LENGTH) return;
            }
        }
    }

    private static float drawPoyntingEdgeReverse(DancingLineScreen screen, Vector2 pStart, Vector2 pEnd, float startDistFromHead) {
        float edgeLen = pStart.dst(pEnd);
        if (edgeLen <= 0.001f) return startDistFromHead;

        for (float d = DOT_SPACING; d <= edgeLen - DOT_SPACING*0.5f; d += DOT_SPACING) {
            float distFromHead = startDistFromHead + (edgeLen - d);
            if (distFromHead > MAX_TRAIL_LENGTH) continue;

            float scale = getTrailScale(distFromHead);
            if (scale > 0f) {
                float t = d/edgeLen;
                float x = MathUtils.lerp(pStart.x, pEnd.x, t);
                float y = MathUtils.lerp(pStart.y, pEnd.y, t);
                screen.drawer.filledCircle(x, y, SMALL_DOT_RADIUS*scale);
            }
        }

        float endDistFromHead = startDistFromHead + edgeLen;
        if (endDistFromHead <= MAX_TRAIL_LENGTH) {
            float scale = getTrailScale(endDistFromHead);
            if (scale > 0f) screen.drawer.filledCircle(pStart.x, pStart.y, BIG_DOT_RADIUS*scale);
        }

        return endDistFromHead;
    }

    private static float getTrailScale(float distFromHead) {
        if (distFromHead >= MAX_TRAIL_LENGTH) return 0f;

        float fadeStart = MAX_TRAIL_LENGTH - FADE_ZONE;
        if (distFromHead <= fadeStart) return 1f;
        return (MAX_TRAIL_LENGTH - distFromHead)/FADE_ZONE;
    }
}
