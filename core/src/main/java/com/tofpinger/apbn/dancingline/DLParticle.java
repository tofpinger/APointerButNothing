package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.graphics.g2d.ParticleEffect;
import com.badlogic.gdx.graphics.g2d.ParticleEmitter;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.Pool;

public class DLParticle implements Pool.Poolable {
    private final ParticleEffect effect;
    private boolean isActive = false;
    private boolean followCamera = true;
    public boolean isBehind = false;

    public DLParticle(ParticleEffect template) {
        this.effect = new ParticleEffect(template);
        this.effect.allowCompletion();

        for (ParticleEmitter emitter : effect.getEmitters()) {
            if (emitter.isBehind()) {
                this.isBehind = true;
                break;
            }
        }
    }

    public void start() {
        this.followCamera = true;
        this.isActive = true;
        effect.start();
    }

    // for oneshot particle (dust...)
    public void playAt(float x, float y) {
        this.followCamera = false;
        this.isActive = true;
        effect.setPosition(x, y);
        effect.start();
    }

    public void stop() {
        isActive = false;
        effect.allowCompletion(); // allow particle finish before stop
    }

    public void update(float delta, float camX, float camY) {
        if (!isActive && effect.isComplete()) return;

        if (followCamera) {
            effect.setPosition(camX, camY);
        }
        effect.update(delta);

        // if oneshot, turn off active when finish
        if (effect.isComplete()) isActive = false;
    }

    public void draw(SpriteBatch batch) {
        if (!isActive && effect.isComplete()) return;
        effect.draw(batch);
    }

    public boolean isActive() {
        return isActive;
    }

    public boolean isFinished() {
        return !isActive && effect.isComplete();
    }

    @Override
    public void reset() {
        this.isActive = false;
        this.followCamera = true;
        effect.reset(false);
    }

    public void dispose() {
        effect.dispose();
    }
}
