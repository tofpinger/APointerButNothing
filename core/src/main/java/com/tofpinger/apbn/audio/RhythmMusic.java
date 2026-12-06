package com.tofpinger.apbn.audio;

import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.tofpinger.apbn.audio.GameAudio.Clip;
import com.tofpinger.apbn.settings.GameSettings;

/** Đồng bộ stream nhạc với thời gian chart của DL/Touhou, không dịch vị trí các event.
 * Offset dương chờ trước khi phát; offset âm bắt đầu sớm trong file. Khi chỉnh lúc pause,
 * chỉ seek nhạc khi tiếp tục, giữ nguyên trạng thái gameplay và vị trí chart.
 */
public final class RhythmMusic implements Disposable {
    private final Music music;
    private final GameAudio audio;
    private final GameSettings settings;
    private final Clip clip;
    private float chartTime, level = 1f;
    private int offsetMs;
    private boolean active, waiting, paused, completed, resumePlayback;

    public RhythmMusic(Music music, GameAudio audio, GameSettings settings, Clip clip) {
        this.music = music;
        this.audio = audio;
        this.settings = settings;
        this.clip = clip;
    }

    public void play(float chartSeconds) {
        stop();
        active = true;
        chartTime = Math.max(0f, chartSeconds);
        offsetMs = settings.getOffsetMs();
        music.setOnCompletionListener(ignored -> completed = true);
        music.setLooping(false);
        synchronize();
    }

    public float update(float delta) {
        if (active && !paused) {
            if (settings.getOffsetMs() != offsetMs) {
                offsetMs = settings.getOffsetMs();
                synchronize();
            }
            if (waiting || completed) chartTime += Math.max(0f, delta);
            else chartTime = Math.max(chartTime, music.getPosition() + offsetMs / 1000f);
            if (waiting && chartTime >= offsetMs / 1000f) synchronize();
        }
        applyVolume();
        return chartTime;
    }

    public void setLevel(float value) {
        level = MathUtils.clamp(value, 0f, 1f);
        applyVolume();
    }

    public void pause() {
        if (paused) return;
        if (active && !waiting && !completed) chartTime = Math.max(chartTime, music.getPosition() + offsetMs / 1000f);
        paused = true;
        resumePlayback = music.isPlaying();
        if (resumePlayback) music.pause();
    }

    public void resume() {
        if (!paused) return;
        paused = false;
        if (active && settings.getOffsetMs() != offsetMs) {
            offsetMs = settings.getOffsetMs();
            synchronize();
        } else if (resumePlayback) {
            applyVolume();
            music.play();
        }
        resumePlayback = false;
    }

    public void stop() {
        active = waiting = paused = completed = resumePlayback = false;
        music.stop();
    }

    @Override
    public void dispose() {
        stop();
        music.setOnCompletionListener(null);
    }

    private void synchronize() {
        float position = chartTime - offsetMs / 1000f;
        music.stop();
        completed = false;
        waiting = position < 0f;
        if (waiting) return;
        music.setVolume(0f); // Không phát buffer ở đầu bài trong lúc seek.
        music.play();
        if (position > 0f) music.setPosition(position);
        applyVolume();
    }

    private void applyVolume() { music.setVolume(audio.volume(clip) * level); }
}
