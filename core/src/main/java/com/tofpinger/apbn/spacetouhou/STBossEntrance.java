package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;

/** Phát các mốc xuất hiện và vẽ bóng sáng của boss trước khi tạo tàu chiến đấu. */
final class STBossEntrance {
    // Mốc nhạc và dữ liệu trình diễn boss.
    // Các mốc đều tính bằng giây; cờ consumed bảo đảm mỗi cue chỉ được screen nhận một lần.

    static final int PHASE = 12;
    static final float START_TIME = 141.226f;
    static final float REVEAL_TIME = 142.856f;
    static final float READY_TIME = 143.856f;
    static final float X = 640f, Y = 558f, SIZE = 132f;
    private TextureRegion region;
    private float musicSeconds;
    private boolean startConsumed, revealConsumed, finishConsumed;

    // Khởi tạo và theo dõi thời gian xuất hiện.
    // Reset khi chơi lại phase 12, nhận đồng hồ nhạc và kiểm tra bóng sáng còn hiển thị hay không.

    void reset(TextureRegion region) {
        this.region = region;
        musicSeconds = 0f;
        startConsumed = revealConsumed = finishConsumed = false;
    }

    void update(float musicSeconds) {
        this.musicSeconds = musicSeconds;
    }

    boolean isVisible() {
        return musicSeconds >= START_TIME && musicSeconds < READY_TIME;
    }

    // Các cue chỉ phát một lần.
    // Báo bắt đầu, lóe sáng và tạo tàu thật; khi nhảy thời gian thì bỏ qua các hiệu ứng đã quá hạn.

    boolean takeStartCue() {
        if (startConsumed || musicSeconds < START_TIME) return false;
        startConsumed = true;
        return musicSeconds < READY_TIME;
    }

    boolean takeRevealCue() {
        if (revealConsumed || musicSeconds < REVEAL_TIME) return false;
        revealConsumed = true;
        // A seek past the accent must not replay an old screen flash.
        return musicSeconds - REVEAL_TIME < 0.2f;
    }

    boolean takeFinishCue() {
        if (finishConsumed || musicSeconds < READY_TIME) return false;
        finishConsumed = true;
        return true;
    }

    // Vẽ bóng sáng trước khi boss hiện hình.
    // Dùng alpha của texture tàu để vẽ nhiều lớp trắng; tàu chiến đấu thật được tạo ở screen sau đó.

    void draw(SpriteBatch batch, ShaderProgram silhouetteShader) {
        if (!isVisible() || region == null) return;
        float appear = smooth((musicSeconds - START_TIME) / 0.25f);
        float charge = smooth((musicSeconds - START_TIME) / (REVEAL_TIME - START_TIME));
        // Hold the charged silhouette until the live ship takes over at READY_TIME.
        float shimmer = 0.9f + 0.1f * MathUtils.sin((musicSeconds - START_TIME) * MathUtils.PI2 * 4f);
        float light = appear * (0.2f + 0.8f * charge) * shimmer;
        float previousColor = batch.getPackedColor();
        ShaderProgram previousShader = batch.getShader();

        batch.setShader(silhouetteShader);
        for (int layer = 3; layer >= 1; layer--) {
            float size = SIZE * (1f + layer * 0.055f + charge * 0.035f);
            batch.setColor(1f, 1f, 1f, light * 0.16f / layer);
            batch.draw(region, X - size / 2f, Y - size / 2f, size, size);
        }
        batch.setColor(1f, 1f, 1f, appear);
        batch.draw(region, X - SIZE / 2f, Y - SIZE / 2f, SIZE, SIZE);
        batch.setShader(previousShader);
        batch.setPackedColor(previousColor);
    }

    // Nội suy độ sáng.
    // Giới hạn đầu vào trong 0–1 rồi dùng đường cong mượt để đầu và cuối chuyển tiếp không bị giật.

    private static float smooth(float value) {
        float t = MathUtils.clamp(value, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
