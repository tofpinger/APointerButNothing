package com.tofpinger.apbn.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.ScreenUtils;

import java.nio.IntBuffer;

/** Khung 16:9 dùng chung ở độ phân giải thật: chụp đúng vùng chơi và giữ các mép ngoài màu đen.
 * Chỉ che mép sau khi Screen vẽ xong, để không cắt nhầm framebuffer của shader. */
public final class GameFrame {
    private static final IntBuffer SCISSOR_BOUNDS = BufferUtils.newIntBuffer(4);

    private GameFrame() {}

    public static int width(int width, int height) {
        return Math.round(Math.min(width / 1280f, height / 720f) * 1280f);
    }

    public static int height(int width, int height) {
        return Math.round(Math.min(width / 1280f, height / 720f) * 720f);
    }

    public static boolean contains(int x, int y) {
        int width = Gdx.graphics.getWidth(), height = Gdx.graphics.getHeight();
        int frameWidth = width(width, height), frameHeight = height(width, height);
        int left = (width - frameWidth) / 2, top = (height - frameHeight) / 2;
        return x >= left && x < left + frameWidth && y >= top && y < top + frameHeight;
    }

    public static TextureRegion capture() {
        int width = Gdx.graphics.getBackBufferWidth(), height = Gdx.graphics.getBackBufferHeight();
        int frameWidth = width(width, height), frameHeight = height(width, height);
        return ScreenUtils.getFrameBufferTexture((width - frameWidth) / 2, (height - frameHeight) / 2,
                frameWidth, frameHeight);
    }

    public static void clearBars() {
        int width = Gdx.graphics.getBackBufferWidth(), height = Gdx.graphics.getBackBufferHeight();
        int frameWidth = width(width, height), frameHeight = height(width, height);
        if (frameWidth == width && frameHeight == height) return;
        int left = (width - frameWidth) / 2, bottom = (height - frameHeight) / 2;
        boolean scissorEnabled = Gdx.gl.glIsEnabled(GL20.GL_SCISSOR_TEST);
        if (scissorEnabled) {
            SCISSOR_BOUNDS.clear();
            Gdx.gl.glGetIntegerv(GL20.GL_SCISSOR_BOX, SCISSOR_BOUNDS);
        }
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        clear(0, 0, left, height);
        clear(left + frameWidth, 0, width - left - frameWidth, height);
        clear(left, 0, frameWidth, bottom);
        clear(left, bottom + frameHeight, frameWidth, height - bottom - frameHeight);
        if (scissorEnabled) {
            Gdx.gl.glScissor(SCISSOR_BOUNDS.get(0), SCISSOR_BOUNDS.get(1),
                    SCISSOR_BOUNDS.get(2), SCISSOR_BOUNDS.get(3));
        } else Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
    }

    private static void clear(int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        Gdx.gl.glScissor(x, y, width, height);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
    }
}
