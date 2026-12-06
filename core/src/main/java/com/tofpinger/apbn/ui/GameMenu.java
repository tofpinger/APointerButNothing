package com.tofpinger.apbn.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.progress.Chapter;

/** Menu trong màn chơi: tạm dừng hoặc thử lại sau khi thua, dùng chung cho game và các cảnh truyện. */
public final class GameMenu extends InputAdapter implements Disposable {
    private static final float COUNTDOWN_SECONDS = 3f;
    private final APointerButNothing game;
    private final Chapter chapter;
    private final Runnable restart;
    private final MenuView view;
    private final SettingsMenu settings;
    private final Runnable pauseAudio, resumeAudio;
    private InputMultiplexer gameplayInput;
    private Music music;
    private TextureRegion snapshot;
    private boolean requested;
    private boolean active;
    private boolean musicWasPlaying;
    private boolean waitingForRelease;
    private boolean failed;
    private String failureDetail = "";
    private boolean countdownRequested;
    private float countdownRemaining;
    private boolean resumedThisFrame;

    public GameMenu(APointerButNothing game, Chapter chapter, Runnable restart) {
        this(game, chapter, restart, () -> {}, () -> {});
    }

    public GameMenu(APointerButNothing game, Chapter chapter, Runnable restart,
                    Runnable pauseAudio, Runnable resumeAudio) {
        this.pauseAudio = pauseAudio;
        this.resumeAudio = resumeAudio;
        this.game = game;
        this.chapter = chapter;
        this.restart = restart;
        view = new MenuView(game);
        settings = new SettingsMenu(game, view);
    }

    // Gắn vào Screen sau khi nhạc và input gameplay đã được tạo.
    public void attach(InputProcessor gameplay, Music music) {
        this.music = music;
        requested = false;
        active = false;
        waitingForRelease = false;
        failed = false;
        failureDetail = "";
        countdownRequested = resumedThisFrame = false;
        countdownRemaining = 0f;
        musicWasPlaying = false;
        releaseSnapshot();
        gameplayInput = new InputMultiplexer(this, gameplay);
        Gdx.input.setInputProcessor(gameplayInput);
    }

    public void requestPause() {
        if (active || requested || failed) return;
        boolean counting = countdownRequested || countdownRemaining > 0f;
        countdownRequested = false;
        countdownRemaining = 0f;
        requested = true;
        if (!counting) musicWasPlaying = music != null && music.isPlaying();
        if (musicWasPlaying) music.pause();
        pauseAudio.run();
        Gdx.input.setInputProcessor(view);
    }

    // Screen gọi sau hiệu ứng chết/kết thúc. Màn thua không có đường tiếp tục trận đã kết thúc.
    public void requestFailure(String detail) {
        if (failed) return;
        failed = true;
        failureDetail = detail;
        waitingForRelease = musicWasPlaying = false;
        countdownRequested = false;
        countdownRemaining = 0f;
        if (music != null) music.stop();
        pauseAudio.run();
        requested = true;
        active = false;
        Gdx.input.setInputProcessor(view);
    }

    @Override
    public boolean keyDown(int keycode) {
        if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.P) {
            requestPause();
            return true;
        }
        if (countdownRequested || countdownRemaining > 0f) return true;
        if (keycode == Input.Keys.R) {
            restart.run();
            return true;
        }
        return requested || active;
    }

    // Khung chụp cảnh và khung vừa tiếp tục dùng delta 0, tránh chạy bù thời gian đếm ngược.
    public float gameplayDelta(float delta) {
        return requested || countdownRequested || resumedThisFrame ? 0f : delta;
    }

    // Screen gọi sau khi đặt lại màn. Chụp cảnh mới trước khi bắt đầu đếm, không chụp menu cũ.
    public void requestCountdown() {
        requested = active = waitingForRelease = failed = resumedThisFrame = false;
        failureDetail = "";
        countdownRequested = true;
        countdownRemaining = 0f;
        musicWasPlaying = music != null && music.isPlaying();
        if (musicWasPlaying) music.pause();
        pauseAudio.run();
        releaseSnapshot();
        Gdx.input.setInputProcessor(this);
    }

    // Gọi đầu render. Khi true, Screen dừng toàn bộ cập nhật và vẽ thế giới.
    public boolean renderIfOpen(float delta) {
        resumedThisFrame = false;
        if (countdownRemaining > 0f) {
            countdownRemaining = Math.max(0f, countdownRemaining - Math.max(0f, delta));
            if (countdownRemaining > 0f) {
                view.drawCountdown(countdownRemaining, snapshot);
                return true;
            }
            resumeGameplay();
            return false;
        }
        if (!active) return false;
        if (waitingForRelease && !activationHeld()) {
            if (chapter == Chapter.DANCING_LINE || chapter == Chapter.SPACE_TOUHOU) {
                beginCountdown();
                view.drawCountdown(countdownRemaining, snapshot);
                return true;
            }
            resumeGameplay();
            return false;
        }
        view.draw(delta, snapshot, true);
        return true;
    }

    // Chụp đúng một lần sau khi thế giới đã vẽ xong, trước khi đổi buffer.
    public void afterRender() {
        if ((!requested && !countdownRequested)
            || Gdx.graphics.getBackBufferWidth() <= 0 || Gdx.graphics.getBackBufferHeight() <= 0) return;
        releaseSnapshot();
        snapshot = GameFrame.capture();
        if (countdownRequested) {
            countdownRequested = false;
            beginCountdown();
            view.drawCountdown(countdownRemaining, snapshot);
            return;
        }
        active = true;
        requested = false;
        if (failed) showFailure();
        else showMain();
        view.draw(1f / 60f, snapshot, true);
    }

    private void beginCountdown() {
        active = waitingForRelease = false;
        countdownRemaining = COUNTDOWN_SECONDS;
        Gdx.input.setInputProcessor(this);
    }

    private void resumeGameplay() {
        active = waitingForRelease = false;
        resumedThisFrame = true;
        Gdx.input.setInputProcessor(gameplayInput);
        if (musicWasPlaying && music != null) music.play();
        resumeAudio.run();
        releaseSnapshot();
    }

    private void showFailure() {
        String subtitle = chapter.title + (failureDetail.isEmpty() ? "" : "\n" + failureDetail);
        view.show("Chưa phải kết thúc", subtitle, false, null,
            new MenuItem("Thử lại", restart),
            new MenuItem("Về màn hình chính", game::openMainMenu));
        // Người chơi thường vẫn giữ phím bắn lúc chết; chờ thả rồi mới nhận thao tác chọn.
        view.waitForRelease();
    }

    private void showMain() {
        view.show("Tạm dừng", chapter.title, false, this::continueGame,
            new MenuItem("Tiếp tục chơi", this::continueGame),
            new MenuItem("Chơi lại", this::confirmRestart),
            new MenuItem("Hướng dẫn điều khiển", this::showControls),
            new MenuItem("Cài đặt", () -> settings.show(this::showMain, false)),
            new MenuItem("Về màn hình chính", this::confirmLeave));
    }

    private void continueGame() {
        // Chờ thả Space/chuột để thao tác chọn menu không thành bắn hay đổi hướng.
        waitingForRelease = true;
    }

    private boolean activationHeld() {
        return Gdx.input.isKeyPressed(Input.Keys.SPACE) || Gdx.input.isKeyPressed(Input.Keys.ENTER)
            || Gdx.input.isKeyPressed(Input.Keys.ESCAPE) || Gdx.input.isKeyPressed(Input.Keys.P)
            || Gdx.input.isButtonPressed(Input.Buttons.LEFT);
    }

    private void showControls() {
        view.show("Hướng dẫn điều khiển", chapter.controls, false, this::showMain,
            new MenuItem("Quay lại", this::showMain));
    }

    private void confirmRestart() {
        view.show("Chơi lại chương này?", "", false, this::showMain,
            new MenuItem("Quay lại", this::showMain),
            new MenuItem("Chơi lại", restart));
    }

    private void confirmLeave() {
        view.show("Về màn hình chính?", "",
            false, this::showMain,
            new MenuItem("Quay lại", this::showMain),
            new MenuItem("Về màn hình chính", game::openMainMenu));
    }

    public void resize(int width, int height) {
        view.resize(width, height);
    }

    public void hide() {
        if (music != null) music.stop();
        InputProcessor current = Gdx.input.getInputProcessor();
        if (current == gameplayInput || current == view || current == this) Gdx.input.setInputProcessor(null);
    }

    private void releaseSnapshot() {
        if (snapshot != null) {
            snapshot.getTexture().dispose();
            snapshot = null;
        }
    }

    @Override
    public void dispose() {
        releaseSnapshot();
        view.dispose();
    }
}
