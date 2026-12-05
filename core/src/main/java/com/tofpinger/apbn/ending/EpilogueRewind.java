package com.tofpinger.apbn.ending;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.FillViewport;
import com.tofpinger.apbn.dancingline.DLRewindSource;
import com.tofpinger.apbn.spacetouhou.STRewindSource;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Plays isolated snapshots backwards through the original games' renderers.
 * This is a staged memory sequence, not a recording of the user's inputs. */
final class EpilogueRewind implements Disposable {
    // Space, horizon, then three route memories: 9.7s before the 2.3s room repair.
    private static final float[] SHOT_SECONDS = {2.5f, 2.4f, 1.6f, 1.6f, 1.6f};
    private static final float[][] SPACE_WINDOWS = {
        {174f, 170f}
    };
    private static final float[][] ROUTE_WINDOWS = {
        {0.725f, 0.695f}, {0.49f, 0.46f}, {0.03f, 0f}
    };
    static final int SHOT_COUNT = SHOT_SECONDS.length;
    static final float DURATION = 9.7f;
    private final FillViewport viewport = new FillViewport(1280, 720);
    private final Texture pixel;
    private final Texture horizon;
    private final Texture[] closingSky = new Texture[12];
    private final ShapeDrawer shapes;
    private STRewindSource space;
    private DLRewindSource line;

    EpilogueRewind(SpriteBatch batch) {
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        pixel = new Texture(pixmap);
        pixmap.dispose();
        shapes = new ShapeDrawer(batch, new TextureRegion(pixel));
        horizon = new Texture(Gdx.files.internal("images/interlude/sea_edge_recolored.png"));
        for (int i = 0; i < closingSky.length; i++) {
            String frame = "images/interlude/sea_edge_crack_frames/frame_"
                    + (i < 10 ? "0" : "") + i + ".png";
            closingSky[i] = new Texture(Gdx.files.internal(frame));
        }
        try {
            space = new STRewindSource(batch, SPACE_WINDOWS);
            line = new DLRewindSource(batch, ROUTE_WINDOWS);
            resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        } catch (RuntimeException failure) {
            dispose();
            throw failure;
        }
    }

    void resize(int width, int height) {
        if (width <= 0 || height <= 0) return;
        viewport.update(width, height, true);
        if (space != null) space.resize(width, height);
        if (line != null) line.resize(width, height);
    }

    void draw(SpriteBatch batch, BitmapFont font, float seconds) {
        float time = MathUtils.clamp(seconds, 0, DURATION);
        // Brief repeated frames simulate a stalled system without delaying the render thread.
        float held = time > 1.85f && time < 2.00f ? 1.85f
                : time > 3.47f && time < 3.60f ? 3.47f
                : time > 5.48f && time < 5.61f ? 5.48f
                : time > 7.14f && time < 7.25f ? 7.14f
                : time > 8.84f && time < 8.96f ? 8.84f : time;
        float sampled = (float) Math.floor(held * 40f) / 40f;
        int shot = 0;
        float elapsed = sampled;
        while (shot < SHOT_COUNT - 1 && elapsed >= SHOT_SECONDS[shot]) elapsed -= SHOT_SECONDS[shot++];
        float local = MathUtils.clamp(elapsed / SHOT_SECONDS[shot], 0f, 1f);
        float color = batch.getPackedColor();
        if (shot == 0) {
            space.draw(batch, 0, MathUtils.lerp(SPACE_WINDOWS[0][0], SPACE_WINDOWS[0][1], local));
        } else if (shot == 1) {
            drawClosingHorizon(batch, local);
        } else {
            int cut = shot - 2;
            float[] window = ROUTE_WINDOWS[cut];
            line.draw(batch, cut, MathUtils.lerp(window[0], window[1], local));
        }
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        shapes.update();
        // Short black edits, displaced scan strips and duplicated pixels mimic decode errors.
        float edit = 1 - Math.min(smooth(local / 0.12f), smooth((1 - local) / 0.12f));
        shapes.setColor(0, 0, 0, edit * 0.78f);
        shapes.filledRectangle(0, 0, 1280, 720);
        // A translucent warning tint pulses over the memories without changing render speed.
        float warning = ((int) (time * 23f) % 19 < 2) ? 0.12f : 0.055f;
        shapes.setColor(0.95f, 0.06f, 0.10f, warning);
        shapes.filledRectangle(0, 0, 1280, 720);
        int glitch = (int)(time * 31f);
        if (glitch % 9 < 3) {
            for (int i = 0; i < 3; i++) {
                float y = (glitch * 73 + i * 179) % 720;
                if (i == 1) shapes.setColor(1f, 0.17f, 0.24f, 0.22f);
                else shapes.setColor(0.25f, 0.8f, 1f, 0.13f);
                shapes.filledRectangle((glitch * 41 + i * 137) % 650, y, 420, 2 + i * 3);
            }
        }
        float cutPulse = 0f;
        float cutTime = 0f;
        for (float shotSeconds : SHOT_SECONDS) {
            cutTime += shotSeconds;
            cutPulse = Math.max(cutPulse, 1f - smooth(Math.abs(time - cutTime) / 0.18f));
        }
        drawSignalNoise(glitch, cutPulse);
        shapes.setColor(0.78f, 0.94f, 1, 0.65f);
        shapes.filledTriangle(1160, 668, 1174, 677, 1174, 659);
        shapes.filledTriangle(1174, 668, 1188, 677, 1188, 659);
        float white = Math.max(1 - smooth(time / 0.8f), smooth((time - DURATION + 0.8f) / 0.8f));
        shapes.setColor(1, 1, 1, white);
        shapes.filledRectangle(0, 0, 1280, 720);
        batch.end();
        batch.setPackedColor(color);
    }

    private void drawSignalNoise(int frame, float cutPulse) {
        boolean lightBurst = frame % 13 < 4;
        int specks = cutPulse > 0f ? 22 + (int) (150f * cutPulse) : lightBurst ? 45 : 0;
        int bands = cutPulse > 0f ? 5 + (int) (21f * cutPulse) : lightBurst ? 6 : 0;
        float alpha = cutPulse > 0f ? 0.08f + 0.38f * cutPulse : 0.17f;
        for (int i = 0; i < specks; i++) {
            int hash = noiseHash(frame * 7919 + i * 104729);
            int second = noiseHash(hash + 524287);
            if (i % 5 == 0) shapes.setColor(0f, 0f, 0f, alpha);
            else if (i % 7 == 0) shapes.setColor(1f, 0.17f, 0.24f, alpha);
            else shapes.setColor(1f, 1f, 1f, alpha);
            shapes.filledRectangle(hash % 1280, second % 720,
                    2 + (hash >>> 12) % 7, 1 + (second >>> 11) % 4);
        }
        for (int i = 0; i < bands; i++) {
            int hash = noiseHash(frame * 15427 + i * 8191);
            int second = noiseHash(hash + 65537);
            shapes.setColor(i % 3 == 0 ? 0f : 1f, i % 3 == 0 ? 0f : 1f,
                    i % 3 == 0 ? 0f : 1f, alpha * 0.75f);
            shapes.filledRectangle(hash % 500, second % 720,
                    260 + (hash >>> 13) % 700, 1 + (second >>> 12) % 4);
        }
    }

    private static int noiseHash(int value) {
        value ^= value >>> 16;
        value *= 0x7feb352d;
        value ^= value >>> 15;
        value *= 0x846ca68b;
        return (value ^ value >>> 16) & 0x7fffffff;
    }

    private void drawClosingHorizon(SpriteBatch batch, float progress) {
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        batch.setColor(Color.WHITE);
        batch.draw(horizon, 0, 0, 1280, 720);
        int frame = Math.min(closingSky.length - 1,
                Math.max(0, Math.round((1f - progress) * (closingSky.length - 1))));
        batch.draw(closingSky[frame], 0, 0, 1280, 720);
        batch.end();
    }

    private static float smooth(float value) {
        float t = MathUtils.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public void dispose() {
        if (space != null) space.dispose();
        if (line != null) line.dispose();
        space = null;
        line = null;
        for (Texture frame : closingSky) if (frame != null) frame.dispose();
        horizon.dispose();
        pixel.dispose();
    }
}
