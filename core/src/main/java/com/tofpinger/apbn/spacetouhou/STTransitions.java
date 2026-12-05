package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.Viewport;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Chuyển cảnh Touhou: boss tạo hình, kết màn theo nhạc và bản sao tàu tan biến. */
final class STTransitions {
    // Mốc nhạc và dữ liệu trình diễn boss.
    // Các mốc đều tính bằng giây; cờ consumed bảo đảm mỗi cue chỉ được screen nhận một lần.

    static final int BOSS_PHASE = 12;
    static final float BOSS_START_TIME = 141.226f;
    static final float BOSS_REVEAL_TIME = 142.856f;
    static final float BOSS_READY_TIME = 143.856f;
    static final float COLOR_REVEAL_DURATION = 0.4f;
    static final float BOSS_X = 640f, BOSS_Y = 558f, BOSS_SIZE = 132f;
    private TextureRegion bossRegion;
    private float musicSeconds;
    private boolean startConsumed, revealConsumed, finishConsumed;

    // Lịch đoạn kết và trạng thái đã chốt.
    // Mốc tính bằng giây nhạc; lưu vị trí xuất phát, kết quả thắng/thua và boss còn sống ở đầu đoạn kết.

    static final float ENDING_START_TIME = 174.25f;
    static final float BOSS_FADE_DURATION = 1.2f;
    static final float ARRIVAL_TIME = 175.67f;
    static final float SHRINK_END_TIME = 178.25f;
    static final float WHITE_TIME = 178.9f;
    static final float DISSOLVE_END_TIME = 178.65f;
    static final float TRACK_DURATION = 180.096f;

    private final Vector2 departure = new Vector2();
    private boolean endingStarted, successful, bossRemaining;
    private ShaderProgram lightShader;

    // Vòng đời bộ chuyển cảnh.
    // Reset mọi trạng thái khi chơi lại; shader ánh sáng được giữ đến khi screen dispose.

    void reset(TextureRegion bossRegion) {
        this.bossRegion = bossRegion;
        musicSeconds = 0f;
        startConsumed = revealConsumed = finishConsumed = false;
        departure.setZero();
        endingStarted = successful = bossRemaining = false;
    }

    void dispose() {
        if (lightShader != null) lightShader.dispose();
        lightShader = null;
    }

    // Theo dõi thời gian xuất hiện boss.
    // Nhận đồng hồ nhạc và kiểm tra bóng sáng còn hiển thị hay không.

    void updateEntrance(float musicSeconds) {
        this.musicSeconds = musicSeconds;
    }

    boolean isBossVisible() {
        return musicSeconds >= BOSS_START_TIME && musicSeconds < BOSS_READY_TIME;
    }

    // Các cue chỉ phát một lần.
    // Báo bắt đầu, lóe sáng và tạo tàu thật; khi nhảy thời gian thì bỏ qua các hiệu ứng đã quá hạn.

    boolean takeBossStartCue() {
        if (startConsumed || musicSeconds < BOSS_START_TIME) return false;
        startConsumed = true;
        return musicSeconds < BOSS_READY_TIME;
    }

    boolean takeBossRevealCue() {
        if (revealConsumed || musicSeconds < BOSS_REVEAL_TIME) return false;
        revealConsumed = true;
        // A seek past the accent must not replay an old screen flash.
        return musicSeconds - BOSS_REVEAL_TIME < 0.2f;
    }

    boolean takeBossReadyCue() {
        if (finishConsumed || musicSeconds < BOSS_READY_TIME) return false;
        finishConsumed = true;
        return true;
    }

    // Vẽ bóng sáng rồi hiện màu tàu ở cuối quá trình tạo hình.
    // Trong 400 ms cuối, quầng trắng và lớp trắng phủ tàu giảm dần; vị trí giữ nguyên đến khi bàn giao tàu thật.

    void drawBossEntrance(SpriteBatch batch, ShaderProgram silhouetteShader) {
        if (!isBossVisible() || bossRegion == null) return;
        float appear = smooth((musicSeconds - BOSS_START_TIME) / 0.25f);
        float charge = smooth((musicSeconds - BOSS_START_TIME) / (BOSS_REVEAL_TIME - BOSS_START_TIME));
        float revealed = smooth((musicSeconds - (BOSS_READY_TIME - COLOR_REVEAL_DURATION)) / COLOR_REVEAL_DURATION);
        float whiteOpacity = appear * (1f - revealed);
        float shimmer = 0.9f + 0.1f * MathUtils.sin((musicSeconds - BOSS_START_TIME) * MathUtils.PI2 * 4f);
        float light = whiteOpacity * (0.2f + 0.8f * charge) * shimmer;
        float previousColor = batch.getPackedColor();
        ShaderProgram previousShader = batch.getShader();

        batch.setShader(silhouetteShader);
        for (int layer = 3; layer >= 1; layer--) {
            float size = BOSS_SIZE * (1f + layer * 0.055f + charge * 0.035f);
            batch.setColor(1f, 1f, 1f, light * 0.16f / layer);
            batch.draw(bossRegion, BOSS_X - size / 2f, BOSS_Y - size / 2f, size, size);
        }
        batch.setShader(previousShader);
        batch.setColor(1f, 1f, 1f, appear);
        batch.draw(bossRegion, BOSS_X - BOSS_SIZE / 2f, BOSS_Y - BOSS_SIZE / 2f, BOSS_SIZE, BOSS_SIZE);
        if (whiteOpacity > 0f) {
            batch.setShader(silhouetteShader);
            batch.setColor(1f, 1f, 1f, whiteOpacity);
            batch.draw(bossRegion, BOSS_X - BOSS_SIZE / 2f, BOSS_Y - BOSS_SIZE / 2f, BOSS_SIZE, BOSS_SIZE);
            batch.setShader(previousShader);
        }
        batch.setPackedColor(previousColor);
    }

    // Chốt kết quả và điều khiển đường bay.
    // Kiểm tra điểm, boss, HP ở đầu đoạn kết; nếu thắng thì đưa tàu nguyên kích thước đến tâm hố.

    boolean beginEnding(float seconds, int score, boolean bossDefeated, STPlayerShip player) {
        if (endingStarted || seconds < ENDING_START_TIME) return false;
        endingStarted = true;
        bossRemaining = !bossDefeated;
        successful = score >= STWhiteHole.SCORE_TARGET && bossDefeated && player.getHealth() > 0;
        departure.set(player.pos);
        updateEnding(seconds, player);
        return true;
    }

    void updateEnding(float seconds, STPlayerShip player) {
        if (!endingStarted) return;
        musicSeconds = Math.max(ENDING_START_TIME, seconds);
        if (successful) {
            float travel = smooth((musicSeconds - ENDING_START_TIME) / (ARRIVAL_TIME - ENDING_START_TIME));
            player.pos.set(MathUtils.lerp(departure.x, STWhiteHole.X, travel),
                MathUtils.lerp(departure.y, STWhiteHole.Y, travel));
        }
    }

    // Trạng thái và tiến độ các hiệu ứng.
    // Tính alpha của boss, tiến độ tan hố khi thua và ánh sáng khi thắng từ cùng một đồng hồ nhạc.

    boolean isEnding() {
        return endingStarted;
    }

    boolean isSuccessful() {
        return endingStarted && successful;
    }

    boolean isFinished() {
        return endingStarted && musicSeconds >= TRACK_DURATION;
    }

    float combatOpacity() {
        float fadeDuration = bossRemaining ? BOSS_FADE_DURATION : 0.55f;
        return endingStarted ? 1f - smooth((musicSeconds - ENDING_START_TIME) / fadeDuration) : 1f;
    }

    float dissolveProgress() {
        // Let the surviving boss fade away before the portal starts to dissolve.
        float start = ENDING_START_TIME + (bossRemaining ? BOSS_FADE_DURATION : 0f);
        return endingStarted && !successful
            ? smooth((musicSeconds - start) / (DISSOLVE_END_TIME - start)) : 0f;
    }

    float lightProgress() {
        return isSuccessful()
            ? MathUtils.clamp((musicSeconds - ARRIVAL_TIME) / (WHITE_TIME - ARRIVAL_TIME), 0f, 1f) : 0f;
    }

    // Vẽ tàu và ánh sáng của đoạn thắng.
    // Đến tâm trước, rồi thu nhỏ chậm; ánh sáng vàng nhạt lan từ tâm và kết thúc bằng toàn màn trắng.

    void drawPlayer(SpriteBatch batch, TextureRegion region, STPlayerShip player) {
        float intake = successful
            ? MathUtils.clamp((musicSeconds - ARRIVAL_TIME) / (SHRINK_END_TIME - ARRIVAL_TIME), 0f, 1f) : 0f;
        float opacity = 1f - smooth((intake - 0.7f) / 0.3f);
        if (opacity <= 0f) return;
        float scale = 1f - smooth(intake) * 0.94f;
        float width = player.width * scale, height = player.height * scale;
        float previousColor = batch.getPackedColor();
        batch.setColor(1f, 1f, 1f, opacity);
        batch.draw(region, player.pos.x - width / 2f, player.pos.y - height / 2f, width, height);
        batch.setPackedColor(previousColor);
    }

    void drawLight(SpriteBatch batch, ShapeDrawer shapes, Viewport world, Viewport screen) {
        float progress = lightProgress();
        if (progress <= 0f) return;
        ensureLightShader();
        float originX = (world.getScreenX() + STWhiteHole.X / world.getWorldWidth() * world.getScreenWidth())
            / Gdx.graphics.getWidth();
        float originY = (world.getScreenY() + STWhiteHole.Y / world.getWorldHeight() * world.getScreenHeight())
            / Gdx.graphics.getHeight();
        ShaderProgram previousShader = batch.getShader();
        float previousColor = batch.getPackedColor();
        screen.apply();
        batch.setProjectionMatrix(screen.getCamera().combined);
        batch.setShader(lightShader);
        batch.begin();
        lightShader.setUniformf("u_resolution", Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        lightShader.setUniformf("u_origin", originX, originY);
        lightShader.setUniformf("u_progress", progress);
        shapes.update();
        shapes.setColor(1f, 1f, 1f, 1f);
        shapes.filledRectangle(0f, 0f, screen.getWorldWidth(), screen.getWorldHeight());
        batch.end();
        batch.setShader(previousShader);
        batch.setPackedColor(previousColor);
    }

    // Các hàm hỗ trợ chuyển tiếp.
    // Tạo shader khi cần và dùng chung đường cong 0–1 để chuyển động, độ sáng không bị giật.

    private void ensureLightShader() {
        if (lightShader == null) lightShader = STShaders.createEndingLight();
    }

    private static float smooth(float value) {
        float t = MathUtils.clamp(value, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}

/** Giữ một bản sao hình tàu để vẽ hiệu ứng chết độc lập với tàu đã trả về pool. */
final class STDeathEffect {
    // Hình tàu và tiến độ tan.
    // Sprite giữ hình dáng lúc chết; tỷ lệ, thời lượng và tuổi hiệu ứng độc lập với đối tượng gốc.

    private static final float FADE_START = 0.15f;
    private final Sprite silhouette;
    private final float scaleX, scaleY, duration;
    private float age;

    // Khởi tạo bản sao và theo dõi thời lượng.
    // Chụp texture, vị trí, tỷ lệ, góc xoay của tàu; tuổi hiệu ứng chạy riêng sau khi tàu đã chết.

    STDeathEffect(TextureRegion region, float x, float y, float width, float height,
        float scaleX, float scaleY, float rotation, float duration) {
        silhouette = new Sprite(region);
        silhouette.setSize(width, height);
        silhouette.setOriginCenter();
        silhouette.setPosition(x - width / 2f, y - height / 2f);
        silhouette.setRotation(rotation);
        this.scaleX = scaleX;
        this.scaleY = scaleY;
        this.duration = duration;
    }

    void update(float delta) {
        age = Math.min(duration, age + Math.max(0f, delta));
    }

    boolean isFinished() {
        return age >= duration;
    }

    // Vẽ tàu trắng mờ dần.
    // Giữ nguyên hình tàu, thêm một bản quầng sáng rất nhẹ và giảm alpha theo tiến độ hiệu ứng.

    void draw(SpriteBatch batch) {
        if (isFinished()) return;
        float progress = age / duration;
        float fade = 1f - MathUtils.clamp((progress - FADE_START) / (1f - FADE_START), 0f, 1f);
        float opacity = fade * fade;

        // A faint, slightly expanding copy softens the edge of the white flash.
        float glowScale = 1.04f + progress * 0.06f;
        silhouette.setScale(scaleX * glowScale, scaleY * glowScale);
        silhouette.setColor(0.88f, 0.95f, 1f, opacity * 0.1f);
        silhouette.draw(batch);
        silhouette.setScale(scaleX, scaleY);
        silhouette.setColor(1f, 1f, 1f, opacity);
        silhouette.draw(batch);
    }
}
