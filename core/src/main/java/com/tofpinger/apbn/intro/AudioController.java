package com.tofpinger.apbn.intro;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;

/**
 * Âm thanh tương tác dùng chung cho cảnh mở đầu và kết thúc. Chỉ phát hai âm thanh do AssetCatalog cung cấp:
 * fan.ogg và glass_crack.ogg. Không có API phát file tùy ý, không nhạc nền,
 * tiếng gió hay thoại.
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

    public static final float FAN_LOUD_VOLUME = 0.40f;
    public static final float FAN_QUIET_VOLUME = 0.03f;
    /** Thời gian giảm từ mức lớn xuống mức nhỏ sau khi hết đoạn mở đầu. */
    public static final float FAN_FADE_SECONDS = 1.0f;
    public static final float GLASS_CRACK_VOLUME = 1.0f;

    private final Sound fan;
    private final Sound glassCrack;

    private long fanInstanceId = -1L;
    private boolean fanPlaying;
    private boolean fanSettled;
    private float fanElapsed;
    private boolean disposed;

    public AudioController(AssetCatalog assets) {
        if (assets == null) {
            throw new IllegalArgumentException("AudioController: AssetCatalog không được null.");
        }
        this.fan = assets.getFanSound();
        this.glassCrack = assets.getGlassCrackSound();
    }

    /** Bắt đầu tiếng quạt (lớn trong đoạn mở đầu rồi giảm nhỏ). Bỏ qua nếu quạt đang chạy. */
    public void startFan() {
        requireActive();
        if (fanPlaying) {
            return;
        }
        long id = fan.loop(FAN_LOUD_VOLUME);
        if (id == -1L) {
            Gdx.app.error(TAG, "Không phát được " + GameConfig.SOUND_FAN);
            return;
        }
        fanInstanceId = id;
        fanPlaying = true;
        fanSettled = false;
        fanElapsed = 0f;
    }

    /** Cập nhật đường giảm âm lượng của quạt; gọi mỗi khung hình. */
    public void update(float delta) {
        requireActive();
        if (!fanPlaying || fanSettled) {
            return;
        }
        fanElapsed += delta;
        float intro = GameConfig.INTRO_DURATION_SECONDS;
        if (fanElapsed <= intro) {
            return;
        }
        float t = MathUtils.clamp((fanElapsed - intro) / FAN_FADE_SECONDS, 0f, 1f);
        fan.setVolume(fanInstanceId, MathUtils.lerp(FAN_LOUD_VOLUME, FAN_QUIET_VOLUME, t));
        if (t >= 1f) {
            fanSettled = true;
        }
    }

    /** Phát một tiếng kính nứt cho mỗi lần va chạm vào cửa sổ. */
    public void onGlassCollision() {
        requireActive();
        if (glassCrack.play(GLASS_CRACK_VOLUME) == -1L) {
            Gdx.app.error(TAG, "Không phát được " + GameConfig.SOUND_GLASS_CRACK);
        }
    }

    /** Poynting thoát qua cửa sổ: dừng hẳn tiếng quạt. */
    public void onWindowExit() {
        requireActive();
        stopFan();
    }

    /** A cheap pitch/volume modulation of the fan already playing during the epilogue. */
    public void setRewindDistortion(float seconds) {
        requireActive();
        if (!fanPlaying) return;
        int step = (int)(seconds * 25f);
        fan.setPitch(fanInstanceId, step % 7 < 2 ? 0.68f : step % 5 == 0 ? 1.43f : 1.08f);
        fan.setVolume(fanInstanceId, step % 11 < 3 ? 0.02f : 0.07f);
    }

    /** Dừng mọi âm thanh đang phát (dùng khi tạm dừng/chuyển màn). */
    public void stopAll() {
        requireActive();
        stopFan();
        glassCrack.stop();
    }

    @Override
    public void dispose() {
        if (disposed) {
            return;
        }
        stopFan();
        glassCrack.stop();
        disposed = true;
    }

    /** Giữ nguyên vị trí phát khi mở menu; tiếp tục mà không khởi động lại tiếng quạt. */
    public void pause() {
        if (fanPlaying) fan.pause(fanInstanceId);
        glassCrack.pause();
    }

    public void resume() {
        if (fanPlaying) fan.resume(fanInstanceId);
        glassCrack.resume();
    }

    // ------------------------------------------------------------------ nội bộ

    private void stopFan() {
        if (fanPlaying) {
            fan.stop(fanInstanceId);
        }
        fanPlaying = false;
        fanSettled = false;
        fanInstanceId = -1L;
        fanElapsed = 0f;
    }

    private void requireActive() {
        if (disposed) {
            throw new IllegalStateException("AudioController: đã dispose.");
        }
    }
}
