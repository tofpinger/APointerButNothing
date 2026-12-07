package com.tofpinger.apbn.intro;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.tofpinger.apbn.audio.GameAudio;
import com.tofpinger.apbn.audio.GameAudio.Clip;
import com.tofpinger.apbn.audio.SoundEffect;

/**
 * Âm thanh tương tác của cảnh mở đầu: quạt, kính và tiếng cánh hoa tách nhẹ.
 * Screen nạp asset; controller theo dõi instance và áp dụng mức âm lượng trong Settings.
 *
 * Quy tắc:
 * - Quạt: startFan() phát lặp lớn trong GameConfig.INTRO_DURATION_SECONDS, sau đó giảm dần
 *   xuống mức nhỏ trong FAN_FADE_SECONDS và lặp nhỏ cho tới khi onWindowExit() dừng hẳn.
 *   Cần gọi update(delta) mỗi khung hình.
 * - Kính: onGlassCollision() phát một tiếng cho mỗi lần va chạm.
 *
 * Các Sound thuộc về AssetCatalog (AssetManager sẽ dispose), nên dispose() ở đây chỉ dừng
 * mọi âm thanh và không dispose Sound để tránh giải phóng hai lần.
 */
public final class AudioController implements Disposable {

    private static final String TAG = "AudioController";

    // Envelope tương đối; gain của từng file và Settings được tính trong GameAudio.
    public static final float FAN_LOUD_VOLUME = 1f;
    public static final float FAN_QUIET_VOLUME = 0.125f;
    /** Thời gian giảm từ mức lớn xuống mức nhỏ sau khi hết đoạn mở đầu. */
    public static final float FAN_FADE_SECONDS = 1.0f;
    public static final float GLASS_CRACK_VOLUME = 1.0f;

    private final Sound fan;
    private final Sound glassCrack;
    private final GameAudio mixer;
    private final SoundEffect petal;

    private long fanInstanceId = -1L;
    private boolean fanPlaying;
    private float fanElapsed;
    private boolean disposed;

    public AudioController(AssetCatalog assets, GameAudio mixer, Sound petalSound) {
        if (assets == null) {
            throw new IllegalArgumentException("AudioController: AssetCatalog không được null.");
        }
        this.fan = assets.getFanSound();
        this.glassCrack = assets.getGlassCrackSound();
        this.mixer = mixer;
        petal = new SoundEffect(mixer, Clip.PETAL, petalSound);
    }

    /** Bắt đầu tiếng quạt (lớn trong đoạn mở đầu rồi giảm nhỏ). Bỏ qua nếu quạt đang chạy. */
    public void startFan() {
        requireActive();
        if (fanPlaying) {
            return;
        }
        long id = fan.loop(mixer.volume(Clip.FAN) * FAN_LOUD_VOLUME);
        if (id == -1L) {
            Gdx.app.error(TAG, "Không phát được " + GameConfig.SOUND_FAN);
            return;
        }
        fanInstanceId = id;
        fanPlaying = true;
        fanElapsed = 0f;
    }

    /** Cập nhật giảm âm lượng quạt và thanh SFX của tiếng cánh hoa đang phát. */
    public void update(float delta) {
        requireActive();
        petal.update();
        if (!fanPlaying) {
            return;
        }
        fanElapsed += delta;
        float intro = GameConfig.INTRO_DURATION_SECONDS;
        float t = MathUtils.clamp((fanElapsed - intro) / FAN_FADE_SECONDS, 0f, 1f);
        fan.setVolume(fanInstanceId, mixer.volume(Clip.FAN)
                * MathUtils.lerp(FAN_LOUD_VOLUME, FAN_QUIET_VOLUME, t));
    }

    /** Phát một tiếng kính nứt cho mỗi lần va chạm vào cửa sổ. */
    public void onGlassCollision() {
        requireActive();
        if (glassCrack.play(mixer.volume(Clip.GLASS) * GLASS_CRACK_VOLUME) == -1L) {
            Gdx.app.error(TAG, "Không phát được " + GameConfig.SOUND_GLASS_CRACK);
        }
    }

    public void onPetalDetached() { requireActive(); petal.play(); }

    /** Poynting thoát qua cửa sổ: dừng hẳn tiếng quạt. */
    public void onWindowExit() {
        requireActive();
        stopFan();
    }

    /** Dừng mọi âm thanh đang phát (dùng khi tạm dừng/chuyển màn). */
    public void stopAll() {
        requireActive();
        stopFan();
        glassCrack.stop();
        petal.stop();
    }

    @Override
    public void dispose() {
        if (disposed) {
            return;
        }
        stopFan();
        glassCrack.stop();
        petal.stop();
        disposed = true;
    }

    /** Giữ nguyên vị trí phát khi mở menu; tiếp tục mà không khởi động lại tiếng quạt. */
    public void pause() {
        if (fanPlaying) fan.pause(fanInstanceId);
        glassCrack.pause();
        petal.pause();
    }

    public void resume() {
        if (fanPlaying) fan.resume(fanInstanceId);
        glassCrack.resume();
        petal.resume();
    }

    // ------------------------------------------------------------------ nội bộ

    private void stopFan() {
        if (fanPlaying) {
            fan.stop(fanInstanceId);
        }
        fanPlaying = false;
        fanInstanceId = -1L;
        fanElapsed = 0f;
    }

    private void requireActive() {
        if (disposed) {
            throw new IllegalStateException("AudioController: đã dispose.");
        }
    }
}
