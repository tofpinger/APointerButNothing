package com.tofpinger.apbn.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.progress.Chapter;

/** Điểm vào chung cho màn chơi, chọn chương và tiếp tục sau khi mở lại game. */
public final class MainMenuScreen extends ScreenAdapter {
    private final APointerButNothing game;
    private final MenuView menu;
    private final SettingsMenu settings;

    public MainMenuScreen(APointerButNothing game) {
        this.game = game;
        queueAssets();
        menu = new MenuView(game);
        settings = new SettingsMenu(game, menu);
    }

    @Override
    public void show() {
        showMain();
        Gdx.input.setInputProcessor(menu);
    }

    @Override
    public void render(float delta) {
        menu.draw(delta, null, false);
    }

    @Override
    public void resize(int width, int height) {
        menu.resize(width, height);
    }

    @Override
    public void hide() {
        if (Gdx.input.getInputProcessor() == menu) Gdx.input.setInputProcessor(null);
    }

    @Override
    public void dispose() {
        menu.dispose();
    }

    private void queueAssets() {
        MenuView.queueAssets(game);
        game.assets.finishLoading();
    }

    // Menu chính chỉ hiện Tiếp tục khi thực sự có dữ liệu lưu trên máy.
    private void showMain() {
        MenuItem begin = game.progress.hasSave()
            ? new MenuItem("Tiếp tục chơi", () -> game.openChapter(game.progress.currentChapter()))
            : new MenuItem("Bắt đầu chơi", () -> game.openChapter(Chapter.firstAvailable()));
        if (game.progress.hasSave()) {
            menu.show("A POINTER\nBUT NOTHING", "", true, null,
                begin, new MenuItem("Chọn chương", this::showChapters),
                new MenuItem("Chơi từ đầu", this::confirmNewGame),
                new MenuItem("Cài đặt", () -> settings.show(this::showMain, true)),
                new MenuItem("Thoát trò chơi", this::confirmQuit));
        } else {
            menu.show("A POINTER\nBUT NOTHING", "", true, null,
                begin, new MenuItem("Chọn chương", this::showChapters),
                new MenuItem("Cài đặt", () -> settings.show(this::showMain, true)),
                new MenuItem("Thoát trò chơi", this::confirmQuit));
        }
    }

    private void showChapters() {
        MenuItem[] choices = new MenuItem[Chapter.values().length + 1];
        int index = 0;
        for (Chapter chapter : Chapter.values()) {
            if (!game.progress.isUnlocked(chapter)) {
                choices[index++] = new MenuItem("???", null, false);
                continue;
            }
            String hint = game.progress.isCompleted(chapter) ? "Đã hoàn thành" : "";
            choices[index++] = new MenuItem(chapter.title, hint, () -> confirmChapter(chapter));
        }
        choices[index] = new MenuItem("Quay lại", this::showMain);
        menu.show("Chọn chương", "", false, this::showMain, choices);
    }

    private void confirmChapter(Chapter chapter) {
        if (!game.progress.hasSave()) {
            game.openChapter(chapter);
            return;
        }
        menu.show(chapter.title, "",
            false, this::showChapters,
            new MenuItem("Quay lại", this::showChapters),
            new MenuItem("Chơi chương này", () -> game.openChapter(chapter)));
    }

    private void confirmNewGame() {
        menu.show("Chơi lại từ đầu?", "",
            false, this::showMain,
            new MenuItem("Quay lại", this::showMain),
            new MenuItem("Bắt đầu lại", () -> game.openChapter(Chapter.firstAvailable())));
    }

    private void confirmQuit() {
        menu.show("Thoát trò chơi?", "",
            false, this::showMain,
            new MenuItem("Quay lại", this::showMain),
            new MenuItem("Thoát trò chơi", () -> Gdx.app.exit()));
    }

}
