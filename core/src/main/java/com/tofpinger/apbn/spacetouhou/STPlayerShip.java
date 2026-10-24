package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.tofpinger.apbn.APointerButNothing;

public class STPlayerShip {
    public Vector2 pos = new Vector2();
    public float speed = 400f;
    public float width = 64f;
    public float height = 64f;
    public float hitboxRadius = 25f;
    private Texture texture;

    private float invincibleTimer = 0f;
    private final float INVINCIBLE_DURATION = 1.5f;

    public STPlayerShip(float startX, float startY, Texture texture) {
        this.pos.set(startX, startY);
        this.texture = texture;
    }

    public void update(float delta) {
        if (Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT)) {
            pos.x -= speed * delta;
        }
        if (Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) {
            pos.x += speed * delta;
        }
        if (Gdx.input.isKeyPressed(Input.Keys.W) || Gdx.input.isKeyPressed(Input.Keys.UP)) {
            pos.y += speed * delta;
        }
        if (Gdx.input.isKeyPressed(Input.Keys.S) || Gdx.input.isKeyPressed(Input.Keys.DOWN)) {
            pos.y -= speed * delta;
        }

        // avoid getting out of screen
        pos.x = MathUtils.clamp(pos.x, width/2f, (float) APointerButNothing.V_WIDTH - width/2f);
        pos.y = MathUtils.clamp(pos.y, height/2f, (float) APointerButNothing.V_HEIGHT - height/2f);

        if (invincibleTimer > 0f) {
            invincibleTimer = Math.max(invincibleTimer - delta, 0f);
        }
    }

    public boolean isInvincible() {
        return invincibleTimer > 0f;
    }
    public void triggerInvincibility() {
        invincibleTimer = INVINCIBLE_DURATION;
    }

    public void draw(SpriteBatch batch) {
        if (isInvincible() && (int)(invincibleTimer * 15) % 2 == 0) {
            return; // skip this frame for flash effect
        }
        batch.draw(texture, pos.x - width/2f, pos.y - height/2f, width, height);
    }

    public void setPosition(float posX, float posY) {
        this.pos.set(posX, posY);
    }
}
