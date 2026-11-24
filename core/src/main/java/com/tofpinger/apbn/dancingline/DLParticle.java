package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.graphics.g2d.ParticleEffect;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public class DLParticle {
    private final ParticleEffect effect;
    private boolean isActive = false;
    private boolean followCamera = true;
    public boolean isBehind = false;

    public DLParticle(ParticleEffect template) {
        this.effect = new ParticleEffect(template);
        this.effect.allowCompletion();

        for (com.badlogic.gdx.graphics.g2d.ParticleEmitter emitter : effect.getEmitters()) {
            if (emitter.isBehind()) {
                this.isBehind = true;
                break;
            }
        }
    }

    public void start() {
        isActive = true;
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
    }

    public void draw(SpriteBatch batch) {
        if (!isActive && effect.isComplete()) return;
        effect.draw(batch);
    }

    public boolean isActive() {
        return isActive;
    }

    public void dispose() {
        effect.dispose();
    }
}
