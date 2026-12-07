package com.tofpinger.apbn.audio;

import com.badlogic.gdx.audio.Sound;

/** Một tiếng ngắn: Screen nạp Sound, lớp này theo dõi instance để pause và áp dụng thanh SFX.
 * Âm thanh trong AssetManager vẫn do ứng dụng sở hữu; stop không giải phóng asset. */
public final class SoundEffect {
    private final GameAudio audio;
    private final GameAudio.Clip clip;
    private final Sound sound;
    private long instance = -1L;

    public SoundEffect(GameAudio audio, GameAudio.Clip clip, Sound sound) {
        this.audio = audio;
        this.clip = clip;
        this.sound = sound;
    }

    public void play() {
        stop();
        instance = sound.play(audio.volume(clip));
    }

    public void update() {
        if (instance >= 0L) sound.setVolume(instance, audio.volume(clip));
    }

    public void pause() { if (instance >= 0L) sound.pause(instance); }
    public void resume() { update(); if (instance >= 0L) sound.resume(instance); }
    public void stop() { if (instance >= 0L) sound.stop(instance); instance = -1L; }
}
