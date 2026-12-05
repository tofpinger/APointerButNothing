package com.tofpinger.apbn.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;

/** Hướng dẫn nhỏ ở đầu màn: ký hiệu phím, mô tả và độ mờ dùng chung cho hai game. */
public final class ControlHints extends Table {
    private final BitmapFont font;
    private final Texture pixel;

    public ControlHints(BitmapFont font, Texture pixel) {
        this.font = font;
        this.pixel = pixel;
        setTouchable(Touchable.disabled);
        setBackground(new TextureRegionDrawable(pixel).tint(new Color(0.025f, 0.04f, 0.07f, 0.7f)));
        pad(7f, 11f, 7f, 1f);
    }

    public ControlHints addHint(String key, String description) {
        add(keyCap(key)).minWidth(key.length() > 2 ? 64f : 26f).height(26f).padRight(5f);
        addDescription(description);
        return this;
    }

    private Label keyCap(String key) {
        Label.LabelStyle keyStyle = new Label.LabelStyle(font, new Color(0.75f, 0.95f, 1f, 1f));
        keyStyle.background = new TextureRegionDrawable(pixel).tint(new Color(0.12f, 0.19f, 0.25f, 1f));
        Label cap = new Label(key, keyStyle);
        cap.setAlignment(Align.center);
        cap.setFontScale(0.8f);
        return cap;
    }

    private void addDescription(String description) {
        Label text = new Label(description, new Label.LabelStyle(font, Color.WHITE));
        text.setFontScale(0.78f);
        add(text).padRight(10f);
    }

    public void updateVisibility(float elapsed, float duration) {
        setVisible(elapsed < duration);
        getColor().a = 0.82f * MathUtils.clamp((duration - elapsed) / 0.6f, 0f, 1f);
    }
}
