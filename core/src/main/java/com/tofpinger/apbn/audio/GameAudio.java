package com.tofpinger.apbn.audio;

import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.math.MathUtils;

/** Mức âm lượng dùng chung. Screen vẫn tự nạp asset; lớp này chỉ tính gain và lưu Settings. */
public final class GameAudio {
    public enum Bus { MUSIC, EFFECTS, AMBIENCE }

    /** Gain đã cân theo LUFS/peak của asset; âm thanh ngắn được cân theo vai trò và mức đỉnh.
     * Nhạc game khoảng -20 LUFS, nhạc truyện khoảng -22 LUFS.
     * Linked Tune dùng phần mở đầu yên hơn của bài, hiện phát đến hết cảnh kết.
     */
    public enum Clip {
        ROOM("audio/story/intro.ogg", Bus.MUSIC, 0.84f), // Nguồn đã nâng 12 dB vì bản gốc quá nhỏ.
        BEACH("audio/story/beach.ogg", Bus.MUSIC, 0.30f),
        END("audio/story/end.ogg", Bus.MUSIC, 0.43f),
        LINKED_TUNE("audio/Linked Tune.mp3", Bus.MUSIC, 0.84f),
        DANCING_LINE("audio/sunnyrain.wav", Bus.MUSIC, 0.30f),
        TOUHOU("audio/melodiniq_riel.mp3", Bus.MUSIC, 0.51f),
        LEGACY_LINE("audio/intro.ogg", Bus.MUSIC, 0.41f),
        REWIND("audio/Glitch.mp3", Bus.EFFECTS, 0.14f), // Nguồn mới rất lớn (-7.3 LUFS), hạ khoảng 17 dB.
        GLASS("audio/story/glass_crack.ogg", Bus.EFFECTS, 0.60f),
        PETAL("audio/story/flower/petal.wav", Bus.EFFECTS, 0.42f),
        DEATH("audio/die_sound.wav", Bus.EFFECTS, 0.80f),
        WATER_SPLASH("audio/water_splash_sound.wav", Bus.EFFECTS, 0.65f),
        SKY_FALL("audio/sky_fall_sound.wav", Bus.EFFECTS, 0.42f),
        PLAYER_SHOT("audio/touhou_graze.mp3", Bus.EFFECTS, 0.07f),
        FAN("audio/story/fan.ogg", Bus.AMBIENCE, 0.24f),
        SEA_WAVES("audio/story/sea_waves.wav", Bus.AMBIENCE, 0.34f),

        // SFX Chương III: cùng mức đỉnh -2.5 dBFS; nền rung trầm dùng gain nhỏ hơn tiếng va/nứt.
        HORIZON_GRAB("audio/story/horizon/grab.wav", Bus.EFFECTS, 0.28f),
        HORIZON_BOUNDARY("audio/story/horizon/boundary.wav", Bus.EFFECTS, 0.45f),
        HORIZON_CRACK("audio/story/horizon/crack.wav", Bus.EFFECTS, 0.45f),
        HORIZON_RUMBLE("audio/story/horizon/rumble.wav", Bus.EFFECTS, 0.20f),
        HORIZON_PULL("audio/story/horizon/pull.wav", Bus.EFFECTS, 0.35f);

        public final String path;
        public final Bus bus;
        private final float gain;

        Clip(String path, Bus bus, float gain) {
            this.path = path;
            this.bus = bus;
            this.gain = gain;
        }
    }

    private final Preferences preferences;
    private float master;
    private final float[] levels = new float[Bus.values().length];

    public GameAudio(Preferences preferences) {
        this.preferences = preferences;
        master = validLevel(preferences.getFloat("master", 1f));
        for (Bus bus : Bus.values()) {
            levels[bus.ordinal()] = validLevel(preferences.getFloat(bus.name(), 1f));
        }
    }

    /** Âm lượng thực = gain của file × master × nhóm âm thanh × envelope của cảnh. */
    public float volume(Clip clip) {
        return master * levels[clip.bus.ordinal()] * clip.gain;
    }

    public float getMaster() { return master; }
    public float getLevel(Bus bus) { return levels[bus.ordinal()]; }
    public void setMaster(float value) { master = validLevel(value); }
    public void setLevel(Bus bus, float value) { levels[bus.ordinal()] = validLevel(value); }

    /** Settings gọi khi xác nhận thay đổi, tránh ghi ổ đĩa liên tục khi kéo slider. */
    public void saveSettings() {
        preferences.putFloat("master", master);
        for (Bus bus : Bus.values()) preferences.putFloat(bus.name(), getLevel(bus));
        preferences.flush();
    }

    private static float validLevel(float value) {
        return Float.isFinite(value) ? MathUtils.clamp(value, 0f, 1f) : 1f;
    }
}
