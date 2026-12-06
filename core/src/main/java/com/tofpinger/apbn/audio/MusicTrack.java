package com.tofpinger.apbn.audio;

import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;

/** Điều khiển một stream nhạc/hiệu ứng dài, với fade và pause. AssetManager sở hữu Music.
 * Screen gọi update bằng delta gameplay: mở menu không làm chạy tiếp fade hoặc đổi cue.
 */
public final class MusicTrack implements Disposable {
    private final GameAudio audio;
    private final GameAudio.Clip clip;
    private final Music music;
    private float level = 1f;
    private float fadeStart, fadeTarget, fadeTime, fadeDuration;
    private boolean fading, stopAfterFade, paused, resumePlayback;
    private boolean interrupted, interruptedPlayback;

    public MusicTrack(GameAudio audio, GameAudio.Clip clip, Music music) {
        this.audio = audio;
        this.clip = clip;
        this.music = music;
        applyVolume();
    }

    /** Bắt đầu từ đầu file; fade chỉ đổi volume, không trì hoãn đồng hồ nhạc/chart. */
    public void play(boolean looping, float fadeSeconds) {
        stop();
        music.setLooping(looping);
        setLevel(fadeSeconds > 0f ? 0f : 1f);
        music.play();
        if (fadeSeconds > 0f) fadeTo(1f, fadeSeconds, false);
    }

    public void fadeOut(float seconds) {
        if (stopAfterFade || !music.isPlaying() && !resumePlayback && !interruptedPlayback) return;
        fadeTo(0f, seconds, true);
    }

    public void setLevel(float value) {
        fading = stopAfterFade = false;
        level = MathUtils.clamp(value, 0f, 1f);
        applyVolume();
    }

    public void fadeToLevel(float value, float seconds) {
        fadeTo(MathUtils.clamp(value, 0f, 1f), seconds, false);
    }

    /** Ngắt tiếng bằng cách giữ nhịp phát, không tua/giải mã lại stream; độc lập với menu pause. */
    public void setInterrupted(boolean value) {
        if (interrupted == value) return;
        interrupted = value;
        if (value) {
            interruptedPlayback = music.isPlaying() || paused && resumePlayback;
            if (music.isPlaying()) music.pause();
        } else {
            if (interruptedPlayback && !paused) music.play();
            interruptedPlayback = false;
        }
    }

    public void update(float delta) {
        if (!paused && fading) {
            fadeTime = Math.min(fadeDuration, fadeTime + Math.max(0f, delta));
            float t = fadeTime / fadeDuration;
            level = MathUtils.lerp(fadeStart, fadeTarget, t * t * (3f - 2f * t));
            if (fadeTime >= fadeDuration) {
                fading = false;
                if (stopAfterFade) stop();
            }
        }
        applyVolume(); // Áp dụng cả thay đổi Settings, không chỉ lúc fade.
    }

    public void pause() {
        if (paused) return;
        paused = true;
        resumePlayback = music.isPlaying() || interruptedPlayback;
        if (music.isPlaying()) music.pause();
    }

    public void resume() {
        if (!paused) return;
        paused = false;
        applyVolume();
        if (resumePlayback && !interrupted) music.play();
        resumePlayback = false;
    }

    public void stop() {
        music.stop();
        paused = resumePlayback = fading = stopAfterFade = interrupted = interruptedPlayback = false;
        level = 0f;
        applyVolume();
    }

    @Override
    public void dispose() { stop(); }

    private void fadeTo(float target, float seconds, boolean stopAtEnd) {
        fadeStart = level;
        fadeTarget = target;
        fadeTime = 0f;
        fadeDuration = Math.max(0f, seconds);
        stopAfterFade = stopAtEnd;
        fading = fadeDuration > 0f;
        if (!fading) {
            level = target;
            if (stopAtEnd) stop();
        }
        applyVolume();
    }

    private void applyVolume() { music.setVolume(audio.volume(clip) * level); }
}
