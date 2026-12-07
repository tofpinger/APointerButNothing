package com.tofpinger.apbn.interlude;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.tofpinger.apbn.APointerButNothing;

/** Ký ức Chương III cho đoạn rewind: dùng đúng ảnh và bộ vẽ nứt/glow/luồng tối hiện tại.
 * Không tạo screen tương tác, không phát SFX và không thay đổi dữ liệu chơi. */
public final class HorizonRewindSource implements Disposable {
    private final FitViewport viewport = new FitViewport(1920, 1080);
    private final Sprite sea, cursor;
    private final Texture pixel;
    private final HorizonVisuals visuals;

    public HorizonRewindSource(APointerButNothing game) {
        Texture backdrop = game.assets.get("textures/story/interlude/sea_edge_recolored.png", Texture.class);
        sea = new Sprite(backdrop);
        float scale = Math.max(1920f / backdrop.getWidth(), 1080f / backdrop.getHeight());
        sea.setBounds((1920 - backdrop.getWidth() * scale) * 0.5f,
            (1080 - backdrop.getHeight() * scale) * 0.5f,
            backdrop.getWidth() * scale, backdrop.getHeight() * scale);
        Texture pointer = game.assets.get("textures/story/poynting_cursor.png", Texture.class);
        cursor = new Sprite(pointer);
        float cursorScale = Math.min(72f / pointer.getWidth(), 96f / pointer.getHeight());
        cursor.setSize(pointer.getWidth() * cursorScale, pointer.getHeight() * cursorScale);
        cursor.setOriginCenter();
        Pixmap map = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        map.setColor(Color.WHITE);
        map.fill();
        pixel = new Texture(map);
        map.dispose();
        String crack = "textures/story/interlude/sea_edge_crack_frames/frame_11.png";
        try {
            visuals = new HorizonVisuals(game.batch, pixel, game.assets.get(crack, Texture.class), crack);
        } catch (RuntimeException failure) {
            pixel.dispose();
            throw failure;
        }
    }

    public void resize(int width, int height) {
        if (width > 0 && height > 0) viewport.update(width, height, true);
    }

    // Luồng tối rút về khe → Poynting trở lại mặt biển → từng nhánh nứt tự khép lại.
    public void draw(SpriteBatch batch, float progress) {
        float p = MathUtils.clamp(progress, 0f, 1f);
        float riftX = sea.getX() + sea.getWidth() * 0.5f;
        float riftY = sea.getY() + sea.getHeight() * 0.72f;
        float returnToSea = smooth((p - 0.10f) / 0.40f);
        float crack = 1f - smooth((p - 0.30f) / 0.55f);
        float dark = 0.82f * (1f - smooth(p / 0.36f));
        cursor.setCenter(MathUtils.lerp(riftX, 960f, returnToSea),
            MathUtils.lerp(riftY, 424f + MathUtils.sin((1f - p) * 9f) * 8f, returnToSea));
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        Gdx.gl.glClearColor(0.012f, 0.014f, 0.025f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        batch.setColor(Color.WHITE);
        batch.begin();
        sea.draw(batch);
        visuals.drawSkyCrack(batch, sea.getX(), sea.getY(), sea.getWidth(), sea.getHeight(), crack);
        visuals.drawPoynting(batch, cursor, smooth(p / 0.20f));
        visuals.drawDarkFlood(batch, pixel, riftX, riftY, dark);
        visuals.drawSpaceStars(batch, smooth((dark - 0.40f) / 0.42f));
        batch.end();
        batch.setColor(Color.WHITE);
    }

    private static float smooth(float value) {
        float p = MathUtils.clamp(value, 0f, 1f);
        return p * p * (3f - 2f * p);
    }

    @Override
    public void dispose() {
        visuals.dispose();
        pixel.dispose();
    }
}
